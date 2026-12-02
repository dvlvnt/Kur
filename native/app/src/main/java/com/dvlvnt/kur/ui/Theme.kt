package com.dvlvnt.kur.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dvlvnt.kur.R

val Figtree = FontFamily(
    Font(R.font.figtree_regular, FontWeight.Normal),
    Font(R.font.figtree_semibold, FontWeight.SemiBold),
    Font(R.font.figtree_bold, FontWeight.Bold),
    Font(R.font.figtree_extrabold, FontWeight.ExtraBold),
)

@Immutable
data class KurColors(
    val bg: Color,        // sayfa zemini
    val surface: Color,   // panel
    val elev: Color,      // alan, çip
    val hi: Color,        // ayraç, çerçeve
    val text: Color,
    val sub: Color,
    val accent: Color,
    val onAccent: Color,
    val up: Color,
    val down: Color,
    val head: Color,      // üst renk geçişi (düz temalarda zeminle aynı)
    val gold: Color,
    val night: Boolean,
    val pill: Shape,
    val upBg: Color = up,
    val downBg: Color = down,
)

// TradingView koyu tema
val TvColors = KurColors(
    bg = Color(0xFF131722), surface = Color(0xFF1E222D), elev = Color(0xFF2A2E39), hi = Color(0xFF363A45),
    text = Color(0xFFD1D4DC), sub = Color(0xFF9598A1), accent = Color(0xFF2962FF), onAccent = Color(0xFFFFFFFF),
    up = Color(0xFF089981), down = Color(0xFFF23645), head = Color(0xFF131722), gold = Color(0xFFF7A600), night = false,
    pill = RoundedCornerShape(6.dp), upBg = Color(0xFF067A67), downBg = Color(0xFFC8202E),
)

val SpotifyColors = KurColors(
    bg = Color(0xFF121212), surface = Color(0xFF181818), elev = Color(0xFF282828), hi = Color(0xFF3E3E3E),
    text = Color(0xFFFFFFFF), sub = Color(0xFFB3B3B3), accent = Color(0xFF1ED760), onAccent = Color(0xFF000000),
    up = Color(0xFF1ED760), down = Color(0xFFF3727F), head = Color(0xFF1F4D33), gold = Color(0xFFE9C46A), night = false,
    pill = CircleShape, upBg = Color(0xFF127A3A), downBg = Color(0xFFB8323F),
)

// Gece: mavi ışığı az, loş, kehribar vurgulu
val GeceColors = KurColors(
    bg = Color(0xFF0B0C10), surface = Color(0xFF13151B), elev = Color(0xFF1C1F27), hi = Color(0xFF2A2E38),
    text = Color(0xFFD8D2C4), sub = Color(0xFF8C8677), accent = Color(0xFFD9A441), onAccent = Color(0xFF15110A),
    up = Color(0xFF8DB580), down = Color(0xFFD27D6E), head = Color(0xFF0B0C10), gold = Color(0xFFD9A441), night = true,
    pill = RoundedCornerShape(6.dp), upBg = Color(0xFF3F6B37), downBg = Color(0xFF8E3B30),
)

val LocalKur = staticCompositionLocalOf { TvColors }
val K: KurColors @Composable get() = LocalKur.current

private const val TNUM = "tnum"

object T {
    val hero = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 34.sp, letterSpacing = (-0.6).sp, lineHeight = 40.sp, fontFeatureSettings = TNUM)
    val h1 = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = (-0.3).sp)
    val h2 = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 19.sp, letterSpacing = (-0.2).sp, fontFeatureSettings = TNUM)
    val h3 = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFeatureSettings = TNUM)
    val body = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp)
    val bodyB = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, fontFeatureSettings = TNUM)
    val num = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, fontFeatureSettings = TNUM)
    val small = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 17.sp, fontFeatureSettings = TNUM)
    val smallB = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, fontFeatureSettings = TNUM)
    val tiny = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, fontFeatureSettings = TNUM)
    val axis = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 11.sp, fontFeatureSettings = TNUM)
}

fun colorsOf(theme: String) = when (theme) { "gece" -> GeceColors; "spot" -> SpotifyColors; else -> TvColors }

@Composable
fun KurTheme(theme: String, content: @Composable () -> Unit) {
    val c = colorsOf(theme)
    val scheme = darkColorScheme(
        primary = c.accent, onPrimary = c.onAccent, background = c.bg, surface = c.surface,
        onBackground = c.text, onSurface = c.text, surfaceVariant = c.elev, onSurfaceVariant = c.sub,
        secondary = c.accent, outline = c.hi, surfaceContainerHigh = c.elev, surfaceContainerLow = c.surface,
    )
    CompositionLocalProvider(LocalKur provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
