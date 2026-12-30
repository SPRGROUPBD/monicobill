package com.example.data

import com.example.model.AppUser
import com.example.model.CleaningBill
import com.example.model.DeletePreviewRow
import com.example.model.DeliveryBill
import com.example.model.DinnerBill
import com.example.model.ExpenseItem
import com.example.model.HolidayInfo
import com.example.model.HsabBill
import com.example.model.HsabRow
import com.example.model.IouItem
import com.example.model.LunchBill
import com.example.model.OnlineUser
import com.example.model.TopSheetReport
import com.example.model.UserRole
import com.example.util.Formatters
import org.json.JSONArray
import org.json.JSONObject

/**
 * Unified repository connecting both Delivery/IOU and Office Bills suites
 * to the single Bill Management System Firebase Realtime Database (bill-managment-system-9eb4b).
 */
class BillRepository(
  private val client: FirebaseRtdbClient,
  private val session: SessionManager,
) {
  // ---- AUTH & USERS ----

  /** Looks up a user by userId or username inside RTDB Users node. */
  suspend fun lookupUser(query: String): Result<Pair<AppUser, String>> {
    val q = query.trim()
    if (q.isEmpty()) return Result.failure(IllegalArgumentException("Enter User ID"))
    return client.getObject("Users").mapCatching { root ->
      if (root == null) throw NoSuchElementException("No users found in database")
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val u = root.optJSONObject(k) ?: continue
        val uid = u.optString("userId", "")
        val uname = u.optString("username", "")
        val email = u.optString("email", "")
        if (uid.equals(q, ignoreCase = true) ||
          uname.equals(q, ignoreCase = true) ||
          email.equals(q, ignoreCase = true)
        ) {
          val storedCred = u.optString("passwordHash").ifBlank { u.optString("password") }
          return@mapCatching parseUser(k, u) to storedCred
        }
      }
      throw NoSuchElementException("User \"$q\" not found")
    }
  }

  /**
   * Verifies credentials against Firebase Auth (if email provided) or against the
   * user record in RTDB (supporting both SHA-256 hashed passwords and existing
   * legacy accounts migrated cleanly on next update).
   */
  suspend fun verifyUserLogin(user: AppUser, storedCredential: String, passwordInput: String): Result<AppUser> {
    if (!user.isActive) return Result.failure(SecurityException("This account is deactivated. Contact Admin."))
    if (passwordInput.isEmpty()) return Result.failure(IllegalArgumentException("Enter password"))

    // 1. If the user has an email address, prefer Firebase Auth verification first
    if (user.email.isNotBlank()) {
      val fbAuth = client.signInWithEmailPassword(user.email, passwordInput)
      if (fbAuth.isSuccess) {
        session.saveUser(user)
        return Result.success(user)
      }
    }

    // 2. Fallback: verify against hashed or existing RTDB password using constant-time comparison
    val inputHash = Formatters.hashPassword(passwordInput)
    val matchesHash = Formatters.constantTimeEquals(storedCredential, inputHash)
    val matchesLegacy = storedCredential.isNotBlank() && Formatters.constantTimeEquals(storedCredential, passwordInput)
    if (!matchesHash && !matchesLegacy) {
      return Result.failure(SecurityException("Incorrect password"))
    }
    session.saveUser(user)
    return Result.success(user)
  }

  suspend fun signInWithFirebaseEmail(email: String, password: String): Result<AppUser> {
    val authRes = client.signInWithEmailPassword(email, password)
    if (authRes.isFailure) return Result.failure(authRes.exceptionOrNull()!!)
    val lookup = lookupUser(email)
    val appUser = if (lookup.isSuccess) {
      val u = lookup.getOrThrow().first
      if (!u.isActive) {
        client.clearAuth()
        return Result.failure(SecurityException("This account is deactivated. Contact Admin."))
      }
      u
    } else {
      val sessionInfo = authRes.getOrThrow()
      AppUser(
        key = sessionInfo.localId,
        userId = sessionInfo.email.substringBefore("@"),
        name = sessionInfo.email.substringBefore("@").replaceFirstChar { it.uppercase() },
        email = sessionInfo.email,
        username = sessionInfo.email,
        role = UserRole.USER,
      )
    }
    session.saveUser(appUser)
    return Result.success(appUser)
  }

  suspend fun bootstrapFirstAdmin(
    userId: String,
    name: String,
    phone: String,
    depot: String,
    email: String,
    password: String,
  ): Result<AppUser> {
    if (password.length < 6) return Result.failure(IllegalArgumentException("Password must be at least 6 characters"))
    val existing = client.getObject("Users").getOrNull()
    if (existing != null && existing.length() > 0) {
      return Result.failure(IllegalStateException("Users already exist. Sign in with an existing account."))
    }
    var userKey = "admin_001"
    if (email.isNotBlank()) {
      client.signUpWithEmailPassword(email, password).getOrNull()?.let { auth ->
        userKey = auth.localId
      }
    }
    val hashed = Formatters.hashPassword(password)
    val obj = JSONObject()
      .put("userId", userId.trim())
      .put("name", name.trim())
      .put("phone", phone.trim())
      .put("depot", depot.trim().ifBlank { "Kushtia" })
      .put("username", userId.trim())
      .put("email", email.trim())
      .put("passwordHash", hashed)
      .put("role", UserRole.SUPERADMIN.key)
      .put("isActive", true)
    return client.putObject("Users/$userKey", obj).map {
      val user = AppUser(
        key = userKey,
        userId = userId.trim(),
        name = name.trim(),
        phone = phone.trim(),
        depot = depot.trim().ifBlank { "Kushtia" },
        username = userId.trim(),
        email = email.trim(),
        role = UserRole.SUPERADMIN,
        isActive = true,
      )
      session.saveUser(user)
      user
    }
  }

  suspend fun checkUserStillActive(userKey: String): Boolean {
    if (userKey.isBlank()) return false
    val raw = client.getRaw("Users/$userKey/isActive").getOrNull() ?: return true
    return raw.trim() != "false"
  }

  suspend fun fetchAllUsers(): Result<List<AppUser>> = client.getObject("Users").map { root ->
    val list = mutableListOf<AppUser>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        root.optJSONObject(k)?.let { list.add(parseUser(k, it)) }
      }
    }
    list.sortedBy { it.name.lowercase() }
  }

  suspend fun saveUser(
    existingKey: String?,
    userId: String,
    name: String,
    phone: String,
    depot: String,
    username: String,
    email: String,
    newPassword: String,
    role: UserRole,
    photoUrl: String,
  ): Result<Unit> {
    if (photoUrl.isNotBlank() && !Formatters.isSafeHttpUrl(photoUrl)) {
      return Result.failure(IllegalArgumentException("Photo URL must start with http:// or https://"))
    }
    val obj = JSONObject()
      .put("userId", userId.trim())
      .put("name", name.trim())
      .put("phone", phone.trim())
      .put("depot", depot.trim().ifBlank { "Kushtia" })
      .put("username", username.trim())
      .put("email", email.trim())
      .put("role", role.key)
      .put("photoUrl", photoUrl.trim())
    if (newPassword.isNotBlank()) {
      obj.put("passwordHash", Formatters.hashPassword(newPassword))
    }
    return if (existingKey.isNullOrBlank()) {
      obj.put("isActive", true)
      client.pushObject("Users", obj).map {}
    } else {
      client.patchObject("Users/$existingKey", obj)
    }
  }

  suspend fun updateProfile(
    userKey: String,
    name: String,
    phone: String,
    depot: String,
    username: String,
    photoUrl: String,
  ): Result<Unit> {
    if (photoUrl.isNotBlank() && !Formatters.isSafeHttpUrl(photoUrl)) {
      return Result.failure(IllegalArgumentException("Photo URL must start with http:// or https://"))
    }
    val obj = JSONObject()
      .put("name", name.trim())
      .put("phone", phone.trim())
      .put("depot", depot.trim().ifBlank { "Kushtia" })
      .put("username", username.trim())
      .put("photoUrl", photoUrl.trim())
    return client.patchObject("Users/$userKey", obj)
  }

  suspend fun changePassword(userKey: String, currentPass: String, newPass: String): Result<Unit> {
    if (newPass.length < 4) return Result.failure(IllegalArgumentException("Password too short"))
    val obj = client.getObject("Users/$userKey").getOrElse { return Result.failure(it) }
      ?: return Result.failure(NoSuchElementException("User not found"))
    val stored = obj.optString("passwordHash").ifBlank { obj.optString("password") }
    val valid = Formatters.constantTimeEquals(stored, Formatters.hashPassword(currentPass)) ||
      Formatters.constantTimeEquals(stored, currentPass)
    if (!valid) return Result.failure(SecurityException("Current password is incorrect"))
    val patch = JSONObject()
      .put("passwordHash", Formatters.hashPassword(newPass))
      .put("password", JSONObject.NULL)
    return client.patchObject("Users/$userKey", patch)
  }

  suspend fun toggleUserActive(userKey: String, active: Boolean): Result<Unit> =
    client.patchObject("Users/$userKey", JSONObject().put("isActive", active))

  suspend fun deleteUser(userKey: String): Result<Unit> =
    client.delete("Users/$userKey")

  // ---- PRESENCE ----

  suspend fun setOnlinePresence(user: AppUser) {
    val (ip, loc) = client.fetchPresenceMeta()
    val obj = JSONObject()
      .put("name", user.name)
      .put("role", user.role.key)
      .put("ip", ip)
      .put("location", loc)
      .put("lastOnline", System.currentTimeMillis())
    client.putObject("OnlineUsers/${user.key}", obj)
  }

  suspend fun removeOnlinePresence(userKey: String) {
    if (userKey.isNotBlank()) client.delete("OnlineUsers/$userKey")
  }

  suspend fun fetchOnlineUsers(): Result<List<OnlineUser>> = client.getObject("OnlineUsers").map { root ->
    val list = mutableListOf<OnlineUser>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        list.add(
          OnlineUser(
            key = k,
            name = o.optString("name", "Unknown"),
            role = o.optString("role", "user"),
            location = o.optString("location", "Unknown"),
            ip = o.optString("ip", "Unknown"),
            lastOnline = o.optLong("lastOnline", 0L),
          )
        )
      }
    }
    list.sortedByDescending { it.lastOnline }
  }

  // ---- DELIVERY BILLS ----

  suspend fun fetchAllBills(): Result<List<DeliveryBill>> = client.getObject("Bills").map { root ->
    session.saveCache("Bills", root?.toString() ?: "null")
    parseBillsTree(root)
  }.recoverCatching {
    val cached = session.loadCache("Bills")
    if (!cached.isNullOrBlank() && cached != "null") parseBillsTree(JSONObject(cached))
    else throw it
  }

  suspend fun saveDeliveryBill(
    bill: DeliveryBill,
    isEditing: Boolean,
    previousIou: IouItem? = null,
  ): Result<Unit> {
    val (year, month) = if (isEditing) bill.year to bill.month else Formatters.extractYearMonth(bill.effectiveDate)
    val daKey = if (isEditing) bill.daKey else Formatters.sanitizeKey(bill.daName)
    val expArr = JSONArray()
    bill.expenses.forEach { e ->
      expArr.put(
        JSONObject()
          .put("date", e.date)
          .put("from", e.from)
          .put("to", e.to)
          .put("mode", e.mode)
          .put("amount", e.amount)
          .put("da", e.da)
          .put("deduction", e.deduction)
      )
    }
    val obj = JSONObject()
      .put("daName", bill.daName)
      .put("depot", bill.depot)
      .put("depDate", bill.depDate)
      .put("retDate", bill.retDate)
      .put("submitDate", bill.submitDate)
      .put("route", bill.route)
      .put("mpo", bill.mpo)
      .put("summaryNo", bill.summaryNo)
      .put("invoiceVal", bill.invoiceVal)
      .put("returnVal", bill.returnVal)
      .put("soldVal", bill.soldVal)
      .put("invoiceQty", bill.invoiceQty)
      .put("bundleQty", bill.bundleQty)
      .put("totalAmount", bill.totalAmount)
      .put("originalAmount", bill.originalAmount)
      .put("deduction", bill.deduction)
      .put("status", bill.status)
      .put("timestamp", System.currentTimeMillis())
      .put("iouId", bill.iouId ?: JSONObject.NULL)
      .put("iouAmount", bill.iouAmount)
      .put("remarks", bill.remarks)
      .put("expenses", expArr)

    val writeRes = if (isEditing && bill.id.isNotBlank()) {
      client.patchObject("Bills/$year/$month/$daKey/${bill.id}", obj)
    } else {
      client.pushObject("Bills/$year/$month/$daKey", obj).map {}
    }
    if (writeRes.isSuccess) {
      // Update linked IOU status
      if (bill.status == "green" && !bill.iouId.isNullOrBlank()) {
        setIouStatusById(bill.iouId, "used")
      } else if (!bill.iouId.isNullOrBlank()) {
        setIouStatusById(bill.iouId, if (bill.status == "draft") "active" else "used")
      }
      if (previousIou != null && previousIou.id != bill.iouId) {
        client.patchObject(
          "IOU_List/${previousIou.year}/${previousIou.month}/${previousIou.daKey}/${previousIou.id}",
          JSONObject().put("status", "active"),
        )
      }
    }
    return writeRes
  }

  suspend fun saveDeduction(
    bill: DeliveryBill,
    updatedExpenses: List<ExpenseItem>,
    remarks: String,
    checkerName: String,
    isSuperAdmin: Boolean,
  ): Result<Unit> {
    val expArr = JSONArray()
    var gross = 0.0
    var ded = 0.0
    var net = 0.0
    updatedExpenses.forEach { e ->
      gross += e.gross
      ded += e.deduction
      net += e.net
      expArr.put(
        JSONObject()
          .put("date", e.date)
          .put("from", e.from)
          .put("to", e.to)
          .put("mode", e.mode)
          .put("amount", e.amount)
          .put("da", e.da)
          .put("deduction", e.deduction)
      )
    }
    val patch = JSONObject()
      .put("expenses", expArr)
      .put("originalAmount", gross)
      .put("deduction", ded)
      .put("totalAmount", net)
      .put("remarks", remarks)
      .put("status", "orange")
    if (isSuperAdmin) patch.put("recheckedBy", checkerName) else patch.put("checkedBy", checkerName)
    return client.patchObject("Bills/${bill.year}/${bill.month}/${bill.daKey}/${bill.id}", patch)
  }

  suspend fun approveBill(bill: DeliveryBill, approverName: String): Result<Unit> {
    val patch = JSONObject()
      .put("status", "green")
      .put("approvedBy", approverName)
    return client.patchObject("Bills/${bill.year}/${bill.month}/${bill.daKey}/${bill.id}", patch)
  }

  suspend fun deleteDeliveryBill(bill: DeliveryBill): Result<Unit> {
    val res = client.delete("Bills/${bill.year}/${bill.month}/${bill.daKey}/${bill.id}")
    if (res.isSuccess && !bill.iouId.isNullOrBlank()) {
      setIouStatusById(bill.iouId, "active")
    }
    return res
  }

  // ---- IOU LIST ----

  suspend fun fetchIous(monthFilter: String): Result<List<IouItem>> {
    val path = if (monthFilter.isNotBlank()) {
      val p = monthFilter.split("-")
      if (p.size == 2) "IOU_List/${p[0]}/${p[1]}" else "IOU_List"
    } else "IOU_List"

    return client.getObject(path).map { root ->
      session.saveCache("IOU_$monthFilter", root?.toString() ?: "null")
      parseIouTree(root, monthFilter)
    }.recoverCatching {
      val cached = session.loadCache("IOU_$monthFilter")
      if (!cached.isNullOrBlank() && cached != "null") parseIouTree(JSONObject(cached), monthFilter)
      else throw it
    }
  }

  suspend fun fetchAllIousRaw(): Result<List<IouItem>> = fetchIous("")

  suspend fun saveIou(item: IouItem, isEditing: Boolean): Result<Unit> {
    val (y, m) = if (isEditing) item.year to item.month else Formatters.extractYearMonth(item.date)
    val daKey = if (isEditing) item.daKey else Formatters.sanitizeKey(item.daName)
    val autoStatus = if (item.isNoBill) "used" else item.status.ifBlank { "active" }
    val obj = JSONObject()
      .put("date", item.date)
      .put("daId", item.daId)
      .put("daName", item.daName)
      .put("territory", item.territory)
      .put("mpo", item.mpo)
      .put("summary", item.summary)
      .put("sales", item.sales)
      .put("returnVal", item.returnVal)
      .put("soldVal", item.sales - item.returnVal)
      .put("qty", item.qty)
      .put("bundleQty", item.bundleQty)
      .put("taka", item.taka)
      .put("percent", item.percent)
      .put("status", autoStatus)
      .put("type", item.type)
      .put("remarks", item.remarks)
      .put("suggestPercent", item.suggestPercent)
    return if (isEditing && item.id.isNotBlank()) {
      client.patchObject("IOU_List/$y/$m/$daKey/${item.id}", obj)
    } else {
      client.pushObject("IOU_List/$y/$m/$daKey", obj).map {}
    }
  }

  suspend fun settleBillPaymentOntoPrevIou(
    prevIou: IouItem,
    extraPayable: Double,
    linkedBillKey: String,
    settledBy: String,
  ): Result<Unit> {
    val patch = JSONObject()
      .put("extraPayable", extraPayable)
      .put("linkedBillKey", linkedBillKey)
      .put("linkedBillSettledAt", System.currentTimeMillis())
      .put("linkedBillSettledBy", settledBy)
    return client.patchObject(
      "IOU_List/${prevIou.year}/${prevIou.month}/${prevIou.daKey}/${prevIou.id}",
      patch,
    )
  }

  suspend fun deleteIou(item: IouItem): Result<Unit> =
    client.delete("IOU_List/${item.year}/${item.month}/${item.daKey}/${item.id}")

  suspend fun setIouStatusById(iouId: String, status: String) {
    val all = fetchAllIousRaw().getOrNull() ?: return
    val target = all.firstOrNull { it.id == iouId } ?: return
    client.patchObject(
      "IOU_List/${target.year}/${target.month}/${target.daKey}/${target.id}",
      JSONObject().put("status", status),
    )
  }

  // ---- TOP SHEETS ----

  suspend fun fetchTopSheets(): Result<List<TopSheetReport>> = client.getObject("TopSheets").map { root ->
    val list = mutableListOf<TopSheetReport>()
    if (root != null) {
      val years = root.keys()
      while (years.hasNext()) {
        val y = years.next()
        val yObj = root.optJSONObject(y) ?: continue
        val months = yObj.keys()
        while (months.hasNext()) {
          val m = months.next()
          val mObj = yObj.optJSONObject(m) ?: continue
          val rIds = mObj.keys()
          while (rIds.hasNext()) {
            val rid = rIds.next()
            val r = mObj.optJSONObject(rid) ?: continue
            val detObj = r.optJSONObject("details")
            val details = mutableMapOf<String, Double>()
            if (detObj != null) {
              val dk = detObj.keys()
              while (dk.hasNext()) {
                val da = dk.next()
                details[da] = detObj.optDouble(da, 0.0)
              }
            }
            list.add(
              TopSheetReport(
                reportId = r.optString("reportId", rid),
                month = r.optString("month", "$y-$m"),
                monthLabel = r.optString("monthLabel", Formatters.fmtMonthLabel("$y-$m")),
                generatedAt = r.optLong("generatedAt", 0L),
                generatedBy = r.optString("generatedBy", ""),
                sales = r.optDouble("sales", 0.0),
                costPercent = r.optDouble("costPercent", 0.0),
                details = details,
                grandTotal = r.optDouble("grandTotal", details.values.sum()),
              )
            )
          }
        }
      }
    }
    list.sortedByDescending { it.generatedAt }
  }

  suspend fun generateTopSheet(
    monthYm: String,
    salesInput: Double,
    generatedBy: String,
    approvedBills: List<DeliveryBill>,
  ): Result<TopSheetReport> {
    val parts = monthYm.split("-")
    if (parts.size != 2) return Result.failure(IllegalArgumentException("Select a valid month"))
    val y = parts[0]
    val m = parts[1]
    val agg = sortedMapOf<String, Double>()
    approvedBills
      .filter { it.status == "green" && Formatters.isDateInMonth(it.effectiveDate, monthYm) }
      .forEach { b -> agg[b.daName] = (agg[b.daName] ?: 0.0) + b.totalAmount }
    if (agg.isEmpty()) return Result.failure(IllegalStateException("No approved bills found for $monthYm"))
    val existingObj = client.getObject("TopSheets/$y/$m").getOrNull()
    val nextIdx = (existingObj?.length() ?: 0) + 1
    val reportId = "KSDB$y$m${nextIdx.toString().padStart(2, '0')}"
    val grandTotal = agg.values.sum()
    val costPct = if (salesInput > 0) (grandTotal / salesInput) * 100.0 else 0.0
    val detailsJson = JSONObject()
    agg.forEach { (da, amt) -> detailsJson.put(da, amt) }
    val obj = JSONObject()
      .put("reportId", reportId)
      .put("month", monthYm)
      .put("monthLabel", Formatters.fmtMonthLabel(monthYm))
      .put("generatedAt", System.currentTimeMillis())
      .put("generatedBy", generatedBy)
      .put("sales", salesInput)
      .put("costPercent", costPct)
      .put("details", detailsJson)
      .put("grandTotal", grandTotal)
    return client.putObject("TopSheets/$y/$m/$reportId", obj).map {
      TopSheetReport(
        reportId = reportId,
        month = monthYm,
        monthLabel = Formatters.fmtMonthLabel(monthYm),
        generatedAt = System.currentTimeMillis(),
        generatedBy = generatedBy,
        sales = salesInput,
        costPercent = costPct,
        details = agg,
        grandTotal = grandTotal,
      )
    }
  }

  // ---- BACKUP / RESTORE / MONTH DELETE ----

  suspend fun exportBackupJson(monthYm: String, nodes: List<String>, exportedBy: String): Result<String> {
    val isMonth = monthYm.isNotBlank()
    val (y, m) = if (isMonth) Formatters.extractYearMonth("$monthYm-01") else "" to ""
    val dataObj = JSONObject()
    for (node in nodes) {
      val path = if (isMonth && node != "Users") "$node/$y/$m" else node
      val raw = client.getRaw(path).getOrElse { return Result.failure(it) }
      when {
        raw == "null" -> dataObj.put(node, JSONObject.NULL)
        raw.trimStart().startsWith("{") -> dataObj.put(node, JSONObject(raw))
        else -> dataObj.put(node, raw)
      }
    }
    val meta = JSONObject()
      .put("system", "Bill Management System")
      .put("depot", "Kushtia")
      .put("exportedAt", Formatters.todayIso())
      .put("exportedBy", exportedBy)
      .put("version", "2.0")
      .put("type", if (isMonth) "month-wise" else "full")
    if (isMonth) {
      meta.put("month", monthYm).put("year", y).put("monthNum", m)
    }
    val nodesArr = JSONArray()
    nodes.forEach { nodesArr.put(it) }
    meta.put("nodes", nodesArr)
    return Result.success(JSONObject().put("_meta", meta).put("data", dataObj).toString(2))
  }

  suspend fun restoreBackupJson(jsonText: String, replaceMode: Boolean, nodes: Set<String>): Result<String> {
    return runCatching {
      val root = JSONObject(jsonText)
      val meta = root.optJSONObject("_meta") ?: JSONObject()
      val data = root.optJSONObject("data") ?: root
      val isMonthWise = meta.optString("type") == "month-wise" &&
        meta.optString("year").isNotBlank() && meta.optString("monthNum").isNotBlank()
      val summary = mutableListOf<String>()
      for (node in nodes) {
        if (!data.has(node) || data.isNull(node)) {
          summary.add("$node: skipped (not in file)")
          continue
        }
        val payload = data.getJSONObject(node)
        val path = if (isMonthWise && node != "Users") {
          "$node/${meta.getString("year")}/${meta.getString("monthNum")}"
        } else node
        val res = if (replaceMode) client.putObject(path, payload) else client.patchObject(path, payload)
        res.getOrThrow()
        summary.add("$path: ${if (replaceMode) "replaced" else "merged"}")
      }
      summary.joinToString("\n")
    }
  }

  suspend fun previewDeleteMonth(monthYm: String, nodes: List<String>): List<DeletePreviewRow> {
    val parts = monthYm.split("-")
    if (parts.size != 2) return emptyList()
    val (y, m) = parts[0] to parts[1]
    return nodes.map { node ->
      val path = "$node/$y/$m"
      val res = client.getObject(path)
      if (res.isFailure) {
        DeletePreviewRow(node, path, 0, 0, emptyList(), res.exceptionOrNull()?.message)
      } else {
        val obj = res.getOrNull()
        var recCount = 0
        var groupCount = 0
        val samples = mutableListOf<String>()
        if (obj != null) {
          if (node == "TopSheets") {
            recCount = obj.length()
            groupCount = recCount
            val keys = obj.keys()
            while (keys.hasNext() && samples.size < 3) samples.add(keys.next())
          } else {
            val keys = obj.keys()
            while (keys.hasNext()) {
              val da = keys.next()
              val sub = obj.optJSONObject(da)
              if (sub != null) {
                recCount += sub.length()
                groupCount++
                if (samples.size < 3) samples.add("$da (${sub.length()})")
              }
            }
          }
        }
        DeletePreviewRow(node, path, recCount, groupCount, samples)
      }
    }
  }

  suspend fun deleteMonthNodes(monthYm: String, nodes: List<String>): Result<String> {
    val parts = monthYm.split("-")
    if (parts.size != 2) return Result.failure(IllegalArgumentException("Select a valid month"))
    val (y, m) = parts[0] to parts[1]
    val done = mutableListOf<String>()
    for (node in nodes) {
      val path = "$node/$y/$m"
      client.delete(path).getOrThrow()
      done.add("$path deleted")
    }
    return Result.success(done.joinToString("\n"))
  }

  // ---- OFFICE BILLS (SYNCED TO SAME bill-managment-system-9eb4b RTDB) ----

  suspend fun fetchHolidays(year: Int): List<HolidayInfo> {
    val cacheKey = "bdH_$year"
    val cached = session.loadCache(cacheKey)
    if (!cached.isNullOrBlank()) {
      runCatching {
        val arr = JSONArray(cached)
        return parseHolidaysArray(arr)
      }
    }
    val remote = client.fetchPublicHolidays(year).getOrNull()
    if (remote != null && remote.length() > 0) {
      session.saveCache(cacheKey, remote.toString())
      return parseHolidaysArray(remote)
    }
    return Formatters.fallbackBdHolidays(year)
  }

  suspend fun fetchLunchBills(): Result<List<LunchBill>> = client.getObject("lunchBills").map { root ->
    session.saveCache("lunchBills", root?.toString() ?: "null")
    parseLunchBills(root)
  }.recoverCatching {
    val c = session.loadCache("lunchBills")
    if (!c.isNullOrBlank() && c != "null") parseLunchBills(JSONObject(c)) else throw it
  }

  suspend fun saveLunchBill(b: LunchBill): Result<Unit> {
    val id = b.id.ifBlank { Formatters.newId("lb") }
    val obj = JSONObject()
      .put("id", id)
      .put("type", "lunch")
      .put("name", b.name)
      .put("month", b.month)
      .put("date", b.date)
      .put("total", b.totalDays)
      .put("friday", b.friday)
      .put("govtHoliday", b.govtHoliday)
      .put("othersHoliday", b.othersHoliday)
      .put("leave", b.leave)
      .put("working", b.working)
      .put("rate", b.rate)
      .put("amount", b.amount)
      .put("remarks", b.remarks)
      .put("timestamp", System.currentTimeMillis())
    return client.putObject("lunchBills/$id", obj)
  }

  suspend fun deleteLunchBill(id: String): Result<Unit> = client.delete("lunchBills/$id")

  suspend fun fetchCleaningBills(): Result<List<CleaningBill>> = client.getObject("cleanBills").map { root ->
    session.saveCache("cleanBills", root?.toString() ?: "null")
    parseCleaningBills(root)
  }.recoverCatching {
    val c = session.loadCache("cleanBills")
    if (!c.isNullOrBlank() && c != "null") parseCleaningBills(JSONObject(c)) else throw it
  }

  suspend fun saveCleaningBill(b: CleaningBill): Result<Unit> {
    val id = b.id.ifBlank { Formatters.newId("cb") }
    val obj = JSONObject()
      .put("id", id)
      .put("type", "clean")
      .put("billNo", b.billNo)
      .put("name", b.name)
      .put("designation", b.designation)
      .put("month", b.month)
      .put("date", b.date)
      .put("amount", b.amount)
      .put("remarks", b.remarks)
      .put("timestamp", System.currentTimeMillis())
    return client.putObject("cleanBills/$id", obj)
  }

  suspend fun deleteCleaningBill(id: String): Result<Unit> = client.delete("cleanBills/$id")

  suspend fun fetchDinnerBills(): Result<List<DinnerBill>> = client.getObject("dinnerBills").map { root ->
    session.saveCache("dinnerBills", root?.toString() ?: "null")
    parseDinnerBills(root)
  }.recoverCatching {
    val c = session.loadCache("dinnerBills")
    if (!c.isNullOrBlank() && c != "null") parseDinnerBills(JSONObject(c)) else throw it
  }

  suspend fun saveDinnerBill(b: DinnerBill): Result<Unit> {
    val id = b.id.ifBlank { Formatters.newId("db") }
    val obj = JSONObject()
      .put("id", id)
      .put("type", "dinner")
      .put("name", b.name)
      .put("date", b.date)
      .put("location", b.location)
      .put("purpose", b.purpose)
      .put("persons", b.persons)
      .put("cost", b.cost)
      .put("total", b.persons * b.cost)
      .put("remarks", b.remarks)
      .put("timestamp", System.currentTimeMillis())
    return client.putObject("dinnerBills/$id", obj)
  }

  suspend fun deleteDinnerBill(id: String): Result<Unit> = client.delete("dinnerBills/$id")

  suspend fun fetchHsabBills(): Result<List<HsabBill>> = client.getObject("hsabBills").map { root ->
    session.saveCache("hsabBills", root?.toString() ?: "null")
    parseHsabBills(root)
  }.recoverCatching {
    val c = session.loadCache("hsabBills")
    if (!c.isNullOrBlank() && c != "null") parseHsabBills(JSONObject(c)) else throw it
  }

  suspend fun saveHsabBill(b: HsabBill): Result<Unit> {
    val id = b.id.ifBlank { Formatters.newId("hb") }
    val arr = JSONArray()
    var total = 0.0
    b.rows.forEach { r ->
      total += r.total
      arr.put(
        JSONObject()
          .put("date", r.date)
          .put("hname", r.holidayName)
          .put("history", r.history)
          .put("rate", r.rate)
          .put("days", r.days)
          .put("total", r.total)
      )
    }
    val obj = JSONObject()
      .put("id", id)
      .put("type", "hsab")
      .put("billNo", b.billNo)
      .put("name", b.name)
      .put("designation", b.designation)
      .put("department", b.department)
      .put("month", b.month)
      .put("date", b.date)
      .put("rows", arr)
      .put("total", total)
      .put("timestamp", System.currentTimeMillis())
    return client.putObject("hsabBills/$id", obj)
  }

  suspend fun deleteHsabBill(id: String): Result<Unit> = client.delete("hsabBills/$id")

  // ---- PARSERS ----

  private fun parseUser(key: String, o: JSONObject) = AppUser(
    key = key,
    userId = o.optString("userId", ""),
    name = o.optString("name", ""),
    phone = o.optString("phone", ""),
    depot = o.optString("depot", "Kushtia"),
    username = o.optString("username", ""),
    email = o.optString("email", ""),
    role = UserRole.fromKey(o.optString("role", "user")),
    photoUrl = o.optString("photoUrl", "").takeIf { Formatters.isSafeHttpUrl(it) }.orEmpty(),
    isActive = if (o.has("isActive")) o.optBoolean("isActive", true) else true,
  )

  private fun parseBillsTree(root: JSONObject?): List<DeliveryBill> {
    if (root == null) return emptyList()
    val list = mutableListOf<DeliveryBill>()
    val years = root.keys()
    while (years.hasNext()) {
      val y = years.next()
      val yObj = root.optJSONObject(y) ?: continue
      val months = yObj.keys()
      while (months.hasNext()) {
        val m = months.next()
        val mObj = yObj.optJSONObject(m) ?: continue
        val das = mObj.keys()
        while (das.hasNext()) {
          val daKey = das.next()
          val daObj = mObj.optJSONObject(daKey) ?: continue
          val bIds = daObj.keys()
          while (bIds.hasNext()) {
            val bid = bIds.next()
            val b = daObj.optJSONObject(bid) ?: continue
            val exps = mutableListOf<ExpenseItem>()
            val arr = b.optJSONArray("expenses")
            if (arr != null) {
              for (i in 0 until arr.length()) {
                val e = arr.optJSONObject(i) ?: continue
                exps.add(
                  ExpenseItem(
                    date = e.optString("date"),
                    from = e.optString("from"),
                    to = e.optString("to"),
                    mode = e.optString("mode", "Rickshaw"),
                    amount = e.optDouble("amount", 0.0),
                    da = e.optDouble("da", 0.0),
                    deduction = e.optDouble("deduction", 0.0),
                  )
                )
              }
            }
            list.add(
              DeliveryBill(
                id = bid,
                year = y,
                month = m,
                daKey = daKey,
                daName = b.optString("daName", daKey),
                depot = b.optString("depot", "Kushtia"),
                depDate = b.optString("depDate"),
                retDate = b.optString("retDate"),
                submitDate = b.optString("submitDate"),
                route = b.optString("route"),
                mpo = b.optString("mpo"),
                summaryNo = b.optString("summaryNo"),
                invoiceVal = b.optDouble("invoiceVal", 0.0),
                returnVal = b.optDouble("returnVal", 0.0),
                soldVal = b.optDouble("soldVal", 0.0),
                invoiceQty = b.optInt("invoiceQty", 0),
                bundleQty = b.optInt("bundleQty", 0),
                totalAmount = b.optDouble("totalAmount", 0.0),
                originalAmount = b.optDouble("originalAmount", 0.0),
                deduction = b.optDouble("deduction", 0.0),
                status = b.optString("status", "red"),
                iouId = if (b.isNull("iouId")) null else b.optString("iouId").ifBlank { null },
                iouAmount = b.optDouble("iouAmount", 0.0),
                remarks = b.optString("remarks"),
                checkedBy = b.optString("checkedBy"),
                recheckedBy = b.optString("recheckedBy"),
                approvedBy = b.optString("approvedBy"),
                timestamp = b.optLong("timestamp", 0L),
                expenses = exps,
              )
            )
          }
        }
      }
    }
    return list.sortedByDescending { it.effectiveDate.ifBlank { it.timestamp.toString() } }
  }

  private fun parseIouTree(root: JSONObject?, scopedMonth: String): List<IouItem> {
    if (root == null) return emptyList()
    val list = mutableListOf<IouItem>()
    if (scopedMonth.isNotBlank() && scopedMonth.contains("-")) {
      val (y, m) = scopedMonth.split("-")[0] to scopedMonth.split("-")[1]
      val das = root.keys()
      while (das.hasNext()) {
        val daKey = das.next()
        val daObj = root.optJSONObject(daKey) ?: continue
        parseIouLeaf(daObj, y, m, daKey, list)
      }
    } else {
      val years = root.keys()
      while (years.hasNext()) {
        val y = years.next()
        val yObj = root.optJSONObject(y) ?: continue
        val months = yObj.keys()
        while (months.hasNext()) {
          val m = months.next()
          val mObj = yObj.optJSONObject(m) ?: continue
          val das = mObj.keys()
          while (das.hasNext()) {
            val daKey = das.next()
            val daObj = mObj.optJSONObject(daKey) ?: continue
            parseIouLeaf(daObj, y, m, daKey, list)
          }
        }
      }
    }
    return list.sortedByDescending { it.date }
  }

  private fun parseIouLeaf(daObj: JSONObject, y: String, m: String, daKey: String, out: MutableList<IouItem>) {
    val ids = daObj.keys()
    while (ids.hasNext()) {
      val id = ids.next()
      val o = daObj.optJSONObject(id) ?: continue
      out.add(
        IouItem(
          id = id,
          year = y,
          month = m,
          daKey = daKey,
          date = o.optString("date"),
          daId = o.optString("daId"),
          daName = o.optString("daName", daKey),
          territory = o.optString("territory"),
          mpo = o.optString("mpo"),
          summary = o.optString("summary"),
          sales = o.optDouble("sales", 0.0),
          returnVal = o.optDouble("returnVal", 0.0),
          soldVal = o.optDouble("soldVal", 0.0),
          qty = o.optInt("qty", 0),
          bundleQty = o.optInt("bundleQty", 0),
          taka = o.optDouble("taka", 0.0),
          percent = o.optString("percent", "0"),
          status = o.optString("status", "active"),
          type = o.optString("type", "Delivery"),
          remarks = o.optString("remarks"),
          suggestPercent = o.optDouble("suggestPercent", 2.5),
          extraPayable = if (o.has("extraPayable") && !o.isNull("extraPayable")) o.optDouble("extraPayable") else null,
          linkedBillKey = if (o.isNull("linkedBillKey")) null else o.optString("linkedBillKey").ifBlank { null },
        )
      )
    }
  }

  private fun parseHolidaysArray(arr: JSONArray): List<HolidayInfo> {
    val list = mutableListOf<HolidayInfo>()
    for (i in 0 until arr.length()) {
      val o = arr.optJSONObject(i) ?: continue
      val d = o.optString("date")
      val n = o.optString("name", o.optString("localName"))
      if (d.isNotBlank() && n.isNotBlank()) list.add(HolidayInfo(d, n))
    }
    return list.sortedBy { it.date }
  }

  private fun parseLunchBills(root: JSONObject?): List<LunchBill> {
    if (root == null) return emptyList()
    val list = mutableListOf<LunchBill>()
    val keys = root.keys()
    while (keys.hasNext()) {
      val k = keys.next()
      val o = root.optJSONObject(k) ?: continue
      list.add(
        LunchBill(
          id = o.optString("id", k),
          name = o.optString("name"),
          month = o.optString("month"),
          date = o.optString("date"),
          totalDays = o.optInt("total", 0),
          friday = o.optInt("friday", 0),
          govtHoliday = o.optInt("govtHoliday", 0),
          othersHoliday = o.optInt("othersHoliday", 0),
          leave = o.optInt("leave", 0),
          working = o.optInt("working", 0),
          rate = o.optDouble("rate", 60.0),
          amount = o.optDouble("amount", 0.0),
          remarks = o.optString("remarks"),
          timestamp = o.optLong("timestamp", 0L),
        )
      )
    }
    return list.sortedByDescending { it.timestamp }
  }

  private fun parseCleaningBills(root: JSONObject?): List<CleaningBill> {
    if (root == null) return emptyList()
    val list = mutableListOf<CleaningBill>()
    val keys = root.keys()
    while (keys.hasNext()) {
      val k = keys.next()
      val o = root.optJSONObject(k) ?: continue
      list.add(
        CleaningBill(
          id = o.optString("id", k),
          billNo = o.optString("billNo"),
          name = o.optString("name"),
          designation = o.optString("designation", "Depot In-charge"),
          month = o.optString("month"),
          date = o.optString("date"),
          amount = o.optDouble("amount", 0.0),
          remarks = o.optString("remarks"),
          timestamp = o.optLong("timestamp", 0L),
        )
      )
    }
    return list.sortedByDescending { it.timestamp }
  }

  private fun parseDinnerBills(root: JSONObject?): List<DinnerBill> {
    if (root == null) return emptyList()
    val list = mutableListOf<DinnerBill>()
    val keys = root.keys()
    while (keys.hasNext()) {
      val k = keys.next()
      val o = root.optJSONObject(k) ?: continue
      list.add(
        DinnerBill(
          id = o.optString("id", k),
          name = o.optString("name"),
          date = o.optString("date"),
          location = o.optString("location"),
          purpose = o.optString("purpose"),
          persons = o.optDouble("persons", 0.0),
          cost = o.optDouble("cost", 0.0),
          total = o.optDouble("total", 0.0),
          remarks = o.optString("remarks"),
          timestamp = o.optLong("timestamp", 0L),
        )
      )
    }
    return list.sortedByDescending { it.timestamp }
  }

  private fun parseHsabBills(root: JSONObject?): List<HsabBill> {
    if (root == null) return emptyList()
    val list = mutableListOf<HsabBill>()
    val keys = root.keys()
    while (keys.hasNext()) {
      val k = keys.next()
      val o = root.optJSONObject(k) ?: continue
      val rows = mutableListOf<HsabRow>()
      val arr = o.optJSONArray("rows")
      if (arr != null) {
        for (i in 0 until arr.length()) {
          val r = arr.optJSONObject(i) ?: continue
          rows.add(
            HsabRow(
              date = r.optString("date"),
              holidayName = r.optString("hname"),
              history = r.optString("history"),
              rate = r.optDouble("rate", 0.0),
              days = r.optDouble("days", 1.0),
            )
          )
        }
      }
      list.add(
        HsabBill(
          id = o.optString("id", k),
          billNo = o.optString("billNo"),
          name = o.optString("name"),
          designation = o.optString("designation", "DIC"),
          department = o.optString("department", "Distribution"),
          month = o.optString("month"),
          date = o.optString("date"),
          rows = rows,
          total = o.optDouble("total", 0.0),
          timestamp = o.optLong("timestamp", 0L),
        )
      )
    }
    return list.sortedByDescending { it.timestamp }
  }
}
