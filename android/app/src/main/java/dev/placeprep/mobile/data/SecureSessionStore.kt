package dev.placeprep.mobile.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class SecureSessionStore(context: Context) {
    private val prefs: SharedPreferences =
        runCatching {
            EncryptedSharedPreferences.create(
                context,
                "placeprep.secure.session",
                MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build(),
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }.getOrElse {
            context.getSharedPreferences("placeprep.session.fallback", Context.MODE_PRIVATE)
        }

    fun getToken(): String? = runCatching { prefs.getString("token", null) }.getOrNull()

    fun saveToken(token: String?) {
        runCatching {
            prefs.edit().putString("token", token).apply()
        }
    }

    fun isRememberSession(): Boolean = runCatching { prefs.getBoolean("remember_session", true) }.getOrDefault(true)

    fun setRememberSession(remember: Boolean) {
        runCatching {
            prefs.edit().putBoolean("remember_session", remember).apply()
        }
    }

    fun savePendingOAuth(state: String, codeVerifier: String) {
        runCatching {
            prefs.edit()
                .putString("oauth_pending_state", state)
                .putString("oauth_pending_verifier", codeVerifier)
                .apply()
        }
    }

    fun getPendingOAuthState(): String? = runCatching { prefs.getString("oauth_pending_state", null) }.getOrNull()

    fun getPendingOAuthVerifier(): String? = runCatching { prefs.getString("oauth_pending_verifier", null) }.getOrNull()

    fun clearPendingOAuth() {
        runCatching {
            prefs.edit()
                .remove("oauth_pending_state")
                .remove("oauth_pending_verifier")
                .apply()
        }
    }
}
