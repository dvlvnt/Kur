package com.dvlvnt.kur.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

private val DRAWN = setOf("EUR", "TRY", "PLN", "USD", "XAUG", "XAGG", "CHF", "GBP", "BTC", "JPY", "UAH", "SEK", "CZK", "RON", "BGN")

/** Yuvarlak, sade bayrak; bilinmeyen para birimlerinde renkli kod */
@Composable
fun Flag(c: String, size: Dp = 28.dp) {
    val ring = K.bg
    if (c !in DRAWN) {
        val (a, b) = tileColors(c)
        Box(
            Modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(Color(a), Color(b)))).border(1.5.dp, ring, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text(c.take(3), style = T.tiny.copy(fontSize = (size.value * 0.3f).sp), color = Color.White, maxLines = 1) }
        return
    }
    Canvas(Modifier.size(size).clip(CircleShape)) {
        drawFlag(c)
        drawCircle(ring, radius = this.size.minDimension / 2 - 0.75.dp.toPx(), style = Stroke(1.5.dp.toPx()))
    }
}

private fun DrawScope.hBands(cols: List<Color>) {
    val h = size.height / cols.size
    cols.forEachIndexed { i, c -> drawRect(c, Offset(0f, i * h), Size(size.width, h + 1)) }
}
private fun DrawScope.vBands(cols: List<Color>) {
    val w = size.width / cols.size
    cols.forEachIndexed { i, c -> drawRect(c, Offset(i * w, 0f), Size(w + 1, size.height)) }
}

private fun DrawScope.star(cx: Float, cy: Float, r: Float, col: Color, rot: Float = -90f) {
    val p = Path()
    for (i in 0 until 10) {
        val rr = if (i % 2 == 0) r else r * 0.42f
        val a = Math.toRadians((rot + i * 36).toDouble())
        val x = cx + rr * cos(a).toFloat(); val y = cy + rr * sin(a).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close(); drawPath(p, col)
}

private fun DrawScope.drawFlag(c: String) {
    val w = size.width; val h = size.height; val cx = w / 2; val cy = h / 2
    when (c) {
        "EUR" -> {
            drawRect(Color(0xFF1F3FB0))
            for (i in 0 until 12) {
                val a = i / 12.0 * Math.PI * 2
                star(cx + w * 0.3f * cos(a).toFloat(), cy + h * 0.3f * sin(a).toFloat(), w * 0.06f, Color(0xFFFFCC00))
            }
        }
        "TRY" -> {
            drawRect(Color(0xFFE30A17))
            drawCircle(Color.White, w * 0.24f, Offset(w * 0.42f, cy))
            drawCircle(Color(0xFFE30A17), w * 0.19f, Offset(w * 0.48f, cy))
            star(w * 0.69f, cy, w * 0.11f, Color.White, rot = 180f)
        }
        "PLN" -> hBands(listOf(Color(0xFFF4F4F4), Color(0xFFDC143C)))
        "USD" -> {
            drawRect(Color.White)
            for (i in 0 until 7) drawRect(Color(0xFFB22234), Offset(0f, i * h / 7f * 1f), Size(w, h / 14f))
            drawRect(Color(0xFF3C3B6E), size = Size(w * 0.48f, h * 0.5f))
        }
        "CHF" -> {
            drawRect(Color(0xFFD52B1E))
            drawRect(Color.White, Offset(cx - w * 0.09f, cy - h * 0.3f), Size(w * 0.18f, h * 0.6f))
            drawRect(Color.White, Offset(cx - w * 0.3f, cy - h * 0.09f), Size(w * 0.6f, h * 0.18f))
        }
        "GBP" -> {
            drawRect(Color(0xFF012169))
            drawLine(Color.White, Offset(0f, 0f), Offset(w, h), w * 0.2f); drawLine(Color.White, Offset(w, 0f), Offset(0f, h), w * 0.2f)
            drawLine(Color(0xFFC8102E), Offset(0f, 0f), Offset(w, h), w * 0.07f); drawLine(Color(0xFFC8102E), Offset(w, 0f), Offset(0f, h), w * 0.07f)
            drawRect(Color.White, Offset(cx - w * 0.15f, 0f), Size(w * 0.3f, h)); drawRect(Color.White, Offset(0f, cy - h * 0.15f), Size(w, h * 0.3f))
            drawRect(Color(0xFFC8102E), Offset(cx - w * 0.09f, 0f), Size(w * 0.18f, h)); drawRect(Color(0xFFC8102E), Offset(0f, cy - h * 0.09f), Size(w, h * 0.18f))
        }
        "JPY" -> { drawRect(Color.White); drawCircle(Color(0xFFBC002D), w * 0.28f) }
        "UAH" -> hBands(listOf(Color(0xFF0057B7), Color(0xFFFFD700)))
        "BGN" -> hBands(listOf(Color.White, Color(0xFF00966E), Color(0xFFD62612)))
        "RON" -> vBands(listOf(Color(0xFF002B7F), Color(0xFFFCD116), Color(0xFFCE1126)))
        "CZK" -> {
            hBands(listOf(Color.White, Color(0xFFD7141A)))
            val p = Path().apply { moveTo(0f, 0f); lineTo(w * 0.5f, cy); lineTo(0f, h); close() }
            drawPath(p, Color(0xFF11457E))
        }
        "SEK" -> {
            drawRect(Color(0xFF006AA7))
            drawRect(Color(0xFFFECC00), Offset(w * 0.3f, 0f), Size(w * 0.16f, h)); drawRect(Color(0xFFFECC00), Offset(0f, cy - h * 0.08f), Size(w, h * 0.16f))
        }
        "XAUG", "XAGG" -> {
            val gold = c == "XAUG"
            drawRect(Brush.linearGradient(if (gold) listOf(Color(0xFFFFE08A), Color(0xFFE0A526), Color(0xFF9C6A0E)) else listOf(Color(0xFFF2F4F7), Color(0xFFB8C0CC), Color(0xFF6B7480)), Offset.Zero, Offset(w, h)))
            drawCircle(Color.White.copy(alpha = 0.5f), w * 0.38f, style = Stroke(w * 0.03f))
            // "Au"/"Ag" yerine sade külçe çizimi
            val ink = if (gold) Color(0xFF6B4500) else Color(0xFF3A414B)
            val p = Path().apply { moveTo(w * 0.3f, h * 0.62f); lineTo(w * 0.7f, h * 0.62f); lineTo(w * 0.62f, h * 0.4f); lineTo(w * 0.38f, h * 0.4f); close() }
            drawPath(p, ink)
        }
        "BTC" -> {
            drawRect(Color(0xFFF7931A))
            val s = Stroke(w * 0.07f)
            drawLine(Color.White, Offset(w * 0.4f, h * 0.27f), Offset(w * 0.4f, h * 0.73f), w * 0.07f)
            drawArc(Color.White, -90f, 180f, false, Offset(w * 0.3f, h * 0.27f), Size(w * 0.32f, h * 0.23f), style = s)
            drawArc(Color.White, -90f, 180f, false, Offset(w * 0.3f, h * 0.5f), Size(w * 0.36f, h * 0.23f), style = s)
        }
    }
}

/** İki bayrak iç içe: TradingView döviz simgesi gibi */
@Composable
fun FlagPair(b: String, q: String, size: Dp = 28.dp) {
    Box(Modifier.size(size * 1.5f, size)) {
        Box(Modifier.align(Alignment.BottomEnd)) { Flag(q, size * 0.75f) }
        Box(Modifier.align(Alignment.TopStart)) { Flag(b, size) }
    }
}
