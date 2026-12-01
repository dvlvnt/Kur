package com.dvlvnt.kur.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap

// Piyasa verisi: Twelve Data (anahtarla, dakikalık), Frankfurter (resmi, anahtarsız), Binance (altın, kripto)

const val OZ = 31.1034768

val CURRENCIES = linkedMapOf(
    "EUR" to "Euro", "USD" to "ABD doları", "TRY" to "Türk lirası", "PLN" to "Polonya zlotisi", "GBP" to "İngiliz sterlini",
    "CHF" to "İsviçre frangı", "JPY" to "Japon yeni", "CZK" to "Çek korunası", "HUF" to "Macar forinti", "RON" to "Rumen leyi",
    "BGN" to "Bulgar levası", "SEK" to "İsveç kronu", "NOK" to "Norveç kronu", "DKK" to "Danimarka kronu", "UAH" to "Ukrayna grivnası",
    "RUB" to "Rus rublesi", "GEL" to "Gürcü larisi", "AZN" to "Azerbaycan manatı", "KZT" to "Kazak tengesi", "AED" to "BAE dirhemi",
    "SAR" to "Suudi riyali", "QAR" to "Katar riyali", "CAD" to "Kanada doları", "AUD" to "Avustralya doları", "CNY" to "Çin yuanı",
    "INR" to "Hint rupisi", "ILS" to "İsrail şekeli", "EGP" to "Mısır lirası", "RSD" to "Sırp dinarı", "MKD" to "Makedon dinarı",
    "XAUG" to "Gram altın", "XAGG" to "Gram gümüş", "BTC" to "Bitcoin", "ETH" to "Ethereum",
)

/** Ekranda görünen kısa kod */
fun code(c: String) = when (c) { "XAUG" -> "Altın"; "XAGG" -> "Gümüş"; "TRY" -> "TL"; else -> c }
fun pname(p: CurPair) = "${code(p.b)} / ${code(p.q)}"
fun curName(c: String) = CURRENCIES[c] ?: c

private data class Bn(val sym: String, val div: Double)
private val BINANCE = mapOf("XAUG" to Bn("PAXGUSDT", OZ), "BTC" to Bn("BTCUSDT", 1.0), "ETH" to Bn("ETHUSDT", 1.0))
private val METAL = mapOf("XAUG" to "XAU", "XAGG" to "XAG")
fun isAsset(c: String) = c in BINANCE || c in METAL

data class Quote(val v: Double, val prev: Double?, val t: Long, val src: String, val open: Boolean = true) {
    val change: Double? get() = prev?.takeIf { it != 0.0 }?.let { (v - it) / it * 100 }
}

data class Pt(val t: Long, val v: Double)
data class Series(val pts: List<Pt>, val note: String = "")

data class Range(val id: String, val label: String, val days: Int)
val RANGES = listOf(
    Range("1G", "1G", 1), Range("1H", "1H", 7), Range("1A", "1A", 31),
    Range("3A", "3A", 92), Range("1Y", "1Y", 366), Range("5Y", "5Y", 1830),
)

class QuoteResult(val map: Map<String, Quote>, val auth: Boolean = false, val limit: Boolean = false)

class Market(private val store: Store) {
    var key: String = ""

    private class ApiErr(msg: String, val auth: Boolean = false, val limit: Boolean = false) : Exception(msg)

