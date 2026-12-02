package com.dvlvnt.kur.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dvlvnt.kur.data.Pt
import com.dvlvnt.kur.data.fmt
import kotlin.math.abs

/** Sayı akarak değişir (eski değerden yenisine) */
@Composable
fun RollNumber(value: Double?, style: TextStyle, color: Color = K.text, decimals: Int? = null, suffix: String = "", fromZero: Boolean = true, secret: Boolean = false) {
    if (secret && LocalHide.current) { Text("•••" + suffix, style = style, color = color, maxLines = 1); return }
    if (value == null || !value.isFinite()) { Text("-", style = style, color = color); return }
    val still = LocalReduceMotion.current
    val f = remember { Animatable(if (fromZero && !still) 0f else 1f) }
    var from by remember { mutableDoubleStateOf(0.0) }
    var to by remember { mutableDoubleStateOf(value) }
    LaunchedEffect(value) {
        if (value != to) { from += (to - from) * f.value; to = value; f.snapTo(0f) }
        val big = abs(to - from) / (abs(to) + 1e-9) > 0.2
        if (still) f.snapTo(1f) else f.animateTo(1f, tween(if (big) 750 else 450, easing = FastOutSlowInEasing))
    }
    val shown = from + (to - from) * f.value
    Text(fmt(shown, decimals ?: com.dvlvnt.kur.data.dp(value)) + suffix, style = style, color = color, maxLines = 1)
}

@Composable
fun Spark(pts: List<Pt>, modifier: Modifier, color: Color, fill: Boolean = false) {
    Canvas(modifier) {
        if (pts.size < 2) return@Canvas
        val lo = pts.minOf { it.v }; val hi = pts.maxOf { it.v }
        val span = (hi - lo).takeIf { it > 0 } ?: 1.0
        val t0 = pts.first().t; val tspan = (pts.last().t - t0).coerceAtLeast(1)
        val path = Path()
        pts.forEachIndexed { i, p ->
            val x = (p.t - t0).toFloat() / tspan * size.width
            val y = size.height - ((p.v - lo) / span).toFloat() * size.height * 0.9f - size.height * 0.05f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        if (fill) {
            val f = Path().apply { addPath(path); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
            drawPath(f, Brush.verticalGradient(listOf(color.copy(alpha = 0.25f), Color.Transparent)))
        }
        drawPath(path, color, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Para birimi için sabit renkli kare kapak (Spotify albüm kapağı gibi) */
private val TILE = mapOf(
    "EUR" to (0xFF2D46B9 to 0xFF5A78FF), "USD" to (0xFF1E7A4A to 0xFF2EBD6B), "TRY" to (0xFFB3263B to 0xFFE8475F),
    "PLN" to (0xFF8C1D40 to 0xFFDC3D6B), "GBP" to (0xFF503750 to 0xFF8D67AB), "CHF" to (0xFFAF2896 to 0xFFE356C4),
    "XAUG" to (0xFF8A6418 to 0xFFE9C46A), "XAGG" to (0xFF5A6470 to 0xFFB8C4D0), "BTC" to (0xFFB35C00 to 0xFFF7931A),
    "ETH" to (0xFF3C3C8C to 0xFF7B7BE0),
)

fun tileColors(c: String): kotlin.Pair<Long, Long> = TILE[c] ?: run {
    val h = (c.hashCode() and 0xFFFFFF)
    (0xFF000000 or (h and 0x5F5F5F).toLong()) to (0xFF000000 or ((h and 0x7F7F7F) + 0x404040).toLong())
}

@Composable
fun CurTile(c: String, label: String, size: Dp = 48.dp, radius: Dp = 4.dp) {
    val (a, b) = tileColors(c)
    val night = K.night
    Box(
        Modifier.size(size).clip(RoundedCornerShape(radius))
            .background(Brush.linearGradient(listOf(Color(a), Color(b)))),
        contentAlignment = Alignment.BottomStart,
    ) {
        if (night) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.35f)))
        Text(label, style = T.smallB.copy(fontSize = (size.value / 4.2f).coerceIn(10f, 22f).sp),
            color = Color.White, modifier = Modifier.padding(start = size / 9, bottom = size / 10), maxLines = 1)
    }
}


val LocalHapticOn = androidx.compose.runtime.compositionLocalOf { true }
val LocalHide = androidx.compose.runtime.compositionLocalOf { false }
val LocalReduceMotion = androidx.compose.runtime.compositionLocalOf { false }

/** Gizli moddayken tutarı ••• yapar */
@Composable
fun hv(s: String): String = if (LocalHide.current) "•••" else s

@Composable
fun haptic(): (Boolean) -> Unit {
    val h = LocalHapticFeedback.current
    val on = LocalHapticOn.current
    return { strong -> if (on) h.performHapticFeedback(if (strong) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove) }
}

/** Yuvarlak (hap) düğme */
@Composable
fun Pill(text: String, modifier: Modifier = Modifier, primary: Boolean = true, small: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val bg = if (primary) K.accent else Color.Transparent
    val fg = if (primary) K.onAccent else K.text
    Box(
        modifier.minimumInteractiveComponentSize().clip(K.pill)
            .then(if (primary) Modifier.background(if (enabled) bg else K.hi) else Modifier.border(1.dp, K.hi, K.pill))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (small) 16.dp else 28.dp, vertical = if (small) 8.dp else 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = if (small) T.smallB else T.bodyB.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = if (enabled) fg else K.sub, maxLines = 1) }
}


/** Seçilebilir küçük hap (Spotify filtre çipleri) */
@Composable
fun Chip(text: String, sel: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.minimumInteractiveComponentSize().clip(K.pill).background(if (sel) K.accent.copy(alpha = if (K.pill == CircleShape) 1f else 0.18f) else K.elev).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = T.smallB, color = if (sel) (if (K.pill == CircleShape) K.onAccent else K.accent) else K.text, maxLines = 1) }
}

