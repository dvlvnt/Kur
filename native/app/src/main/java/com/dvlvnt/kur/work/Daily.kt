package com.dvlvnt.kur.work

import android.content.Context
import com.dvlvnt.kur.data.AppState
import com.dvlvnt.kur.data.Fired
import com.dvlvnt.kur.data.Market
import com.dvlvnt.kur.data.Quote
import com.dvlvnt.kur.data.Store
import com.dvlvnt.kur.data.code
import com.dvlvnt.kur.data.fmt
import com.dvlvnt.kur.data.pct
import com.dvlvnt.kur.data.planTxt
import com.dvlvnt.kur.data.remaining
import com.dvlvnt.kur.data.title
import com.dvlvnt.kur.data.valueTl
import com.dvlvnt.kur.data.weekStart
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Zamanlanmış bildirimler: sabah özeti, haftalık rapor, zirve uyarısı, ödeme planı hatırlatması */
object Daily {
    private fun sym(id: String) = id.split('/').let { "${code(it[0])}/${code(it.getOrElse(1) { "" })}" }

    suspend fun run(ctx: Context, store: Store, s: AppState, q: Map<String, Quote>, m: Market) {
        val now = LocalTime.now(); val today = LocalDate.now()
        val mins = now.hour * 60 + now.minute

        // sabah özeti
        val sm = s.summary.h * 60 + s.summary.m
        if (s.summary.on && mins >= sm && mins < sm + 180 && store.getStr("st.sum") != today.toString()) {
            store.putStr("st.sum", today.toString())
            Notify.show(ctx, Fired("Günaydın, kurlar", summary(s, q), ""), id = 4100, quiet = true)
        }

        // haftalık rapor: seçilen gün ve saat
        if (s.weekly.on && today.dayOfWeek.value == s.weekly.d && mins >= s.weekly.h * 60 + s.weekly.m && store.getStr("st.wk") != weekStart(today)) {
            store.putStr("st.wk", weekStart(today))
            val lines = s.pairs.take(6).mapNotNull { p ->
                val cur = q[p.id]?.v ?: return@mapNotNull null
                val pts = runCatching { m.series(p, "1A").pts }.getOrDefault(emptyList())
                val t = System.currentTimeMillis() - 7 * 86_400_000L
                val base = pts.lastOrNull { it.t <= t }?.v ?: return@mapNotNull null
                "${sym(p.id)} ${fmt(cur)} (${pct((cur - base) / base * 100)})"
            }
            if (lines.isNotEmpty()) Notify.show(ctx, Fired("Bu hafta kurlar", lines.joinToString("\n"), ""), id = 4200, quiet = true)
        }

        // zirve uyarısı: 2 saatte bir kontrol, her kur için günde bir bildirim
        val pkAt = store.getStr("st.pkAt")?.toLongOrNull() ?: 0L
        if (s.peakOn && System.currentTimeMillis() - pkAt > 2 * 3_600_000L) {
            store.putStr("st.pkAt", System.currentTimeMillis().toString())
            s.pairs.forEach { p ->
                val cur = q[p.id]?.v ?: return@forEach
                val key = "st.pk.${p.id}"
                if (store.getStr(key) == today.toString()) return@forEach
                val pts = runCatching { m.series(p, "1A").pts }.getOrDefault(emptyList())
                val start = today.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                val past = pts.filter { it.t < start }
                if (past.size < 15) return@forEach
                val hi = past.maxOf { it.v }; val lo = past.minOf { it.v }
                val msg = when {
                    cur > hi -> "${sym(p.id)} son 30 günün en yükseğinde: ${fmt(cur)} (önceki zirve ${fmt(hi)})"
                    cur < lo -> "${sym(p.id)} son 30 günün en düşüğünde: ${fmt(cur)} (önceki dip ${fmt(lo)})"
                    else -> null
                }
                if (msg != null) {
                    store.putStr(key, today.toString())
                    Notify.show(ctx, Fired(if (cur > hi) "30 günün zirvesi" else "30 günün dibi", msg, p.id), id = 4300 + (p.id.hashCode() and 0xFF), quiet = true)
                }
            }
        }

        // ödeme planı hatırlatması: plan günü 10:00 sonrası, ayda bir
        if (now.hour >= 10) s.debts.forEach { d ->
            val p = d.plan ?: return@forEach
            if (!p.remind || d.remaining() < 0.005) return@forEach
            val day = p.day.coerceIn(1, today.lengthOfMonth())
            val ym = today.toString().take(7)
            val key = "st.plan.${d.id}"
            if (today.dayOfMonth >= day && store.getStr(key) != ym) {
                store.putStr(key, ym)
                Notify.show(ctx, Fired("Ödeme günü: ${d.title()}", "Bu ayki ödemen: ${d.planTxt()}. Kalan borç ${d.valueTl(q)?.let { fmt(it, 0) + " TL" } ?: ""}", "debt:${d.id}"), id = 4400 + (d.id.hashCode() and 0xFF), quiet = true)
            }
        }
    }

    fun summary(s: AppState, q: Map<String, Quote>): String {
        val lines = s.pairs.take(5).mapNotNull { p ->
            val x = q[p.id] ?: return@mapNotNull null
            "${sym(p.id)} ${fmt(x.v)}" + (x.change?.let { " (${pct(it)})" } ?: "")
        }.toMutableList()
        val open = s.debts.filter { it.remaining() >= 0.005 }
        if (open.isNotEmpty()) {
            val vals = open.mapNotNull { it.valueTl(q) }
            if (vals.size == open.size) lines += "Borç toplamı ${fmt(vals.sum(), 0)} TL"
        }
        return lines.joinToString("\n")
    }
}
