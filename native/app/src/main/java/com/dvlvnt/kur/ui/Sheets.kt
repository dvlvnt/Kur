package com.dvlvnt.kur.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.dvlvnt.kur.data.remTxt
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
                is Sheet.LotS -> LotSheet(vm, sh.id)
                is Sheet.SendS -> SendSheet(vm, sh.id)
                Sheet.Sal -> SalarySheet(vm)
                Sheet.Jew -> JewSheet(vm)
                is Sheet.PlanS -> PlanSheet(vm, sh.debtId)
                is Sheet.Note -> NoteSheet(vm, sh.pair)
                Sheet.Fee -> FeeSheet(vm)
                is Sheet.ShareS -> ShareSheet(vm, sh.debtId)
            }
        }
    }
}

@Composable
fun Title(t: String, sub: String? = null) {
    Text(t, style = T.h2, color = K.text, modifier = Modifier.padding(top = 4.dp, bottom = if (sub == null) 16.dp else 4.dp))
    if (sub != null) Text(sub, style = T.small, color = K.sub, modifier = Modifier.padding(bottom = 16.dp))
}

@Composable
fun ResBox(rows: List<Pair<String, String>>, big: Pair<String, String>? = null) {
    if (rows.isEmpty() && big == null) return
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp).clip(RoundedCornerShape(8.dp)).background(K.elev).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { (a, b) -> Row { Text(a, style = T.small, color = K.sub, modifier = Modifier.weight(1f)); Text(b, style = T.smallB, color = K.text) } }
        big?.let { (a, b) -> Row(verticalAlignment = Alignment.CenterVertically) { Text(a, style = T.body, color = K.sub, modifier = Modifier.weight(1f)); Text(b, style = T.h3, color = K.text) } }
    }
}

@Composable
fun Seg(items: List<Pair<String, String>>, sel: String, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (id, l) -> Chip(l, id == sel) { onPick(id) } }
    }
}

