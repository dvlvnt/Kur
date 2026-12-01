package com.dvlvnt.kur.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
    val surface: Color,   // kart
    val elev: Color,      // yükseltilmiş (chip, alan)
    val hi: Color,        // basılı / ayraç
    val text: Color,
    val sub: Color,
    val accent: Color,
    val onAccent: Color,
    val up: Color,
    val down: Color,
    val head: Color,      // üst kısımdaki renk geçişinin başı
    val gold: Color,
    val night: Boolean,
)

// Spotify: birebir renkler
val SpotifyColors = KurColors(
    bg = Color(0xFF121212), surface = Color(0xFF181818), elev = Color(0xFF282828), hi = Color(0xFF3E3E3E),
    text = Color(0xFFFFFFFF), sub = Color(0xFFB3B3B3), accent = Color(0xFF1ED760), onAccent = Color(0xFF000000),
    up = Color(0xFF1ED760), down = Color(0xFFF3727F), head = Color(0xFF1F4D33), gold = Color(0xFFE9C46A), night = false,
)

// Gece: mavi ışığı az, parlaklığı düşük, sıcak kehribar vurgulu
val GeceColors = KurColors(
    bg = Color(0xFF0B0C10), surface = Color(0xFF13151B), elev = Color(0xFF1C1F27), hi = Color(0xFF2A2E38),
    text = Color(0xFFD8D2C4), sub = Color(0xFF8C8677), accent = Color(0xFFD9A441), onAccent = Color(0xFF15110A),
    up = Color(0xFF8DB580), down = Color(0xFFD27D6E), head = Color(0xFF2B2215), gold = Color(0xFFD9A441), night = true,
)

val LocalKur = staticCompositionLocalOf { SpotifyColors }
val K: KurColors @Composable get() = LocalKur.current

object T {
    val hero = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp, letterSpacing = (-1.2).sp, lineHeight = 48.sp)
    val h1 = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, letterSpacing = (-0.6).sp)
    val h2 = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.3).sp)
    val h3 = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    val body = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp)
    val bodyB = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    val num = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    val small = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 17.sp)
    val smallB = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    val tiny = TextStyle(fontFamily = Figtree, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
}

@Composable
fun KurTheme(theme: String, content: @Composable () -> Unit) {
    val c = if (theme == "gece") GeceColors else SpotifyColors
    val scheme = darkColorScheme(
        primary = c.accent, onPrimary = c.onAccent, background = c.bg, surface = c.surface,
        onBackground = c.text, onSurface = c.text, surfaceVariant = c.elev, onSurfaceVariant = c.sub,
        secondary = c.accent, outline = c.hi, surfaceContainerHigh = c.elev, surfaceContainerLow = c.surface,
    )
    CompositionLocalProvider(LocalKur provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
