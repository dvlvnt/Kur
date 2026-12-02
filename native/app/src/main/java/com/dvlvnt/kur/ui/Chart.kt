package com.dvlvnt.kur.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dvlvnt.kur.data.Pt
import com.dvlvnt.kur.data.TR
import com.dvlvnt.kur.data.fmt
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Grafikte yatay çizgi (alarm vb.) */
data class ChartLine(val v: Double, val label: String, val color: Color)

data class Candle(val t: Long, val o: Double, val h: Double, val l: Double, val c: Double)

/** Kapanış noktalarından mum: her mum önceki mumun kapanışıyla açılır */
fun toCandles(pts: List<Pt>, limit: Int = 70): List<Candle> {
    if (pts.size < 2) return emptyList()
    val n = min(limit, pts.size)
    val out = ArrayList<Candle>(n)
    var prev = pts.first().v
    for (i in 0 until n) {
        val a = i * pts.size / n; val b = max((i + 1) * pts.size / n, a + 1)
        val seg = pts.subList(a, b)
        val c = seg.last().v
        val hi = max(prev, seg.maxOf { it.v }); val lo = min(prev, seg.minOf { it.v })
        out += Candle(seg.last().t, prev, hi, lo, c)
        prev = c
    }
    return out
}

fun axisTime(t: Long, range: String): String {
    val z = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault())
    val p = when (range) { "1G" -> "HH:mm"; "1H", "1A" -> "d MMM"; "3A", "1Y" -> "MMM"; else -> "yyyy" }
    return z.format(DateTimeFormatter.ofPattern(p, TR))
}

private fun niceStep(raw: Double): Double {
    if (raw <= 0) return 1.0
    val e = 10.0.pow(floor(log10(raw)))
    val f = raw / e
    return e * when { f < 1.5 -> 1.0; f < 3 -> 2.0; f < 7 -> 5.0; else -> 10.0 }
}

private fun DrawScope.tag(tm: TextMeasurer, text: String, style: TextStyle, bg: Color, fg: Color, x: Float, yMid: Float, w: Float) {
    val r = tm.measure(text, style.copy(color = fg))
    val h = r.size.height + 6.dp.toPx()
    val top = (yMid - h / 2).coerceIn(0f, size.height - h)
    drawRoundRect(bg, Offset(x, top), Size(w, h), CornerRadius(3.dp.toPx()))
    drawText(r, topLeft = Offset(x + 5.dp.toPx(), top + 3.dp.toPx()))
}

private fun DrawScope.dashLine(c: Color, y: Float, x2: Float, w: Float = 1f) =
    drawLine(c, Offset(0f, y), Offset(x2, y), w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))

/**
 * TradingView tarzı grafik: sağda fiyat ekseni, altta zaman ekseni, son fiyat etiketi,
 * alarm çizgileri, parmakla gezince artı imleci.
 */
