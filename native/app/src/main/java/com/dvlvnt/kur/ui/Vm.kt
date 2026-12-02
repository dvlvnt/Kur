package com.dvlvnt.kur.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dvlvnt.kur.data.AppState
import com.dvlvnt.kur.data.CurPair
import com.dvlvnt.kur.data.GOLD
import com.dvlvnt.kur.data.Market
import com.dvlvnt.kur.data.Pt
import com.dvlvnt.kur.data.Quote
import com.dvlvnt.kur.data.Series
import com.dvlvnt.kur.data.Store
import com.dvlvnt.kur.data.checkAlarms
import com.dvlvnt.kur.data.isAsset
import com.dvlvnt.kur.data.neededPairs
import com.dvlvnt.kur.data.ratePair
import com.dvlvnt.kur.work.CheckWorker
import com.dvlvnt.kur.work.Notify
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

sealed interface Scr {
    data object Home : Scr
    data class Pair(val id: String) : Scr
    data class DebtS(val id: String) : Scr
    data class Tool(val id: String) : Scr // hold | sends | salary | cmp | jew
}

sealed interface Sheet {
    data object AddPair : Sheet
    data class Pick(val side: String) : Sheet // conv b | q
    data class AlarmEdit(val target: String, val alarmId: String?) : Sheet
    data class DebtEdit(val id: String?) : Sheet
    data class Pay(val debtId: String) : Sheet
    data class Prem(val debtId: String) : Sheet
    data class LotS(val id: String?) : Sheet
    data class SendS(val id: String?) : Sheet
    data object Sal : Sheet
    data object Jew : Sheet
    data class PlanS(val debtId: String) : Sheet
    data class Note(val pair: String) : Sheet
    data object Fee : Sheet
    data class ShareS(val debtId: String) : Sheet
}

class Vm(app: Application) : AndroidViewModel(app) {
    private val store = Store.get(app)
    val market = Market(store)

    var s by mutableStateOf(store.load()); private set
    val q = mutableStateMapOf<String, Quote>()
    val sparks = mutableStateMapOf<String, List<Pt>>()
    val stack = mutableStateListOf<Scr>(Scr.Home)
    var sheet by mutableStateOf<Sheet?>(null)
    var status by mutableStateOf("Yükleniyor"); private set
    var live by mutableStateOf(false); private set
    var toast by mutableStateOf<String?>(null)
    /** Alt çubuk mesajı; geri alınabilir işlemlerde "Geri al" düğmesi */
    data class Snack(val msg: String, val action: String? = null, val undo: (() -> Unit)? = null, val id: Long = System.nanoTime())
    var snack by mutableStateOf<Snack?>(null)
    var offline by mutableStateOf(false); private set
    var lastOk by mutableStateOf<String?>(null); private set
    var askNotif by mutableStateOf(false)
    var banner by mutableStateOf<String?>(null)
    var tab by mutableStateOf("list") // list | conv | debts | alarms | menu
    var locked by mutableStateOf(s.lock)
    var hiddenAt = 0L
    /** Etkinlik tarafından bağlanır: parmak izi / ekran kilidi sorar, başarılıysa çağırır */
    var auth: ((() -> Unit) -> Unit)? = null
    var bioError: () -> String? = { null }
    private var loop: Job? = null
    private var lastKeyErr = false

    init {
        market.key = s.key
        Notify.channel(app)
        CheckWorker.schedule(app, true)
    }

    val top: Scr get() = stack.last()
    fun go(x: Scr) { stack.add(x) }
    fun back(): Boolean {
        if (sheet != null) { sheet = null; return true }
        if (stack.size > 1) { stack.removeAt(stack.lastIndex); return true }
        if (tab != "list") { tab = "list"; return true }
        return false
    }
    fun say(t: String) { snack = Snack(t) }

    /** Silme gibi işlemler: hemen uygular, alt çubukta "Geri al" sunar */
    fun remove(msg: String, fn: (AppState) -> AppState) {
        val before = s
        update(fn)
        snack = Snack(msg, "Geri al", { update { before } })
    }

    fun update(fn: (AppState) -> AppState) {
        val n = fn(s)
        val keyChanged = n.key != s.key
        s = n; store.save(n)
        market.key = n.key
        runCatching { com.dvlvnt.kur.work.Widgets.push(getApplication(), n, q) }
        
        if (keyChanged) refresh()
    }

    /* ---------- fiyatlar ---------- */
    private fun wanted(): List<CurPair> = s.neededPairs()

    fun refresh() {
        viewModelScope.launch {
            val r = runCatching { market.quotes(wanted()) }.getOrNull()
            if (r == null || r.map.isEmpty()) { status = "Bağlantı yok"; live = false; offline = true; return@launch }
            offline = false
            q.putAll(r.map)
            val hm = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            lastOk = hm
            live = s.key.isNotBlank() && !r.auth && !r.limit && r.map.values.any { it.src == "td" }
            status = when {
                r.auth -> "Anahtar geçersiz"
                r.limit -> "Günlük hak doldu · $hm"
                s.key.isBlank() -> "Günlük kur · $hm"
                else -> "Canlı · $hm"
            }
            if (r.auth && !lastKeyErr) say("Twelve Data anahtarı kabul edilmedi. Ayarlardan kontrol et")
            lastKeyErr = r.auth
            val (n, fired) = checkAlarms(s, q)
            if (fired.isNotEmpty() || n.astate != s.astate) { s = n; store.save(n) }
            fired.forEach { Notify.show(getApplication(), it); banner = it.body }
            runCatching { com.dvlvnt.kur.work.Widgets.push(getApplication(), s, q) }
        }
    }

