package com.example.data

import android.content.Context
import com.example.model.AppUser
import com.example.model.UserRole
import org.json.JSONObject

/**
 * Persists only non-sensitive session profile metadata and offline JSON cache.
 * Passwords are never saved to SharedPreferences.
 */
class SessionManager(context: Context) {
  private val prefs = context.getSharedPreferences("monico_bills_prefs", Context.MODE_PRIVATE)

  fun saveUser(user: AppUser) {
    val obj = JSONObject()
      .put("key", user.key)
      .put("userId", user.userId)
      .put("name", user.name)
      .put("phone", user.phone)
      .put("companyId", user.companyId)
      .put("companyName", user.companyName)
      .put("depot", user.depot)
      .put("depotId", user.depotId)
      .put("username", user.username)
      .put("email", user.email)
      .put("role", user.role.key)
      .put("photoUrl", user.photoUrl)
      .put("isActive", user.isActive)
    prefs.edit().putString(KEY_USER, obj.toString()).apply()
  }

  fun loadUser(): AppUser? {
    val raw = prefs.getString(KEY_USER, null) ?: return null
    return runCatching {
      val o = JSONObject(raw)
      AppUser(
        key = o.optString("key"),
        userId = o.optString("userId"),
        name = o.optString("name"),
        phone = o.optString("phone"),
        companyId = o.optString("companyId", ""),
        companyName = o.optString("companyName", ""),
        depot = o.optString("depot", FirebaseConfig.DEFAULT_DEPOT_NAME),
        depotId = o.optString("depotId", ""),
        username = o.optString("username"),
        email = o.optString("email"),
        role = UserRole.fromKey(o.optString("role")),
        photoUrl = o.optString("photoUrl"),
        isActive = o.optBoolean("isActive", true),
      )
    }.getOrNull()
  }

  fun saveActiveDepot(
    depotId: String,
    databaseUrl: String,
    attendanceDbUrl: String = "",
    damageDbUrl: String = "",
    dccDbUrl: String = "",
    honorariumDbUrl: String = "",
    companyId: String = FirebaseConfig.DEFAULT_COMPANY_ID,
  ) {
    prefs.edit()
      .putString(KEY_ACTIVE_COMPANY_ID, companyId.ifBlank { FirebaseConfig.DEFAULT_COMPANY_ID })
      .putString(KEY_ACTIVE_DEPOT_ID, depotId)
      .putString(KEY_ACTIVE_DEPOT_URL, FirebaseConfig.normalizeDatabaseUrl(databaseUrl))
      .putString(KEY_ATT_DB_URL, FirebaseConfig.normalizeDatabaseUrl(attendanceDbUrl))
      .putString(KEY_DMG_DB_URL, FirebaseConfig.normalizeDatabaseUrl(damageDbUrl))
      .putString(KEY_DCC_DB_URL, FirebaseConfig.normalizeDatabaseUrl(dccDbUrl))
      .putString(KEY_HON_DB_URL, FirebaseConfig.normalizeDatabaseUrl(honorariumDbUrl))
      .apply()
  }

  fun hasSavedActiveDepot(): Boolean = prefs.contains(KEY_ACTIVE_DEPOT_ID)

  fun loadActiveCompanyId(): String = prefs.getString(KEY_ACTIVE_COMPANY_ID, FirebaseConfig.DEFAULT_COMPANY_ID).orEmpty()
    .ifBlank { FirebaseConfig.DEFAULT_COMPANY_ID }

  fun loadActiveDepotId(): String = prefs.getString(KEY_ACTIVE_DEPOT_ID, FirebaseConfig.DEFAULT_DEPOT_ID).orEmpty()
    .ifBlank { FirebaseConfig.DEFAULT_DEPOT_ID }

  fun loadActiveDepotUrl(): String = prefs.getString(KEY_ACTIVE_DEPOT_URL, FirebaseConfig.DATABASE_URL).orEmpty()
    .ifBlank { FirebaseConfig.DATABASE_URL }

  fun loadModuleDbUrl(module: String): String {
    val key = when (module.lowercase()) {
      "attendance" -> KEY_ATT_DB_URL
      "damage" -> KEY_DMG_DB_URL
      "dcc" -> KEY_DCC_DB_URL
      "honorarium" -> KEY_HON_DB_URL
      else -> KEY_ACTIVE_DEPOT_URL
    }
    return prefs.getString(key, "").orEmpty().ifBlank { loadActiveDepotUrl() }
  }

  fun clearUser() {
    prefs.edit()
      .remove(KEY_USER)
      .remove(KEY_ACTIVE_COMPANY_ID)
      .remove(KEY_ACTIVE_DEPOT_ID)
      .remove(KEY_ACTIVE_DEPOT_URL)
      .remove(KEY_ATT_DB_URL)
      .remove(KEY_DMG_DB_URL)
      .remove(KEY_DCC_DB_URL)
      .remove(KEY_HON_DB_URL)
      .apply()
  }

  fun saveCache(key: String, json: String) {
    val depotPrefix = loadActiveDepotId()
    prefs.edit().putString("cache_${depotPrefix}_$key", json).apply()
  }

  fun loadCache(key: String): String? {
    val depotPrefix = loadActiveDepotId()
    return prefs.getString("cache_${depotPrefix}_$key", null)
  }

  fun clearDepotCaches() {
    val editor = prefs.edit()
    prefs.all.keys.filter { it.startsWith("cache_") }.forEach { editor.remove(it) }
    editor.apply()
  }

  companion object {
    private const val KEY_USER = "auth_user_v2"
    private const val KEY_ACTIVE_COMPANY_ID = "active_company_id_v1"
    private const val KEY_ACTIVE_DEPOT_ID = "active_depot_id_v1"
    private const val KEY_ACTIVE_DEPOT_URL = "active_depot_url_v1"
    private const val KEY_ATT_DB_URL = "active_att_db_url_v1"
    private const val KEY_DMG_DB_URL = "active_dmg_db_url_v1"
    private const val KEY_DCC_DB_URL = "active_dcc_db_url_v1"
    private const val KEY_HON_DB_URL = "active_hon_db_url_v1"
  }
}
