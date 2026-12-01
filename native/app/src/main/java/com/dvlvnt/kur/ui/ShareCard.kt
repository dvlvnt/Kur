package com.dvlvnt.kur.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.dvlvnt.kur.R
import com.dvlvnt.kur.data.*
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Paylaşılacak kart: başlık, büyük rakam ve bölümler */
data class ShareInfo(
    val kicker: String, val title: String, val sub: String,
    val bigLabel: String, val big: String, val bigSub: String?,
    val sections: List<Pair<String, List<Pair<String, String>>>>,
    val plain: String,
)

fun debtShareInfo(d: Debt, q: Map<String, Quote>): ShareInfo {
    val gold = d.isGold
    val now = d.valueTl(q)
    val g = q[GOLD.id]?.v
    val start = mutableListOf("Aldığın gün" to dateTxt(d.date), "Alınan" to d.amount())
    if (gold) {
        if (d.unit != "g" || d.karat != 24) start += "Saf altın karşılığı" to "${fmt(d.has0(), 3)} gr"
        d.recv?.let { r ->
            start += "Gönderilen para" to tl(r)
            start += "O gün gram fiyatı (${d.k()} ayar)" to fmt(r / d.grams(), 2) + " TL"
        }
        d.p0?.let { start += "O gün saf altın (piyasa)" to fmt(it, 2) + " TL" }
    } else if (d.cur != "TRY") d.p0?.let { p ->
        start += "O gün 1 ${code(d.cur!!)}" to fmt(p, 4) + " TL"
        start += "O gün TL karşılığı" to tl((d.qty ?: 0.0) * p)
    }
    val unitS = if (gold) "gr saf" else code(d.cur!!)
    val pays = if (d.payments.isEmpty()) listOf("Ödeme" to "Henüz yok")
    else d.payments.takeLast(6).map { p ->
        dateTxt(p.date) to when (p.kind) { "gold" -> amountTxt(p.qty ?: 0.0, p.unit, p.karat); "cur" -> "${fmt(p.qty ?: 0.0, 2)} ${code(d.cur ?: "TRY")}"; else -> tl(p.tl ?: 0.0) }
    } + listOf("Toplam düşülen" to "${fmt(d.payments.sumOf { it.has }, if (gold) 3 else 2)} $unitS")
    val left = mutableListOf("Kalan" to d.remOwnTxt())
    if (gold) {
        left += "Kalan saf altın" to "${fmt(d.remaining(), 3)} gr"
        g?.let { left += "Bugün gram saf altın" to fmt(it, 2) + " TL" }
        left += "Kuyumcu farkı" to "%" + fmt(d.premPct(), 1)
    }
    val bigSub = if (gold && g != null) "Saf altın fiyatıyla ${tl(d.remaining() * g)}" else null
    val plain = buildList {
        add(d.title()); add("Alınan: ${d.amount()} (${dateTxt(d.date)})")
        d.recv?.let { add("Gönderilen para: ${tl(it)}") }
        add(if (d.payments.isNotEmpty()) "Ödenen: ${d.payments.size} ödeme" else "Ödeme: henüz yok")
        add("Kalan: ${d.remTxt()}")
        now?.let { add("Bugünkü değeri: ${tl(it)}" + if (gold) " (kuyumcu fiyatıyla)" else "") }
    }.joinToString("\n")
    return ShareInfo(
        if (gold) "Altın borcu" else "${code(d.cur!!)} borcu", d.title(), "${d.amount()} · ${dateTxt(d.date)}",
        if (d.remaining() < 0.005) "Durum" else if (gold) "Bugünkü değeri, kuyumcu fiyatıyla" else "Bugünkü TL karşılığı",
        if (d.remaining() < 0.005) "Ödendi" else now?.let { tl(it) } ?: "-", bigSub,
        listOf("Borcu aldığın gün" to start, "Ödemeler" to pays, "Bugün" to left), plain,
    )
}

private const val W = 1080f
private const val PAD = 64f

private class Pens(ctx: Context) {
    val reg: Typeface = ResourcesCompat.getFont(ctx, R.font.figtree_regular) ?: Typeface.DEFAULT
    val semi: Typeface = ResourcesCompat.getFont(ctx, R.font.figtree_semibold) ?: Typeface.DEFAULT_BOLD
    val bold: Typeface = ResourcesCompat.getFont(ctx, R.font.figtree_bold) ?: Typeface.DEFAULT_BOLD
    val xb: Typeface = ResourcesCompat.getFont(ctx, R.font.figtree_extrabold) ?: Typeface.DEFAULT_BOLD
    fun p(tf: Typeface, size: Float, color: Int, right: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = tf; textSize = size; this.color = color; if (right) textAlign = Paint.Align.RIGHT
    }
}