@Composable
fun DateField(value: String, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    val d = runCatching { LocalDate.parse(value) }.getOrDefault(LocalDate.now())
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(K.elev).clickable {
            DatePickerDialog(ctx, { _, y, m, day -> onPick(LocalDate.of(y, m + 1, day).toString()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
        }.padding(horizontal = 14.dp, vertical = 12.dp),
    ) { Text(dateTxt(value), style = T.body, color = K.text) }
}

/* ---------- kur ekle ---------- */
private val QUICK = listOf("TRY", "EUR", "USD", "PLN")

@Composable
private fun ColumnScope.AddPairSheet(vm: Vm) {
    var b by remember { mutableStateOf<String?>(null) }
    var q by remember { mutableStateOf("TRY") }
    val tick = haptic()
    if (b == null) {
        Title("Kur ekle", "1 / 2 · Neyi izlemek istiyorsun?")
        CurList("") { c -> tick(false); b = c; if (q == c) q = if (c == "TRY") "EUR" else "TRY" }
        return
    }
    val base = b!!
    Row(verticalAlignment = Alignment.CenterVertically) {
        Flag(base, 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(CURRENCIES[base] ?: base, style = T.h2, color = K.text)
            Text("2 / 2 · Neye göre gösterilsin?", style = T.small, color = K.sub)
        }
        Text("Değiştir", style = T.smallB, color = K.accent, modifier = Modifier.clip(K.pill).clickable { b = null }.padding(8.dp))
    }
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QUICK.filter { it != base }.forEach { c ->
            val sel = q == c
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (sel) K.accent.copy(alpha = 0.16f) else K.elev)
                    .then(if (sel) Modifier.border(1.5.dp, K.accent, RoundedCornerShape(8.dp)) else Modifier)
                    .clickable { tick(false); q = c }.padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Flag(c, 30.dp)
                Text(code(c), style = T.smallB, color = if (sel) K.text else K.sub, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
    var more by remember { mutableStateOf(false) }
    if (q !in QUICK) Text("Seçili: ${CURRENCIES[q] ?: q}", style = T.smallB, color = K.accent, modifier = Modifier.padding(top = 10.dp))
    Text(if (more) "Listeyi kapat" else "Başka para birimi", style = T.smallB, color = K.sub, modifier = Modifier.padding(top = 10.dp).clip(K.pill).clickable { more = !more }.padding(8.dp))
    if (more) CurList(q) { c -> if (c != base) { q = c; more = false } }
    val preview = vm.q["$base/$q"]?.v
    Spacer(Modifier.height(10.dp))
    Pill("${code(base)}/${code(q)} ekle", Modifier.fillMaxWidth()) { vm.addPair(base, q); vm.sheet = null; vm.say("${code(base)}/${code(q)} listeye eklendi") }
    if (preview != null) Text("Şu an 1 ${code(base)} = ${fmt(preview)} ${code(q)}", style = T.small, color = K.sub, modifier = Modifier.padding(top = 8.dp))
}

@Composable
fun CurList(sel: String, onPick: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        CURRENCIES.forEach { (c, name) ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(if (c == sel) K.elev else K.surface).clickable { onPick(c) }.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Flag(c, 36.dp)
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
    var name by remember { mutableStateOf(ex?.name ?: "") }
    var loud by remember { mutableStateOf(ex?.loud ?: false) }
    val ctx = LocalContext.current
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
    Spacer(Modifier.height(14.dp))
    Label("Alarm adı")
    Field(name, { name = it.take(40) }, Modifier.fillMaxWidth(), hint = "Örneğin: Euro bozdurma zamanı")
    SwitchRowCompact("Tam ekran alarm", "Çalar saat gibi ekranı açar ve kapatana kadar çalar", loud) { on ->
        loud = on
        if (on && android.os.Build.VERSION.SDK_INT >= 34) {
            val nm = ctx.getSystemService(android.app.NotificationManager::class.java)
            if (!nm.canUseFullScreenIntent()) {
                vm.say("Tam ekran izni ver: açılan ayarda Kur N'yi aç")
                runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, android.net.Uri.parse("package:" + ctx.packageName))) }
            }
        }
    }
    SwitchRowCompact("Her seferinde haber ver", "Kapalıysa bir kez çalar ve kapanır", repeat) { repeat = it }
    Spacer(Modifier.height(8.dp))
    Pill(if (ex == null) "Alarmı kur" else "Kaydet", Modifier.fillMaxWidth()) {
        if (!(value > 0)) { vm.say("Bir değer yaz"); return@Pill }
        val a = Alarm(ex?.id ?: newId(), targetId, type, value, repeat, true, name.trim().ifEmpty { null }, loud)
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
fun SwitchRowCompact(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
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
    var cur by remember { mutableStateOf(ex?.cur) } // null = altın
    var who by remember { mutableStateOf(ex?.who ?: "") }
    var date by remember { mutableStateOf(ex?.date ?: today()) }
    var unit by remember { mutableStateOf(ex?.unit ?: "g") }
    var karat by remember { mutableStateOf(ex?.karat ?: 22) }
    var qty by remember { mutableStateOf(ex?.qty?.let { fmt(it, if (it % 1.0 == 0.0) 0 else 2) } ?: "") }
    var recv by remember { mutableStateOf(ex?.recv?.let { fmt(it, 0) } ?: "") }
    var prem by remember { mutableStateOf(fmt(ex?.premPct() ?: PREM_DEF, 1)) }
    var note by remember { mutableStateOf(ex?.note ?: "") }
    var sure by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    val tick = haptic()
    val g = vm.q[GOLD.id]?.v
    val c = cur
    val rate = when { c == null -> null; c == "TRY" -> 1.0; else -> vm.q["$c/TRY"]?.v }
    LaunchedEffect(c) { if (c == null && g == null) vm.refresh(); if (c != null && c != "TRY" && rate == null) vm.ensure(CurPairOf(c, "TRY")) }

    Title(if (ex == null) "Borç ekle" else "Borcu düzenle")
    Label("Ne olarak aldın?")
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOf<String?>(null) + listOf("TRY", "EUR", "USD", "PLN")).forEach { k ->
            val sel = c == k
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (sel) K.accent.copy(alpha = 0.16f) else K.elev)
                    .then(if (sel) Modifier.border(1.5.dp, K.accent, RoundedCornerShape(8.dp)) else Modifier)
                    .clickable { tick(false); cur = k }.padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Flag(k ?: "XAUG", 28.dp)
                Text(if (k == null) "Altın" else code(k), style = T.tiny, color = if (sel) K.text else K.sub, modifier = Modifier.padding(top = 5.dp))
            }
        }
    }
    if (c != null && c !in listOf("TRY", "EUR", "USD", "PLN")) Text("Seçili: ${CURRENCIES[c] ?: c}", style = T.smallB, color = K.accent)
    Text(if (more) "Listeyi kapat" else "Başka para birimi", style = T.smallB, color = K.sub, modifier = Modifier.clip(K.pill).clickable { more = !more }.padding(8.dp))
    if (more) CurList(c ?: "") { k -> cur = if (k == "XAUG") null else k; more = false }
    Spacer(Modifier.height(8.dp))
    Label("Kimden aldın"); Field(who, { who = it.take(40) }, Modifier.fillMaxWidth(), hint = "İsim (isteğe bağlı)")
    Spacer(Modifier.height(12.dp))
    Label("Tarih"); DateField(date) { date = it }
    Spacer(Modifier.height(12.dp))
    if (c == null) {
        Label("Altın")
        Seg(UNIT_ITEMS, unit) { unit = it; tick(false) }
        Field(qty, { qty = it }, Modifier.fillMaxWidth(), hint = "31,25", number = true, suffix = if (unit == "g") "gr" else "adet")
        if (unit == "g") { Spacer(Modifier.height(10.dp)); Seg(KARAT_ITEMS, "$karat") { karat = it.toInt(); tick(false) } }
        Spacer(Modifier.height(12.dp))
        Label("Sana gönderilen para"); Field(recv, { recv = it }, Modifier.fillMaxWidth(), hint = "200.000", number = true, suffix = "TL")
        Spacer(Modifier.height(12.dp))
        Label("Kuyumcu farkı (işçilik dahil satış fiyatı, saf altına göre)"); Field(prem, { prem = it }, Modifier.fillMaxWidth(), hint = fmt(PREM_DEF, 0), number = true, suffix = "%")
    } else {
        Label("Tutar"); Field(qty, { qty = it }, Modifier.fillMaxWidth(), hint = "1.000", number = true, suffix = code(c))
    }
    Spacer(Modifier.height(12.dp))
    Label("Not"); Field(note, { note = it.take(80) }, Modifier.fillMaxWidth(), hint = "İsteğe bağlı")

    val q = parseNum(qty) ?: 0.0
    val r = parseNum(recv) ?: 0.0
    val pm = 1 + (parseNum(prem)?.coerceIn(0.0, 30.0) ?: PREM_DEF) / 100
    if (q > 0 && c == null) {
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
    } else if (q > 0 && rate != null && c != "TRY") {
        ResBox(listOf("1 ${code(c!!)}" to "${fmt(rate)} TL"), "Bugünkü TL karşılığı" to tl(q * rate))
    } else Spacer(Modifier.height(12.dp))

    Pill(if (ex == null) "Borcu ekle" else "Kaydet", Modifier.fillMaxWidth()) {
        if (!(q > 0)) { vm.say(if (c == null) "Altın miktarını yaz" else "Tutarı yaz"); return@Pill }
        val d = (ex ?: Debt(id = newId(), date = date)).copy(
            who = who.trim().ifEmpty { null }, date = date, qty = q, cur = c,
            unit = if (c == null) unit else "g", karat = if (c == null && unit == "g") karat else 22,
            recv = if (c == null) r.takeIf { it > 0 } else null, note = note.trim().ifEmpty { null },
            prem = if (c == null) parseNum(prem)?.coerceIn(0.0, 30.0) ?: PREM_DEF else null,
            p0 = if (ex != null && ex.date == date && ex.cur == c) ex.p0 else null,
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

fun CurPairOf(b: String, q: String) = com.dvlvnt.kur.data.CurPair("$b/$q", b, q)

/* ---------- ödeme ---------- */
@Composable
private fun ColumnScope.PaySheet(vm: Vm, debtId: String) {
    val d = vm.s.debts.find { it.id == debtId } ?: return
    val gold = d.cur == null
    val dc = d.cur ?: "TRY"
    var kind by remember { mutableStateOf(if (gold) "gold" else "cur") }
    var date by remember { mutableStateOf(today()) }
    var unit by remember { mutableStateOf("g") }
    var karat by remember { mutableStateOf(d.k()) }
    var qty by remember { mutableStateOf("") }
    var amt by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var loadingPrice by remember { mutableStateOf(false) }
    val tick = haptic()
    LaunchedEffect(kind, date) {
        if (kind == "tl") {
            loadingPrice = true
            price = (if (gold) vm.goldOn(date) else vm.rateOn(CurPairOf(dc, "TRY"), date))?.let { fmt(it, if (gold) 2 else 4) } ?: price
            loadingPrice = false
        }
    }
    Title("Ödeme ekle", "Kalan: ${d.remTxt()}")
    val kinds = if (gold) listOf("gold" to "Altın verdim", "tl" to "Para verdim") else if (dc == "TRY") listOf("cur" to "TL verdim") else listOf("cur" to "${code(dc)} verdim", "tl" to "TL verdim")
    if (kinds.size > 1) Seg(kinds, kind) { kind = it; tick(false) }
    Label("Tarih"); DateField(date) { date = it }
    Spacer(Modifier.height(12.dp))
    when (kind) {
        "gold" -> {
            Seg(UNIT_ITEMS, unit) { unit = it; tick(false) }
            Field(qty, { qty = it }, Modifier.fillMaxWidth(), hint = "10", number = true, suffix = if (unit == "g") "gr" else "adet")
            if (unit == "g") { Spacer(Modifier.height(10.dp)); Seg(KARAT_ITEMS, "$karat") { karat = it.toInt(); tick(false) } }
        }
        "cur" -> Field(qty, { qty = it }, Modifier.fillMaxWidth(), hint = "100", number = true, suffix = code(dc))
        else -> {
            Field(amt, { amt = it }, Modifier.fillMaxWidth(), hint = "50.000", number = true, suffix = "TL")
            Spacer(Modifier.height(12.dp))
            Label(if (gold) "O gün 24 ayar gram fiyatı (saf altın, kuyumcu farkı %${fmt(d.premPct(), 1)} ayrıca eklenir)" else "O gün 1 ${code(dc)} kaç TL")
            Field(price, { price = it }, Modifier.fillMaxWidth(), hint = if (loadingPrice) "Yükleniyor" else "Elle yaz", number = true, suffix = "TL")
        }
    }
    val has = when (kind) {
        "gold" -> (parseNum(qty) ?: 0.0).let { if (it > 0) hasGrams(it, unit, karat) else 0.0 }
        "cur" -> parseNum(qty) ?: 0.0
        else -> { val a = parseNum(amt) ?: 0.0; val p = parseNum(price) ?: 0.0; if (a > 0 && p > 0) a / (p * (if (gold) d.premOf() else 1.0)) else 0.0 }
    }
    val u = if (gold) "gr" else code(dc)
    if (has > 0) ResBox(listOf((if (gold) "Düşülecek saf altın" else "Düşülecek") to "${fmt(has, if (gold) 3 else 2)} $u"), "Kalan borç" to "${fmt(max(0.0, d.remaining() - has), if (gold) 3 else 2)} $u")
    else Spacer(Modifier.height(12.dp))
    Pill("Ödemeyi kaydet", Modifier.fillMaxWidth()) {
        if (!(has > 0)) { vm.say(if (kind == "tl") "Tutarı ve kuru yaz" else "Miktarı yaz"); return@Pill }
        val p = when (kind) {
            "gold" -> Payment(newId(), date, "gold", qty = parseNum(qty), unit = unit, karat = if (unit == "g") karat else 22, has = has)
            "cur" -> Payment(newId(), date, "cur", qty = parseNum(qty), has = has)
            else -> Payment(newId(), date, "tl", tl = parseNum(amt), price = parseNum(price), has = has)
        }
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

@Composable
private fun ColumnScope.ShareSheet(vm: Vm, debtId: String) {
    val d = vm.s.debts.find { it.id == debtId } ?: return
    val ctx = LocalContext.current
    val info = debtShareInfo(d, vm.q)
    Title("Borç durumunu paylaş", "WhatsApp'ta resim, belge ya da yazı olarak gider")
    listOf(
        Triple("Resim", "Güzel bir kart, sohbette direkt görünür", "png"),
        Triple("PDF", "Belge olarak, saklamak ve yazdırmak için", "pdf"),
        Triple("Yazı", "Kısa mesaj", "txt"),
    ).forEach { (t, sub, k) ->
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(8.dp)).background(K.elev).clickable {
                vm.sheet = null
                runCatching { when (k) { "png" -> sharePng(ctx, info); "pdf" -> sharePdf(ctx, info); else -> shareText(ctx, info) } }
                    .onFailure { vm.say("Paylaşılamadı") }
            }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(t, style = T.bodyB, color = K.text)
                Text(sub, style = T.small, color = K.sub)
            }
        }
    }
}
