package com.dvlvnt.kur.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dvlvnt.kur.data.Alarm
import com.dvlvnt.kur.data.AlarmState
import com.dvlvnt.kur.data.CURRENCIES
import com.dvlvnt.kur.data.Debt
import com.dvlvnt.kur.data.GOLD
import com.dvlvnt.kur.data.KARAT
import com.dvlvnt.kur.data.PREM_DEF
import com.dvlvnt.kur.data.Payment
import com.dvlvnt.kur.data.UNITS
import com.dvlvnt.kur.data.code
import com.dvlvnt.kur.data.dateTxt
import com.dvlvnt.kur.data.fmt
import com.dvlvnt.kur.data.hasGrams
import com.dvlvnt.kur.data.k
import com.dvlvnt.kur.data.newId
import com.dvlvnt.kur.data.parseNum
import com.dvlvnt.kur.data.pct
import com.dvlvnt.kur.data.premOf
import com.dvlvnt.kur.data.premPct
import com.dvlvnt.kur.data.remaining
import com.dvlvnt.kur.data.target
import com.dvlvnt.kur.data.tl
import com.dvlvnt.kur.data.today
import com.dvlvnt.kur.data.valueOf
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetHost(vm: Vm) {
    val sh = vm.sheet ?: return
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { vm.sheet = null }, sheetState = state,
        containerColor = K.surface, contentColor = K.text, scrimColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.6f),
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(36.dp, 4.dp).clip(CircleShape).background(K.hi)) },
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
            when (sh) {
                Sheet.AddPair -> AddPairSheet(vm)
                is Sheet.Pick -> PickSheet(vm, sh.side)
                is Sheet.AlarmEdit -> AlarmSheet(vm, sh.target, sh.alarmId)
                is Sheet.DebtEdit -> DebtSheet(vm, sh.id)
                is Sheet.Pay -> PaySheet(vm, sh.debtId)
                is Sheet.Prem -> PremSheet(vm, sh.debtId)
            }
        }
    }
}

@Composable
private fun Title(t: String, sub: String? = null) {
    Text(t, style = T.h2, color = K.text, modifier = Modifier.padding(top = 4.dp, bottom = if (sub == null) 16.dp else 4.dp))
    if (sub != null) Text(sub, style = T.small, color = K.sub, modifier = Modifier.padding(bottom = 16.dp))
}

@Composable
private fun ResBox(rows: List<Pair<String, String>>, big: Pair<String, String>? = null) {
    if (rows.isEmpty() && big == null) return
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).clip(RoundedCornerShape(8.dp)).background(K.elev).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { (a, b) -> Row { Text(a, style = T.small, color = K.sub, modifier = Modifier.weight(1f)); Text(b, style = T.smallB, color = K.text) } }
        big?.let { (a, b) -> Row(verticalAlignment = Alignment.CenterVertically) { Text(a, style = T.body, color = K.sub, modifier = Modifier.weight(1f)); Text(b, style = T.h3, color = K.text) } }
    }
}

@Composable
private fun Seg(items: List<Pair<String, String>>, sel: String, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (id, l) -> Chip(l, id == sel) { onPick(id) } }
    }
}

