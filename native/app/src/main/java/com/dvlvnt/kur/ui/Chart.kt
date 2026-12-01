package com.dvlvnt.kur.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dvlvnt.kur.data.Pt

/** Etkileşimli çizgi grafik: parmakla gezince o anın değeri üstte görünür */
@Composable
fun LineChart(
    pts: List<Pt>, loading: Boolean, note: String, height: Dp = 220.dp,
    ref: Double? = null, onScrub: (Pt?) -> Unit,
) {
    val up = pts.size < 2 || pts.last().v >= pts.first().v
    val color = if (up) K.up else K.down
    val grid = K.hi
    var sel by remember { mutableStateOf<Int?>(null) }
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(pts) { if (pts.isNotEmpty()) { reveal.snapTo(0f); reveal.animateTo(1f, tween(700)) } }

    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
            if (pts.size < 2) {
                Text(if (loading) "Grafik yükleniyor" else note.ifEmpty { "Bu aralık için veri yok" }, style = T.small, color = K.sub)
            } else {
                Canvas(
                    Modifier.fillMaxSize().pointerInput(pts) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            fun pick(x: Float) {
                                val i = ((x / size.width) * (pts.size - 1)).toInt().coerceIn(0, pts.size - 1)
                                if (i != sel) { sel = i; onScrub(pts[i]) }
                            }
                            pick(down.position.x)
                            while (true) {
                                val e = awaitPointerEvent()
                                val c = e.changes.firstOrNull() ?: break
                                if (!c.pressed) break
                                pick(c.position.x); c.consume()
                            }
                            sel = null; onScrub(null)
                        }
                    },
                ) {
                    val lo = pts.minOf { it.v }; val hi = pts.maxOf { it.v }
                    val span = (hi - lo).takeIf { it > 0 } ?: (hi * 0.01 + 1e-9)
                    val top = 12.dp.toPx(); val bot = size.height - 8.dp.toPx()
                    fun x(i: Int) = i.toFloat() / (pts.size - 1) * size.width
                    fun y(v: Double) = (bot - ((v - lo) / span) * (bot - top)).toFloat()
                    // yatay ızgara
                    for (k in 0..3) {
                        val yy = top + (bot - top) * k / 3f
                        drawLine(grid.copy(alpha = 0.35f), Offset(0f, yy), Offset(size.width, yy), 1f)
                    }
                    if (ref != null && ref in lo..hi) {
                        drawLine(K_SUB_FALLBACK, Offset(0f, y(ref)), Offset(size.width, y(ref)), 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
                    }
                    val path = Path()
                    pts.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(i), y(p.v)) else path.lineTo(x(i), y(p.v)) }
                    val fill = Path().apply { addPath(path); lineTo(size.width, bot); lineTo(0f, bot); close() }
                    clipRect(right = size.width * reveal.value) {
                        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), Color.Transparent), startY = top, endY = bot))
                        drawPath(path, color, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    sel?.let { i ->
                        val px = x(i); val py = y(pts[i].v)
                        drawLine(Color.White.copy(alpha = 0.5f), Offset(px, 0f), Offset(px, size.height), 1.dp.toPx())
                        drawCircle(Color.Black, 7.dp.toPx(), Offset(px, py))
                        drawCircle(color, 5.dp.toPx(), Offset(px, py))
                    }
                }
            }
        }
        if (note.isNotEmpty() && pts.size >= 2) Text(note, style = T.small, color = K.sub, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
    }
}

private val K_SUB_FALLBACK = Color(0x99B3B3B3)