@Composable
fun ChipRow(items: List<Pair<String, String>>, sel: String, modifier: Modifier = Modifier, onPick: (String) -> Unit) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (id, label) -> Chip(label, id == sel) { onPick(id) } }
    }
}

@Composable
fun IconBtn(icon: ImageVector, desc: String, tint: Color = K.text, size: Dp = 48.dp, onClick: () -> Unit) {
    Box(Modifier.size(size).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = tint, modifier = Modifier.size(24.dp))
    }
}

@Composable
fun Field(
    value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, hint: String = "", suffix: String = "",
    number: Boolean = false, style: TextStyle = T.body, password: Boolean = false, singleLine: Boolean = true,
) {
    Row(
        modifier.clip(RoundedCornerShape(6.dp)).background(K.elev).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, style = style, color = K.sub.copy(alpha = 0.7f), maxLines = 1)
            BasicTextField(
                value, onChange, singleLine = singleLine, textStyle = style.copy(color = K.text),
                cursorBrush = SolidColor(K.accent), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else if (password) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
                visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else VisualTransformation.None,
            )
        }
        if (suffix.isNotEmpty()) { Spacer(Modifier.width(8.dp)); Text(suffix, style = T.bodyB, color = K.sub) }
    }
}

@Composable
fun Label(text: String, modifier: Modifier = Modifier) {
    Text(text, style = T.smallB, color = K.sub, modifier = modifier.padding(bottom = 6.dp))
}

@Composable
fun SectionHead(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 28.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = T.h2, color = K.text, modifier = Modifier.weight(1f))
        if (action != null) Text(action, style = T.smallB, color = K.accent, modifier = Modifier.minimumInteractiveComponentSize().clip(K.pill).clickable(onClick = onAction).padding(horizontal = 12.dp, vertical = 10.dp))
    }
}

@Composable
fun SwitchRow(title: String, sub: String? = null, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!on) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = T.bodyB, color = K.text)
            if (sub != null) Text(sub, style = T.small, color = K.sub)
        }
        Switch(on, onChange, colors = SwitchDefaults.colors(
            checkedThumbColor = K.onAccent, checkedTrackColor = K.accent, uncheckedThumbColor = K.sub, uncheckedTrackColor = K.elev, uncheckedBorderColor = K.hi,
        ))
    }
}

@Composable
fun InfoRow(label: String, value: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = if (action != null) 6.dp else 16.dp, top = if (action != null) 0.dp else 10.dp, bottom = if (action != null) 0.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = T.body, color = K.sub, modifier = Modifier.weight(1f))
        Text(value, style = T.bodyB, color = K.text)
        if (action != null) Text(action, style = T.smallB, color = K.accent, modifier = Modifier.padding(start = 4.dp).minimumInteractiveComponentSize().clip(K.pill).clickable(onClick = onAction).padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

@Composable
fun ChangeText(c: Double?, style: TextStyle = T.smallB) {
    if (c == null) return
    Text(com.dvlvnt.kur.data.pct(c), style = style, color = if (c >= 0) K.up else K.down, maxLines = 1, overflow = TextOverflow.Clip)
}

@Composable
fun RowScope.Gap() = Spacer(Modifier.weight(1f))

@Suppress("unused")
val noRipple = MutableInteractionSource()
