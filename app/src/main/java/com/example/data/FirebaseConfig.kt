package com.example.data

import com.example.BuildConfig
import com.example.model.DepotConfig
import java.net.URI

/**
 * Unified Firebase configuration pointing the master depot registry to
 * bill-managment-system-9eb4b while supporting depot-wise RTDB switching.
 *
 * Optional CI/local overrides can be supplied via Gradle BuildConfig / Secrets.
 */
object FirebaseConfig {
  const val PROJECT_ID = "bill-managment-system-9eb4b"
  const val AUTH_DOMAIN = "bill-managment-system-9eb4b.firebaseapp.com"
  const val DATABASE_URL =
    "https://bill-managment-system-9eb4b-default-rtdb.europe-west1.firebasedatabase.app"
  const val STORAGE_BUCKET = "bill-managment-system-9eb4b.firebasestorage.app"
  const val MESSAGING_SENDER_ID = "892965689484"
  const val APP_ID = "1:892965689484:web:0dff1de9620845dfd643a9"

  // Public Firebase Web API Key for the user's existing Bill Management System project
  const val API_KEY = "AIzaSyBEfqrkg43zgcswURyDkmd_2uRipyPOKNg"

  // System Admin bootstrap identity (salted SHA-256 hash only; never stores raw password)
  const val SYSTEM_ADMIN_KEY = "sysadmin_ks"
  const val SYSTEM_ADMIN_ID = "KS"
  const val SYSTEM_ADMIN_NAME = "System Admin"
  const val SYSTEM_ADMIN_PASSWORD_HASH =
    "57e8ddc84058aba93ab6c8d7e116645fdf121a777f3d663e27bae7112c9df089"

  const val DEFAULT_COMPANY_ID = "monico"
  const val DEFAULT_COMPANY_NAME = "Monico Pharma Ltd"
  const val DEFAULT_COMPANY_PHONE = ""
  const val DEFAULT_COMPANY_ADDRESS =
    "04-01, Dr Anowarul Korim Sarok, Kanabiler More, Jugiya, Kushtia-7000"

  const val DEFAULT_DEPOT_ID = "kushtia"
  const val DEFAULT_DEPOT_NAME = "Kushtia"
  const val DEFAULT_DEPOT_CODE = "KS"
  const val DEFAULT_DEPOT_ADDRESS =
    "04-01, Dr Anowarul Korim Sarok, Kanabiler More, Jugiya, Kushtia-7000"

  data class ParsedFirebaseConfig(
    val apiKey: String = "",
    val authDomain: String = "",
    val databaseUrl: String = "",
    val projectId: String = "",
    val storageBucket: String = "",
    val messagingSenderId: String = "",
    val appId: String = "",
    val measurementId: String = "",
    val sourceType: String = "",
  ) {
    val hasAnyField: Boolean
      get() = apiKey.isNotBlank() ||
        authDomain.isNotBlank() ||
        databaseUrl.isNotBlank() ||
        projectId.isNotBlank() ||
        storageBucket.isNotBlank() ||
        messagingSenderId.isNotBlank() ||
        appId.isNotBlank() ||
        measurementId.isNotBlank()
  }

  fun defaultCompany(): com.example.model.CompanyConfig = com.example.model.CompanyConfig(
    id = DEFAULT_COMPANY_ID,
    name = DEFAULT_COMPANY_NAME,
    address = DEFAULT_COMPANY_ADDRESS,
    phone = DEFAULT_COMPANY_PHONE,
    logo = "",
    powerAdminKey = "",
    powerAdminId = "",
    powerAdminName = "",
    apiKey = API_KEY,
    authDomain = AUTH_DOMAIN,
    databaseUrl = DATABASE_URL.trimEnd('/'),
    projectId = PROJECT_ID,
    storageBucket = STORAGE_BUCKET,
    messagingSenderId = MESSAGING_SENDER_ID,
    appId = APP_ID,
    measurementId = "",
    isDefault = true,
    isActive = true,
  )

  fun defaultDepot(): DepotConfig = DepotConfig(
    id = DEFAULT_DEPOT_ID,
    companyId = DEFAULT_COMPANY_ID,
    code = DEFAULT_DEPOT_CODE,
    name = DEFAULT_DEPOT_NAME,
    address = DEFAULT_DEPOT_ADDRESS,
    phone = "",
    apiKey = API_KEY,
    authDomain = AUTH_DOMAIN,
    databaseUrl = DATABASE_URL.trimEnd('/'),
    projectId = PROJECT_ID,
    storageBucket = STORAGE_BUCKET,
    messagingSenderId = MESSAGING_SENDER_ID,
    appId = APP_ID,
    measurementId = "",
    isDefault = true,
    isActive = true,
  )

  fun normalizeDatabaseUrl(raw: String): String =
    raw.trim().trimEnd('/').removeSuffix(".json").trimEnd('/')

  fun isValidFirebaseRtdbUrl(raw: String): Boolean {
    val clean = normalizeDatabaseUrl(raw)
    if (clean.isBlank() || clean.contains(" ") || clean.contains("?") || clean.contains("#")) return false
    return runCatching {
      val uri = URI(clean)
      val host = uri.host?.lowercase().orEmpty()
      uri.scheme.equals("https", ignoreCase = true) &&
        (uri.path.isNullOrEmpty() || uri.path == "/") &&
        (host.endsWith(".firebasedatabase.app") || host.endsWith(".firebaseio.com"))
    }.getOrDefault(false)
  }

