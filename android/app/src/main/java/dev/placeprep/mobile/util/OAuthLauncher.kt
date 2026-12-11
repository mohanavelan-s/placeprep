package dev.placeprep.mobile.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.browser.auth.AuthTabColorSchemeParams
import androidx.browser.auth.AuthTabIntent
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import dev.placeprep.mobile.data.SecureSessionStore
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

data class PkceSession(
    val state: String,
    val codeVerifier: String,
    val codeChallenge: String,
)

object OAuthLauncher {
    private const val GOOGLE_MOBILE_AUTH_URL = "https://placeprep-nine.vercel.app/mobile-google"
    private const val OAUTH_BASE_URL = "https://placeprep-production-cc7278c1.up.railway.app/oauth/authorize"
    private const val CLIENT_ID = "placeprep-mobile-app"
    private const val REDIRECT_URI = "placeprep://oauth/callback"
    private const val REDIRECT_SCHEME = "placeprep"
    private const val CODE_CHALLENGE_METHOD = "S256"
    private const val SCOPES = "openid profile email placeprep:all"
    private const val DEFAULT_TEST_CHALLENGE = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"

    private val secureRandom = SecureRandom()

    private fun urlEncode(value: String): String {
        return URLEncoder.encode(value, StandardCharsets.UTF_8.toString()).replace("+", "%20")
    }

    fun generateRandomToken(byteLength: Int = 32): String {
        val bytes = ByteArray(byteLength)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun computeS256Challenge(codeVerifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(StandardCharsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    fun createPkceSession(): PkceSession {
        val state = generateRandomToken(24)
        val verifier = generateRandomToken(32)
        val challenge = computeS256Challenge(verifier)
        return PkceSession(
            state = state,
            codeVerifier = verifier,
            codeChallenge = challenge,
        )
    }

    fun buildGoogleSignInUrl(state: String): String {
        return "$GOOGLE_MOBILE_AUTH_URL?state=${urlEncode(state)}"
    }

    fun buildAuthUrl(
        state: String = "mobile_login",
        codeChallenge: String = DEFAULT_TEST_CHALLENGE,
    ): String {
        return "$OAUTH_BASE_URL?response_type=code&client_id=$CLIENT_ID&redirect_uri=${urlEncode(REDIRECT_URI)}&scope=${urlEncode(SCOPES)}&state=${urlEncode(state)}&code_challenge=${urlEncode(codeChallenge)}&code_challenge_method=$CODE_CHALLENGE_METHOD"
    }

    fun launch(
        context: Context,
        sessionStore: SecureSessionStore? = null,
        authTabLauncher: ActivityResultLauncher<Intent>? = null,
    ) {
        val pkce = createPkceSession()
        (sessionStore ?: SecureSessionStore(context)).savePendingOAuth(
            state = pkce.state,
            codeVerifier = pkce.codeVerifier,
        )
        val authUri = Uri.parse(buildGoogleSignInUrl(state = pkce.state))

        if (authTabLauncher != null) {
            val authTabLaunched = runCatching {
                val colorSchemeParams = AuthTabColorSchemeParams.Builder()
                    .setToolbarColor(0xFF080809.toInt())
                    .setNavigationBarColor(0xFF080809.toInt())
                    .build()
                val authTabIntent = AuthTabIntent.Builder()
                    .setDefaultColorSchemeParams(colorSchemeParams)
                    .build()
                authTabIntent.launch(authTabLauncher, authUri, REDIRECT_SCHEME)
                true
            }.getOrDefault(false)
            if (authTabLaunched) {
                return
            }
        }

        try {
            val colorSchemeParams = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(0xFF080809.toInt())
                .setNavigationBarColor(0xFF080809.toInt())
                .build()

            val customTabsIntent = CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(colorSchemeParams)
                .setShowTitle(true)
                .setUrlBarHidingEnabled(true)
                .setShareState(CustomTabsIntent.SHARE_STATE_OFF)
                .build()

            customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            customTabsIntent.launchUrl(context, authUri)
        } catch (_: Exception) {
            val fallbackIntent = Intent(Intent.ACTION_VIEW, authUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallbackIntent)
        }
    }
}