@Composable
fun TvChart(
    pts: List<Pt>, loading: Boolean, note: String, range: String, type: String,
    lines: List<ChartLine> = emptyList(), height: Dp = 340.dp, decimals: Int? = null,
    onScrub: (Pt?) -> Unit,
) {
    val k = K
    val tm = rememberTextMeasurer()
    val candles = remember(pts) { toCandles(pts) }
    var touch by remember { mutableStateOf<Offset?>(null) }
    val reveal = remember { Animatable(0f) }
    val still = LocalReduceMotion.current
    LaunchedEffect(pts, type) { if (pts.isNotEmpty()) { if (still) reveal.snapTo(1f) else { reveal.snapTo(0f); reveal.animateTo(1f, tween(600)) } } }

    Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
        if (pts.size < 2) {
            Text(if (loading) "Grafik yükleniyor" else note.ifEmpty { "Bu aralık için veri yok" }, style = T.small, color = k.sub)
            return@Box
        }
        val isC = type == "candle"
        val n = if (isC) candles.size else pts.size
        Canvas(
            Modifier.fillMaxSize().pointerInput(pts, type) {
                val axisW = 62.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    fun at(o: Offset) {
                        val pw = size.width - axisW
                        val x = o.x.coerceIn(0f, pw - 1)
                        val i = if (isC) (x / pw * n).toInt().coerceIn(0, n - 1) else ((x / pw) * (n - 1) + 0.5f).toInt().coerceIn(0, n - 1)
                        touch = Offset(x, o.y)
                        onScrub(if (isC) Pt(candles[i].t, candles[i].c) else pts[i])
                    }
                    at(down.position)
                    while (true) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull() ?: break
                        if (!c.pressed) break
                        at(c.position); c.consume()
                    }
                    touch = null; onScrub(null)
                }
            },
        ) {
            val axisW = 62.dp.toPx(); val timeH = 22.dp.toPx()
            val pw = size.width - axisW; val top = 10.dp.toPx(); val bot = size.height - timeH - 6.dp.toPx()
            val last = pts.last().v
            var lo = if (isC) candles.minOf { it.l } else pts.minOf { it.v }
            var hi = if (isC) candles.maxOf { it.h } else pts.maxOf { it.v }
            // yakın alarm çizgileri görünsün diye aralığı genişlet
            lines.forEach { if (abs(it.v - last) / last < 0.25) { lo = min(lo, it.v); hi = max(hi, it.v) } }
            val pad = (hi - lo).takeIf { it > 0 }?.times(0.08) ?: (abs(hi) * 0.01 + 1e-9)
            lo -= pad; hi += pad
            val span = hi - lo
            fun y(v: Double) = (bot - (v - lo) / span * (bot - top)).toFloat()
            fun vAt(yy: Float) = lo + (bot - yy) / (bot - top) * span
            val dec = decimals ?: com.dvlvnt.kur.data.dp(last)
            val axisStyle = T.axis.copy(color = k.sub)

            // ızgara + fiyat ekseni
            val step = niceStep(span / 5)
            var g = ceil(lo / step) * step
            while (g <= hi) {
                val yy = y(g)
                drawLine(k.hi.copy(alpha = 0.45f), Offset(0f, yy), Offset(pw, yy), 1f)
                val r = tm.measure(fmt(g, dec), axisStyle)
                drawText(r, topLeft = Offset(pw + 6.dp.toPx(), yy - r.size.height / 2))
                g += step
            }
            // zaman ekseni
            val tAt: (Int) -> Long = { i -> if (isC) candles[i].t else pts[i].t }
            val xs = listOf(0.12f, 0.38f, 0.64f, 0.9f)
            xs.forEach { f ->
                val i = (f * (n - 1)).toInt()
                val xx = f * pw
                drawLine(k.hi.copy(alpha = 0.3f), Offset(xx, top), Offset(xx, bot), 1f)
                val r = tm.measure(axisTime(tAt(i), range), axisStyle)
                drawText(r, topLeft = Offset(xx - r.size.width / 2, bot + 8.dp.toPx()))
            }
            drawLine(k.hi, Offset(pw, 0f), Offset(pw, bot), 1f)
            drawLine(k.hi, Offset(0f, bot), Offset(size.width, bot), 1f)

            val up = last >= pts.first().v
            val lineColor = if (up) k.up else k.down
            clipRect(right = pw * reveal.value, bottom = bot) {
                if (isC) {
                    val cw = pw / n
                    candles.forEachIndexed { i, c ->
                        val cx = (i + 0.5f) * cw
                        val col = if (c.c >= c.o) k.up else k.down
                        drawLine(col, Offset(cx, y(c.h)), Offset(cx, y(c.l)), max(1f, 1.dp.toPx()))
                        val t1 = y(max(c.o, c.c)); val t2 = y(min(c.o, c.c))
                        drawRect(col, Offset(cx - cw * 0.34f, t1), Size(cw * 0.68f, max(1.5f, t2 - t1)))
                    }
                } else {
                    val path = Path()
                    pts.forEachIndexed { i, p -> val xx = i.toFloat() / (n - 1) * pw; if (i == 0) path.moveTo(xx, y(p.v)) else path.lineTo(xx, y(p.v)) }
                    if (type == "area") {
                        val f = Path().apply { addPath(path); lineTo(pw, bot); lineTo(0f, bot); close() }
                        drawPath(f, Brush.verticalGradient(listOf(k.accent.copy(alpha = 0.28f), Color.Transparent), startY = top, endY = bot))
                        drawPath(path, k.accent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    } else drawPath(path, lineColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }

            // alarm çizgileri; sağ eksen etiketi son fiyatın etiketiyle çakışırsa kaydırılır
            val alarmInk = Color(0xFF131722)
            val alarmStyle = T.tiny.copy(color = alarmInk)
            val lastY = y(last)
            val tagH = tm.measure("0", T.axis).size.height + 8.dp.toPx()
            val used = mutableListOf(lastY)
            lines.forEach { l ->
                val inside = l.v in lo..hi
                val yy = if (inside) y(l.v) else if (l.v > hi) top else bot
                if (inside) dashLine(l.color, yy, pw, 1.5.dp.toPx())
                val r = tm.measure(l.label, alarmStyle)
                drawRoundRect(l.color, Offset(6.dp.toPx(), yy - r.size.height - 6.dp.toPx()), Size(r.size.width + 10.dp.toPx(), r.size.height + 4.dp.toPx()), CornerRadius(3.dp.toPx()))
                drawText(r, topLeft = Offset(11.dp.toPx(), yy - r.size.height - 4.dp.toPx()))
                var ty = yy
                var guard = 0
                while (used.any { abs(it - ty) < tagH } && guard++ < 6) ty = if (yy <= lastY) ty - tagH / 2 else ty + tagH / 2
                used += ty
                tag(tm, fmt(l.v, dec), T.axis, l.color, alarmInk, pw + 2.dp.toPx(), ty, axisW - 4.dp.toPx())
            }
            // son fiyat
            val ly = y(last)
            dashLine(lineColor.copy(alpha = 0.8f), ly, pw)
            tag(tm, fmt(last, dec), T.axis.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), lineColor, Color.White, pw + 2.dp.toPx(), ly, axisW - 4.dp.toPx())

            // artı imleci
            touch?.let { o ->
                val ty = o.y.coerceIn(top, bot)
                val cross = k.text.copy(alpha = 0.55f)
                drawLine(cross, Offset(o.x, 0f), Offset(o.x, bot), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))
                drawLine(cross, Offset(0f, ty), Offset(pw, ty), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)))
                tag(tm, fmt(vAt(ty), dec), T.axis, k.elev, k.text, pw + 2.dp.toPx(), ty, axisW - 4.dp.toPx())
                val i = if (isC) (o.x / pw * n).toInt().coerceIn(0, n - 1) else ((o.x / pw) * (n - 1) + 0.5f).toInt().coerceIn(0, n - 1)
                val tr = tm.measure(com.dvlvnt.kur.ui.ptTime(tAt(i), range), T.axis.copy(color = k.text))
                val tw = tr.size.width + 10.dp.toPx()
                val tx = (o.x - tw / 2).coerceIn(0f, pw - tw)
                drawRoundRect(k.elev, Offset(tx, bot + 2.dp.toPx()), Size(tw, tr.size.height + 6.dp.toPx()), CornerRadius(3.dp.toPx()))
                drawText(tr, topLeft = Offset(tx + 5.dp.toPx(), bot + 5.dp.toPx()))
                if (!isC) {
                    val px = i.toFloat() / (n - 1) * pw
                    drawCircle(k.bg, 6.dp.toPx(), Offset(px, y(pts[i].v)))
                    drawCircle(lineColor, 4.dp.toPx(), Offset(px, y(pts[i].v)))
                }
            }
        }
    }
}
