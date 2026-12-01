package com.dvlvnt.kur.data

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.time.Instant

val JSON = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    coerceInputValues = true
    isLenient = true
    explicitNulls = false
}

/** Uygulama durumu: tek JSON, eski web sürümündeki "kur.v1" ile aynı biçim. */
class Store(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("kur", Context.MODE_PRIVATE)

    fun load(): AppState {
        val raw = sp.getString(KEY, null) ?: return AppState()
        return decode(raw) ?: AppState()
    }

    fun save(s: AppState) {
        sp.edit().putString(KEY, JSON.encodeToString(AppState.serializer(), s)).apply()
    }

    fun backupText(s: AppState): String {
        val o = buildJsonObject {
            put("app", "kur"); put("v", 1); put("at", Instant.now().toString())
            put("data", buildJsonObject { put(KEY, JSON.encodeToString(AppState.serializer(), s)) })
        }
        return o.toString()
    }

    /** Eski Kur'un ya da bu sürümün yedek dosyası → durum. Hatalıysa null. */
    fun parseBackup(text: String): AppState? = runCatching {
        val root = JSON.parseToJsonElement(text).jsonObject
        val inner: String = when {
            root["data"] is JsonObject -> root["data"]!!.jsonObject[KEY]!!.jsonPrimitive.content
            root.containsKey("pairs") -> text // doğrudan durum
            else -> return null
        }
        decode(inner)
    }.getOrNull()

    private fun decode(raw: String): AppState? = runCatching {
        var s = JSON.decodeFromString(AppState.serializer(), raw)
        if (!s.v3) s = s.copy(theme = if (s.theme == "gece") "gece" else "tv", v3 = true)
        if (s.theme !in setOf("tv", "spot", "gece")) s = s.copy(theme = "tv")
        if (s.pairs.isEmpty()) s = s.copy(pairs = DEFAULT_PAIRS)
        s
    }.getOrNull()

    // Twelve Data günlük bütçe sayacı
    fun budget(): Triple<String, Int, Pair<Long, Int>> {
        val day = java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString()
        val d = sp.getString("b.day", "")
        if (d != day) return Triple(day, 0, 0L to 0)
        return Triple(day, sp.getInt("b.n", 0), sp.getLong("b.minAt", 0) to sp.getInt("b.min", 0))
    }
    fun canSpend(n: Int): Boolean {
        val (_, used, m) = budget()
        val now = System.currentTimeMillis() / 60000
        val min = if (m.first == now) m.second else 0
        return used + n <= DAILY && min + n <= 8
    }
    fun spend(n: Int) {
        val (day, used, m) = budget()
        val now = System.currentTimeMillis() / 60000
        val min = if (m.first == now) m.second else 0
        sp.edit().putString("b.day", day).putInt("b.n", used + n).putLong("b.minAt", now).putInt("b.min", min + n).apply()
    }
    fun usedToday() = budget().second

    fun bad(): Set<String> = sp.getStringSet("bad", emptySet()) ?: emptySet()
    fun markBad(s: String) { sp.edit().putStringSet("bad", bad() + s).apply() }

    fun getStr(k: String): String? = sp.getString(k, null)
    fun putStr(k: String, v: String) { sp.edit().putString(k, v).apply() }

    companion object {
        const val KEY = "kur.v1"
        const val DAILY = 790
        @Volatile private var inst: Store? = null
        fun get(ctx: Context): Store = inst ?: synchronized(this) { inst ?: Store(ctx).also { inst = it } }
    }
}

@Suppress("unused")
private fun JsonPrimitive.d() = content.toDoubleOrNull()
