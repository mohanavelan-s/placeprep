package dev.placeprep.mobile.ui.theme

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * Unified Quiet Luxury + Ambient Focus design system for PlacePrep 3.0.
 * Consolidates previously duplicated Web, Workspace, and Bento palettes.
 */
object PlacePrepColors {
    val Canvas = Color(0xFF09090B)
    val Surface = Color(0xFF121215)
    val SurfaceElevated = Color(0xFF16161B)
    val SurfaceInteractive = Color(0xFF1A1A1F)
    val CardSubtle = Color(0xFF0F0F13)

    val TextPrimary = Color(0xFFF3EBDD)
    val TextSecondary = Color(0xFFA1A1AA)
    val TextMuted = Color(0xFF71717A)

    val BorderSubtle = Color(0x12FFFFFF)     // rgba(255,255,255,0.07)
    val BorderProminent = Color(0x24FFFFFF)  // rgba(255,255,255,0.14)

    val Accent = Color(0xFFE11D48)           // PlacePrep Crimson
    val AccentSoft = Color(0xFFFB7185)
    val AccentSubtle = Color(0x1FE11D48)     // rgba(225,29,72,0.12)
    val AccentBorder = Color(0x52E11D48)

    val Success = Color(0xFF34D399)
    val SuccessSubtle = Color(0x1A34D399)
    val Warning = Color(0xFFFBBF24)
    val WarningSubtle = Color(0x1AFBBF24)
    val Danger = Color(0xFFF87171)
    val DangerSubtle = Color(0x1AF87171)
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}
