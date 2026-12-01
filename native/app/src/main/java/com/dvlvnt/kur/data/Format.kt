package com.dvlvnt.kur.data

import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

val TR: Locale = Locale.forLanguageTag("tr-TR")

/** Değere göre ondalık hane sayısı (web sürümüyle aynı). */
fun dp(v: Double): Int {
    val a = abs(v)
    return when {
        a == 0.0 -> 2
        a < 0.01 -> 6
        a < 1 -> 5
        a < 100 -> 4
        a < 10000 -> 2
        else -> 0
    }
}

fun fmt(v: Double, d: Int = dp(v)): String {
    if (v.isNaN() || v.isInfinite()) return "-"
    val f = NumberFormat.getNumberInstance(TR)
    f.minimumFractionDigits = d; f.maximumFractionDigits = d
    return f.format(v)
}

fun tl(v: Double): String = fmt(v, 0) + " TL"

fun pct(v: Double): String {
    if (v.isNaN() || v.isInfinite()) return ""
    val s = fmt(abs(v), 2)
    return (if (v >= 0) "+%" else "−%") + s
}

/** "1.234,5" ya da "1234.5" → sayı */
fun parseNum(s: String): Double? {
    val t = s.trim().replace(" ", "")
    if (t.isEmpty()) return null
    val norm = if (t.contains(',')) t.replace(".", "").replace(',', '.') else {
        // tek nokta ve ardından 1-2 hane: ondalık; aksi halde binlik ayıracı
        if (Regex("^\\d+\\.\\d{1,2}$").matches(t)) t else t.replace(".", "")
    }
    return norm.toDoubleOrNull()
}

private val MON = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
private val MON3 = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")

fun dateTxt(iso: String): String = runCatching {
    val d = LocalDate.parse(iso.take(10)); "${d.dayOfMonth} ${MON[d.monthValue - 1]} ${d.year}"
}.getOrDefault(iso)

fun monShort(m: Int) = MON3[m - 1]

fun today(): String = LocalDate.now().toString()