    fun start() {
        if (loop?.isActive == true) return
        loop = viewModelScope.launch {
            while (isActive) {
                val before = store.usedToday()
                refresh()
                delay(4000) // yenilemenin bitmesini bekle, harcanan hakkı ölç
                val per = (store.usedToday() - before).coerceAtLeast(lastPer)
                if (per > 0) lastPer = per
                val min = when {
                    s.key.isBlank() -> 10
                    s.every > 1 -> s.every
                    else -> autoMinutes(lastPer)
                }
                nextMin = min
                delay(min * 60_000L - 4000)
            }
        }
    }
    private var lastPer = 6
    var nextMin by mutableStateOf(1); private set

    /** Kalan günlük hak, UTC gün sonuna kadar yetecek şekilde yenileme aralığı (dakika) */
    private fun autoMinutes(per: Int): Int {
        val now = java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC)
        val minsLeft = java.time.Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay(java.time.ZoneOffset.UTC)).toMinutes().coerceAtLeast(1)
        // arka plan kontrolü için günde ~100 hak ayrılır
        val left = (Store.DAILY - store.usedToday() - 100).coerceAtLeast(0)
        if (left <= per) return 60
        val m = kotlin.math.ceil(per.toDouble() * minsLeft / left).toInt()
        return m.coerceIn(1, 60)
    }

    fun ensure(p: CurPair) {
        viewModelScope.launch { runCatching { market.quotes(listOf(p)).map }.getOrNull()?.let { q.putAll(it) } }
    }
    fun stop() { loop?.cancel(); loop = null }

    fun loadSpark(p: CurPair, force: Boolean = false) {
        if (!force && sparks.containsKey(p.id)) return
        viewModelScope.launch { sparks[p.id] = runCatching { market.series(p, "1A").pts }.getOrDefault(emptyList()) }
    }

    suspend fun series(p: CurPair, range: String): Series = runCatching { market.series(p, range) }.getOrDefault(Series(emptyList(), "Grafik yüklenemedi"))

    /** Geçmiş bir günün 24 ayar gram fiyatı */
    suspend fun goldOn(date: String): Double? = rateOn(GOLD, date)

    /** Bir kurun geçmiş bir gündeki değeri */
    suspend fun rateOn(p: CurPair, date: String): Double? {
        val GOLD = p
        val today = java.time.LocalDate.now()
        val d = runCatching { java.time.LocalDate.parse(date) }.getOrNull() ?: return q[GOLD.id]?.v
        if (!d.isBefore(today)) return q[GOLD.id]?.v ?: runCatching { market.quotes(listOf(GOLD)).map[GOLD.id]?.v }.getOrNull()
        val days = java.time.temporal.ChronoUnit.DAYS.between(d, today)
        val rid = when { days <= 30 -> "1A"; days <= 90 -> "3A"; days <= 365 -> "1Y"; else -> "5Y" }
        val t = d.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        return series(GOLD, rid).pts.minByOrNull { kotlin.math.abs(it.t - t) }?.v
    }

    /* ---------- kurlar ---------- */
    fun addPair(b: String, q2: String) {
        val id = "$b/$q2"
        if (s.pairs.any { it.id == id }) { say("Bu kur zaten listede"); return }
        val p = CurPair(id, b, q2)
        update { it.copy(pairs = it.pairs + p) }
        loadSpark(p); refresh()
    }
    fun removePair(id: String) {
        remove("${id.replace("TRY", "TL")} listeden kaldırıldı") { st -> st.copy(pairs = st.pairs.filter { it.id != id }, alarms = st.alarms.filter { it.pair != id }) }
    }
    fun movePair(id: String, dir: Int) {
        update { st ->
            val l = st.pairs.toMutableList(); val i = l.indexOfFirst { it.id == id }; val j = i + dir
            if (i < 0 || j !in l.indices) st else { val x = l[i]; l[i] = l[j]; l[j] = x; st.copy(pairs = l) }
        }
    }

    /** 0: tamam, 1: şifre gerekli ya da yanlış, 2: Kur yedeği değil */
    fun importBackup(text: String, pass: String? = null): Int {
        val locked = store.isLocked(text)
        val n0 = store.parseBackup(text, pass) ?: return if (locked) 1 else 2
        val n = n0.copy(key = n0.key.ifEmpty { s.key })
        sparks.clear(); q.clear()
        update { n }
        market.key = n.key
        refresh()
        return 0
    }
    fun isLockedBackup(text: String) = store.isLocked(text)
    fun backupText(pass: String? = null, withKey: Boolean = false) = store.backupText(s, pass, withKey)
    fun used() = store.usedToday()

    fun isGoldPair(p: CurPair) = isAsset(p.b) || isAsset(p.q)
}
