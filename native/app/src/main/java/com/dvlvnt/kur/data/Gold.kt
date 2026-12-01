package com.dvlvnt.kur.data

import kotlin.math.abs
import kotlin.math.max

// Altın hesapları: ayar saflığı, çeyrek/yarım/tam, kalan borç, kuyumcu farkı
val KARAT = mapOf(24 to 0.995, 22 to 0.916, 18 to 0.75, 14 to 0.585)

data class GoldUnit(val label: String, val short: String, val g: Double = 1.0, val k: Int = 22)

val UNITS = linkedMapOf(
    "g" to GoldUnit("Gram", "gr"),
    "ceyrek" to GoldUnit("Çeyrek", "çeyrek", 1.75, 22),
    "yarim" to GoldUnit("Yarım", "yarım", 3.5, 22),
    "tam" to GoldUnit("Tam", "tam", 7.0, 22),
    "ata" to GoldUnit("Ata", "Ata", 7.216, 22),
)

const val PREM_DEF = 5.0

/** Saf (has) altın gramı */
fun hasGrams(qty: Double, unit: String, karat: Int): Double {
    val u = UNITS[unit] ?: UNITS["g"]!!
    return if (unit == "g") qty * (KARAT[karat] ?: 0.916) else qty * u.g * (KARAT[u.k] ?: 0.916)
}

fun amountTxt(qty: Double, unit: String, karat: Int): String {
    val q = fmt(qty, if (qty % 1.0 == 0.0) 0 else 2)
    return if (unit == "g") "$q gr $karat ayar" else "$q ${UNITS[unit]?.short ?: unit}"
}

val Debt.isGold: Boolean get() = cur == null
fun Debt.has0(): Double = if (cur != null) (qty ?: 0.0) else hasGrams(qty ?: 0.0, unit, karat)
fun Debt.remaining(): Double = max(0.0, has0() - payments.sumOf { it.has })
fun Debt.premPct(): Double = prem ?: PREM_DEF
fun Debt.premOf(): Double = 1 + premPct() / 100
fun Debt.grams(): Double = if (unit == "g") (qty ?: 0.0) else (qty ?: 0.0) * (UNITS[unit]?.g ?: 1.0)
fun Debt.k(): Int = if (unit == "g") karat else 22
fun Debt.title(): String = who?.takeIf { it.isNotBlank() } ?: if (cur == null) "Altın borcu" else "${code(cur)} borcu"

/** Para borcunun TL'ye çevrileceği kur çifti */
fun Debt.ratePair(): CurPair? = if (cur == null || cur == "TRY") null else CurPair("$cur/TRY", cur, "TRY")

/** Borcun bugünkü TL karşılığı (altında kuyumcu farkı dahil) */
fun Debt.valueTl(q: Map<String, Quote>): Double? {
    val rem = remaining()
    if (cur == null) { val g = q[GOLD.id]?.v ?: return null; return rem * g * premOf() }
    if (cur == "TRY") return rem
    val r = q["$cur/TRY"]?.v ?: return null
    return rem * r
}

/** Borcun asıl miktarı: "50 gr 22 ayar", "1.200 EUR" */
fun Debt.amount(): String = if (cur != null) "${fmt(qty ?: 0.0, if ((qty ?: 0.0) % 1.0 == 0.0) 0 else 2)} ${code(cur)}" else amountTxt(qty ?: 0.0, unit, karat)
/** Kalan, borcun alındığı birimde: "31,25 gr 22 ayar" ya da "4 çeyrek" */
fun Debt.remOwnTxt(): String {
    if (cur != null) return "${fmt(remaining(), 2)} ${code(cur)}"
    val r = remaining()
    return if (unit == "g") "${fmt(r / (KARAT[karat] ?: 0.916), 2)} gr $karat ayar"
    else { val u = UNITS[unit] ?: UNITS["g"]!!; val n = r / (u.g * (KARAT[u.k] ?: 0.916)); "${fmt(n, if (abs(n - Math.round(n)) < 0.005) 0 else 2)} ${u.short}" }
}
fun Debt.remTxt(): String = if (cur != null) remOwnTxt() else if (unit == "g" && karat == 24) "${fmt(remaining(), 2)} gr saf" else "${remOwnTxt()} (${fmt(remaining(), 2)} gr saf)"
