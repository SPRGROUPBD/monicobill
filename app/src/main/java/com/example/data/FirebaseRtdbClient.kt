package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Lightweight Firebase Auth + Realtime Database REST client using OkHttp.
 * Supports auth ID tokens when signed in via Firebase Auth, and works seamlessly
 * without requiring google-services.json.
 */
class FirebaseRtdbClient(
  val masterBaseUrl: String = FirebaseConfig.DATABASE_URL.trimEnd('/'),
  private val apiKey: String = FirebaseConfig.API_KEY,
) {
  private val jsonMedia = "application/json; charset=utf-8".toMediaType()

  @Volatile
  var activeBaseUrl: String = masterBaseUrl
    private set

  @Volatile
  var depotScopePrefix: String = ""
    private set

  fun setActiveDatabaseUrl(rawUrl: String, scopePrefix: String = ""): Boolean {
    val clean = FirebaseConfig.normalizeDatabaseUrl(rawUrl)
    if (!FirebaseConfig.isValidFirebaseRtdbUrl(clean)) return false
    activeBaseUrl = clean
    depotScopePrefix = scopePrefix.trim().trim('/')
    return true
  }

  companion object {
    val MODULE_FOLDERS: Map<String, String> = mapOf(
      "delivery" to "Bill_Management_System",
      "office" to "Office_Bill_Management",
      "conveyance" to "Conveyance_Bill_System",
      "bank" to "Bank_Deposit_Portal",
      "depot" to "Depot_Management_System",
      "attendance" to "Attendance",
      "damage" to "Damage_Repacking",
      "dcc" to "DCC_Application",
      "honorarium" to "Doctor_Honorarium",
      "transport" to "Transport_Bill",
    )

    private val MODULE_FOLDER_SET: Set<String> = MODULE_FOLDERS.values.toSet()

    val NODE_TO_FOLDER_MAP: Map<String, String> = mapOf(
      // Bill Management System (Delivery Bill, IOU, TopSheets, Users, OnlineUsers)
      "Bills" to "Bill_Management_System/Bills",
      "IOU_List" to "Bill_Management_System/IOU_List",
      "TopSheets" to "Bill_Management_System/TopSheets",
      "Users" to "Bill_Management_System/Users",
      "OnlineUsers" to "Bill_Management_System/OnlineUsers",
      // Monico Pharma - Bill Management (Office Bills)
      "lunchBills" to "Office_Bill_Management/lunchBills",
      "cleanBills" to "Office_Bill_Management/cleanBills",
      "dinnerBills" to "Office_Bill_Management/dinnerBills",
      "hsabBills" to "Office_Bill_Management/hsabBills",
      // MONICO PHARMA LTD- System (Conveyance Bill — exact HTML nodes: bills, ious, locations)
      "convBills" to "Conveyance_Bill_System/bills",
      "convIous" to "Conveyance_Bill_System/ious",
      "convLocations" to "Conveyance_Bill_System/locations",
      "convTypes" to "Conveyance_Bill_System/convTypes",
      "convSettings" to "Conveyance_Bill_System/convSettings",
      // Bank Deposit Portal | Monico Pharma (exact HTML nodes: banks, bankDeposits)
      "banks" to "Bank_Deposit_Portal/banks",
      "bankDeposits" to "Bank_Deposit_Portal/bankDeposits",
      // Depot Management System (exact HTML nodes: bills, categories, particulars, reportEntries, reports, topSheets, uploads)
      "bills" to "Depot_Management_System/bills",
      "categories" to "Depot_Management_System/categories",
      "particulars" to "Depot_Management_System/particulars",
      "reportEntries" to "Depot_Management_System/reportEntries",
      "reports" to "Depot_Management_System/reports",
      "topSheets" to "Depot_Management_System/topSheets",
      "uploads" to "Depot_Management_System/uploads",
      // Additional AccuDesk module nodes
      "attendanceRecords" to "Attendance/attendanceRecords",
      "damageRepackings" to "Damage_Repacking/damageRepackings",
      "dccApplications" to "DCC_Application/dccApplications",
      "doctorHonorariums" to "Doctor_Honorarium/doctorHonorariums",
      "transportBills" to "Transport_Bill/transportBills",
    )

    fun mapToModuleFolder(path: String): String {
      val clean = path.trim('/')
      if (clean.isEmpty() || clean.startsWith(".info")) return clean
      if (clean.startsWith("DepotsData/")) {
        val parts = clean.split("/", limit = 3)
        return if (parts.size == 3) {
          "DepotsData/${parts[1]}/${mapToModuleFolder(parts[2])}"
        } else clean
      }
      val slash = clean.indexOf('/')
      val first = if (slash >= 0) clean.substring(0, slash) else clean
      if (first in MODULE_FOLDER_SET) return clean
      val mapped = NODE_TO_FOLDER_MAP[first] ?: return clean
      return if (slash >= 0) mapped + clean.substring(slash) else mapped
    }
  }

  fun mapModulePath(module: String, path: String): String {
    val clean = path.trim('/')
    if (clean.isEmpty() || clean.startsWith(".info") || clean.startsWith("DepotsData/")) return clean
    val modFolder = MODULE_FOLDERS[module].orEmpty()
    val first = clean.substringBefore('/')
    return if (modFolder.isNotEmpty() && first !in MODULE_FOLDER_SET) "$modFolder/$clean" else clean
  }

  fun scopedPath(path: String): String {
    val cleanPath = path.trim('/')
    if (cleanPath.isEmpty()) return depotScopePrefix.trim('/')
    val foldered = mapToModuleFolder(cleanPath)
    val prefix = depotScopePrefix.trim('/')
    if (prefix.isEmpty() || foldered.startsWith("DepotsData/")) return foldered
    return "$prefix/$foldered"
  }

  fun resetToMaster() {
    activeBaseUrl = masterBaseUrl
    depotScopePrefix = ""
  }

  val httpClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(12, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .writeTimeout(15, TimeUnit.SECONDS)
    .build()

  @Volatile
  var idToken: String? = null

  @Volatile
  var authLocalId: String? = null

  private fun buildNodeUrlFor(rootUrl: String, path: String, useAuthToken: Boolean = true): String {
    val clean = path.trim('/').split("/").filter { it.isNotBlank() }
      .joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
    val token = if (useAuthToken) idToken else null
    val suffix = if (!token.isNullOrBlank()) "?auth=${URLEncoder.encode(token, "UTF-8")}" else ""
    val base = rootUrl.trimEnd('/')
    return if (clean.isEmpty()) "$base/.json$suffix" else "$base/$clean.json$suffix"
  }

  private fun buildNodeUrl(path: String): String =
    buildNodeUrlFor(activeBaseUrl, scopedPath(path), useAuthToken = (activeBaseUrl == masterBaseUrl))

  /** Sign in with Firebase Authentication (Email/Password REST API). */
  suspend fun signInWithEmailPassword(email: String, password: String): Result<FirebaseAuthSession> =
    withContext(Dispatchers.IO) {
      runCatching {
        val url = "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$apiKey"
        val body = JSONObject()
          .put("email", email.trim())
          .put("password", password)
          .put("returnSecureToken", true)
        val req = Request.Builder()
          .url(url)
          .post(body.toString().toRequestBody(jsonMedia))
          .build()
        httpClient.newCall(req).execute().use { resp ->
          val text = resp.body?.string().orEmpty()
          if (!resp.isSuccessful) {
            val errMsg = runCatching {
              JSONObject(text).optJSONObject("error")?.optString("message")
            }.getOrNull().orEmpty()
            throw IOException(humanizeAuthError(errMsg.ifBlank { "Authentication failed (${resp.code})" }))
          }
          val obj = JSONObject(text)
          val token = obj.getString("idToken")
          val localId = obj.getString("localId")
          val respEmail = obj.optString("email", email.trim())
          idToken = token
          authLocalId = localId
          FirebaseAuthSession(idToken = token, localId = localId, email = respEmail)
        }
      }
    }

  /** Create a new Firebase Authentication account (Email/Password REST API). */
  suspend fun signUpWithEmailPassword(email: String, password: String): Result<FirebaseAuthSession> =
    withContext(Dispatchers.IO) {
      runCatching {
        val url = "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$apiKey"
        val body = JSONObject()
          .put("email", email.trim())
          .put("password", password)
          .put("returnSecureToken", true)
        val req = Request.Builder()
          .url(url)
          .post(body.toString().toRequestBody(jsonMedia))
          .build()
        httpClient.newCall(req).execute().use { resp ->
          val text = resp.body?.string().orEmpty()
          if (!resp.isSuccessful) {
            val errMsg = runCatching {
              JSONObject(text).optJSONObject("error")?.optString("message")
            }.getOrNull().orEmpty()
            throw IOException(humanizeAuthError(errMsg.ifBlank { "Account creation failed (${resp.code})" }))
          }
          val obj = JSONObject(text)
          val token = obj.getString("idToken")
          val localId = obj.getString("localId")
          idToken = token
          authLocalId = localId
          FirebaseAuthSession(idToken = token, localId = localId, email = obj.optString("email", email.trim()))
        }
      }
    }

  fun clearAuth() {
    idToken = null
    authLocalId = null
  }

  private fun humanizeAuthError(code: String): String = when {
    code.contains("EMAIL_NOT_FOUND") || code.contains("INVALID_LOGIN_CREDENTIALS") ->
      "Invalid email or password"
    code.contains("INVALID_PASSWORD") -> "Incorrect password"
    code.contains("USER_DISABLED") -> "This account has been deactivated"
    code.contains("EMAIL_EXISTS") -> "An account with this email already exists"
    code.contains("WEAK_PASSWORD") -> "Password should be at least 6 characters"
    code.contains("OPERATION_NOT_ALLOWED") ->
      "Email/Password sign-in is not enabled in Firebase Console"
    else -> code.replace("_", " ")
  }

  suspend fun getObject(path: String): Result<JSONObject?> = withContext(Dispatchers.IO) {
    runCatching {
      val req = Request.Builder().url(buildNodeUrl(path)).get().build()
      httpClient.newCall(req).execute().use { resp ->
        val text = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) throw IOException("Database read failed (${resp.code})")
        if (text.isBlank() || text == "null") null else JSONObject(text)
      }
    }
  }

  suspend fun getRaw(path: String): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val req = Request.Builder().url(buildNodeUrl(path)).get().build()
      httpClient.newCall(req).execute().use { resp ->
        val text = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) throw IOException("Database read failed (${resp.code})")
        text.ifBlank { "null" }
      }
    }
  }

  suspend fun putJson(path: String, json: String): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val req = Request.Builder()
        .url(buildNodeUrl(path))
        .put(json.toRequestBody(jsonMedia))
        .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) throw IOException("Database write failed (${resp.code})")
      }
    }
  }

  suspend fun putObject(path: String, obj: JSONObject): Result<Unit> = putJson(path, obj.toString())

  suspend fun patchObject(path: String, obj: JSONObject): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val req = Request.Builder()
        .url(buildNodeUrl(path))
        .patch(obj.toString().toRequestBody(jsonMedia))
        .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) throw IOException("Database update failed (${resp.code})")
      }
    }
  }

  suspend fun pushObject(path: String, obj: JSONObject): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val req = Request.Builder()
        .url(buildNodeUrl(path))
        .post(obj.toString().toRequestBody(jsonMedia))
        .build()
      httpClient.newCall(req).execute().use { resp ->
        val text = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) throw IOException("Database create failed (${resp.code})")
        JSONObject(text).optString("name", "")
      }
    }
  }

  suspend fun delete(path: String): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val req = Request.Builder().url(buildNodeUrl(path)).delete().build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) throw IOException("Database delete failed (${resp.code})")
      }
    }
  }

  /** Fetch Bangladesh public holidays from Nager.Date API. */
  suspend fun fetchPublicHolidays(year: Int): Result<JSONArray> = withContext(Dispatchers.IO) {
    runCatching {
      val req = Request.Builder()
        .url("https://date.nager.at/api/v3/PublicHolidays/$year/BD")
        .get()
        .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) throw IOException("Holiday API unavailable (${resp.code})")
        JSONArray(resp.body?.string().orEmpty())
      }
    }
  }

  private fun applyScopeIfNeeded(cleanUrl: String, path: String, isMaster: Boolean): String {
    val cleanPath = path.trim('/')
    if (isMaster) return cleanPath
    val foldered = mapToModuleFolder(cleanPath)
    if (depotScopePrefix.isEmpty()) return foldered
    if (cleanUrl != activeBaseUrl) return foldered
    if (foldered.startsWith("DepotsData/")) return foldered
    return if (foldered.isEmpty()) depotScopePrefix else "$depotScopePrefix/$foldered"
  }

  suspend fun getRawAtUrl(rootUrl: String, path: String, isMaster: Boolean = false): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val clean = FirebaseConfig.normalizeDatabaseUrl(rootUrl)
      if (!FirebaseConfig.isValidFirebaseRtdbUrl(clean)) throw IllegalArgumentException("Invalid Firebase RTDB URL")
      val finalPath = applyScopeIfNeeded(clean, path, isMaster)
      val req = Request.Builder().url(buildNodeUrlFor(clean, finalPath, useAuthToken = (clean == masterBaseUrl))).get().build()
      httpClient.newCall(req).execute().use { resp ->
        val text = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) throw IOException("Database read failed (${resp.code})")
        text.ifBlank { "null" }
      }
    }
  }

  suspend fun getObjectAtUrl(rootUrl: String, path: String, isMaster: Boolean = false): Result<JSONObject?> = withContext(Dispatchers.IO) {
    runCatching {
      val clean = FirebaseConfig.normalizeDatabaseUrl(rootUrl)
      if (!FirebaseConfig.isValidFirebaseRtdbUrl(clean)) throw IllegalArgumentException("Invalid Firebase RTDB URL")
      val finalPath = applyScopeIfNeeded(clean, path, isMaster)
      val req = Request.Builder().url(buildNodeUrlFor(clean, finalPath, useAuthToken = (clean == masterBaseUrl))).get().build()
      httpClient.newCall(req).execute().use { resp ->
        val text = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) throw IOException("Database read failed (${resp.code})")
        if (text.isBlank() || text == "null") null else JSONObject(text)
      }
    }
  }

  suspend fun putJsonAtUrl(rootUrl: String, path: String, json: String, isMaster: Boolean = false): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val clean = FirebaseConfig.normalizeDatabaseUrl(rootUrl)
      if (!FirebaseConfig.isValidFirebaseRtdbUrl(clean)) throw IllegalArgumentException("Invalid Firebase RTDB URL")
      val finalPath = applyScopeIfNeeded(clean, path, isMaster)
      val req = Request.Builder()
        .url(buildNodeUrlFor(clean, finalPath, useAuthToken = (clean == masterBaseUrl)))
        .put(json.toRequestBody(jsonMedia))
        .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) throw IOException("Database write failed (${resp.code})")
      }
    }
  }

  suspend fun putObjectAtUrl(rootUrl: String, path: String, obj: JSONObject, isMaster: Boolean = false): Result<Unit> =
    putJsonAtUrl(rootUrl, path, obj.toString(), isMaster)

  suspend fun patchObjectAtUrl(rootUrl: String, path: String, obj: JSONObject, isMaster: Boolean = false): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val clean = FirebaseConfig.normalizeDatabaseUrl(rootUrl)
      if (!FirebaseConfig.isValidFirebaseRtdbUrl(clean)) throw IllegalArgumentException("Invalid Firebase RTDB URL")
      val finalPath = applyScopeIfNeeded(clean, path, isMaster)
      val req = Request.Builder()
        .url(buildNodeUrlFor(clean, finalPath, useAuthToken = (clean == masterBaseUrl)))
        .patch(obj.toString().toRequestBody(jsonMedia))
        .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) throw IOException("Database update failed (${resp.code})")
      }
    }
  }

  suspend fun pushObjectAtUrl(rootUrl: String, path: String, obj: JSONObject, isMaster: Boolean = false): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val clean = FirebaseConfig.normalizeDatabaseUrl(rootUrl)
      if (!FirebaseConfig.isValidFirebaseRtdbUrl(clean)) throw IllegalArgumentException("Invalid Firebase RTDB URL")
      val finalPath = applyScopeIfNeeded(clean, path, isMaster)
      val req = Request.Builder()
        .url(buildNodeUrlFor(clean, finalPath, useAuthToken = (clean == masterBaseUrl)))
        .post(obj.toString().toRequestBody(jsonMedia))
        .build()
      httpClient.newCall(req).execute().use { resp ->
        val text = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) throw IOException("Database create failed (${resp.code})")
        JSONObject(text).optString("name", "")
      }
    }
  }

  suspend fun deleteAtUrl(rootUrl: String, path: String, isMaster: Boolean = false): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
      val clean = FirebaseConfig.normalizeDatabaseUrl(rootUrl)
      if (!FirebaseConfig.isValidFirebaseRtdbUrl(clean)) throw IllegalArgumentException("Invalid Firebase RTDB URL")
      val finalPath = applyScopeIfNeeded(clean, path, isMaster)
      val req = Request.Builder()
        .url(buildNodeUrlFor(clean, finalPath, useAuthToken = (clean == masterBaseUrl)))
        .delete()
        .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) throw IOException("Database delete failed (${resp.code})")
      }
    }
  }

  suspend fun getMasterObject(path: String): Result<JSONObject?> = getObjectAtUrl(masterBaseUrl, path, isMaster = true)
  suspend fun putMasterObject(path: String, obj: JSONObject): Result<Unit> = putObjectAtUrl(masterBaseUrl, path, obj, isMaster = true)
  suspend fun patchMasterObject(path: String, obj: JSONObject): Result<Unit> = patchObjectAtUrl(masterBaseUrl, path, obj, isMaster = true)
  suspend fun deleteMaster(path: String): Result<Unit> = deleteAtUrl(masterBaseUrl, path, isMaster = true)

  /** Lightweight connectivity ping against any RTDB root shallow key. */
  suspend fun pingUrl(rootUrl: String): Result<Boolean> = withContext(Dispatchers.IO) {
    runCatching {
      val clean = FirebaseConfig.normalizeDatabaseUrl(rootUrl)
      if (!FirebaseConfig.isValidFirebaseRtdbUrl(clean)) {
        throw IllegalArgumentException("URL must be https://*.firebasedatabase.app or https://*.firebaseio.com")
      }
      val url = "$clean/Users.json?shallow=true" +
        (if (clean == masterBaseUrl && !idToken.isNullOrBlank()) "&auth=${URLEncoder.encode(idToken, "UTF-8")}" else "")
      val req = Request.Builder().url(url).get().build()
      httpClient.newCall(req).execute().use { resp ->
        if (resp.code in 200..299) true
        else throw IOException("HTTP ${resp.code} — check database rules or URL")
      }
    }
  }

  /** Lightweight connectivity ping against active RTDB root shallow key. */
  suspend fun ping(): Boolean = withContext(Dispatchers.IO) {
    runCatching {
      val url = "$activeBaseUrl/Users.json?shallow=true" +
        (if (activeBaseUrl == masterBaseUrl && !idToken.isNullOrBlank()) "&auth=${URLEncoder.encode(idToken, "UTF-8")}" else "")
      val req = Request.Builder().url(url).get().build()
      httpClient.newCall(req).execute().use { resp -> resp.code in 200..499 }
    }.getOrDefault(false)
  }

  /** Fetch approximate IP/location for live presence panel (optional, fails gracefully). */
  suspend fun fetchPresenceMeta(): Pair<String, String> = withContext(Dispatchers.IO) {
    runCatching {
      val req = Request.Builder().url("https://ipwho.is/").get().build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@runCatching "Unknown" to "Unknown"
        val obj = JSONObject(resp.body?.string().orEmpty())
        val ip = obj.optString("ip", "Unknown").ifBlank { "Unknown" }
        val city = obj.optString("city", "")
        val country = obj.optString("country", "Unknown")
        val loc = listOf(city, country).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Unknown" }
        ip to loc
      }
    }.getOrDefault("Unknown" to "Unknown")
  }
}

data class FirebaseAuthSession(
  val idToken: String,
  val localId: String,
  val email: String,
)