  /**
   * Parses either an Android `google-services.json` file or a Firebase Web JSON / JS config snippet.
   */
  fun parseFirebaseConfigText(rawText: String): Result<ParsedFirebaseConfig> = runCatching {
    val text = rawText.trim().removePrefix("\uFEFF")
    if (text.isBlank()) throw IllegalArgumentException("Empty config file or text")

    // 1) Try standard JSON first (google-services.json or strict Firebase JSON)
    val jsonObj = runCatching { org.json.JSONObject(text) }.getOrNull()
    if (jsonObj != null) {
      if (jsonObj.has("project_info")) {
        val pi = jsonObj.optJSONObject("project_info") ?: org.json.JSONObject()
        val projectId = pi.optString("project_id", "").trim()
        val projectNumber = pi.optString("project_number", "").trim()
        val rawDbUrl = pi.optString("firebase_url", "").trim()
        val storageBucket = pi.optString("storage_bucket", "").trim()
        val clients = jsonObj.optJSONArray("client")
        val firstClient = if (clients != null && clients.length() > 0) clients.optJSONObject(0) else null
        val clientInfo = firstClient?.optJSONObject("client_info")
        val appId = clientInfo?.optString("mobilesdk_app_id", "").orEmpty().trim()
        val apiKeys = firstClient?.optJSONArray("api_key")
        val apiKey = if (apiKeys != null && apiKeys.length() > 0) {
          apiKeys.optJSONObject(0)?.optString("current_key", "").orEmpty().trim()
        } else ""
        val analyticsProp = firstClient
          ?.optJSONObject("services")
          ?.optJSONObject("analytics_service")
          ?.optJSONObject("analytics_property")
        val measurementId = analyticsProp?.optString("tracking_id", "").orEmpty().trim()
          .ifBlank { jsonObj.optString("measurementId", "").trim() }
        val authDomain = if (projectId.isNotBlank()) "$projectId.firebaseapp.com" else ""
        val parsed = ParsedFirebaseConfig(
          apiKey = apiKey,
          authDomain = authDomain,
          databaseUrl = normalizeDatabaseUrl(rawDbUrl),
          projectId = projectId,
          storageBucket = storageBucket,
          messagingSenderId = projectNumber,
          appId = appId,
          measurementId = measurementId,
          sourceType = "google-services.json",
        )
        if (!parsed.hasAnyField) throw IllegalArgumentException("No Firebase fields found in google-services.json")
        return@runCatching parsed
      }

      val parsed = ParsedFirebaseConfig(
        apiKey = jsonObj.optString("apiKey", jsonObj.optString("api_key", "")).trim(),
        authDomain = jsonObj.optString("authDomain", jsonObj.optString("auth_domain", "")).trim(),
        databaseUrl = normalizeDatabaseUrl(
          jsonObj.optString("databaseURL", jsonObj.optString("databaseUrl", jsonObj.optString("firebase_url", ""))),
        ),
        projectId = jsonObj.optString("projectId", jsonObj.optString("project_id", "")).trim(),
        storageBucket = jsonObj.optString("storageBucket", jsonObj.optString("storage_bucket", "")).trim(),
        messagingSenderId = jsonObj.optString("messagingSenderId", jsonObj.optString("project_number", "")).trim(),
        appId = jsonObj.optString("appId", jsonObj.optString("mobilesdk_app_id", "")).trim(),
        measurementId = jsonObj.optString("measurementId", jsonObj.optString("measurement_id", "")).trim(),
        sourceType = "Firebase JSON",
      )
      if (parsed.hasAnyField) return@runCatching parsed
    }

    // 2) Fallback: parse key: value or JS object snippet (e.g. `const firebaseConfig = { apiKey: "...", ... }`)
    fun grab(vararg keys: String): String {
      for (k in keys) {
        val regex = Regex("""["']?$k["']?\s*[:=]\s*["']?([^"',}\r\n]+)["']?""", RegexOption.IGNORE_CASE)
        val m = regex.find(text)
        if (m != null) {
          val v = m.groupValues[1].trim().trimEnd(',', ';')
          if (v.isNotBlank()) return v
        }
      }
      return ""
    }

    val parsed = ParsedFirebaseConfig(
      apiKey = grab("apiKey", "api_key", "current_key"),
      authDomain = grab("authDomain", "auth_domain"),
      databaseUrl = normalizeDatabaseUrl(grab("databaseURL", "databaseUrl", "firebase_url")),
      projectId = grab("projectId", "project_id"),
      storageBucket = grab("storageBucket", "storage_bucket"),
      messagingSenderId = grab("messagingSenderId", "project_number"),
      appId = grab("appId", "mobilesdk_app_id"),
      measurementId = grab("measurementId", "measurement_id", "tracking_id"),
      sourceType = "Firebase Config Snippet",
    )
    if (!parsed.hasAnyField) {
      throw IllegalArgumentException("Could not find Firebase config fields. Upload google-services.json or paste valid Firebase config.")
    }
    parsed.copy(
      authDomain = parsed.authDomain.ifBlank { if (parsed.projectId.isNotBlank()) "${parsed.projectId}.firebaseapp.com" else "" },
    )
  }

  // Optional BuildConfig check helper if extended later
  val isConfigured: Boolean
    get() = DATABASE_URL.startsWith("https://") && PROJECT_ID.isNotBlank() && BuildConfig.APPLICATION_ID.isNotBlank()
}
