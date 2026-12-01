package com.dvlvnt.kur.data

import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.max

/* ---------- ödeme planı ---------- */
fun Plan.has(): Double = hasGrams(qty, unit, karat)
fun Plan.txt(): String = amountTxt(qty, unit, karat)

/** Plan için kalan ay sayısı ve tahmini bitiş */
fun Debt.planEnd(): Pair<Int, LocalDate>? {
    val p = plan ?: return null
    val per = if (cur != null) p.qty else p.has()
    if (per <= 0) return null
    val n = ceil(remaining() / per).toInt()
    if (n <= 0) return 0 to LocalDate.now()
    var d = LocalDate.now().withDayOfMonth(1).plusMonths(0)
    val day = p.day.coerceIn(1, 28)
    d = if (LocalDate.now().dayOfMonth <= day) d.withDayOfMonth(day) else d.plusMonths(1).withDayOfMonth(day)
    return n to d.plusMonths((n - 1).toLong())
}

fun Debt.planTxt(): String? {
    val p = plan ?: return null
    return if (cur != null) "${fmt(p.qty, if (p.qty % 1.0 == 0.0) 0 else 2)} ${code(cur)}" else p.txt()
}

/* ---------- birikim ---------- */
data class HoldRow(val cur: String, val amt: Double, val cost: Double, val value: Double?)

fun Hold.rows(q: Map<String, Quote>): List<HoldRow> {
    val by = lots.groupBy { it.cur }
    return by.map { (c, ls) ->
        val amt = ls.sumOf { if (it.kind == "sell") -it.amt else it.amt }
        val bought = ls.filter { it.kind != "sell" }.sumOf { it.amt }
        val costAll = ls.filter { it.kind != "sell" }.sumOf { it.cost ?: 0.0 }
        // satışlarda maliyet orantılı düşer
        val cost = if (bought > 0) costAll * max(0.0, amt) / bought else 0.0
        val rate = if (c == base) 1.0 else q["$c/$base"]?.v
        HoldRow(c, amt, cost, rate?.let { it * amt })
    }.filter { it.amt > 1e-9 }.sortedByDescending { it.value ?: 0.0 }
}

fun Lot.txt(): String = if (cur == "XAUG" && qty != null && unit != null) amountTxt(qty, unit, karat ?: 24) else "${fmt(amt, if (amt % 1.0 == 0.0) 0 else 2)} ${code(cur)}"

/* ---------- bozdurma puanı ---------- */
/** Bugünkü değer son dönemdeki günlerin yüzde kaçından yüksek (0-100) */
fun percentile(pts: List<Pt>, v: Double): Int? {
    if (pts.size < 10) return null
    return (pts.count { it.v < v } * 100.0 / pts.size).toInt()
}

fun scoreTxt(p: Int, base: String): Pair<String, String> = when {
    p >= 85 -> "Çok iyi" to "${code(base)} son 3 ayın en yüksek seviyelerinde. Bozdurmak için iyi zaman."
    p >= 65 -> "İyi" to "${code(base)} son 3 ayın ortalamasının üstünde."
    p >= 35 -> "Orta" to "${code(base)} son 3 ayın ortalaması civarında."
    p >= 15 -> "Zayıf" to "${code(base)} son 3 ayın ortalamasının altında. Acele etmiyorsan bekleyebilirsin."
    else -> "Kötü" to "${code(base)} son 3 ayın en düşük seviyelerinde. Bozdurmak için kötü zaman, almak için iyi."
}

fun weekStart(d: LocalDate = LocalDate.now()): String = d.minusDays((d.dayOfWeek.value - 1).toLong()).toString()
