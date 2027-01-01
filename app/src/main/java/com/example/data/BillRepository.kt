package com.example.data

import com.example.model.AppUser
import com.example.model.AttConfig
import com.example.model.AttDayRecord
import com.example.model.AttHoliday
import com.example.model.AttStaffUser
import com.example.model.AttendanceRecord
import com.example.model.BankDeposit
import com.example.model.BankItem
import com.example.model.CleaningBill
import com.example.model.CompanyConfig
import com.example.model.ConvBill
import com.example.model.ConvIou
import com.example.model.ConvLocation
import com.example.model.ConvRow
import com.example.model.DamageRepacking
import com.example.model.DccApplicant
import com.example.model.DccApplication
import com.example.model.DccForm
import com.example.model.DccMgmtPerson
import com.example.model.DccSignatures
import com.example.model.DccUserAccount
import com.example.model.DeletePreviewRow
import com.example.model.DeliveryBill
import com.example.model.DepotBillItem
import com.example.model.DepotCategory
import com.example.model.DepotConfig
import com.example.model.DepotParticular
import com.example.model.DinnerBill
import com.example.model.DmgChallan
import com.example.model.DmgEntry
import com.example.model.DmgProduct
import com.example.model.DmgReason
import com.example.model.DmgSignatures
import com.example.model.DoctorHonorarium
import com.example.model.ExpenseItem
import com.example.model.HolidayInfo
import com.example.model.HonDoctor
import com.example.model.HonMpo
import com.example.model.HonMpoTransfer
import com.example.model.HonPayOrder
import com.example.model.HonSalesAlloc
import com.example.model.HonSalesEntry
import com.example.model.HonSettings
import com.example.model.HonSlab
import com.example.model.HsabBill
import com.example.model.HsabRow
import com.example.model.IouItem
import com.example.model.LunchBill
import com.example.model.OnlineUser
import com.example.model.TopSheetReport
import com.example.model.TransportBill
import com.example.model.UserRole
import com.example.util.Formatters
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Unified repository connecting both Delivery/IOU and Office Bills suites
 * to the single Bill Management System Firebase Realtime Database (bill-managment-system-9eb4b).
 */
