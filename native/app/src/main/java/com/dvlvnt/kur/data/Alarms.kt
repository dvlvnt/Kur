package com.dvlvnt.kur.data

import kotlin.math.abs
import kotlin.math.sign

val GOLD = CurPair("XAUG/TRY", "XAUG", "TRY")

/** Alarmın neye baktığı: bir kur ya da bir borcunun TL karşılığı */
data class Target(val id: String, val label: String, val unit: String, val debt: Debt? = null, val pair: CurPair? = null)

fun AppState.target(id: String): Target {
    if (id.startsWith("debt:")) {
        val d = debts.find { "debt:${it.id}" == id }
        return Target(id, d?.title() ?: "Silinmiş borç", "TL", debt = d)
    }
    val p = pairs.find { it.id == id } ?: CurPair(id, id.substringBefore('/'), id.substringAfter('/'))
    return Target(id, pname(p), code(p.q), pair = p)
}

fun vfmt(t: Target, v: Double) = if (t.debt != null) fmt(v, 0) else fmt(v)

/** Kurun ya da borcun şu anki değeri */
fun valueOf(t: Target, q: Map<String, Quote>): Double? {
    if (t.debt != null) return t.debt.valueTl(q)
    return q[t.id]?.v
}

fun AppState.alarmText(a: Alarm): String {
    val t = target(a.pair); val v = vfmt(t, a.value); val u = if (t.debt != null) " TL" else ""
    return when (a.type) {
        "up" -> "$v$u üstüne çıkınca"
        "down" -> "$v$u altına inince"
        "near" -> "$v$u seviyesine gelince"
        else -> "Bir günde %${fmt(a.value, 1)} değişince"
    }
}

data class Fired(val title: String, val body: String, val pair: String, val loud: Boolean = false)

/** Alarmları kontrol eder; güncel durum ve çalan alarmlar döner */
fun checkAlarms(s: AppState, q: Map<String, Quote>): Pair<AppState, List<Fired>> {
    val fired = mutableListOf<Fired>()
    val astate = s.astate.toMutableMap()
    val alarms = s.alarms.map { a ->
        if (!a.active) return@map a
        val t = s.target(a.pair)
        val cur = valueOf(t, q) ?: return@map a
        var st = astate[a.id] ?: AlarmState()
        val name = t.label; val v = vfmt(t, a.value); val cv = vfmt(t, cur); val isDebt = t.debt != null
        var hit = false; var msg = ""; var away = true
        val nm = a.name?.takeIf { it.isNotBlank() }
        when (a.type) {
            "up" -> if (cur >= a.value) { hit = true; msg = if (isDebt) "$name: borcun $v TL'yi geçti, şimdi $cv TL" else "$name $v üstüne çıktı: $cv" }
            "down" -> if (cur <= a.value) { hit = true; msg = if (isDebt) "$name: borcun $v TL'nin altına indi, şimdi $cv TL" else "$name $v altına indi: $cv" }
            "near" -> {
                val side = sign(cur - a.value).toInt(); val dist = abs(cur - a.value) / a.value
                val crossed = st.side != null && side != 0 && side != st.side
                if (dist <= 0.005 || crossed) { hit = true; msg = if (isDebt) "$name: borcun $v TL seviyesine geldi, şimdi $cv TL" else "$name $v seviyesine geldi: $cv" }
                away = dist > 0.01
                if (side != 0) st = st.copy(side = side)
            }
            "chg" -> { val c = q[a.pair]?.change; if (c != null && abs(c) >= a.value) { hit = true; msg = "$name bugün ${pct(c)}: $cv" } }
        }
        var out = a
        if (hit && st.armed) {
            st = st.copy(armed = false, firedAt = System.currentTimeMillis())
            if (!a.repeat) out = a.copy(active = false)
            fired += Fired(nm ?: if (isDebt) "Borç alarmı" else "Kur alarmı", msg, a.pair, a.loud)
        } else if (!hit && a.repeat && (a.type != "near" || away)) st = st.copy(armed = true)
        astate[a.id] = st
        out
    }
    return s.copy(alarms = alarms, astate = astate) to fired
}

/** Alarmlar için hangi kurlar çekilmeli */
fun alarmPairs(s: AppState): List<CurPair> {
    val out = LinkedHashMap<String, CurPair>()
    for (a in s.alarms) if (a.active) {
        if (a.pair.startsWith("debt:")) {
            val d = s.debts.find { "debt:${it.id}" == a.pair }
            if (d?.cur == null) out[GOLD.id] = GOLD else d.ratePair()?.let { out[it.id] = it }
        }
        else out[a.pair] = s.pairs.find { it.id == a.pair } ?: CurPair(a.pair, a.pair.substringBefore('/'), a.pair.substringAfter('/'))
    }
    return out.values.toList()
}

/** Uygulamanın ve widget'ın ihtiyaç duyduğu bütün kurlar */
fun AppState.neededPairs(): List<CurPair> {
    val m = LinkedHashMap<String, CurPair>()
    pairs.forEach { m[it.id] = it }
    if (debts.any { it.cur == null } || jew.isNotEmpty()) m[GOLD.id] = GOLD
    debts.mapNotNull { it.ratePair() }.forEach { m[it.id] = it }
    if (conv.b != conv.q) m["${conv.b}/${conv.q}"] = CurPair("${conv.b}/${conv.q}", conv.b, conv.q)
    conv.more.filter { it != conv.b }.forEach { c -> m["${conv.b}/$c"] = CurPair("${conv.b}/$c", conv.b, c) }
    hold.lots.map { it.cur }.distinct().filter { it != hold.base }.forEach { c -> m["$c/${hold.base}"] = CurPair("$c/${hold.base}", c, hold.base) }
    salary?.takeIf { it.cur != "TRY" }?.let { m["${it.cur}/TRY"] = CurPair("${it.cur}/TRY", it.cur, "TRY") }
    alarms.filter { it.active && !it.pair.startsWith("debt:") }.forEach { a ->
        if (a.pair !in m) m[a.pair] = CurPair(a.pair, a.pair.substringBefore('/'), a.pair.substringAfter('/'))
    }
    return m.values.toList()
}
