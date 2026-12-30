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
  private val baseUrl: String = FirebaseConfig.DATABASE_URL.trimEnd('/'),
  private val apiKey: String = FirebaseConfig.API_KEY,
) {
  private val jsonMedia = "application/json; charset=utf-8".toMediaType()

  val httpClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(12, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .writeTimeout(15, TimeUnit.SECONDS)
    .build()

  @Volatile
  var idToken: String? = null

  @Volatile
  var authLocalId: String? = null

  private fun buildNodeUrl(path: String): String {
    val clean = path.trim('/').split("/").filter { it.isNotBlank() }
      .joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
    val token = idToken
    val suffix = if (!token.isNullOrBlank()) "?auth=${URLEncoder.encode(token, "UTF-8")}" else ""
    return if (clean.isEmpty()) "$baseUrl/.json$suffix" else "$baseUrl/$clean.json$suffix"
  }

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

  /** Lightweight connectivity ping against RTDB root shallow key. */
  suspend fun ping(): Boolean = withContext(Dispatchers.IO) {
    runCatching {
      val url = "$baseUrl/Users.json?shallow=true" +
        (if (!idToken.isNullOrBlank()) "&auth=${URLEncoder.encode(idToken, "UTF-8")}" else "")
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
