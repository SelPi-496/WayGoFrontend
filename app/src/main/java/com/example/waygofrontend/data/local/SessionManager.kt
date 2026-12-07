package com.example.waygofrontend.data.local

import android.content.Context
import com.example.waygofrontend.data.model.User
import com.example.waygofrontend.data.remote.AdminTokenStore

/**
 * Lưu phiên đăng nhập của người dùng qua SharedPreferences để tự động ghi nhớ khi mở lại app.
 */
class SessionManager(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun activeUserId(): String? = prefs.getString(KEY_USER_ID, null)?.takeIf { it.isNotBlank() }

    fun activeUserEmail(): String? = prefs.getString(KEY_USER_EMAIL, null)

    fun activeUserRole(): String? = prefs.getString(KEY_USER_ROLE, null)

    fun adminToken(): String? = prefs.getString(KEY_ADMIN_TOKEN, null)?.takeIf { it.isNotBlank() }

    fun isLoggedIn(): Boolean = !activeUserId().isNullOrBlank()

    fun isAdmin(): Boolean = activeUserRole().equals("admin", ignoreCase = true)

    fun saveSession(user: User, adminToken: String? = null) {
        val editor = prefs.edit()
            .putString(KEY_USER_ID, user.id)
            .putString(KEY_USER_EMAIL, user.email)
            .putString(KEY_USER_ROLE, user.role)

        if (user.role == "admin") {
            if (!adminToken.isNullOrBlank()) {
                editor.putString(KEY_ADMIN_TOKEN, adminToken)
                AdminTokenStore.token = adminToken
            }
        } else {
            editor.remove(KEY_ADMIN_TOKEN)
            AdminTokenStore.clear()
        }
        editor.apply()
    }

    fun saveAdminToken(token: String?) {
        val editor = prefs.edit()
        if (token.isNullOrBlank()) {
            editor.remove(KEY_ADMIN_TOKEN)
            AdminTokenStore.clear()
        } else {
            editor.putString(KEY_ADMIN_TOKEN, token)
            AdminTokenStore.token = token
        }
        editor.apply()
    }

    fun clearSession() {
        prefs.edit().clear().apply()
        AdminTokenStore.clear()
    }

    private companion object {
        const val PREFS_NAME = "waygo_session"
        const val KEY_USER_ID = "active_user_id"
        const val KEY_USER_EMAIL = "active_user_email"
        const val KEY_USER_ROLE = "active_user_role"
        const val KEY_ADMIN_TOKEN = "admin_token"
    }
}