    private fun get(url: String): JsonElement? {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 12000; c.readTimeout = 12000
        c.setRequestProperty("Accept", "application/json")
        return try {
            val ok = c.responseCode in 200..299
            val body = (if (ok) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: return null
            val j = runCatching { JSON.parseToJsonElement(body) }.getOrNull()
            if (!ok && (j as? JsonObject)?.get("code") == null) throw ApiErr("HTTP ${c.responseCode}")
            j
        } finally { c.disconnect() }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun JsonElement?.obj() = this as? JsonObject
    private fun JsonObject.str(k: String) = (this[k] as? kotlinx.serialization.json.JsonPrimitive)?.content
    private fun JsonObject.num(k: String) = str(k)?.toDoubleOrNull()

    /* ---------- Twelve Data ---------- */
    private val TD = "https://api.twelvedata.com"

    private fun tdQuote(symbols0: List<String>): Map<String, Quote> {
        val bad = store.bad()
        val symbols = symbols0.filter { it !in bad }.distinct()
        if (symbols.isEmpty() || key.isBlank()) return emptyMap()
        if (!store.canSpend(symbols.size)) throw ApiErr("limit", limit = true)
        store.spend(symbols.size)
        val j = get("$TD/quote?symbol=${enc(symbols.joinToString(","))}&apikey=${enc(key)}").obj() ?: return emptyMap()
        if (j.str("status") == "error") {
            val m = j.str("message") ?: ""
            if (Regex("api ?key", RegexOption.IGNORE_CASE).containsMatchIn(m)) throw ApiErr(m, auth = true)
            if (symbols.size > 1) throw ApiErr(m)
        }
        val out = HashMap<String, Quote>()
        for (s in symbols) {
            val q = (if (symbols.size == 1) j else j[s].obj()) ?: continue
            if (q.str("status") == "error" || q["code"] != null) {
                val code = q.num("code")?.toInt()
                if ((code == 400 || code == 404) && Regex("symbol|not found|invalid", RegexOption.IGNORE_CASE).containsMatchIn(q.str("message") ?: "")) store.markBad(s)
                continue
            }
            val close = q.num("close") ?: continue
            val prev = q.num("previous_close")?.takeIf { it != 0.0 }
            val ts = (q.num("timestamp") ?: 0.0).toLong() * 1000
            out[s] = Quote(close, prev, if (ts > 0) ts else System.currentTimeMillis(), "td", q.str("is_market_open") != "false")
        }
        return out
    }

    private fun tdSeries(symbol: String, interval: String, size: Int): List<Pt>? {
        if (key.isBlank() || symbol in store.bad()) return null
        if (!store.canSpend(1)) throw ApiErr("limit", limit = true)
        store.spend(1)
        val j = get("$TD/time_series?symbol=${enc(symbol)}&interval=$interval&outputsize=$size&timezone=Europe/Warsaw&apikey=${enc(key)}").obj() ?: return null
        val vals = j["values"] as? JsonArray ?: return null
        val zone = ZoneId.of("Europe/Warsaw")
        return vals.mapNotNull { r ->
            val o = r.jsonObject
            val dt = o.str("datetime") ?: return@mapNotNull null
            val t = runCatching {
                if (dt.length > 10) LocalDateTime.parse(dt.replace(' ', 'T')).atZone(zone).toInstant().toEpochMilli()
                else LocalDate.parse(dt).atStartOfDay(zone).toInstant().toEpochMilli()
            }.getOrNull() ?: return@mapNotNull null
            o.num("close")?.let { Pt(t, it) }
        }.sortedBy { it.t }
    }

    suspend fun testKey(k: String): Boolean = withContext(Dispatchers.IO) {
        val j = get("$TD/price?symbol=EUR/USD&apikey=${enc(k.trim())}").obj()
        store.spend(1)
        if (j?.str("price") != null) true else throw Exception(j?.str("message") ?: "Anahtar doğrulanamadı")
    }

    /* ---------- Frankfurter ---------- */
    private val FF = "https://api.frankfurter.dev/v2"
    private fun ffDate(s: String) = LocalDate.parse(s.take(10)).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun ffLatest(base: String, quotes: List<String>): Map<String, Quote> {
        val rows = get("$FF/rates?base=$base&quotes=${quotes.joinToString(",")}") as? JsonArray ?: return emptyMap()
        return rows.mapNotNull { r ->
            val o = r.jsonObject
            val q = o.str("quote") ?: return@mapNotNull null
            val v = o.num("rate") ?: return@mapNotNull null
            "$base/$q" to Quote(v, null, ffDate(o.str("date") ?: LocalDate.now().toString()), "ff")
        }.toMap()
    }

    private fun ffSeries(base: String, quote: String, from: String, group: String?): List<Pt>? {
        val rows = get("$FF/rates?base=$base&quotes=$quote&from=$from${if (group != null) "&group=$group" else ""}") as? JsonArray ?: return null
        return rows.mapNotNull { r ->
            val o = r.jsonObject
            if (o.str("quote") != quote) return@mapNotNull null
            val v = o.num("rate") ?: return@mapNotNull null
            Pt(ffDate(o.str("date") ?: return@mapNotNull null), v)
        }.sortedBy { it.t }
    }

    /* ---------- Binance ---------- */
    private val BN = "https://data-api.binance.vision/api/v3"
    private fun bnTicker(sym: String): Quote? {
        val j = get("$BN/ticker/24hr?symbol=$sym").obj() ?: return null
        return Quote(j.num("lastPrice") ?: return null, j.num("openPrice"), (j.num("closeTime") ?: 0.0).toLong(), "bn")
    }
    private fun bnKlines(sym: String, interval: String, limit: Int): List<Pt> {
        val arr = get("$BN/klines?symbol=$sym&interval=$interval&limit=$limit") as? JsonArray ?: return emptyList()
        return arr.mapNotNull { k ->
            val a = k.jsonArray
            val t = a[6].jsonPrimitive.content.toDoubleOrNull()?.toLong() ?: return@mapNotNull null
            val v = a[4].jsonPrimitive.content.toDoubleOrNull() ?: return@mapNotNull null
            Pt(t, v)
        }
    }

    /* ---------- birleşik: anlık fiyatlar ---------- */
    private sealed class Plan(val p: CurPair) {
        class Td(p: CurPair, val s: String) : Plan(p)
        class Cross(p: CurPair) : Plan(p)
        class Asset(p: CurPair, val a: String, val other: String, val inv: Boolean) : Plan(p)
    }

    suspend fun quotes(pairs: List<CurPair>): QuoteResult = withContext(Dispatchers.IO) {
        val bad = store.bad()
        val need = LinkedHashSet<String>()
        val plan = pairs.map { p ->
            when {
                isAsset(p.b) || isAsset(p.q) -> {
                    val a = if (isAsset(p.b)) p.b else p.q
                    val other = if (isAsset(p.b)) p.q else p.b
                    if (other != "USD") need += "USD/$other"
                    Plan.Asset(p, a, other, isAsset(p.q))
                }
                "${p.b}/${p.q}" !in bad -> { need += "${p.b}/${p.q}"; Plan.Td(p, "${p.b}/${p.q}") }
                else -> {
                    if (p.b != "USD") need += "${p.b}/USD"
                    if (p.q != "USD") need += "USD/${p.q}"
                    Plan.Cross(p)
                }
            }
        }.toMutableList()

        val td = HashMap<String, Quote>()
        var err: ApiErr? = null
        if (key.isNotBlank() && need.isNotEmpty()) {
            try { td += tdQuote(need.toList()) } catch (e: ApiErr) { err = e } catch (_: Exception) {}
            if (err == null) {
                val nowBad = store.bad()
                val extra = LinkedHashSet<String>()
                plan.forEachIndexed { i, x ->
                    if (x is Plan.Td && td[x.s] == null && x.s in nowBad) {
                        plan[i] = Plan.Cross(x.p)
                        if (x.p.b != "USD") extra += "${x.p.b}/USD"
                        if (x.p.q != "USD") extra += "USD/${x.p.q}"
                    }
                }
                if (extra.isNotEmpty()) runCatching { td += tdQuote(extra.filter { td[it] == null }) }
            }
        }
        val one = Quote(1.0, 1.0, System.currentTimeMillis(), "td")
        fun usdTo(c: String) = if (c == "USD") one else td["USD/$c"]
        fun toUsd(c: String) = if (c == "USD") one else td["$c/USD"]

        val ffNeed = LinkedHashMap<String, MutableSet<String>>()
        for (x in plan) when (x) {
            is Plan.Td -> if (td[x.s] == null) ffNeed.getOrPut(x.p.b) { LinkedHashSet() } += x.p.q
            is Plan.Cross -> if (toUsd(x.p.b) == null || usdTo(x.p.q) == null) ffNeed.getOrPut(x.p.b) { LinkedHashSet() } += x.p.q
            is Plan.Asset -> if (usdTo(x.other) == null) ffNeed.getOrPut("USD") { LinkedHashSet() } += x.other
        }
        val ff = ConcurrentHashMap<String, Quote>()
        val assets = ConcurrentHashMap<String, Quote>()
        coroutineScope {
            val jobs = ffNeed.map { (b, qs) -> async { runCatching { ff += ffLatest(b, qs.toList()) } } } +
                plan.filterIsInstance<Plan.Asset>().map { it.a }.distinct().filter { it in BINANCE }.map { a ->
                    async { runCatching { bnTicker(BINANCE.getValue(a).sym)?.let { assets[a] = it } } }
                }
            jobs.awaitAll()
        }
        val out = HashMap<String, Quote>()
        for (x in plan) {
            val p = x.p
            val q: Quote? = when (x) {
                is Plan.Td -> td[x.s] ?: ff[x.s]
                is Plan.Cross -> {
                    val a = toUsd(p.b); val c = usdTo(p.q)
                    if (a != null && c != null) Quote(a.v * c.v, if (a.prev != null && c.prev != null) a.prev * c.prev else null, System.currentTimeMillis(), "td", a.open)
                    else ff["${p.b}/${p.q}"]
                }
                is Plan.Asset -> {
                    val asq = assets[x.a]; val fx = usdTo(x.other) ?: ff["USD/${x.other}"]
                    val div = BINANCE[x.a]?.div
                    if (asq != null && fx != null && div != null) {
                        val unit = asq.v / div
                        val unitPrev = (asq.prev ?: asq.v) / div
                        var v = unit * fx.v; var prev = unitPrev * (fx.prev ?: fx.v)
                        if (x.inv) { v = 1 / v; prev = 1 / prev }
                        Quote(v, prev, asq.t, "bn")
                    } else null
                }
            }
            if (q != null) out[p.id] = q
        }
        QuoteResult(out, auth = err?.auth == true, limit = err?.limit == true)
    }

    /* ---------- birleşik: grafik ---------- */
    private val cache = ConcurrentHashMap<String, Pair<Long, Series>>()

    suspend fun series(p: CurPair, rangeId: String): Series = withContext(Dispatchers.IO) {
        val r = RANGES.first { it.id == rangeId }
        val ck = "${p.id}|$rangeId"
        val ttl = when (rangeId) { "1G" -> 5 * 60_000L; "1H" -> 30 * 60_000L; else -> 6 * 3_600_000L }
        cache[ck]?.let { if (System.currentTimeMillis() - it.first < ttl) return@withContext it.second }
        var data: List<Pt>? = null
        var note = ""
        val from = LocalDate.now().minusDays(r.days.toLong()).toString()
        val group = if (r.days > 400) "week" else null
        try {
            if (isAsset(p.b) || isAsset(p.q)) {
                val a = if (isAsset(p.b)) p.b else p.q
                val other = if (isAsset(p.b)) p.q else p.b
                val inv = isAsset(p.q)
                if (rangeId == "1G" || rangeId == "1H" || a !in METAL) {
                    val bn = BINANCE[a]
                    if (bn != null) {
                        val (iv, lim) = when (rangeId) { "1G" -> "5m" to 288; "1H" -> "1h" to 168; else -> "1d" to minOf(1000, r.days) }
                        val k = bnKlines(bn.sym, iv, lim)
                        val fx = if (other == "USD") 1.0 else quotes(listOf(CurPair("x", "USD", other))).map["x"]?.v ?: Double.NaN
                        data = k.map { Pt(it.t, it.v / bn.div * fx) }
                        if (rangeId != "1G" && rangeId != "1H") note = "Geçmiş, bugünkü kurla çevrildi"
                    }
                } else {
                    data = ffSeries(METAL.getValue(a), other, from, group)?.map { Pt(it.t, it.v / OZ) }
                }
                if (inv) data = data?.map { Pt(it.t, 1 / it.v) }
            } else if (rangeId == "1G" || rangeId == "1H") {
                val (iv, size) = if (rangeId == "1G") "5min" to 288 else "1h" to 168
                if (key.isBlank()) note = "Gün içi grafik için Twelve Data anahtarı gerekir"
                else {
                    val s = "${p.b}/${p.q}"
                    if (s !in store.bad()) data = tdSeries(s, iv, size)
                    if (data == null) {
                        val a = if (p.b == "USD") null else tdSeries("${p.b}/USD", iv, size)
                        val c = if (p.q == "USD") null else tdSeries("USD/${p.q}", iv, size)
                        if ((a != null || p.b == "USD") && (c != null || p.q == "USD")) {
                            data = when {
                                a != null && c != null -> { val cm = c.associate { it.t to it.v }; a.mapNotNull { x -> cm[x.t]?.let { Pt(x.t, x.v * it) } } }
                                a != null -> a
                                else -> c
                            }
                        }
                    }
                }
            } else {
                data = ffSeries(p.b, p.q, from, group)
            }
        } catch (e: ApiErr) {
            if (e.limit) note = "Bugünkü Twelve Data hakkı doldu"
        } catch (_: Exception) {
            note = "Grafik yüklenemedi"
        }
        val pts = data?.filter { it.v.isFinite() && it.v > 0 } ?: emptyList()
        val res = Series(pts, note)
        if (pts.isNotEmpty()) cache[ck] = System.currentTimeMillis() to res
        res
    }
}