@Composable
private fun DateField(value: String, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    val d = runCatching { LocalDate.parse(value) }.getOrDefault(LocalDate.now())
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(K.elev).clickable {
            DatePickerDialog(ctx, { _, y, m, day -> onPick(LocalDate.of(y, m + 1, day).toString()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
        }.padding(horizontal = 14.dp, vertical = 12.dp),
    ) { Text(dateTxt(value), style = T.body, color = K.text) }
}

/* ---------- kur ekle ---------- */
@Composable
private fun ColumnScope.AddPairSheet(vm: Vm) {
    var b by remember { mutableStateOf("EUR") }
    var q by remember { mutableStateOf("TRY") }
    var side by remember { mutableStateOf("b") }
    Title("Kur ekle", "Önce neyi, sonra neye göre görmek istediğini seç")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Chip("${code(b)} (birim)", side == "b") { side = "b" }
        Chip("${code(q)} (karşılık)", side == "q") { side = "q" }
    }
    Spacer(Modifier.height(8.dp))
    CurList(if (side == "b") b else q) { c -> if (side == "b") { b = c; side = "q" } else q = c }
    Pill("${code(b)} / ${code(q)} ekle", Modifier.fillMaxWidth(), enabled = b != q) { vm.addPair(b, q); vm.sheet = null }
}

@Composable
private fun CurList(sel: String, onPick: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        CURRENCIES.forEach { (c, name) ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(if (c == sel) K.elev else K.surface).clickable { onPick(c) }.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CurTile(c, code(c).take(4), 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = T.bodyB, color = if (c == sel) K.accent else K.text)
                    Text(code(c), style = T.small, color = K.sub)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.PickSheet(vm: Vm, side: String) {
    Title(if (side == "b") "Çevrilecek para" else "Karşılığı")
    val cur = if (side == "b") vm.s.conv.b else vm.s.conv.q
    CurList(cur) { c ->
        vm.update { it.copy(conv = if (side == "b") it.conv.copy(b = c) else it.conv.copy(q = c)) }
        vm.sheet = null; vm.refresh()
    }
}

/* ---------- alarm ---------- */
@Composable
private fun ColumnScope.AlarmSheet(vm: Vm, targetId: String, alarmId: String?) {
    val t = vm.s.target(targetId)
    val cur = valueOf(t, vm.q)
    val ex = vm.s.alarms.find { it.id == alarmId }
    val isDebt = t.debt != null
    var type by remember { mutableStateOf(ex?.type ?: "up") }
    var value by remember { mutableStateOf(ex?.value ?: cur?.let { r5(it * 1.01) } ?: 1.0) }
    var txt by remember { mutableStateOf(show(value, type, isDebt)) }
    var repeat by remember { mutableStateOf(ex?.repeat ?: false) }
    val tick = haptic()
    fun setV(v: Double) { value = v; txt = show(v, type, isDebt) }

    Title(if (ex == null) "Alarm kur" else "Alarmı düzenle", t.label + (cur?.let { " · şimdi ${if (isDebt) fmt(it, 0) else fmt(it)} ${t.unit}" } ?: ""))
    val types = mutableListOf("up" to "Üstüne çıkınca", "down" to "Altına inince", "near" to (if (isDebt) "Bu rakama gelince" else "Bu fiyata gelince"))
    if (!isDebt) types += "chg" to "Günlük değişim"
    Seg(types, type) { n ->
        tick(false)
        if (n == "chg" && type != "chg") setV(1.0)
        if (n != "chg" && type == "chg") setV(cur?.let { r5(it * (if (n == "down") 0.99 else 1.01)) } ?: 1.0)
        type = n
        if (n == "chg") txt = show(value, n, isDebt)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        val step = if (type == "chg") 0.1 else stepOf(value, isDebt)
        IconBtn(Icons.Rounded.Remove, "Azalt") { tick(false); setV(max(0.0, r5(value - step))) }
        Field(txt, { v -> txt = v; parseNum(v)?.let { value = it } }, Modifier.weight(1f), number = true, style = T.h2, suffix = if (type == "chg") "%" else t.unit)
        IconBtn(Icons.Rounded.Add, "Artır") { tick(false); setV(r5(value + step)) }
    }
    val hint = when {
        type == "chg" -> "Önceki kapanışa göre yükseliş ya da düşüş bu oranı geçince"
        cur == null -> ""
        type == "up" && value <= cur -> "Zaten bu değerin üstünde, hemen haber verir"
        type == "down" && value >= cur -> "Zaten bu değerin altında, hemen haber verir"
        type == "near" -> "${pct((value - cur) / cur * 100)} uzakta. Bu değere %0,5 yaklaşınca ya da üstünden geçince haber verir"
        else -> "Şu ankinden ${pct((value - cur) / cur * 100)} uzakta"
    }
    if (hint.isNotEmpty()) Text(hint, style = T.small, color = K.sub, modifier = Modifier.padding(top = 8.dp))
    SwitchRowCompact("Her seferinde haber ver", "Kapalıysa bir kez çalar ve kapanır", repeat) { repeat = it }
    Spacer(Modifier.height(8.dp))
    Pill(if (ex == null) "Alarmı kur" else "Kaydet", Modifier.fillMaxWidth()) {
        if (!(value > 0)) { vm.say("Bir değer yaz"); return@Pill }
        val a = Alarm(ex?.id ?: newId(), targetId, type, value, repeat, true)
        vm.update { st -> st.copy(alarms = if (ex != null) st.alarms.map { if (it.id == a.id) a else it } else st.alarms + a, astate = st.astate + (a.id to AlarmState())) }
        vm.askNotif = true; tick(true); vm.sheet = null
        vm.say(if (ex == null) "Alarm kuruldu" else "Alarm kaydedildi")
    }
    if (ex != null) {
        Spacer(Modifier.height(10.dp))
        Pill("Alarmı sil", Modifier.fillMaxWidth(), primary = false) {
            vm.update { st -> st.copy(alarms = st.alarms.filter { it.id != ex.id }, astate = st.astate - ex.id) }
            vm.sheet = null; vm.say("Alarm silindi")
        }
    }
}

@Composable
private fun SwitchRowCompact(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Box(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(K.elev)) { SwitchRow(title, sub, on, onChange) }
}

private fun r5(v: Double) = if (v == 0.0) 0.0 else java.math.BigDecimal(v).round(java.math.MathContext(5)).toDouble()
private fun stepOf(v: Double, debt: Boolean): Double {
    if (debt) return 1000.0
    val a = abs(v)
    return when { a >= 1000 -> 10.0; a >= 100 -> 1.0; a >= 10 -> 0.1; a >= 1 -> 0.01; else -> 0.0001 }
}
private fun show(v: Double, type: String, debt: Boolean) = when {
    type == "chg" -> fmt(v, 1)
    debt -> fmt(v, 0)
    else -> fmt(v)
}

/* ---------- altın borcu ---------- */
private val UNIT_ITEMS = UNITS.map { (k, u) -> k to u.label }
private val KARAT_ITEMS = listOf(24, 22, 18, 14).map { "$it" to "$it ayar" }

@Composable
private fun ColumnScope.DebtSheet(vm: Vm, id: String?) {
    val ex = vm.s.debts.find { it.id == id }
    var who by remember { mutableStateOf(ex?.who ?: "") }
    var date by remember { mutableStateOf(ex?.date ?: today()) }
    var unit by remember { mutableStateOf(ex?.unit ?: "g") }
    var karat by remember { mutableStateOf(ex?.karat ?: 22) }
    var qty by remember { mutableStateOf(ex?.qty?.let { fmt(it, if (it % 1.0 == 0.0) 0 else 2) } ?: "") }
    var recv by remember { mutableStateOf(ex?.recv?.let { fmt(it, 0) } ?: "") }
    var prem by remember { mutableStateOf(fmt(ex?.premPct() ?: PREM_DEF, 1)) }
    var note by remember { mutableStateOf(ex?.note ?: "") }
    var sure by remember { mutableStateOf(false) }
    val tick = haptic()
    val g = vm.q[GOLD.id]?.v
    LaunchedEffect(Unit) { if (g == null) vm.refresh() }

    Title(if (ex == null) "Altın borcu ekle" else "Borcu düzenle")
    Label("Kimden aldın"); Field(who, { who = it.take(40) }, Modifier.fillMaxWidth(), hint = "İsim (isteğe bağlı)")
    Spacer(Modifier.height(12.dp))
    Label("Tarih"); DateField(date) { date = it }
    Spacer(Modifier.height(12.dp))
    Label("Altın")
    Seg(UNIT_ITEMS, unit) { unit = it; tick(false) }
    Field(qty, { qty = it }, Modifier.fillMaxWidth(), hint = "31,25", number = true, suffix = if (unit == "g") "gr" else "adet")
    if (unit == "g") { Spacer(Modifier.height(10.dp)); Seg(KARAT_ITEMS, "$karat") { karat = it.toInt(); tick(false) } }
    Spacer(Modifier.height(12.dp))
    Label("Sana gönderilen para"); Field(recv, { recv = it }, Modifier.fillMaxWidth(), hint = "200.000", number = true, suffix = "TL")
    Spacer(Modifier.height(12.dp))
    Label("Kuyumcu farkı (işçilik dahil satış fiyatı, saf altına göre)"); Field(prem, { prem = it }, Modifier.fillMaxWidth(), hint = fmt(PREM_DEF, 0), number = true, suffix = "%")
    Spacer(Modifier.height(12.dp))
    Label("Not"); Field(note, { note = it.take(80) }, Modifier.fillMaxWidth(), hint = "İsteğe bağlı")

    val q = parseNum(qty) ?: 0.0
    val r = parseNum(recv) ?: 0.0
    val pm = 1 + (parseNum(prem)?.coerceIn(0.0, 30.0) ?: PREM_DEF) / 100
    if (q > 0) {
        val has = hasGrams(q, unit, karat)
        val rows = mutableListOf("Saf altın karşılığı" to "${fmt(has, 3)} gr")
        if (r > 0) {
            val grams = if (unit == "g") q else q * (UNITS[unit]?.g ?: 1.0)
            rows += "O gün gram fiyatı (${if (unit == "g") karat else 22} ayar)" to tl(r / grams)
            rows += "24 ayar karşılığı" to tl(r / has)
        }
        if (g != null) {
            rows += "Saf altın fiyatıyla" to tl(has * g)
            if (r > 0) { val df = has * g * pm - r; rows += "Fark" to "${if (df >= 0) "+" else "−"}${tl(abs(df))} (%${fmt(abs(df) / r * 100, 2)})" }
        }
        ResBox(rows, g?.let { "Bugün, kuyumcu fiyatıyla" to tl(has * it * pm) })
    } else Spacer(Modifier.height(12.dp))

    Pill(if (ex == null) "Borcu ekle" else "Kaydet", Modifier.fillMaxWidth()) {
        if (!(q > 0)) { vm.say("Altın miktarını yaz"); return@Pill }
        val d = (ex ?: Debt(id = newId(), date = date)).copy(
            who = who.trim().ifEmpty { null }, date = date, qty = q, unit = unit, karat = if (unit == "g") karat else 22,
            recv = r.takeIf { it > 0 }, note = note.trim().ifEmpty { null },
            prem = parseNum(prem)?.coerceIn(0.0, 30.0) ?: PREM_DEF,
        )
        vm.update { st -> st.copy(debts = if (ex != null) st.debts.map { if (it.id == d.id) d else it } else listOf(d) + st.debts) }
        tick(true); vm.sheet = null; vm.refresh()
        vm.say(if (ex == null) "Borç eklendi" else "Borç kaydedildi")
    }
    if (ex != null) {
        Spacer(Modifier.height(10.dp))
        LaunchedEffect(sure) { if (sure) { kotlinx.coroutines.delay(3000); sure = false } }
        Pill(if (sure) "Silmek için tekrar dokun" else "Bu borcu sil", Modifier.fillMaxWidth(), primary = false) {
            if (!sure) { sure = true; tick(true); return@Pill }
            vm.update { st -> st.copy(debts = st.debts.filter { it.id != ex.id }, alarms = st.alarms.filter { it.pair != "debt:${ex.id}" }) }
            vm.sheet = null; vm.back(); vm.say("Borç silindi")
        }
    }
}

/* ---------- ödeme ---------- */
@Composable
private fun ColumnScope.PaySheet(vm: Vm, debtId: String) {
    val d = vm.s.debts.find { it.id == debtId } ?: return
    var kind by remember { mutableStateOf("gold") }
    var date by remember { mutableStateOf(today()) }
    var unit by remember { mutableStateOf("g") }
    var karat by remember { mutableStateOf(d.k()) }
    var qty by remember { mutableStateOf("") }
    var amt by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var loadingPrice by remember { mutableStateOf(false) }
    val tick = haptic()
    LaunchedEffect(kind, date) {
        if (kind == "tl") { loadingPrice = true; price = vm.goldOn(date)?.let { fmt(it, 2) } ?: price; loadingPrice = false }
    }
    Title("Ödeme ekle")
    Seg(listOf("gold" to "Altın verdim", "tl" to "Para verdim"), kind) { kind = it; tick(false) }
    Label("Tarih"); DateField(date) { date = it }
    Spacer(Modifier.height(12.dp))
    if (kind == "gold") {
        Seg(UNIT_ITEMS, unit) { unit = it; tick(false) }
        Field(qty, { qty = it }, Modifier.fillMaxWidth(), hint = "10", number = true, suffix = if (unit == "g") "gr" else "adet")
        if (unit == "g") { Spacer(Modifier.height(10.dp)); Seg(KARAT_ITEMS, "$karat") { karat = it.toInt(); tick(false) } }
    } else {
        Field(amt, { amt = it }, Modifier.fillMaxWidth(), hint = "50.000", number = true, suffix = "TL")
        Spacer(Modifier.height(12.dp))
        Label("O gün 24 ayar gram fiyatı (saf altın, kuyumcu farkı %${fmt(d.premPct(), 1)} ayrıca eklenir)")
        Field(price, { price = it }, Modifier.fillMaxWidth(), hint = if (loadingPrice) "Yükleniyor" else "Elle yaz", number = true, suffix = "TL")
    }
    val has = if (kind == "gold") (parseNum(qty) ?: 0.0).let { if (it > 0) hasGrams(it, unit, karat) else 0.0 }
    else { val a = parseNum(amt) ?: 0.0; val p = parseNum(price) ?: 0.0; if (a > 0 && p > 0) a / (p * d.premOf()) else 0.0 }
    if (has > 0) ResBox(listOf("Düşülecek saf altın" to "${fmt(has, 3)} gr"), "Kalan borç" to "${fmt(max(0.0, d.remaining() - has), 3)} gr")
    else Spacer(Modifier.height(12.dp))
    Pill("Ödemeyi kaydet", Modifier.fillMaxWidth()) {
        if (!(has > 0)) { vm.say(if (kind == "gold") "Altın miktarını yaz" else "Tutarı ve gram fiyatını yaz"); return@Pill }
        val p = if (kind == "gold") Payment(newId(), date, "gold", qty = parseNum(qty), unit = unit, karat = if (unit == "g") karat else 22, has = has)
        else Payment(newId(), date, "tl", tl = parseNum(amt), price = parseNum(price), has = has)
        vm.update { st -> st.copy(debts = st.debts.map { if (it.id == debtId) it.copy(payments = (it.payments + p).sortedBy { x -> x.date }) else it }) }
        tick(true); vm.sheet = null; vm.say("Ödeme kaydedildi")
    }
}

/* ---------- kuyumcu farkı ---------- */
@Composable
private fun ColumnScope.PremSheet(vm: Vm, debtId: String) {
    val d = vm.s.debts.find { it.id == debtId } ?: return
    val g = vm.q[GOLD.id]?.v
    val k = d.k()
    val base = g?.let { it * (KARAT[k] ?: 0.916) }
    var price by remember { mutableStateOf("") }
    var p by remember { mutableStateOf(fmt(d.premPct(), 2)) }
    Title("Kuyumcu farkı", "Kuyumcunun $k ayar gram satış fiyatını yazarsan farkı ben hesaplarım. Ya da yüzdeyi doğrudan yaz.")
    Label("Kuyumcunun bugünkü $k ayar gram satış fiyatı")
    Field(price, { v -> price = v; val pr = parseNum(v); if (base != null && pr != null && pr > 0) p = fmt(max(0.0, (pr / base - 1) * 100), 2) },
        Modifier.fillMaxWidth(), hint = base?.let { fmt(it * d.premOf(), 2) } ?: "", number = true, suffix = "TL")
    Spacer(Modifier.height(12.dp))
    Label("Kuyumcu farkı"); Field(p, { p = it }, Modifier.fillMaxWidth(), number = true, suffix = "%")
    val pc = max(0.0, parseNum(p) ?: 0.0)
    if (g != null && base != null) ResBox(listOf("$k ayar gram (saf)" to tl(base)), "Borç kuyumcu fiyatıyla" to tl(d.remaining() * g * (1 + pc / 100)))
    else Spacer(Modifier.height(12.dp))
    Pill("Kaydet", Modifier.fillMaxWidth()) {
        val v = min(30.0, pc)
        vm.update { st -> st.copy(debts = st.debts.map { if (it.id == debtId) it.copy(prem = v) else it }) }
        vm.sheet = null; vm.say("Kuyumcu farkı %${fmt(v, 2)} olarak kaydedildi")
    }
}