class BillRepository(
  private val client: FirebaseRtdbClient,
  private val session: SessionManager,
) {
  // ---- COMPANIES, DEPOTS & MASTER REGISTRY ----

  suspend fun fetchCompanies(): Result<List<CompanyConfig>> = runCatching {
    val root = client.getMasterObject("Companies").getOrNull()
    val list = mutableListOf<CompanyConfig>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        val c = parseCompany(k, o)
        if (c.name.isNotBlank()) list.add(c)
      }
    }
    if (list.none { it.isDefault || it.id == FirebaseConfig.DEFAULT_COMPANY_ID }) {
      list.add(0, FirebaseConfig.defaultCompany())
    }
    list.sortedWith(compareByDescending<CompanyConfig> { it.isDefault }.thenBy { it.name.lowercase() })
  }

  suspend fun saveCompany(
    company: CompanyConfig,
    powerAdminPassword: String,
    isEditing: Boolean,
  ): Result<CompanyConfig> {
    if (company.name.isBlank()) return Result.failure(IllegalArgumentException("Enter Company Name"))
    if (company.powerAdminId.isBlank() && !company.isDefault) {
      return Result.failure(IllegalArgumentException("Enter Power Admin ID"))
    }
    if (company.powerAdminName.isBlank() && !company.isDefault) {
      return Result.failure(IllegalArgumentException("Enter Power Admin Name"))
    }
    if (!isEditing && !company.isDefault && powerAdminPassword.isBlank()) {
      return Result.failure(IllegalArgumentException("Enter Power Admin Password"))
    }
    val cleanUrl = FirebaseConfig.normalizeDatabaseUrl(company.databaseUrl)
    if (cleanUrl.isNotBlank() && !FirebaseConfig.isValidFirebaseRtdbUrl(cleanUrl)) {
      return Result.failure(IllegalArgumentException("Company Database URL must be https://*.firebasedatabase.app or https://*.firebaseio.com"))
    }
    val cleanAtt = FirebaseConfig.normalizeDatabaseUrl(company.attendanceDbUrl)
    val cleanDmg = FirebaseConfig.normalizeDatabaseUrl(company.damageDbUrl)
    val cleanDcc = FirebaseConfig.normalizeDatabaseUrl(company.dccDbUrl)
    val cleanHon = FirebaseConfig.normalizeDatabaseUrl(company.honorariumDbUrl)
    listOf(cleanAtt, cleanDmg, cleanDcc, cleanHon).forEach { opt ->
      if (opt.isNotBlank() && !FirebaseConfig.isValidFirebaseRtdbUrl(opt)) {
        return Result.failure(IllegalArgumentException("Optional module DB URL must be https://*.firebasedatabase.app or https://*.firebaseio.com"))
      }
    }

    val id = if (isEditing && company.id.isNotBlank()) company.id
    else Formatters.sanitizeKey(company.name.trim().lowercase().replace(Regex("\\s+"), "_"))
      .ifBlank { Formatters.newId("comp") }
    val isDefault = company.isDefault || id == FirebaseConfig.DEFAULT_COMPANY_ID
    val paId = company.powerAdminId.trim()
    val paKey = company.powerAdminKey.ifBlank {
      if (paId.isNotBlank()) "pa_${id}_${Formatters.sanitizeKey(paId)}" else ""
    }
    val now = System.currentTimeMillis()
    val finalDbUrl = cleanUrl.ifBlank { if (isDefault) FirebaseConfig.DATABASE_URL.trimEnd('/') else "" }

    val obj = JSONObject()
      .put("id", id)
      .put("name", company.name.trim())
      .put("address", company.address.trim())
      .put("phone", company.phone.trim())
      .put("logo", company.logo.trim())
      .put("powerAdminKey", paKey)
      .put("powerAdminId", paId)
      .put("powerAdminName", company.powerAdminName.trim())
      .put("apiKey", company.apiKey.trim())
      .put("authDomain", company.authDomain.trim())
      .put("databaseUrl", finalDbUrl)
      .put("projectId", company.projectId.trim())
      .put("storageBucket", company.storageBucket.trim())
      .put("messagingSenderId", company.messagingSenderId.trim())
      .put("appId", company.appId.trim())
      .put("measurementId", company.measurementId.trim())
      .put("attendanceDbUrl", cleanAtt)
      .put("damageDbUrl", cleanDmg)
      .put("dccDbUrl", cleanDcc)
      .put("honorariumDbUrl", cleanHon)
      .put("isDefault", isDefault)
      .put("isActive", if (isDefault) true else company.isActive)
      .put("createdAt", if (company.createdAt > 0L) company.createdAt else now)
      .put("updatedAt", now)

    val saveRes = client.putMasterObject("Companies/$id", obj)
    if (saveRes.isFailure) return Result.failure(saveRes.exceptionOrNull()!!)

    // Create / update Power Admin account in Master Users & UserDirectory
    if (paKey.isNotBlank() && paId.isNotBlank()) {
      val paObj = JSONObject()
        .put("userId", paId)
        .put("username", paId)
        .put("name", company.powerAdminName.trim().ifBlank { "${company.name.trim()} Admin" })
        .put("phone", company.phone.trim())
        .put("companyId", id)
        .put("companyName", company.name.trim())
        .put("depot", "ALL")
        .put("depotId", "")
        .put("role", UserRole.POWERADMIN.key)
        .put("isActive", if (isDefault) true else company.isActive)
      if (powerAdminPassword.isNotBlank()) {
        paObj.put("passwordHash", Formatters.hashPassword(powerAdminPassword))
      }
      if (!isEditing) {
        client.putMasterObject("Users/$paKey", paObj)
        client.putMasterObject("UserDirectory/$paKey", paObj)
      } else {
        val existingPa = client.getMasterObject("Users/$paKey").getOrNull()
        if (existingPa == null) {
          client.putMasterObject("Users/$paKey", paObj)
          client.putMasterObject("UserDirectory/$paKey", paObj)
        } else {
          client.patchMasterObject("Users/$paKey", paObj)
          client.patchMasterObject("UserDirectory/$paKey", paObj)
        }
      }
    }
    return Result.success(parseCompany(id, obj))
  }

  suspend fun deleteCompany(company: CompanyConfig): Result<Unit> {
    if (company.isDefault || company.id == FirebaseConfig.DEFAULT_COMPANY_ID) {
      return Result.failure(IllegalArgumentException("Default Monico Pharma company cannot be deleted"))
    }
    if (company.powerAdminKey.isNotBlank()) {
      client.deleteMaster("Users/${company.powerAdminKey}")
      client.deleteMaster("UserDirectory/${company.powerAdminKey}")
    }
    return client.deleteMaster("Companies/${company.id}")
  }

  private fun parseCompany(key: String, o: JSONObject) = CompanyConfig(
    id = o.optString("id", key).ifBlank { key },
    name = o.optString("name", key),
    address = o.optString("address", ""),
    phone = o.optString("phone", ""),
    logo = o.optString("logo", ""),
    powerAdminKey = o.optString("powerAdminKey", ""),
    powerAdminId = o.optString("powerAdminId", ""),
    powerAdminName = o.optString("powerAdminName", ""),
    apiKey = o.optString("apiKey", ""),
    authDomain = o.optString("authDomain", ""),
    databaseUrl = FirebaseConfig.normalizeDatabaseUrl(o.optString("databaseUrl", o.optString("databaseURL", ""))),
    projectId = o.optString("projectId", ""),
    storageBucket = o.optString("storageBucket", ""),
    messagingSenderId = o.optString("messagingSenderId", ""),
    appId = o.optString("appId", ""),
    measurementId = o.optString("measurementId", ""),
    attendanceDbUrl = FirebaseConfig.normalizeDatabaseUrl(o.optString("attendanceDbUrl", "")),
    damageDbUrl = FirebaseConfig.normalizeDatabaseUrl(o.optString("damageDbUrl", "")),
    dccDbUrl = FirebaseConfig.normalizeDatabaseUrl(o.optString("dccDbUrl", "")),
    honorariumDbUrl = FirebaseConfig.normalizeDatabaseUrl(o.optString("honorariumDbUrl", "")),
    isDefault = o.optBoolean("isDefault", key == FirebaseConfig.DEFAULT_COMPANY_ID),
    isActive = o.optBoolean("isActive", true),
    createdAt = o.optLong("createdAt", 0L),
    updatedAt = o.optLong("updatedAt", 0L),
  )

  suspend fun fetchDepots(): Result<List<DepotConfig>> = runCatching {
    val root = client.getMasterObject("Depots").getOrNull()
    val list = mutableListOf<DepotConfig>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        val d = parseDepot(k, o)
        if (d.name.isNotBlank() && FirebaseConfig.isValidFirebaseRtdbUrl(d.databaseUrl)) {
          list.add(d)
        }
      }
    }
    if (list.none { it.isDefault || it.id == FirebaseConfig.DEFAULT_DEPOT_ID }) {
      val def = FirebaseConfig.defaultDepot()
      list.add(0, def)
    }
    list.sortedWith(compareByDescending<DepotConfig> { it.isDefault }.thenBy { it.name.lowercase() })
  }

  suspend fun saveDepot(depot: DepotConfig, isEditing: Boolean): Result<DepotConfig> {
    val cleanUrl = FirebaseConfig.normalizeDatabaseUrl(depot.databaseUrl)
    val cleanAtt = FirebaseConfig.normalizeDatabaseUrl(depot.attendanceDbUrl)
    val cleanDmg = FirebaseConfig.normalizeDatabaseUrl(depot.damageDbUrl)
    val cleanDcc = FirebaseConfig.normalizeDatabaseUrl(depot.dccDbUrl)
    val cleanHon = FirebaseConfig.normalizeDatabaseUrl(depot.honorariumDbUrl)
    if (depot.name.isBlank()) return Result.failure(IllegalArgumentException("Enter Depot Name"))
    if (depot.code.isBlank()) return Result.failure(IllegalArgumentException("Enter Depot Code"))
    if (!FirebaseConfig.isValidFirebaseRtdbUrl(cleanUrl)) {
      return Result.failure(IllegalArgumentException("Database URL must be https://*.firebasedatabase.app or https://*.firebaseio.com"))
    }
    listOf(cleanAtt, cleanDmg, cleanDcc, cleanHon).forEach { opt ->
      if (opt.isNotBlank() && !FirebaseConfig.isValidFirebaseRtdbUrl(opt)) {
        return Result.failure(IllegalArgumentException("Optional module DB URL must be https://*.firebasedatabase.app or https://*.firebaseio.com"))
      }
    }
    val id = if (isEditing && depot.id.isNotBlank()) depot.id
    else Formatters.sanitizeKey(
      "${depot.companyId.ifBlank { FirebaseConfig.DEFAULT_COMPANY_ID }}_${depot.name.trim().lowercase()}".replace(Regex("\\s+"), "_")
    ).ifBlank { Formatters.newId("depot") }
    val now = System.currentTimeMillis()
    val isDefault = depot.isDefault || id == FirebaseConfig.DEFAULT_DEPOT_ID
    val compId = if (isDefault) FirebaseConfig.DEFAULT_COMPANY_ID else depot.companyId.ifBlank { FirebaseConfig.DEFAULT_COMPANY_ID }
    val obj = JSONObject()
      .put("id", id)
      .put("companyId", compId)
      .put("code", depot.code.trim().uppercase())
      .put("name", depot.name.trim())
      .put("address", depot.address.trim())
      .put("phone", depot.phone.trim())
      .put("apiKey", depot.apiKey.trim())
      .put("authDomain", depot.authDomain.trim())
      .put("databaseUrl", cleanUrl)
      .put("projectId", depot.projectId.trim())
      .put("storageBucket", depot.storageBucket.trim())
      .put("messagingSenderId", depot.messagingSenderId.trim())
      .put("appId", depot.appId.trim())
      .put("measurementId", depot.measurementId.trim())
      .put("attendanceDbUrl", cleanAtt)
      .put("damageDbUrl", cleanDmg)
      .put("dccDbUrl", cleanDcc)
      .put("honorariumDbUrl", cleanHon)
      .put("isDefault", isDefault)
      .put("isActive", if (isDefault) true else depot.isActive)
      .put("createdAt", if (depot.createdAt > 0L) depot.createdAt else now)
      .put("updatedAt", now)
    return client.putMasterObject("Depots/$id", obj).map {
      parseDepot(id, obj)
    }
  }

  suspend fun deleteDepot(depot: DepotConfig): Result<Unit> {
    if (depot.isDefault || depot.id == FirebaseConfig.DEFAULT_DEPOT_ID) {
      return Result.failure(IllegalArgumentException("Default Kushtia depot cannot be deleted"))
    }
    return client.deleteMaster("Depots/${depot.id}")
  }

  suspend fun testDepotConnection(url: String): Result<Boolean> = client.pingUrl(url)

  fun clearDepotCaches() = session.clearDepotCaches()

  /**
   * Ensures strict depot-level isolation:
   * - Default Kushtia depot keeps root paths for backward compatibility.
   * - Any non-default depot sharing its RTDB URL with Master or another depot is scoped under DepotsData/{depotId}.
   */
  fun scopePrefixForDepot(depot: DepotConfig, allDepots: List<DepotConfig> = emptyList()): String {
    if (depot.isDefault || depot.id == FirebaseConfig.DEFAULT_DEPOT_ID) return ""
    val normUrl = FirebaseConfig.normalizeDatabaseUrl(depot.databaseUrl)
    val sharesWithMaster = normUrl == FirebaseConfig.normalizeDatabaseUrl(client.masterBaseUrl)
    val sharesWithOther = allDepots.count { FirebaseConfig.normalizeDatabaseUrl(it.databaseUrl) == normUrl } > 1
    return if (sharesWithMaster || sharesWithOther) "DepotsData/${depot.id}" else ""
  }

  fun setActiveDatabase(depot: DepotConfig, allDepots: List<DepotConfig> = emptyList()) {
    val scope = scopePrefixForDepot(depot, allDepots)
    client.setActiveDatabaseUrl(depot.databaseUrl, scope)
    session.saveActiveDepot(
      depotId = depot.id,
      databaseUrl = depot.databaseUrl,
      attendanceDbUrl = depot.attendanceDbUrl,
      damageDbUrl = depot.damageDbUrl,
      dccDbUrl = depot.dccDbUrl,
      honorariumDbUrl = depot.honorariumDbUrl,
      companyId = depot.companyId,
    )
  }

  fun moduleDbUrl(module: String): String =
    session.loadModuleDbUrl(module).ifBlank { client.activeBaseUrl }

  private fun modPath(module: String, path: String): String =
    client.mapModulePath(module, path)

  private fun parseDepot(key: String, o: JSONObject) = DepotConfig(
    id = o.optString("id", key).ifBlank { key },
    companyId = o.optString("companyId", FirebaseConfig.DEFAULT_COMPANY_ID).ifBlank { FirebaseConfig.DEFAULT_COMPANY_ID },
    code = o.optString("code", ""),
    name = o.optString("name", key),
    address = o.optString("address", ""),
    phone = o.optString("phone", ""),
    apiKey = o.optString("apiKey", ""),
    authDomain = o.optString("authDomain", ""),
    databaseUrl = FirebaseConfig.normalizeDatabaseUrl(o.optString("databaseUrl", o.optString("databaseURL", ""))),
    projectId = o.optString("projectId", ""),
    storageBucket = o.optString("storageBucket", ""),
    messagingSenderId = o.optString("messagingSenderId", ""),
    appId = o.optString("appId", ""),
    measurementId = o.optString("measurementId", ""),
    attendanceDbUrl = FirebaseConfig.normalizeDatabaseUrl(o.optString("attendanceDbUrl", "")),
    damageDbUrl = FirebaseConfig.normalizeDatabaseUrl(o.optString("damageDbUrl", "")),
    dccDbUrl = FirebaseConfig.normalizeDatabaseUrl(o.optString("dccDbUrl", "")),
    honorariumDbUrl = FirebaseConfig.normalizeDatabaseUrl(o.optString("honorariumDbUrl", "")),
    isDefault = o.optBoolean("isDefault", key == FirebaseConfig.DEFAULT_DEPOT_ID),
    isActive = o.optBoolean("isActive", true),
    createdAt = o.optLong("createdAt", 0L),
    updatedAt = o.optLong("updatedAt", 0L),
  )

  private fun matchUserInObject(root: JSONObject?, query: String, fallbackDepot: DepotConfig? = null): Pair<AppUser, String>? {
    if (root == null) return null
    val keys = root.keys()
    while (keys.hasNext()) {
      val k = keys.next()
      val u = root.optJSONObject(k) ?: continue
      val uid = u.optString("userId", "")
      val uname = u.optString("username", "")
      val email = u.optString("email", "")
      if (uid.equals(query, ignoreCase = true) ||
        uname.equals(query, ignoreCase = true) ||
        email.equals(query, ignoreCase = true) ||
        k.equals(query, ignoreCase = true)
      ) {
        val storedCred = u.optString("passwordHash").ifBlank { u.optString("password") }
        val parsed = parseUser(k, u)
        val user = if (parsed.depotId.isBlank() && fallbackDepot != null) {
          parsed.copy(depotId = fallbackDepot.id, depot = parsed.depot.ifBlank { fallbackDepot.name })
        } else parsed
        return user to storedCred
      }
    }
    return null
  }

  // ---- AUTH & USERS ----

  /** Looks up a user by userId or username across Master Users, UserDirectory, and active depot DBs. */
  suspend fun lookupUser(query: String): Result<Pair<AppUser, String>> {
    val q = query.trim()
    if (q.isEmpty()) return Result.failure(IllegalArgumentException("Enter User ID"))
    return runCatching {
      // 1. Check Master Users (includes Kushtia users and KS if saved)
      val masterUsers = client.getMasterObject("Users").getOrNull()
      matchUserInObject(masterUsers, q, FirebaseConfig.defaultDepot())?.let { return@runCatching it }

      // 2. Check Master UserDirectory index (for other depots)
      val dirUsers = client.getMasterObject("UserDirectory").getOrNull()
      matchUserInObject(dirUsers, q, null)?.let { return@runCatching it }

      // 3. Check each active depot's own Bill_Management_System/Users folder (scoped if sharing DB)
      val depots = fetchDepots().getOrDefault(listOf(FirebaseConfig.defaultDepot()))
      for (d in depots.filter { it.isActive }) {
        val scope = scopePrefixForDepot(d, depots)
        val path = if (scope.isBlank()) "Bill_Management_System/Users" else "$scope/Bill_Management_System/Users"
        val depotUsers = client.getObjectAtUrl(d.databaseUrl, path).getOrNull()
        matchUserInObject(depotUsers, q, d)?.let { return@runCatching it }
        // Read-only fallback for pre-migration non-default depot users
        if (!d.isDefault) {
          val legacyPath = if (scope.isBlank()) "Users" else "$scope/Users"
          val legacyUsers = client.getObjectAtUrl(d.databaseUrl, legacyPath, isMaster = true).getOrNull()
          matchUserInObject(legacyUsers, q, d)?.let { return@runCatching it }
        }
      }

      // 4. Bootstrap System Admin KS (salted SHA-256 hash only; no raw password literal)
      if (q.equals(FirebaseConfig.SYSTEM_ADMIN_ID, ignoreCase = true) ||
        q.equals(FirebaseConfig.SYSTEM_ADMIN_KEY, ignoreCase = true)
      ) {
        val sysUser = AppUser(
          key = FirebaseConfig.SYSTEM_ADMIN_KEY,
          userId = FirebaseConfig.SYSTEM_ADMIN_ID,
          name = FirebaseConfig.SYSTEM_ADMIN_NAME,
          companyId = "ALL",
          companyName = "All Companies",
          depot = "ALL",
          depotId = "",
          username = FirebaseConfig.SYSTEM_ADMIN_ID,
          role = UserRole.SYSTEMADMIN,
          isActive = true,
        )
        return@runCatching sysUser to FirebaseConfig.SYSTEM_ADMIN_PASSWORD_HASH
      }

      throw NoSuchElementException("User \"$q\" not found")
    }
  }

  /**
   * Verifies credentials against hashed or existing RTDB password using constant-time comparison.
   * For System Admin KS bootstrap, seeds Users/sysadmin_ks with salted SHA-256 hash in Master DB.
   */
  suspend fun verifyUserLogin(user: AppUser, storedCredential: String, passwordInput: String): Result<AppUser> {
    if (!user.isActive) return Result.failure(SecurityException("This account is deactivated. Contact Admin."))
    if (passwordInput.isEmpty()) return Result.failure(IllegalArgumentException("Enter password"))

    val inputHash = Formatters.hashPassword(passwordInput)
    val matchesHash = Formatters.constantTimeEquals(storedCredential, inputHash)
    val matchesLegacy = storedCredential.isNotBlank() && Formatters.constantTimeEquals(storedCredential, passwordInput)
    if (!matchesHash && !matchesLegacy) {
      return Result.failure(SecurityException("Incorrect password"))
    }
    if (user.key == FirebaseConfig.SYSTEM_ADMIN_KEY && user.role == UserRole.SYSTEMADMIN) {
      val existing = client.getMasterObject("Users/${FirebaseConfig.SYSTEM_ADMIN_KEY}").getOrNull()
      if (existing == null) {
        val obj = JSONObject()
          .put("userId", FirebaseConfig.SYSTEM_ADMIN_ID)
          .put("username", FirebaseConfig.SYSTEM_ADMIN_ID)
          .put("name", FirebaseConfig.SYSTEM_ADMIN_NAME)
          .put("role", UserRole.SYSTEMADMIN.key)
          .put("depot", "ALL")
          .put("depotId", "")
          .put("passwordHash", FirebaseConfig.SYSTEM_ADMIN_PASSWORD_HASH)
          .put("isActive", true)
        client.putMasterObject("Users/${FirebaseConfig.SYSTEM_ADMIN_KEY}", obj)
      }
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
    if (password.isEmpty()) return Result.failure(IllegalArgumentException("Enter a password"))
    val existing = client.getObject("Users").getOrNull()
    if (existing != null && existing.length() > 0) {
      return Result.failure(IllegalStateException("Users already exist. Sign in with an existing account."))
    }
    val userKey = Formatters.sanitizeKey(userId.trim()).ifBlank { "admin_001" }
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
    if (userKey == FirebaseConfig.SYSTEM_ADMIN_KEY || userKey.startsWith("pa_")) {
      val obj = client.getMasterObject("Users/$userKey").getOrNull() ?: return true
      return obj.optBoolean("isActive", true)
    }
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

  suspend fun fetchUsersForDepot(depot: DepotConfig, allDepots: List<DepotConfig> = emptyList()): Result<List<AppUser>> {
    val scope = scopePrefixForDepot(depot, allDepots)
    val path = if (scope.isBlank()) "Users" else "$scope/Users"
    return client.getObjectAtUrl(depot.databaseUrl, path).map { root ->
      val list = mutableListOf<AppUser>()
      if (root != null) {
        val keys = root.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          if (k == FirebaseConfig.SYSTEM_ADMIN_KEY || k.startsWith("pa_")) continue
          root.optJSONObject(k)?.let {
            val u = parseUser(k, it)
            list.add(
              u.copy(
                depotId = u.depotId.ifBlank { depot.id },
                depot = u.depot.ifBlank { depot.name },
                companyId = u.companyId.ifBlank { depot.companyId },
              )
            )
          }
        }
      }
      list.sortedBy { it.name.lowercase() }
    }
  }

  suspend fun saveUserForDepot(
    depot: DepotConfig,
    existingKey: String?,
    userId: String,
    name: String,
    phone: String,
    username: String,
    email: String,
    newPassword: String,
    role: UserRole,
    photoUrl: String,
    allDepots: List<DepotConfig> = emptyList(),
  ): Result<Unit> {
    if (photoUrl.isNotBlank() && !Formatters.isSafeHttpUrl(photoUrl)) {
      return Result.failure(IllegalArgumentException("Photo URL must start with http:// or https://"))
    }
    if (role == UserRole.SYSTEMADMIN || role == UserRole.POWERADMIN) {
      return Result.failure(IllegalArgumentException("Cannot assign System Admin or Power Admin role to a depot user"))
    }
    val key = existingKey?.takeIf { it.isNotBlank() }
      ?: Formatters.sanitizeKey(userId.trim()).ifBlank { Formatters.newId("u") }
    val obj = JSONObject()
      .put("userId", userId.trim())
      .put("name", name.trim())
      .put("phone", phone.trim())
      .put("companyId", depot.companyId.ifBlank { FirebaseConfig.DEFAULT_COMPANY_ID })
      .put("depot", depot.name.trim())
      .put("depotId", depot.id)
      .put("username", username.trim().ifBlank { userId.trim() })
      .put("email", email.trim())
      .put("role", role.key)
      .put("photoUrl", photoUrl.trim())
    if (newPassword.isNotBlank()) {
      obj.put("passwordHash", Formatters.hashPassword(newPassword))
    }
    if (existingKey.isNullOrBlank()) {
      obj.put("isActive", true)
    }
    val scope = scopePrefixForDepot(depot, allDepots)
    val userPath = if (scope.isBlank()) "Users/$key" else "$scope/Users/$key"
    val writeRes = if (existingKey.isNullOrBlank()) {
      client.putObjectAtUrl(depot.databaseUrl, userPath, obj)
    } else {
      client.patchObjectAtUrl(depot.databaseUrl, userPath, obj)
    }
    if (writeRes.isSuccess) {
      // Keep Master UserDirectory index in sync so cross-depot login always routes to the right depot DB
      if (existingKey.isNullOrBlank()) {
        client.putMasterObject("UserDirectory/$key", obj)
      } else {
        client.patchMasterObject("UserDirectory/$key", obj)
      }
    }
    return writeRes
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
    val activeDep = fetchDepots().getOrDefault(listOf(FirebaseConfig.defaultDepot()))
      .firstOrNull { it.name.equals(depot.trim(), ignoreCase = true) || it.id.equals(depot.trim(), ignoreCase = true) }
      ?: FirebaseConfig.defaultDepot()
    return saveUserForDepot(activeDep, existingKey, userId, name, phone, username, email, newPassword, role, photoUrl)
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
    val isMasterUser = userKey == FirebaseConfig.SYSTEM_ADMIN_KEY || userKey.startsWith("pa_")
    val res = if (isMasterUser) {
      client.patchMasterObject("Users/$userKey", obj).also {
        if (it.isSuccess && userKey.startsWith("pa_")) client.patchMasterObject("UserDirectory/$userKey", obj)
      }
    } else {
      client.patchObject("Users/$userKey", obj).also {
        if (it.isSuccess) client.patchMasterObject("UserDirectory/$userKey", obj)
      }
    }
    return res
  }

  suspend fun changePassword(userKey: String, currentPass: String, newPass: String): Result<Unit> {
    if (newPass.isEmpty()) return Result.failure(IllegalArgumentException("Enter a new password"))
    val isSys = userKey == FirebaseConfig.SYSTEM_ADMIN_KEY
    val isMasterUser = isSys || userKey.startsWith("pa_")
    val obj = (if (isMasterUser) client.getMasterObject("Users/$userKey") else client.getObject("Users/$userKey"))
      .getOrElse { return Result.failure(it) }
    val stored = obj?.optString("passwordHash")?.ifBlank { obj.optString("password") }
      ?: if (isSys) FirebaseConfig.SYSTEM_ADMIN_PASSWORD_HASH else return Result.failure(NoSuchElementException("User not found"))
    val valid = Formatters.constantTimeEquals(stored, Formatters.hashPassword(currentPass)) ||
      Formatters.constantTimeEquals(stored, currentPass)
    if (!valid) return Result.failure(SecurityException("Current password is incorrect"))
    val patch = JSONObject()
      .put("passwordHash", Formatters.hashPassword(newPass))
      .put("password", JSONObject.NULL)
    return if (isMasterUser) {
      client.patchMasterObject("Users/$userKey", patch).also {
        if (it.isSuccess && userKey.startsWith("pa_")) client.patchMasterObject("UserDirectory/$userKey", patch)
      }
    } else {
      client.patchObject("Users/$userKey", patch).also {
        if (it.isSuccess) client.patchMasterObject("UserDirectory/$userKey", patch)
      }
    }
  }

  suspend fun toggleUserActiveForDepot(depot: DepotConfig, userKey: String, active: Boolean, allDepots: List<DepotConfig> = emptyList()): Result<Unit> {
    val patch = JSONObject().put("isActive", active)
    val scope = scopePrefixForDepot(depot, allDepots)
    val path = if (scope.isBlank()) "Users/$userKey" else "$scope/Users/$userKey"
    val res = client.patchObjectAtUrl(depot.databaseUrl, path, patch)
    if (res.isSuccess) {
      client.patchMasterObject("UserDirectory/$userKey", patch)
    }
    return res
  }

  suspend fun deleteUserForDepot(depot: DepotConfig, userKey: String, allDepots: List<DepotConfig> = emptyList()): Result<Unit> {
    if (userKey == FirebaseConfig.SYSTEM_ADMIN_KEY || userKey.startsWith("pa_")) {
      return Result.failure(IllegalArgumentException("System Admin or Power Admin account cannot be deleted here"))
    }
    val scope = scopePrefixForDepot(depot, allDepots)
    val path = if (scope.isBlank()) "Users/$userKey" else "$scope/Users/$userKey"
    val res = client.deleteAtUrl(depot.databaseUrl, path)
    if (res.isSuccess) {
      client.deleteMaster("UserDirectory/$userKey")
    }
    return res
  }

  suspend fun toggleUserActive(userKey: String, active: Boolean): Result<Unit> {
    val patch = JSONObject().put("isActive", active)
    return client.patchObject("Users/$userKey", patch).also {
      if (it.isSuccess) client.patchMasterObject("UserDirectory/$userKey", patch)
    }
  }

  suspend fun deleteUser(userKey: String): Result<Unit> {
    if (userKey == FirebaseConfig.SYSTEM_ADMIN_KEY) {
      return Result.failure(IllegalArgumentException("System Admin account cannot be deleted"))
    }
    return client.delete("Users/$userKey").also {
      if (it.isSuccess) client.deleteMaster("UserDirectory/$userKey")
    }
  }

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
    companyId = o.optString("companyId", ""),
    companyName = o.optString("companyName", ""),
    depot = o.optString("depot", FirebaseConfig.DEFAULT_DEPOT_NAME),
    depotId = o.optString("depotId", ""),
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
            fun addExpenseObj(e: JSONObject) {
              val rawAmt = e.optDouble("amount", Double.NaN)
              val amt = if (rawAmt.isNaN()) e.optString("amount").toDoubleOrNull() ?: 0.0 else rawAmt
              val rawDa = e.optDouble("da", Double.NaN)
              val da = if (rawDa.isNaN()) e.optString("da").toDoubleOrNull() ?: 0.0 else rawDa
              val rawDed = e.optDouble("deduction", Double.NaN)
              val ded = if (rawDed.isNaN()) e.optString("deduction").toDoubleOrNull() ?: 0.0 else rawDed
              val mode = e.optString("mode", "Rickshaw").ifBlank { "Rickshaw" }
              val dateIso = Formatters.toIsoDate(e.optString("date"))
              val from = e.optString("from")
              val to = e.optString("to")
              if (dateIso.isNotBlank() || from.isNotBlank() || to.isNotBlank() || amt != 0.0 || da != 0.0 || ded != 0.0) {
                exps.add(
                  ExpenseItem(
                    date = dateIso,
                    from = from,
                    to = to,
                    mode = mode,
                    amount = amt,
                    da = da,
                    deduction = ded,
                  )
                )
              }
            }
            val arr = b.optJSONArray("expenses")
            if (arr != null) {
              for (i in 0 until arr.length()) {
                val e = arr.optJSONObject(i) ?: continue
                addExpenseObj(e)
              }
            } else {
              val expObj = b.optJSONObject("expenses")
              if (expObj != null) {
                val keys = mutableListOf<String>()
                val it = expObj.keys()
                while (it.hasNext()) keys.add(it.next())
                keys.sortWith(compareBy({ it.toIntOrNull() ?: Int.MAX_VALUE }, { it }))
                for (k in keys) {
                  val e = expObj.optJSONObject(k) ?: continue
                  addExpenseObj(e)
                }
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

  // ---- CONVEYANCE BILL (convBills, convIous, convLocations) ----

  suspend fun fetchConvBills(): Result<List<ConvBill>> = client.getObject("convBills").map { root ->
    val list = mutableListOf<ConvBill>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        val rows = mutableListOf<ConvRow>()
        val arr = o.optJSONArray("rows")
        if (arr != null) {
          for (i in 0 until arr.length()) {
            val r = arr.optJSONObject(i) ?: continue
            rows.add(
              ConvRow(
                from = r.optString("from"),
                to = r.optString("to"),
                mode = r.optString("mode", "Rickshaw"),
                amount = r.optDouble("amount", 0.0),
              )
            )
          }
        }
        list.add(
          ConvBill(
            id = k,
            billNo = o.optString("billNo"),
            billDate = o.optString("billDate"),
            name = o.optString("name"),
            depot = o.optString("depot", "Kushtia"),
            dept = o.optString("dept", "Distribution"),
            purpose = o.optString("purpose"),
            rows = rows,
            total = o.optDouble("total", rows.sumOf { it.amount }),
            iouId = o.optString("iouId").takeIf { it.isNotBlank() && it != "null" },
            cnNumber = o.optString("cnNumber"),
            convType = o.optString("convType"),
            ref = o.optString("ref"),
            timestamp = o.optLong("timestamp", 0L),
          )
        )
      }
    }
    list.sortedByDescending { it.timestamp }
  }

  suspend fun saveConvBill(b: ConvBill, prevIouId: String? = null): Result<String> {
    val rowsArr = JSONArray()
    b.rows.forEach { r ->
      rowsArr.put(
        JSONObject()
          .put("from", r.from.trim())
          .put("to", r.to.trim())
          .put("mode", r.mode.trim())
          .put("amount", r.amount)
      )
    }
    val billNo = b.billNo.ifBlank {
      val ym = b.billDate.take(7).replace("-", "")
      "CB-${ym}-${System.currentTimeMillis().toString().takeLast(4)}"
    }
    val total = b.rows.sumOf { it.amount }
    val obj = JSONObject()
      .put("billNo", billNo)
      .put("billDate", b.billDate)
      .put("name", b.name.trim())
      .put("depot", b.depot.trim())
      .put("dept", b.dept.trim())
      .put("purpose", b.purpose.trim())
      .put("rows", rowsArr)
      .put("total", total)
      .put("iouId", b.iouId ?: JSONObject.NULL)
      .put("cnNumber", b.cnNumber)
      .put("convType", b.convType)
      .put("ref", b.ref)
      .put("timestamp", System.currentTimeMillis())

    val saveRes = if (b.id.isBlank()) {
      client.pushObject("convBills", obj)
    } else {
      client.patchObject("convBills/${b.id}", obj).map { b.id }
    }
    if (saveRes.isSuccess) {
      val savedId = saveRes.getOrThrow()
      if (!prevIouId.isNullOrBlank() && prevIouId != b.iouId) {
        client.patchObject("convIous/$prevIouId", JSONObject().put("status", "Pending").put("usedInBillId", JSONObject.NULL))
      }
      if (!b.iouId.isNullOrBlank()) {
        client.patchObject("convIous/${b.iouId}", JSONObject().put("status", "Used").put("usedInBillId", savedId))
      }
    }
    return saveRes
  }

  suspend fun deleteConvBill(b: ConvBill): Result<Unit> {
    val res = client.delete("convBills/${b.id}")
    if (res.isSuccess && !b.iouId.isNullOrBlank()) {
      client.patchObject("convIous/${b.iouId}", JSONObject().put("status", "Pending").put("usedInBillId", JSONObject.NULL))
    }
    return res
  }

  suspend fun fetchConvIous(): Result<List<ConvIou>> = client.getObject("convIous").map { root ->
    val list = mutableListOf<ConvIou>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        list.add(
          ConvIou(
            id = k,
            iouNo = o.optString("iouNo"),
            iouDate = o.optString("iouDate"),
            name = o.optString("name"),
            depot = o.optString("depot", "Kushtia"),
            dept = o.optString("dept", "Distribution"),
            purpose = o.optString("purpose"),
            convType = o.optString("convType"),
            cnNumber = o.optString("cnNumber"),
            ref = o.optString("ref"),
            amount = o.optDouble("amount", 0.0),
            iouType = o.optString("iouType", "Bill Entry"),
            status = o.optString("status", "Pending"),
            usedInBillId = o.optString("usedInBillId").takeIf { it.isNotBlank() && it != "null" },
            timestamp = o.optLong("timestamp", 0L),
          )
        )
      }
    }
    list.sortedByDescending { it.timestamp }
  }

  suspend fun saveConvIou(item: ConvIou): Result<String> {
    val iouNo = item.iouNo.ifBlank { "CIOU-${System.currentTimeMillis().toString().takeLast(5)}" }
    val status = if (item.id.isBlank()) {
      if (item.iouType == "Bill Payment No Bill") "Auto Used" else "Pending"
    } else item.status
    val obj = JSONObject()
      .put("iouNo", iouNo)
      .put("iouDate", item.iouDate)
      .put("name", item.name.trim())
      .put("depot", item.depot.trim())
      .put("dept", item.dept.trim())
      .put("purpose", item.purpose.trim())
      .put("convType", item.convType.trim())
      .put("cnNumber", item.cnNumber.trim())
      .put("ref", item.ref.trim())
      .put("amount", item.amount)
      .put("iouType", item.iouType)
      .put("status", status)
      .put("timestamp", System.currentTimeMillis())
    return if (item.id.isBlank()) client.pushObject("convIous", obj)
    else client.patchObject("convIous/${item.id}", obj).map { item.id }
  }

  suspend fun deleteConvIou(id: String): Result<Unit> = client.delete("convIous/$id")

  suspend fun fetchConvLocations(): Result<List<ConvLocation>> = client.getObject("convLocations").map { root ->
    val list = mutableListOf<ConvLocation>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        val n = o.optString("name")
        if (n.isNotBlank()) list.add(ConvLocation(id = k, name = n, timestamp = o.optLong("timestamp", 0L)))
      }
    }
    list.sortedBy { it.name.lowercase() }
  }

  suspend fun saveConvLocation(name: String): Result<String> =
    client.pushObject("convLocations", JSONObject().put("name", name.trim()).put("timestamp", System.currentTimeMillis()))

  suspend fun deleteConvLocation(id: String): Result<Unit> = client.delete("convLocations/$id")

  // ---- BANK DEPOSIT (banks, bankDeposits) ----

  suspend fun fetchBanks(): Result<List<BankItem>> = client.getObject("banks").map { root ->
    val list = mutableListOf<BankItem>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        list.add(
          BankItem(
            id = k,
            name = o.optString("name"),
            accountNo = o.optString("accountNo"),
            branch = o.optString("branch"),
            isActive = o.optBoolean("isActive", true),
          )
        )
      }
    }
    list.sortedBy { it.name.lowercase() }
  }

  suspend fun saveBank(b: BankItem): Result<String> {
    val obj = JSONObject()
      .put("name", b.name.trim())
      .put("accountNo", b.accountNo.trim())
      .put("branch", b.branch.trim())
      .put("isActive", b.isActive)
    return if (b.id.isBlank()) client.pushObject("banks", obj)
    else client.patchObject("banks/${b.id}", obj).map { b.id }
  }

  suspend fun toggleBankActive(id: String, active: Boolean): Result<Unit> =
    client.patchObject("banks/$id", JSONObject().put("isActive", active))

  suspend fun deleteBank(id: String): Result<Unit> = client.delete("banks/$id")

  suspend fun fetchBankDeposits(): Result<List<BankDeposit>> = client.getObject("bankDeposits").map { root ->
    val list = mutableListOf<BankDeposit>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        list.add(
          BankDeposit(
            id = k,
            month = o.optString("month"),
            date = o.optString("date"),
            bankId = o.optString("bankId"),
            bankName = o.optString("bankName"),
            accountNo = o.optString("accountNo"),
            branch = o.optString("branch"),
            amount = o.optDouble("amount", 0.0),
            territory = o.optString("territory"),
            trxNo = o.optString("trxNo").takeIf { it != "null" }.orEmpty(),
          )
        )
      }
    }
    list.sortedByDescending { it.date }
  }

  suspend fun saveBankDeposit(d: BankDeposit): Result<String> {
    val obj = JSONObject()
      .put("month", d.month)
      .put("date", d.date)
      .put("bankId", d.bankId)
      .put("bankName", d.bankName)
      .put("accountNo", d.accountNo.trim())
      .put("branch", d.branch.trim())
      .put("amount", d.amount)
      .put("territory", d.territory.trim())
      .put("trxNo", d.trxNo.trim().ifBlank { JSONObject.NULL })
    return if (d.id.isBlank()) client.pushObject("bankDeposits", obj)
    else client.patchObject("bankDeposits/${d.id}", obj).map { d.id }
  }

  suspend fun deleteBankDeposit(id: String): Result<Unit> = client.delete("bankDeposits/$id")

  // ---- DEPOT BILL (bills, categories, particulars) ----

  suspend fun fetchDepotCategories(): Result<List<DepotCategory>> = client.getObject("categories").map { root ->
    val list = mutableListOf<DepotCategory>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        val n = o.optString("name")
        if (n.isNotBlank()) list.add(DepotCategory(id = k, name = n, color = o.optString("color", "#0D9488")))
      }
    }
    list.sortedBy { it.name.lowercase() }
  }

  suspend fun fetchDepotParticulars(): Result<List<DepotParticular>> = client.getObject("particulars").map { root ->
    val list = mutableListOf<DepotParticular>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        val n = o.optString("name")
        if (n.isNotBlank()) list.add(DepotParticular(id = k, name = n, category = o.optString("category")))
      }
    }
    list.sortedBy { it.name.lowercase() }
  }

  suspend fun saveDepotParticular(name: String, category: String): Result<String> =
    client.pushObject("particulars", JSONObject().put("name", name.trim()).put("category", category.trim()))

  suspend fun deleteDepotParticular(id: String): Result<Unit> = client.delete("particulars/$id")

  suspend fun fetchDepotBills(): Result<List<DepotBillItem>> = client.getObject("bills").map { root ->
    val list = mutableListOf<DepotBillItem>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        list.add(
          DepotBillItem(
            id = k,
            month = o.optString("month"),
            category = o.optString("category"),
            particular = o.optString("particular"),
            qty = o.optInt("qty", 1).coerceAtLeast(1),
            ref = o.optString("ref"),
            type = o.optString("type", "Debit"),
            amount = o.optDouble("amount", 0.0),
            checked = o.optBoolean("checked", false),
            checkedByName = o.optString("checkedByName").takeIf { it != "null" }.orEmpty(),
          )
        )
      }
    }
    list.sortedByDescending { it.month }
  }

  suspend fun saveDepotBill(b: DepotBillItem): Result<String> {
    val obj = JSONObject()
      .put("month", b.month)
      .put("category", b.category.trim())
      .put("particular", b.particular.trim())
      .put("qty", b.qty.coerceAtLeast(1))
      .put("ref", b.ref.trim())
      .put("type", b.type)
      .put("amount", b.amount)
    return if (b.id.isBlank()) client.pushObject("bills", obj)
    else client.patchObject("bills/${b.id}", obj).map { b.id }
  }

  suspend fun toggleDepotBillCheck(id: String, checked: Boolean, userKey: String, userName: String): Result<Unit> {
    val patch = if (checked) {
      JSONObject()
        .put("checked", true)
        .put("checkedBy", userKey)
        .put("checkedByName", userName)
        .put("checkedAt", Formatters.todayIso())
    } else {
      JSONObject()
        .put("checked", false)
        .put("checkedBy", JSONObject.NULL)
        .put("checkedByName", JSONObject.NULL)
        .put("checkedAt", JSONObject.NULL)
    }
    return client.patchObject("bills/$id", patch)
  }

  suspend fun deleteDepotBill(id: String): Result<Unit> = client.delete("bills/$id")

  // ---- ATTENDANCE RECORDS ----

  suspend fun fetchAttendanceRecords(): Result<List<AttendanceRecord>> = client.getObject("attendanceRecords").map { root ->
    val list = mutableListOf<AttendanceRecord>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        list.add(
          AttendanceRecord(
            id = k,
            date = o.optString("date"),
            staffName = o.optString("staffName"),
            status = o.optString("status", "Present"),
            checkIn = o.optString("checkIn", "09:00"),
            checkOut = o.optString("checkOut", "17:30"),
            remarks = o.optString("remarks"),
            markedBy = o.optString("markedBy"),
            timestamp = o.optLong("timestamp", 0L),
          )
        )
      }
    }
    list.sortedWith(compareByDescending<AttendanceRecord> { it.date }.thenByDescending { it.timestamp })
  }

  suspend fun saveAttendance(r: AttendanceRecord): Result<String> {
    val obj = JSONObject()
      .put("date", r.date.trim())
      .put("staffName", r.staffName.trim())
      .put("status", r.status)
      .put("checkIn", r.checkIn.trim())
      .put("checkOut", r.checkOut.trim())
      .put("remarks", r.remarks.trim())
      .put("markedBy", r.markedBy.trim())
      .put("timestamp", System.currentTimeMillis())
    return if (r.id.isBlank()) client.pushObject("attendanceRecords", obj)
    else client.patchObject("attendanceRecords/${r.id}", obj).map { r.id }
  }

  suspend fun deleteAttendance(id: String): Result<Unit> = client.delete("attendanceRecords/$id")

  // ---- TRANSPORT BILLS ----

  suspend fun fetchTransportBills(): Result<List<TransportBill>> = client.getObject("transportBills").map { root ->
    val list = mutableListOf<TransportBill>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        list.add(
          TransportBill(
            id = k,
            date = o.optString("date"),
            billNo = o.optString("billNo"),
            vehicle = o.optString("vehicle"),
            challanNo = o.optString("challanNo"),
            from = o.optString("from"),
            to = o.optString("to"),
            amount = o.optDouble("amount", 0.0),
            labour = o.optDouble("labour", 0.0),
            total = o.optDouble("total", o.optDouble("amount", 0.0)),
            status = o.optString("status", "Pending"),
            remarks = o.optString("remarks"),
            enteredBy = o.optString("enteredBy"),
            timestamp = o.optLong("timestamp", 0L),
          )
        )
      }
    }
    list.sortedWith(compareByDescending<TransportBill> { it.date }.thenByDescending { it.timestamp })
  }

  suspend fun saveTransportBill(b: TransportBill): Result<String> {
    val tot = b.amount + b.labour
    val obj = JSONObject()
      .put("date", b.date.trim())
      .put("billNo", b.billNo.trim())
      .put("vehicle", b.vehicle.trim())
      .put("challanNo", b.challanNo.trim())
      .put("from", b.from.trim())
      .put("to", b.to.trim())
      .put("amount", b.amount)
      .put("labour", b.labour)
      .put("total", tot)
      .put("status", b.status)
      .put("remarks", b.remarks.trim())
      .put("enteredBy", b.enteredBy.trim())
      .put("timestamp", System.currentTimeMillis())
    return if (b.id.isBlank()) client.pushObject("transportBills", obj)
    else client.patchObject("transportBills/${b.id}", obj).map { b.id }
  }

  suspend fun deleteTransportBill(id: String): Result<Unit> = client.delete("transportBills/$id")

  // ---- DAMAGE & REPACKING ----

  suspend fun fetchDamageRepackings(): Result<List<DamageRepacking>> = client.getObject("damageRepackings").map { root ->
    val list = mutableListOf<DamageRepacking>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        list.add(
          DamageRepacking(
            id = k,
            date = o.optString("date"),
            refNo = o.optString("refNo"),
            productName = o.optString("productName"),
            batchNo = o.optString("batchNo"),
            qty = o.optInt("qty", 1),
            damageValue = o.optDouble("damageValue", 0.0),
            repackCost = o.optDouble("repackCost", 0.0),
            status = o.optString("status", "Reported"),
            reason = o.optString("reason"),
            enteredBy = o.optString("enteredBy"),
            timestamp = o.optLong("timestamp", 0L),
          )
        )
      }
    }
    list.sortedWith(compareByDescending<DamageRepacking> { it.date }.thenByDescending { it.timestamp })
  }

  suspend fun saveDamageRepacking(d: DamageRepacking): Result<String> {
    val obj = JSONObject()
      .put("date", d.date.trim())
      .put("refNo", d.refNo.trim())
      .put("productName", d.productName.trim())
      .put("batchNo", d.batchNo.trim())
      .put("qty", d.qty.coerceAtLeast(0))
      .put("damageValue", d.damageValue)
      .put("repackCost", d.repackCost)
      .put("status", d.status)
      .put("reason", d.reason.trim())
      .put("enteredBy", d.enteredBy.trim())
      .put("timestamp", System.currentTimeMillis())
    return if (d.id.isBlank()) client.pushObject("damageRepackings", obj)
    else client.patchObject("damageRepackings/${d.id}", obj).map { d.id }
  }

  suspend fun deleteDamageRepacking(id: String): Result<Unit> = client.delete("damageRepackings/$id")

  // ---- DCC APPLICATIONS ----

  suspend fun fetchDccApplications(): Result<List<DccApplication>> = client.getObject("dccApplications").map { root ->
    val list = mutableListOf<DccApplication>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        list.add(
          DccApplication(
            id = k,
            date = o.optString("date"),
            appNo = o.optString("appNo"),
            applicant = o.optString("applicant"),
            partyName = o.optString("partyName"),
            requestedAmount = o.optDouble("requestedAmount", 0.0),
            approvedAmount = o.optDouble("approvedAmount", 0.0),
            status = o.optString("status", "Pending"),
            subject = o.optString("subject"),
            enteredBy = o.optString("enteredBy"),
            timestamp = o.optLong("timestamp", 0L),
          )
        )
      }
    }
    list.sortedWith(compareByDescending<DccApplication> { it.date }.thenByDescending { it.timestamp })
  }

  suspend fun saveDccApplication(a: DccApplication): Result<String> {
    val obj = JSONObject()
      .put("date", a.date.trim())
      .put("appNo", a.appNo.trim())
      .put("applicant", a.applicant.trim())
      .put("partyName", a.partyName.trim())
      .put("requestedAmount", a.requestedAmount)
      .put("approvedAmount", a.approvedAmount)
      .put("status", a.status)
      .put("subject", a.subject.trim())
      .put("enteredBy", a.enteredBy.trim())
      .put("timestamp", System.currentTimeMillis())
    return if (a.id.isBlank()) client.pushObject("dccApplications", obj)
    else client.patchObject("dccApplications/${a.id}", obj).map { a.id }
  }

  suspend fun approveDccApplication(a: DccApplication, approvedBy: String): Result<Unit> =
    client.patchObject(
      "dccApplications/${a.id}",
      JSONObject()
        .put("status", "Approved")
        .put("approvedAmount", if (a.approvedAmount > 0.0) a.approvedAmount else a.requestedAmount)
        .put("approvedBy", approvedBy),
    )

  suspend fun deleteDccApplication(id: String): Result<Unit> = client.delete("dccApplications/$id")

  // ---- DOCTOR HONORARIUM ----

  suspend fun fetchDoctorHonorariums(): Result<List<DoctorHonorarium>> = client.getObject("doctorHonorariums").map { root ->
    val list = mutableListOf<DoctorHonorarium>()
    if (root != null) {
      val keys = root.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = root.optJSONObject(k) ?: continue
        list.add(
          DoctorHonorarium(
            id = k,
            date = o.optString("date"),
            voucherNo = o.optString("voucherNo"),
            doctorName = o.optString("doctorName"),
            specialty = o.optString("specialty"),
            territory = o.optString("territory"),
            purpose = o.optString("purpose"),
            amount = o.optDouble("amount", 0.0),
            paymentMode = o.optString("paymentMode", "Cash"),
            status = o.optString("status", "Pending"),
            remarks = o.optString("remarks"),
            enteredBy = o.optString("enteredBy"),
            timestamp = o.optLong("timestamp", 0L),
          )
        )
      }
    }
    list.sortedWith(compareByDescending<DoctorHonorarium> { it.date }.thenByDescending { it.timestamp })
  }

  suspend fun saveDoctorHonorarium(h: DoctorHonorarium): Result<String> {
    val obj = JSONObject()
      .put("date", h.date.trim())
      .put("voucherNo", h.voucherNo.trim())
      .put("doctorName", h.doctorName.trim())
      .put("specialty", h.specialty.trim())
      .put("territory", h.territory.trim())
      .put("purpose", h.purpose.trim())
      .put("amount", h.amount)
      .put("paymentMode", h.paymentMode)
      .put("status", h.status)
      .put("remarks", h.remarks.trim())
      .put("enteredBy", h.enteredBy.trim())
      .put("timestamp", System.currentTimeMillis())
    return if (h.id.isBlank()) client.pushObject("doctorHonorariums", obj)
    else client.patchObject("doctorHonorariums/${h.id}", obj).map { h.id }
  }

  suspend fun markHonorariumPaid(id: String, paidBy: String): Result<Unit> =
    client.patchObject("doctorHonorariums/$id", JSONObject().put("status", "Paid").put("paidBy", paidBy))

  suspend fun deleteDoctorHonorarium(id: String): Result<Unit> = client.delete("doctorHonorariums/$id")

  // ---- UPGRADED MODULE 1: ATTENDANCE & PAYROLL (moduleDbUrl("attendance")) ----

  data class AttModuleSnapshot(
    val config: AttConfig = AttConfig(),
    val staff: List<AttStaffUser> = emptyList(),
    val userImages: Map<String, String> = emptyMap(),
    val holidays: List<AttHoliday> = emptyList(),
    val signatures: Map<String, String> = emptyMap(),
    val attByDate: Map<String, Map<String, AttDayRecord>> = emptyMap(),
  )

  suspend fun fetchAttModuleData(): Result<AttModuleSnapshot> = runCatching {
    val db = moduleDbUrl("attendance")
    val cfgObj = client.getObjectAtUrl(db, modPath("attendance", "config")).getOrNull()
    val config = if (cfgObj != null) {
      AttConfig(
        startTime = cfgObj.optString("startTime", "08:30"),
        lateTime = cfgObj.optString("lateTime", "09:10"),
        endTime = cfgObj.optString("endTime", "19:00"),
        checkoutUnlockTime = cfgObj.optString("checkoutUnlockTime", "19:00"),
      )
    } else AttConfig()

    val staffObj = client.getObjectAtUrl(db, modPath("attendance", "users")).getOrNull()
    val staffList = mutableListOf<AttStaffUser>()
    if (staffObj != null) {
      val keys = staffObj.keys()
      while (keys.hasNext()) {
        val uid = keys.next()
        val o = staffObj.optJSONObject(uid) ?: continue
        staffList.add(
          AttStaffUser(
            uid = uid,
            id = o.optString("id", uid),
            name = o.optString("name", ""),
            designation = o.optString("designation", ""),
            depot = o.optString("depot", ""),
            joinDate = o.optString("joinDate", ""),
            salary = o.optDouble("salary", 0.0),
            mobile = o.optString("mobile", ""),
            role = o.optString("role", "DA"),
            password = o.optString("password", ""),
            active = o.optBoolean("active", true),
            deactivatedAt = o.optString("deactivatedAt", ""),
          )
        )
      }
    }

    val imgsObj = client.getObjectAtUrl(db, modPath("attendance", "userImages")).getOrNull()
    val imgMap = mutableMapOf<String, String>()
    if (imgsObj != null) {
      val keys = imgsObj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val v = imgsObj.optString(k, "")
        if (v.isNotBlank() && v != "null") imgMap[k] = v
      }
    }

    val holObj = client.getObjectAtUrl(db, modPath("attendance", "holidays")).getOrNull()
    val holidays = mutableListOf<AttHoliday>()
    if (holObj != null) {
      val keys = holObj.keys()
      while (keys.hasNext()) {
        val dateStr = keys.next()
        val nested = holObj.optJSONObject(dateStr)
        val name = nested?.optString("name", "Holiday") ?: holObj.optString(dateStr, "Holiday")
        holidays.add(AttHoliday(date = dateStr, name = name))
      }
    }

    val sigObj = client.getObjectAtUrl(db, modPath("attendance", "signatures")).getOrNull()
    val sigMap = mutableMapOf<String, String>()
    if (sigObj != null) {
      val keys = sigObj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val v = sigObj.optString(k, "")
        if (v.isNotBlank() && v != "null") sigMap[k] = v
      }
    }

    val attObj = client.getObjectAtUrl(db, modPath("attendance", "attendance")).getOrNull()
    val attByDate = mutableMapOf<String, Map<String, AttDayRecord>>()
    if (attObj != null) {
      val dateKeys = attObj.keys()
      while (dateKeys.hasNext()) {
        val dateStr = dateKeys.next()
        val dayJson = attObj.optJSONObject(dateStr) ?: continue
        val perUser = mutableMapOf<String, AttDayRecord>()
        val uKeys = dayJson.keys()
        while (uKeys.hasNext()) {
          val uid = uKeys.next()
          val r = dayJson.optJSONObject(uid) ?: continue
          perUser[uid] = AttDayRecord(
            date = dateStr,
            uid = uid,
            status = r.optString("status", "P"),
            approved = r.optBoolean("approved", true),
            submittedBy = r.optString("submittedBy", ""),
            inTime = r.optString("inTime", ""),
            outTime = r.optString("outTime", ""),
            inLocation = r.optString("inLocation", ""),
            outLocation = r.optString("outLocation", ""),
            image = r.optString("image", ""),
          )
        }
        attByDate[dateStr] = perUser
      }
    }

    AttModuleSnapshot(
      config = config,
      staff = staffList.sortedWith(compareBy<AttStaffUser> { !it.active }.thenBy { it.id.lowercase() }.thenBy { it.name.lowercase() }),
      userImages = imgMap,
      holidays = holidays.sortedByDescending { it.date },
      signatures = sigMap,
      attByDate = attByDate,
    )
  }

  suspend fun saveAttRecord(rec: AttDayRecord): Result<Unit> {
    val db = moduleDbUrl("attendance")
    val obj = JSONObject()
      .put("status", rec.status)
      .put("approved", rec.approved)
      .put("submittedBy", rec.submittedBy)
      .put("inTime", rec.inTime)
      .put("outTime", rec.outTime)
      .put("inLocation", rec.inLocation)
      .put("outLocation", rec.outLocation)
    if (rec.image.isNotBlank()) obj.put("image", rec.image)
    return client.putObjectAtUrl(db, modPath("attendance", "attendance/${rec.date}/${rec.uid}"), obj)
  }

  suspend fun saveAttBulkDay(date: String, records: List<AttDayRecord>): Result<Unit> {
    val db = moduleDbUrl("attendance")
    val dayPatch = JSONObject()
    records.forEach { rec ->
      val obj = JSONObject()
        .put("status", rec.status)
        .put("approved", rec.approved)
        .put("submittedBy", rec.submittedBy)
        .put("inTime", rec.inTime)
        .put("outTime", rec.outTime)
        .put("inLocation", rec.inLocation)
        .put("outLocation", rec.outLocation)
      dayPatch.put(rec.uid, obj)
    }
    return client.patchObjectAtUrl(db, modPath("attendance", "attendance/$date"), dayPatch)
  }

  suspend fun approveAttRecord(date: String, uid: String, approve: Boolean): Result<Unit> {
    val db = moduleDbUrl("attendance")
    return if (approve) {
      client.patchObjectAtUrl(db, modPath("attendance", "attendance/$date/$uid"), JSONObject().put("approved", true))
    } else {
      client.deleteAtUrl(db, modPath("attendance", "attendance/$date/$uid"))
    }
  }

  suspend fun deleteAttRecord(date: String, uid: String): Result<Unit> =
    client.deleteAtUrl(moduleDbUrl("attendance"), modPath("attendance", "attendance/$date/$uid"))

  suspend fun saveAttStaff(staff: AttStaffUser, imageDataUrl: String? = null): Result<Unit> {
    val db = moduleDbUrl("attendance")
    val uid = staff.uid.ifBlank { Formatters.sanitizeKey(staff.id.ifBlank { staff.name }.lowercase()) }.ifBlank { Formatters.newId("att") }
    val obj = JSONObject()
      .put("id", staff.id.trim())
      .put("name", staff.name.trim())
      .put("designation", staff.designation.trim())
      .put("depot", staff.depot.trim())
      .put("joinDate", staff.joinDate.trim())
      .put("salary", staff.salary)
      .put("mobile", staff.mobile.trim())
      .put("role", staff.role)
      .put("password", staff.password)
      .put("active", staff.active)
      .put("deactivatedAt", staff.deactivatedAt)
    val res = client.putObjectAtUrl(db, modPath("attendance", "users/$uid"), obj)
    if (res.isSuccess && !imageDataUrl.isNullOrBlank()) {
      client.putJsonAtUrl(db, modPath("attendance", "userImages/$uid"), JSONObject.quote(imageDataUrl))
    }
    return res
  }

  suspend fun toggleAttStaffActive(staff: AttStaffUser): Result<Unit> {
    val db = moduleDbUrl("attendance")
    val next = !staff.active
    val patch = JSONObject()
      .put("active", next)
      .put("deactivatedAt", if (next) "" else Formatters.todayIso())
    return client.patchObjectAtUrl(db, modPath("attendance", "users/${staff.uid}"), patch)
  }

  suspend fun deleteAttStaff(uid: String): Result<Unit> =
    client.deleteAtUrl(moduleDbUrl("attendance"), modPath("attendance", "users/$uid"))

  suspend fun importAttStaffFromDepotUsers(depotUsers: List<AppUser>, existingStaff: List<AttStaffUser>, depotName: String): Result<Int> = runCatching {
    val db = moduleDbUrl("attendance")
    val existingIds = existingStaff.map { it.id.lowercase() }.toSet()
    var count = 0
    depotUsers.filter { it.isActive }.forEach { u ->
      val staffId = u.userId.ifBlank { u.key }
      if (staffId.lowercase() !in existingIds) {
        val uid = Formatters.sanitizeKey(u.key.ifBlank { staffId })
        val obj = JSONObject()
          .put("id", staffId)
          .put("name", u.name)
          .put("designation", u.role.label)
          .put("depot", depotName)
          .put("joinDate", Formatters.todayIso())
          .put("salary", 0.0)
          .put("mobile", u.phone)
          .put("role", u.role.shortLabel)
          .put("password", "")
          .put("active", true)
        if (client.putObjectAtUrl(db, modPath("attendance", "users/$uid"), obj).isSuccess) count++
      }
    }
    count
  }

  suspend fun saveAttHoliday(date: String, name: String): Result<Unit> =
    client.putJsonAtUrl(moduleDbUrl("attendance"), modPath("attendance", "holidays/$date"), JSONObject.quote(name.trim()))

  suspend fun deleteAttHoliday(date: String): Result<Unit> =
    client.deleteAtUrl(moduleDbUrl("attendance"), modPath("attendance", "holidays/$date"))

  suspend fun saveAttConfig(cfg: AttConfig): Result<Unit> {
    val obj = JSONObject()
      .put("startTime", cfg.startTime)
      .put("lateTime", cfg.lateTime)
      .put("endTime", cfg.endTime)
      .put("checkoutUnlockTime", cfg.checkoutUnlockTime)
    return client.putObjectAtUrl(moduleDbUrl("attendance"), modPath("attendance", "config"), obj)
  }

  suspend fun saveAttSignature(key: String, dataUrl: String): Result<Unit> {
    val db = moduleDbUrl("attendance")
    return if (dataUrl.isBlank()) client.deleteAtUrl(db, modPath("attendance", "signatures/$key"))
    else client.putJsonAtUrl(db, modPath("attendance", "signatures/$key"), JSONObject.quote(dataUrl))
  }

  // ---- UPGRADED MODULE 2: DAMAGE & REPACKING (moduleDbUrl("damage")) ----

  data class DmgModuleSnapshot(
    val products: List<DmgProduct> = emptyList(),
    val reasons: List<DmgReason> = emptyList(),
    val refR: Int = 0,
    val refD: Int = 0,
    val history: List<DmgChallan> = emptyList(),
    val signatures: DmgSignatures = DmgSignatures(),
  )

  private val defaultDmgReasons = listOf(
    DmgReason(name = "Damaged Carton / Outer Box", type = "repacking"),
    DmgReason(name = "Label Torn / Faded", type = "repacking"),
    DmgReason(name = "Foil / Blister Press Damage", type = "repacking"),
    DmgReason(name = "Transit Breakage", type = "damage"),
    DmgReason(name = "Leakage / Spillage", type = "damage"),
    DmgReason(name = "Date Expired", type = "damage"),
    DmgReason(name = "Customer Market Return Damage", type = "damage"),
    DmgReason(name = "Moisture / Rain Affected", type = "damage"),
  )

  suspend fun fetchDmgModuleData(): Result<DmgModuleSnapshot> = runCatching {
    val db = moduleDbUrl("damage")
    val prodObj = client.getObjectAtUrl(db, modPath("damage", "mp_products")).getOrNull()
    val products = mutableListOf<DmgProduct>()
    if (prodObj != null) {
      val keys = prodObj.keys()
      while (keys.hasNext()) {
        val id = keys.next()
        val o = prodObj.optJSONObject(id) ?: continue
        products.add(DmgProduct(id = id, name = o.optString("name", ""), pack = o.optString("pack", ""), mrp = o.optDouble("mrp", 0.0)))
      }
    }

    val reasonObj = client.getObjectAtUrl(db, modPath("damage", "mp_reasons")).getOrNull()
    val reasons = mutableListOf<DmgReason>()
    if (reasonObj != null) {
      val keys = reasonObj.keys()
      while (keys.hasNext()) {
        val id = keys.next()
        val o = reasonObj.optJSONObject(id) ?: continue
        reasons.add(DmgReason(id = id, name = o.optString("name", ""), type = o.optString("type", "repacking")))
      }
    } else {
      defaultDmgReasons.forEachIndexed { idx, r ->
        val obj = JSONObject().put("name", r.name).put("type", r.type)
        val pushed = client.pushObjectAtUrl(db, modPath("damage", "mp_reasons"), obj).getOrNull() ?: "def_$idx"
        reasons.add(r.copy(id = pushed))
      }
    }

    val cntObj = client.getObjectAtUrl(db, modPath("damage", "mp_counters")).getOrNull()
    val refR = cntObj?.optInt("mp_ref_r", 0) ?: 0
    val refD = cntObj?.optInt("mp_ref_d", 0) ?: 0

    val histObj = client.getObjectAtUrl(db, modPath("damage", "mp_history")).getOrNull()
    val history = mutableListOf<DmgChallan>()
    if (histObj != null) {
      val keys = histObj.keys()
      while (keys.hasNext()) {
        val id = keys.next()
        val o = histObj.optJSONObject(id) ?: continue
        val arr = o.optJSONArray("entries")
        val entries = mutableListOf<DmgEntry>()
        if (arr != null) {
          for (i in 0 until arr.length()) {
            val e = arr.optJSONObject(i) ?: continue
            entries.add(
              DmgEntry(
                product = e.optString("product", ""),
                packSize = e.optString("packSize", ""),
                batch = e.optString("batch", ""),
                mfgDate = e.optString("mfgDate", ""),
                expDate = e.optString("expDate", ""),
                qty = e.optInt("qty", 1),
                mrp = e.optDouble("mrp", 0.0),
                reason = e.optString("reason", ""),
                remarks = e.optString("remarks", ""),
              )
            )
          }
        }
        history.add(
          DmgChallan(
            id = id,
            type = o.optString("type", "repacking"),
            ref = o.optString("ref", ""),
            date = o.optString("date", ""),
            createdAt = o.optString("createdAt", ""),
            entries = entries,
          )
        )
      }
    }

    val sigObj = client.getObjectAtUrl(db, modPath("damage", "mp_signatures")).getOrNull()
    val signatures = DmgSignatures(
      dic = sigObj?.optString("dic", "")?.takeIf { it != "null" }.orEmpty(),
      srRsm = sigObj?.optString("srRsm", "")?.takeIf { it != "null" }.orEmpty(),
    )

    DmgModuleSnapshot(
      products = products.sortedBy { it.name.lowercase() },
      reasons = reasons,
      refR = refR,
      refD = refD,
      history = history.sortedByDescending { it.id },
      signatures = signatures,
    )
  }

  suspend fun saveDmgChallan(challan: DmgChallan, nextCounter: Int): Result<Unit> {
    val db = moduleDbUrl("damage")
    val tsId = challan.id.ifBlank { System.currentTimeMillis().toString() }
    val arr = JSONArray()
    challan.entries.forEach { e ->
      arr.put(
        JSONObject()
          .put("product", e.product)
          .put("packSize", e.packSize)
          .put("batch", e.batch)
          .put("mfgDate", e.mfgDate)
          .put("expDate", e.expDate)
          .put("qty", e.qty)
          .put("mrp", e.mrp)
          .put("reason", e.reason)
          .put("remarks", e.remarks)
      )
    }
    val obj = JSONObject()
      .put("type", challan.type)
      .put("ref", challan.ref)
      .put("date", challan.date)
      .put("createdAt", challan.createdAt.ifBlank { Formatters.todayIso() })
      .put("entries", arr)
    val res = client.putObjectAtUrl(db, modPath("damage", "mp_history/$tsId"), obj)
    if (res.isSuccess) {
      val cntKey = if (challan.type == "damage") "mp_ref_d" else "mp_ref_r"
      client.putJsonAtUrl(db, modPath("damage", "mp_counters/$cntKey"), nextCounter.toString())
    }
    return res
  }

  suspend fun deleteDmgChallan(id: String): Result<Unit> =
    client.deleteAtUrl(moduleDbUrl("damage"), modPath("damage", "mp_history/$id"))

  suspend fun saveDmgProduct(p: DmgProduct): Result<String> {
    val db = moduleDbUrl("damage")
    val obj = JSONObject()
      .put("name", p.name.trim())
      .put("pack", p.pack.trim())
      .put("mrp", p.mrp)
    return if (p.id.isBlank()) client.pushObjectAtUrl(db, modPath("damage", "mp_products"), obj)
    else client.patchObjectAtUrl(db, modPath("damage", "mp_products/${p.id}"), obj).map { p.id }
  }

  suspend fun importDmgProductsCsv(csvText: String): Result<Int> = runCatching {
    val db = moduleDbUrl("damage")
    var imported = 0
    csvText.lines().drop(1).forEach { line ->
      val parts = line.split(",").map { it.trim().trim('"') }
      if (parts.isNotEmpty() && parts[0].isNotBlank()) {
        val obj = JSONObject()
          .put("name", parts[0])
          .put("pack", parts.getOrNull(1).orEmpty())
          .put("mrp", parts.getOrNull(2)?.toDoubleOrNull() ?: 0.0)
        if (client.pushObjectAtUrl(db, modPath("damage", "mp_products"), obj).isSuccess) imported++
      }
    }
    imported
  }

  suspend fun deleteDmgProduct(id: String): Result<Unit> =
    client.deleteAtUrl(moduleDbUrl("damage"), modPath("damage", "mp_products/$id"))

  suspend fun saveDmgReason(name: String, type: String): Result<String> =
    client.pushObjectAtUrl(moduleDbUrl("damage"), modPath("damage", "mp_reasons"), JSONObject().put("name", name.trim()).put("type", type))

  suspend fun deleteDmgReason(id: String): Result<Unit> =
    client.deleteAtUrl(moduleDbUrl("damage"), modPath("damage", "mp_reasons/$id"))

  suspend fun saveDmgSignature(key: String, dataUrl: String): Result<Unit> {
    val db = moduleDbUrl("damage")
    return if (dataUrl.isBlank()) client.deleteAtUrl(db, modPath("damage", "mp_signatures/$key"))
    else client.putJsonAtUrl(db, modPath("damage", "mp_signatures/$key"), JSONObject.quote(dataUrl))
  }

  // ---- UPGRADED MODULE 3: DCC APPLICATION (moduleDbUrl("dcc")) ----

  data class DccModuleSnapshot(
    val forms: List<DccForm> = emptyList(),
    val applicants: List<DccApplicant> = emptyList(),
    val amList: List<DccMgmtPerson> = emptyList(),
    val rsmList: List<DccMgmtPerson> = emptyList(),
    val users: List<DccUserAccount> = emptyList(),
  )

  private fun parseMgmtMap(obj: JSONObject?): List<DccMgmtPerson> {
    val list = mutableListOf<DccMgmtPerson>()
    if (obj == null) return list
    val keys = obj.keys()
    while (keys.hasNext()) {
      val id = keys.next()
      val o = obj.optJSONObject(id) ?: continue
      list.add(
        DccMgmtPerson(
          id = o.optString("id", id).ifBlank { id },
          name = o.optString("name", ""),
          region = o.optString("region", ""),
          phone = o.optString("phone", ""),
        )
      )
    }
    return list.sortedBy { it.name.lowercase() }
  }

  suspend fun fetchDccModuleData(): Result<DccModuleSnapshot> = runCatching {
    val db = moduleDbUrl("dcc")
    val formsObj = client.getObjectAtUrl(db, modPath("dcc", "forms")).getOrNull()
    val forms = mutableListOf<DccForm>()
    if (formsObj != null) {
      val keys = formsObj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val o = formsObj.optJSONObject(k) ?: continue
        val sig = o.optJSONObject("signatures")
        forms.add(
          DccForm(
            key = k,
            formNumber = o.optString("formNumber", ""),
            formId = o.optString("formId", ""),
            dateBangla = o.optString("dateBangla", ""),
            chemistCode = o.optString("chemistCode", ""),
            pharmacyName = o.optString("pharmacyName", ""),
            pharmacyAddress = o.optString("pharmacyAddress", ""),
            dccName = o.optString("dccName", ""),
            dccMobile = o.optString("dccMobile", ""),
            startDate = o.optString("startDate", ""),
            endDate = o.optString("endDate", ""),
            salesAmount = o.optDouble("salesAmount", 0.0),
            discountPercent = o.optDouble("discountPercent", 0.0),
            applicantId = o.optString("applicantId", ""),
            depotName = o.optString("depotName", "Kushtia"),
            region = o.optString("region", ""),
            territory = o.optString("territory", ""),
            mpoName = o.optString("mpoName", ""),
            amName = o.optString("amName", ""),
            rsmName = o.optString("rsmName", ""),
            dicName = o.optString("dicName", ""),
            dicDate = o.optString("dicDate", ""),
            chemistSignText = o.optString("chemistSignText", ""),
            signatures = DccSignatures(
              mpo = sig?.optString("mpo", "")?.takeIf { it != "null" }.orEmpty(),
              am = sig?.optString("am", "")?.takeIf { it != "null" }.orEmpty(),
              rsm = sig?.optString("rsm", "")?.takeIf { it != "null" }.orEmpty(),
              pmd = sig?.optString("pmd", "")?.takeIf { it != "null" }.orEmpty(),
              hop = sig?.optString("hop", "")?.takeIf { it != "null" }.orEmpty(),
              it = sig?.optString("it", "")?.takeIf { it != "null" }.orEmpty(),
              dic = sig?.optString("dic", "")?.takeIf { it != "null" }.orEmpty(),
            ),
            status = o.optString("status", "Pending at AM"),
            remarks = o.optString("remarks", ""),
            createdBy = o.optString("createdBy", ""),
            createdAt = o.optString("createdAt", ""),
            updatedAt = o.optString("updatedAt", ""),
          )
        )
      }
    }

    val appObj = client.getObjectAtUrl(db, modPath("dcc", "applicants")).getOrNull()
    val applicants = mutableListOf<DccApplicant>()
    if (appObj != null) {
      val keys = appObj.keys()
      while (keys.hasNext()) {
        val id = keys.next()
        val o = appObj.optJSONObject(id) ?: continue
        applicants.add(
          DccApplicant(
            id = o.optString("id", id).ifBlank { id },
            name = o.optString("name", ""),
            depotName = o.optString("depotName", ""),
            region = o.optString("region", ""),
            territory = o.optString("territory", ""),
            mobile = o.optString("mobile", ""),
          )
        )
      }
    }

    val amList = parseMgmtMap(client.getObjectAtUrl(db, modPath("dcc", "management/am")).getOrNull())
    val rsmList = parseMgmtMap(client.getObjectAtUrl(db, modPath("dcc", "management/rsm")).getOrNull())

    val usersObj = client.getObjectAtUrl(db, modPath("dcc", "users")).getOrNull()
    val users = mutableListOf<DccUserAccount>()
    if (usersObj != null) {
      val keys = usersObj.keys()
      while (keys.hasNext()) {
        val id = keys.next()
        val o = usersObj.optJSONObject(id) ?: continue
        users.add(
          DccUserAccount(
            id = id,
            username = o.optString("username", id),
            role = o.optString("role", "MPO"),
            name = o.optString("name", ""),
            password = o.optString("password", ""),
          )
        )
      }
    }

    DccModuleSnapshot(
      forms = forms.sortedByDescending { it.updatedAt.ifBlank { it.createdAt } },
      applicants = applicants.sortedBy { it.name.lowercase() },
      amList = amList,
      rsmList = rsmList,
      users = users.sortedBy { it.username.lowercase() },
    )
  }

  suspend fun saveDccForm(form: DccForm): Result<String> {
    val db = moduleDbUrl("dcc")
    val key = form.key.ifBlank { Formatters.sanitizeKey(form.formNumber.ifBlank { "dcc_${System.currentTimeMillis()}" }) }
    val sigObj = JSONObject()
      .put("mpo", form.signatures.mpo)
      .put("am", form.signatures.am)
      .put("rsm", form.signatures.rsm)
      .put("pmd", form.signatures.pmd)
      .put("hop", form.signatures.hop)
      .put("it", form.signatures.it)
      .put("dic", form.signatures.dic)
    val nowIso = Formatters.todayIso() + "T" + java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
    val obj = JSONObject()
      .put("formNumber", form.formNumber.trim().uppercase())
      .put("formId", form.formId.trim().uppercase())
      .put("dateBangla", form.dateBangla)
      .put("chemistCode", form.chemistCode.trim().uppercase())
      .put("pharmacyName", form.pharmacyName.trim().uppercase())
      .put("pharmacyAddress", form.pharmacyAddress.trim().uppercase())
      .put("dccName", form.dccName.trim().uppercase())
      .put("dccMobile", form.dccMobile.trim())
      .put("startDate", form.startDate)
      .put("endDate", form.endDate)
      .put("salesAmount", form.salesAmount)
      .put("discountPercent", form.discountPercent)
      .put("applicantId", form.applicantId.trim().uppercase())
      .put("depotName", form.depotName.trim().uppercase())
      .put("region", form.region.trim().uppercase())
      .put("territory", form.territory.trim().uppercase())
      .put("mpoName", form.mpoName.trim().uppercase())
      .put("amName", form.amName.trim().uppercase())
      .put("rsmName", form.rsmName.trim().uppercase())
      .put("dicName", form.dicName.trim().uppercase())
      .put("dicDate", form.dicDate)
      .put("chemistSignText", form.chemistSignText.trim().uppercase())
      .put("signatures", sigObj)
      .put("status", form.status)
      .put("remarks", form.remarks)
      .put("createdBy", form.createdBy)
      .put("createdAt", form.createdAt.ifBlank { nowIso })
      .put("updatedAt", nowIso)
    return client.putObjectAtUrl(db, modPath("dcc", "forms/$key"), obj).map { key }
  }

  suspend fun transitionDccForm(key: String, nextStatus: String, remarks: String): Result<Unit> {
    val db = moduleDbUrl("dcc")
    val nowIso = Formatters.todayIso() + "T" + java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
    val patch = JSONObject()
      .put("status", nextStatus)
      .put("remarks", remarks)
      .put("updatedAt", nowIso)
    return client.patchObjectAtUrl(db, modPath("dcc", "forms/$key"), patch)
  }

  suspend fun deleteDccForm(key: String): Result<Unit> =
    client.deleteAtUrl(moduleDbUrl("dcc"), modPath("dcc", "forms/$key"))

  suspend fun saveDccApplicant(a: DccApplicant): Result<Unit> {
    val db = moduleDbUrl("dcc")
    val id = Formatters.sanitizeKey(a.id.ifBlank { Formatters.newId("app") }.uppercase())
    val obj = JSONObject()
      .put("id", id)
      .put("name", a.name.trim().uppercase())
      .put("depotName", a.depotName.trim().uppercase())
      .put("region", a.region.trim().uppercase())
      .put("territory", a.territory.trim().uppercase())
      .put("mobile", a.mobile.trim())
    return client.putObjectAtUrl(db, modPath("dcc", "applicants/$id"), obj)
  }

  suspend fun saveDccMgmtPerson(node: String, p: DccMgmtPerson): Result<Unit> {
    val db = moduleDbUrl("dcc")
    val id = Formatters.sanitizeKey(p.id.ifBlank { Formatters.newId(node) })
    val obj = JSONObject()
      .put("id", id)
      .put("name", p.name.trim().uppercase())
      .put("region", p.region.trim().uppercase())
      .put("phone", p.phone.trim())
    return client.putObjectAtUrl(db, modPath("dcc", "management/$node/$id"), obj)
  }

  suspend fun saveDccUserAccount(u: DccUserAccount): Result<Unit> {
    val db = moduleDbUrl("dcc")
    val id = Formatters.sanitizeKey(u.id.ifBlank { u.username.lowercase() })
    val obj = JSONObject()
      .put("username", u.username.trim())
      .put("role", u.role)
      .put("name", u.name.trim())
      .put("password", u.password)
    return client.putObjectAtUrl(db, modPath("dcc", "users/$id"), obj)
  }

  suspend fun deleteDccMasterItem(path: String): Result<Unit> =
    client.deleteAtUrl(moduleDbUrl("dcc"), modPath("dcc", path))

  // ---- UPGRADED MODULE 4: DOCTOR HONORARIUM (moduleDbUrl("honorarium")) ----

  data class HonModuleSnapshot(
    val doctors: List<HonDoctor> = emptyList(),
    val mpos: List<HonMpo> = emptyList(),
    val payOrders: List<HonPayOrder> = emptyList(),
    val mpoSalesByMonth: Map<String, Map<String, HonSalesEntry>> = emptyMap(),
    val salesWiseByMonth: Map<String, Map<String, Map<String, HonSalesAlloc>>> = emptyMap(),
    val holdupsByMonth: Map<String, Set<String>> = emptyMap(),
    val areas: List<String> = emptyList(),
    val settings: HonSettings = HonSettings(),
  )

  suspend fun fetchHonModuleData(): Result<HonModuleSnapshot> = runCatching {
    val db = moduleDbUrl("honorarium")

    val docsObj = client.getObjectAtUrl(db, modPath("honorarium", "doctors")).getOrNull()
    val doctors = mutableListOf<HonDoctor>()
    if (docsObj != null) {
      val keys = docsObj.keys()
      while (keys.hasNext()) {
        val id = keys.next()
        val o = docsObj.optJSONObject(id) ?: continue
        val histArr = o.optJSONArray("mpoHistory")
        val hist = mutableListOf<HonMpoTransfer>()
        if (histArr != null) {
          for (i in 0 until histArr.length()) {
            val h = histArr.optJSONObject(i) ?: continue
            hist.add(HonMpoTransfer(h.optString("date"), h.optString("prevMpoId"), h.optString("newMpoId")))
          }
        }
        doctors.add(
          HonDoctor(
            id = id,
            doctorId = o.optString("doctorId", o.optString("id", id)),
            name = o.optString("name", ""),
            degree = o.optString("degree", ""),
            specialty = o.optString("specialty", ""),
            chamber = o.optString("chamber", ""),
            mobile = o.optString("mobile", ""),
            territory = o.optString("territory", ""),
            amount = o.optDouble("amount", 0.0),
            bankName = o.optString("bankName", ""),
            acNo = o.optString("acNo", ""),
            branchName = o.optString("branchName", ""),
            assignedMpoId = o.optString("assignedMpoId", ""),
            mpoHistory = hist,
            active = o.optBoolean("active", true),
          )
        )
      }
    }

    val mpoObj = client.getObjectAtUrl(db, modPath("honorarium", "mpos")).getOrNull()
    val mpos = mutableListOf<HonMpo>()
    if (mpoObj != null) {
      val keys = mpoObj.keys()
      while (keys.hasNext()) {
        val id = keys.next()
        val o = mpoObj.optJSONObject(id) ?: continue
        mpos.add(
          HonMpo(
            id = id,
            name = o.optString("name", ""),
            employeeId = o.optString("employeeId", ""),
            area = o.optString("area", ""),
            territory = o.optString("territory", ""),
            mobile = o.optString("mobile", ""),
            joiningDate = o.optString("joiningDate", ""),
            active = o.optBoolean("active", true),
          )
        )
      }
    }

    val poObj = client.getObjectAtUrl(db, modPath("honorarium", "honorarium")).getOrNull()
    val payOrders = mutableListOf<HonPayOrder>()
    if (poObj != null) {
      val keys = poObj.keys()
      while (keys.hasNext()) {
        val id = keys.next()
        val o = poObj.optJSONObject(id) ?: continue
        payOrders.add(
          HonPayOrder(
            id = id,
            doctorId = o.optString("doctorId", ""),
            mpoId = o.optString("mpoId", ""),
            amount = o.optDouble("amount", 0.0),
            month = o.optString("month", ""),
            payOrderNo = o.optString("payOrderNo", ""),
            poDate = o.optString("poDate", ""),
            poType = o.optString("poType", "In Favor of Doctor"),
            commission = o.optDouble("commission", 0.0),
            vat = o.optDouble("vat", 0.0),
            tp1 = o.optDouble("tp1", 0.0),
            tp2 = o.optDouble("tp2", 0.0),
            remarks = o.optString("remarks", ""),
            poImage = o.optString("poImage", "").takeIf { it != "null" }.orEmpty(),
            isCancelled = o.optBoolean("isCancelled", false),
          )
        )
      }
    }

    val salesObj = client.getObjectAtUrl(db, modPath("honorarium", "mpoSales")).getOrNull()
    val mpoSalesByMonth = mutableMapOf<String, Map<String, HonSalesEntry>>()
    if (salesObj != null) {
      val months = salesObj.keys()
      while (months.hasNext()) {
        val ym = months.next()
        val mMapObj = salesObj.optJSONObject(ym) ?: continue
        val perMpo = mutableMapOf<String, HonSalesEntry>()
        val mIds = mMapObj.keys()
        while (mIds.hasNext()) {
          val mid = mIds.next()
          val s = mMapObj.optJSONObject(mid) ?: continue
          perMpo[mid] = HonSalesEntry(mpoId = mid, month = ym, tp1 = s.optDouble("tp1", 0.0), tp2 = s.optDouble("tp2", 0.0), commit = s.optDouble("commit", 0.0))
        }
        mpoSalesByMonth[ym] = perMpo
      }
    }

    val swObj = client.getObjectAtUrl(db, modPath("honorarium", "salesWiseHonorarium")).getOrNull()
    val salesWiseByMonth = mutableMapOf<String, Map<String, Map<String, HonSalesAlloc>>>()
    if (swObj != null) {
      val months = swObj.keys()
      while (months.hasNext()) {
        val ym = months.next()
        val mObj = swObj.optJSONObject(ym) ?: continue
        val byMpo = mutableMapOf<String, Map<String, HonSalesAlloc>>()
        val mIds = mObj.keys()
        while (mIds.hasNext()) {
          val mid = mIds.next()
          val dObj = mObj.optJSONObject(mid) ?: continue
          val byDoc = mutableMapOf<String, HonSalesAlloc>()
          val dIds = dObj.keys()
          while (dIds.hasNext()) {
            val did = dIds.next()
            val a = dObj.optJSONObject(did) ?: continue
            byDoc[did] = HonSalesAlloc(amount = a.optDouble("amount", 0.0), defaultAmount = a.optDouble("defaultAmount", 0.0), manuallyEdited = a.optBoolean("manuallyEdited", false))
          }
          byMpo[mid] = byDoc
        }
        salesWiseByMonth[ym] = byMpo
      }
    }

    val holdObj = client.getObjectAtUrl(db, modPath("honorarium", "holdups")).getOrNull()
    val holdupsByMonth = mutableMapOf<String, Set<String>>()
    if (holdObj != null) {
      val months = holdObj.keys()
      while (months.hasNext()) {
        val ym = months.next()
        val hMap = holdObj.optJSONObject(ym) ?: continue
        val set = mutableSetOf<String>()
        val dIds = hMap.keys()
        while (dIds.hasNext()) {
          val did = dIds.next()
          if (hMap.optBoolean(did, false)) set.add(did)
        }
        holdupsByMonth[ym] = set
      }
    }

    val areasRaw = client.getRawAtUrl(db, modPath("honorarium", "areas")).getOrNull().orEmpty()
    val areas = mutableListOf<String>()
    if (areasRaw.isNotBlank() && areasRaw != "null") {
      val parsed = runCatching { JSONTokener(areasRaw).nextValue() }.getOrNull()
      when (parsed) {
        is JSONArray -> for (i in 0 until parsed.length()) parsed.optString(i).takeIf { it.isNotBlank() }?.let { areas.add(it) }
        is JSONObject -> {
          val keys = parsed.keys()
          while (keys.hasNext()) parsed.optString(keys.next()).takeIf { it.isNotBlank() }?.let { areas.add(it) }
        }
      }
    }

    val setObj = client.getObjectAtUrl(db, modPath("honorarium", "settings")).getOrNull()
    val settings = if (setObj != null) {
      val slabsArr = setObj.optJSONArray("commissionSlabs")
      val slabs = mutableListOf<HonSlab>()
      if (slabsArr != null) {
        for (i in 0 until slabsArr.length()) {
          val s = slabsArr.optJSONObject(i) ?: continue
          slabs.add(HonSlab(s.optDouble("min", 0.0), s.optDouble("max", 0.0), s.optDouble("commission", 0.0)))
        }
      }
      val qs = setObj.optJSONObject("qualifiedSales")
      val sigs = setObj.optJSONObject("signatures")
      HonSettings(
        defaultType = setObj.optString("defaultType", "In Favor of Doctor"),
        commissionSlabs = slabs.ifEmpty { HonSettings().commissionSlabs },
        qualifiedCurrentMonth = qs?.optDouble("currentMonth", 80000.0) ?: 80000.0,
        qualifiedNextMonth = qs?.optDouble("nextMonth", 80000.0) ?: 80000.0,
        dicSign = sigs?.optString("dic", "")?.takeIf { it != "null" }.orEmpty(),
        rsmSign = sigs?.optString("rsm", "")?.takeIf { it != "null" }.orEmpty(),
      )
    } else HonSettings()

    HonModuleSnapshot(
      doctors = doctors.sortedBy { it.name.lowercase() },
      mpos = mpos.sortedBy { it.name.lowercase() },
      payOrders = payOrders.sortedByDescending { it.poDate.ifBlank { it.month } },
      mpoSalesByMonth = mpoSalesByMonth,
      salesWiseByMonth = salesWiseByMonth,
      holdupsByMonth = holdupsByMonth,
      areas = areas.distinct().sorted(),
      settings = settings,
    )
  }

  suspend fun saveHonPayOrder(po: HonPayOrder): Result<String> {
    val db = moduleDbUrl("honorarium")
    val obj = JSONObject()
      .put("doctorId", po.doctorId)
      .put("mpoId", po.mpoId)
      .put("amount", po.amount)
      .put("month", po.month)
      .put("payOrderNo", po.payOrderNo.trim())
      .put("poDate", po.poDate)
      .put("poType", po.poType)
      .put("commission", po.commission)
      .put("vat", po.vat)
      .put("tp1", po.tp1)
      .put("tp2", po.tp2)
      .put("remarks", po.remarks.trim())
      .put("poImage", po.poImage)
      .put("isCancelled", po.isCancelled)
    return if (po.id.isBlank()) client.pushObjectAtUrl(db, modPath("honorarium", "honorarium"), obj)
    else client.putObjectAtUrl(db, modPath("honorarium", "honorarium/${po.id}"), obj).map { po.id }
  }

  suspend fun quickSaveHonPoNo(id: String, poNo: String): Result<Unit> =
    client.patchObjectAtUrl(moduleDbUrl("honorarium"), modPath("honorarium", "honorarium/$id"), JSONObject().put("payOrderNo", poNo.trim()))

  suspend fun toggleCancelHonPo(id: String, isCancelled: Boolean): Result<Unit> =
    client.patchObjectAtUrl(moduleDbUrl("honorarium"), modPath("honorarium", "honorarium/$id"), JSONObject().put("isCancelled", isCancelled))

  suspend fun deleteHonPayOrder(id: String): Result<Unit> =
    client.deleteAtUrl(moduleDbUrl("honorarium"), modPath("honorarium", "honorarium/$id"))

  suspend fun saveHonMpoSale(ym: String, entry: HonSalesEntry): Result<Unit> {
    val obj = JSONObject().put("tp1", entry.tp1).put("tp2", entry.tp2).put("commit", entry.commit)
    return client.putObjectAtUrl(moduleDbUrl("honorarium"), modPath("honorarium", "mpoSales/$ym/${entry.mpoId}"), obj)
  }

  suspend fun saveHonSalesAlloc(ym: String, mpoId: String, docId: String, alloc: HonSalesAlloc): Result<Unit> {
    val obj = JSONObject()
      .put("amount", alloc.amount)
      .put("defaultAmount", alloc.defaultAmount)
      .put("manuallyEdited", alloc.manuallyEdited)
    return client.putObjectAtUrl(moduleDbUrl("honorarium"), modPath("honorarium", "salesWiseHonorarium/$ym/$mpoId/$docId"), obj)
  }

  suspend fun autoDistributeHonMonth(
    ym: String,
    doctors: List<HonDoctor>,
    mpos: List<HonMpo>,
    salesMap: Map<String, HonSalesEntry>,
    qualifiedLimit: Double,
  ): Result<Int> = runCatching {
    val db = moduleDbUrl("honorarium")
    var updated = 0
    mpos.filter { it.active }.forEach { mpo ->
      val tp2 = salesMap[mpo.id]?.tp2 ?: 0.0
      val earned = if (tp2 < qualifiedLimit) 0.0 else 2000.0 + kotlin.math.floor(kotlin.math.max(0.0, tp2 - 80000.0) / 10000.0) * 1000.0
      val mpoDocs = doctors.filter { it.active && it.assignedMpoId == mpo.id }
      if (mpoDocs.isNotEmpty()) {
        val totalBase = mpoDocs.sumOf { it.amount }
        mpoDocs.forEach { d ->
          val share = if (earned <= 0.0) 0.0
          else if (totalBase > 0.0) kotlin.math.round((d.amount / totalBase) * earned)
          else kotlin.math.round(earned / mpoDocs.size)
          val obj = JSONObject().put("amount", share).put("defaultAmount", share).put("manuallyEdited", false)
          if (client.putObjectAtUrl(db, modPath("honorarium", "salesWiseHonorarium/$ym/${mpo.id}/${d.id}"), obj).isSuccess) updated++
        }
      }
    }
    updated
  }

  suspend fun toggleHonHold(ym: String, docId: String, hold: Boolean): Result<Unit> {
    val db = moduleDbUrl("honorarium")
    return if (hold) client.putJsonAtUrl(db, modPath("honorarium", "holdups/$ym/$docId"), "true")
    else client.deleteAtUrl(db, modPath("honorarium", "holdups/$ym/$docId"))
  }

  suspend fun saveHonDoctor(doc: HonDoctor, prevAssignedMpoId: String): Result<String> {
    val db = moduleDbUrl("honorarium")
    val hist = doc.mpoHistory.toMutableList()
    if (doc.id.isNotBlank() && prevAssignedMpoId.isNotBlank() && prevAssignedMpoId != doc.assignedMpoId) {
      hist.add(HonMpoTransfer(date = Formatters.todayIso(), prevMpoId = prevAssignedMpoId, newMpoId = doc.assignedMpoId))
    } else if (doc.id.isBlank() && doc.assignedMpoId.isNotBlank()) {
      hist.add(HonMpoTransfer(date = Formatters.todayIso(), prevMpoId = "", newMpoId = doc.assignedMpoId))
    }
    val histArr = JSONArray()
    hist.forEach { h ->
      histArr.put(JSONObject().put("date", h.date).put("prevMpoId", h.prevMpoId).put("newMpoId", h.newMpoId))
    }
    val obj = JSONObject()
      .put("id", doc.doctorId.trim().uppercase())
      .put("doctorId", doc.doctorId.trim().uppercase())
      .put("name", doc.name.trim())
      .put("degree", doc.degree.trim())
      .put("specialty", doc.specialty.trim())
      .put("chamber", doc.chamber.trim())
      .put("mobile", doc.mobile.trim())
      .put("territory", doc.territory.trim())
      .put("amount", doc.amount)
      .put("bankName", doc.bankName.trim())
      .put("acNo", doc.acNo.trim())
      .put("branchName", doc.branchName.trim())
      .put("assignedMpoId", doc.assignedMpoId)
      .put("mpoHistory", histArr)
      .put("active", doc.active)
    return if (doc.id.isBlank()) client.pushObjectAtUrl(db, modPath("honorarium", "doctors"), obj)
    else client.putObjectAtUrl(db, modPath("honorarium", "doctors/${doc.id}"), obj).map { doc.id }
  }

  suspend fun deleteHonDoctor(id: String): Result<Unit> =
    client.deleteAtUrl(moduleDbUrl("honorarium"), modPath("honorarium", "doctors/$id"))

  suspend fun saveHonMpo(mpo: HonMpo): Result<String> {
    val db = moduleDbUrl("honorarium")
    val obj = JSONObject()
      .put("name", mpo.name.trim())
      .put("employeeId", mpo.employeeId.trim())
      .put("area", mpo.area.trim())
      .put("territory", mpo.territory.trim())
      .put("mobile", mpo.mobile.trim())
      .put("joiningDate", mpo.joiningDate.trim())
      .put("active", mpo.active)
    return if (mpo.id.isBlank()) client.pushObjectAtUrl(db, modPath("honorarium", "mpos"), obj)
    else client.putObjectAtUrl(db, modPath("honorarium", "mpos/${mpo.id}"), obj).map { mpo.id }
  }

  suspend fun deleteHonMpo(id: String): Result<Unit> =
    client.deleteAtUrl(moduleDbUrl("honorarium"), modPath("honorarium", "mpos/$id"))

  suspend fun saveHonSettings(settings: HonSettings): Result<Unit> {
    val slabsArr = JSONArray()
    settings.commissionSlabs.forEach { s ->
      slabsArr.put(JSONObject().put("min", s.min).put("max", s.max).put("commission", s.commission))
    }
    val obj = JSONObject()
      .put("defaultType", settings.defaultType)
      .put("commissionSlabs", slabsArr)
      .put("qualifiedSales", JSONObject().put("currentMonth", settings.qualifiedCurrentMonth).put("nextMonth", settings.qualifiedNextMonth))
      .put("signatures", JSONObject().put("dic", settings.dicSign).put("rsm", settings.rsmSign))
    return client.putObjectAtUrl(moduleDbUrl("honorarium"), modPath("honorarium", "settings"), obj)
  }

  suspend fun saveHonSignature(key: String, dataUrl: String): Result<Unit> {
    val db = moduleDbUrl("honorarium")
    return if (dataUrl.isBlank()) client.deleteAtUrl(db, modPath("honorarium", "settings/signatures/$key"))
    else client.putJsonAtUrl(db, modPath("honorarium", "settings/signatures/$key"), JSONObject.quote(dataUrl))
  }

  suspend fun saveHonAreas(areas: List<String>): Result<Unit> {
    val arr = JSONArray()
    areas.distinct().forEach { arr.put(it) }
    return client.putJsonAtUrl(moduleDbUrl("honorarium"), modPath("honorarium", "areas"), arr.toString())
  }
}