private const val BG = 0xFF131722.toInt(); private const val PANEL = 0xFF1E222D.toInt(); private const val LINE = 0xFF2A2E39.toInt()
private const val TXT = 0xFFD1D4DC.toInt(); private const val SUB = 0xFF787B86.toInt(); private const val GOLD_C = 0xFFF7A600.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()

private fun height(i: ShareInfo): Float {
    var h = PAD + 8 + 50 + 80 + 50 + 40 // başlık
    h += 60 + 120 + (if (i.bigSub != null) 50 else 0) + 70 // büyük panel
    i.sections.forEach { (_, rows) -> h += 90 + rows.size * 66f + 20 }
    return h + 90 + PAD
}

private fun draw(c: Canvas, ctx: Context, i: ShareInfo) {
    val p = Pens(ctx)
    val h = height(i)
    c.drawColor(BG)
    c.drawRect(0f, 0f, W, 10f, Paint().apply { color = GOLD_C })
    var y = PAD + 40
    c.drawText(i.kicker, PAD, y, p.p(p.semi, 34f, GOLD_C)); y += 80
    c.drawText(ellipsize(i.title, p.p(p.xb, 66f, WHITE), W - 2 * PAD), PAD, y, p.p(p.xb, 66f, WHITE)); y += 54
    c.drawText(i.sub, PAD, y, p.p(p.reg, 32f, SUB)); y += 50

    // büyük panel
    val ph = 60 + 120 + (if (i.bigSub != null) 50 else 0) + 20f
    c.drawRoundRect(RectF(PAD - 8, y, W - PAD + 8, y + ph), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PANEL })
    c.drawRoundRect(RectF(PAD - 8, y, W - PAD + 8, y + ph), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD_C; style = Paint.Style.STROKE; strokeWidth = 2f; alpha = 90 })
    var py = y + 60
    c.drawText(i.bigLabel, PAD + 28, py, p.p(p.semi, 32f, SUB)); py += 110
    c.drawText(i.big, PAD + 28, py, p.p(p.bold, 104f, WHITE)); py += 50
    i.bigSub?.let { c.drawText(it, PAD + 28, py, p.p(p.reg, 32f, SUB)) }
    y += ph + 50

    val line = Paint().apply { color = LINE; strokeWidth = 2f }
    i.sections.forEach { (head, rows) ->
        y += 40
        c.drawText(head, PAD, y, p.p(p.bold, 40f, TXT)); y += 30
        rows.forEach { (a, b) ->
            y += 50
            c.drawText(ellipsize(a, p.p(p.reg, 34f, SUB), W / 2 - PAD), PAD, y, p.p(p.reg, 34f, SUB))
            c.drawText(b, W - PAD, y, p.p(p.semi, 34f, TXT, right = true))
            y += 16
            c.drawLine(PAD, y, W - PAD, y, line)
        }
        y += 20
    }
    val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", TR))
    c.drawText("$stamp · Kur N", W / 2, h - PAD + 10, p.p(p.reg, 28f, SUB).apply { textAlign = Paint.Align.CENTER })
}

private fun ellipsize(s: String, p: Paint, max: Float): String {
    if (p.measureText(s) <= max) return s
    var t = s
    while (t.isNotEmpty() && p.measureText("$t…") > max) t = t.dropLast(1)
    return "$t…"
}

private fun out(ctx: Context, name: String): File = File(ctx.cacheDir, "share").apply { mkdirs() }.let { File(it, name) }

private fun send(ctx: Context, f: File, mime: String, text: String?) {
    val uri = FileProvider.getUriForFile(ctx, "com.dvlvnt.kurn.files", f)
    val i = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    if (text != null) i.putExtra(Intent.EXTRA_TEXT, text)
    ctx.startActivity(Intent.createChooser(i, "Paylaş").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun sharePng(ctx: Context, i: ShareInfo) {
    val h = height(i)
    val bmp = Bitmap.createBitmap(W.toInt(), h.toInt(), Bitmap.Config.ARGB_8888)
    draw(Canvas(bmp), ctx, i)
    val f = out(ctx, "borc-${today()}.png")
    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    send(ctx, f, "image/png", null)
}

fun sharePdf(ctx: Context, i: ShareInfo) {
    val h = height(i)
    val scale = 595f / W
    val doc = PdfDocument()
    val page = doc.startPage(PdfDocument.PageInfo.Builder(595, (h * scale).toInt() + 1, 1).create())
    page.canvas.scale(scale, scale)
    draw(page.canvas, ctx, i)
    doc.finishPage(page)
    val f = out(ctx, "borc-${today()}.pdf")
    f.outputStream().use { doc.writeTo(it) }
    doc.close()
    send(ctx, f, "application/pdf", null)
}

fun shareText(ctx: Context, i: ShareInfo) {
    val x = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, i.plain)
    ctx.startActivity(Intent.createChooser(x, "Paylaş").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
