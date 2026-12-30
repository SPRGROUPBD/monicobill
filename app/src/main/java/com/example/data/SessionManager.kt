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
      .put("depot", user.depot)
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
        depot = o.optString("depot", "Kushtia"),
        username = o.optString("username"),
        email = o.optString("email"),
        role = UserRole.fromKey(o.optString("role")),
        photoUrl = o.optString("photoUrl"),
        isActive = o.optBoolean("isActive", true),
      )
    }.getOrNull()
  }

  fun clearUser() {
    prefs.edit().remove(KEY_USER).apply()
  }

  fun saveCache(key: String, json: String) {
    prefs.edit().putString("cache_$key", json).apply()
  }

  fun loadCache(key: String): String? = prefs.getString("cache_$key", null)

  companion object {
    private const val KEY_USER = "auth_user_v2"
  }
}
