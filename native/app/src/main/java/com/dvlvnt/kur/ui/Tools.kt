package com.dvlvnt.kur.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.dvlvnt.kur.data.*
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max

/* ---------- ortak ---------- */
private val QUICK_C = listOf("TRY", "EUR", "USD", "PLN", "XAUG")

/** Hızlı para seçimi: bayraklı kutular + tam liste */
@Composable
fun CurPicker(sel: String, items: List<String> = QUICK_C, onPick: (String) -> Unit) {
    var more by remember { mutableStateOf(false) }
    val tick = haptic()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { c ->
            val on = sel == c
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (on) K.accent.copy(alpha = 0.16f) else K.elev)
                    .then(if (on) Modifier.border(1.5.dp, K.accent, RoundedCornerShape(8.dp)) else Modifier)
                    .clickable { tick(false); onPick(c) }.padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Flag(c, 26.dp)
                Text(code(c), style = T.tiny, color = if (on) K.text else K.sub, modifier = Modifier.padding(top = 5.dp), maxLines = 1)
            }
        }
    }
    if (sel !in items) Text("Seçili: ${curName(sel)}", style = T.smallB, color = K.accent, modifier = Modifier.padding(top = 8.dp))
    Text(if (more) "Listeyi kapat" else "Başka para birimi", style = T.smallB, color = K.sub, modifier = Modifier.padding(top = 4.dp).clip(K.pill).clickable { more = !more }.padding(8.dp))
    if (more) CurList(sel) { onPick(it); more = false }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(K.surface).border(1.dp, K.hi, RoundedCornerShape(10.dp)).padding(16.dp), content = content)
}

@Composable
private fun DelBtn(onDelete: () -> Unit) {
    var sure by remember { mutableStateOf(false) }
    LaunchedEffect(sure) { if (sure) { delay(2500); sure = false } }
    val tick = haptic()
    IconBtn(Icons.Rounded.Delete, "Sil", tint = if (sure) K.down else K.sub) { if (!sure) { sure = true; tick(true) } else onDelete() }
}

private fun tl0(v: Double) = fmt(v, 0) + " TL"
private fun signed(v: Double, d: Int = 0) = (if (v >= 0) "+" else "−") + fmt(abs(v), d)

@Composable
fun ToolScreen(vm: Vm, id: String) {
    when (id) {
        "hold" -> HoldScreen(vm)
        "sends" -> SendsScreen(vm)
        "salary" -> SalaryScreen(vm)
        "cmp" -> CompareScreen(vm)
        "jew" -> JewScreen(vm)
    }
}

/* ================= birikim ================= */
@Composable
private fun HoldScreen(vm: Vm) {
    val h = vm.s.hold
    val rows = h.rows(vm.q)
    val total = if (rows.all { it.value != null }) rows.sumOf { it.value!! } else null
    val cost = rows.sumOf { it.cost }
    LaunchedEffect(h.lots.size) { vm.refresh() }
    Column(Modifier.fillMaxSize().background(K.bg).verticalScroll(rememberScrollState())) {
        TopBar("Birikim", "Elindeki paranın ve altının bugünkü değeri", onBack = { vm.back() }) {
            IconBtn(Icons.Rounded.Add, "Ekle") { vm.sheet = Sheet.LotS(null) }
        }
        Panel {
            Text("Toplam değer", style = T.smallB, color = K.sub)
            RollNumber(total, T.hero, decimals = 0, suffix = " ${code(h.base)}", secret = true)
            if (cost > 0 && total != null) {
                val pl = total - cost
                Text("${signed(pl)} ${code(h.base)} (${pct(pl / cost * 100)}) · ödediğin ${fmt(cost, 0)} ${code(h.base)}", style = T.bodyB, color = if (pl >= 0) K.up else K.down, modifier = Modifier.padding(top = 4.dp))
            }
        }
        if (h.lots.isEmpty()) {
            Text("Elindeki Euro, Zloti, Dolar ya da altını ekle. Bugünkü TL değerini ve kâr/zararını hesaplarım.", style = T.body, color = K.sub, modifier = Modifier.padding(16.dp))
            Box(Modifier.padding(horizontal = 16.dp)) { Pill("Birikim ekle") { vm.sheet = Sheet.LotS(null) } }
        }
        if (rows.isNotEmpty()) SectionHead("Dağılım")
        rows.forEach { r ->
            val share = if (total != null && total > 0 && r.value != null) r.value / total else 0.0
            Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Flag(r.cur, 34.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (r.cur == "XAUG") "${fmt(r.amt, 2)} gr saf altın" else "${fmt(r.amt, 2)} ${code(r.cur)}", style = T.bodyB, color = K.text)
                    Box(Modifier.padding(top = 6.dp).fillMaxWidth(0.9f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(K.elev)) {
                        Box(Modifier.fillMaxWidth(share.toFloat().coerceIn(0f, 1f)).height(4.dp).background(K.accent))
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(hv(r.value?.let { tl0(it) } ?: "-"), style = T.num, color = K.text)
                    if (r.cost > 0 && r.value != null) Text(pct((r.value - r.cost) / r.cost * 100), style = T.small, color = if (r.value >= r.cost) K.up else K.down)
                }
            }
        }
        if (h.lots.isNotEmpty()) SectionHead("Hareketler", "Ekle") { vm.sheet = Sheet.LotS(null) }
        h.lots.sortedByDescending { it.date ?: "" }.forEach { l ->
            Row(Modifier.fillMaxWidth().clickable { vm.sheet = Sheet.LotS(l.id) }.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text((if (l.kind == "sell") "Sattım · " else "Aldım · ") + l.txt(), style = T.bodyB, color = K.text)
                    Text(listOfNotNull(l.date?.let { dateTxt(it) }, l.cost?.let { "ödenen ${tl0(it)}" }, l.note).joinToString(" · "), style = T.small, color = K.sub, maxLines = 1)
                }
                DelBtn { vm.update { st -> st.copy(hold = st.hold.copy(lots = st.hold.lots.filter { it.id != l.id })) } }
            }
        }
        Spacer(Modifier.navigationBarsPadding().height(32.dp))
    }
}

@Composable
fun ColumnScope.LotSheet(vm: Vm, id: String?) {
    val ex = vm.s.hold.lots.find { it.id == id }
    var kind by remember { mutableStateOf(ex?.kind ?: "buy") }
    var cur by remember { mutableStateOf(ex?.cur ?: "EUR") }
    var qty by remember { mutableStateOf((ex?.qty ?: ex?.amt)?.let { fmt(it, 2) } ?: "") }
    var unit by remember { mutableStateOf(ex?.unit ?: "g") }
    var karat by remember { mutableStateOf(ex?.karat ?: 24) }
    var cost by remember { mutableStateOf(ex?.cost?.let { fmt(it, 0) } ?: "") }
    var date by remember { mutableStateOf(ex?.date ?: today()) }
    var note by remember { mutableStateOf(ex?.note ?: "") }
    val gold = cur == "XAUG"
    Title(if (ex == null) "Birikim ekle" else "Düzenle")
    Seg(listOf("buy" to "Aldım / elimde var", "sell" to "Sattım / harcadım"), kind) { kind = it }
    CurPicker(cur) { cur = it }
    Spacer(Modifier.height(12.dp))
    if (gold) {
        Seg(listOf("g" to "Gram", "ceyrek" to "Çeyrek", "yarim" to "Yarım", "tam" to "Tam", "ata" to "Ata"), unit) { unit = it }
        Field(qty, { qty = it }, Modifier.fillMaxWidth(), hint = "10", number = true, suffix = if (unit == "g") "gr" else "adet")
        if (unit == "g") { Spacer(Modifier.height(10.dp)); Seg(listOf(24, 22, 18, 14).map { "$it" to "$it ayar" }, "$karat") { karat = it.toInt() } }
    } else Field(qty, { qty = it }, Modifier.fillMaxWidth(), hint = "1.000", number = true, suffix = code(cur))
    if (kind == "buy") {
        Spacer(Modifier.height(12.dp))
        Label("Kaç TL ödedin (kâr/zarar için, isteğe bağlı)")
        Field(cost, { cost = it }, Modifier.fillMaxWidth(), hint = "50.000", number = true, suffix = "TL")
    }
    Spacer(Modifier.height(12.dp)); Label("Tarih"); DateField(date) { date = it }
    Spacer(Modifier.height(12.dp)); Label("Not"); Field(note, { note = it.take(60) }, Modifier.fillMaxWidth(), hint = "İsteğe bağlı")
    Spacer(Modifier.height(16.dp))
    Pill("Kaydet", Modifier.fillMaxWidth()) {
        val q = parseNum(qty) ?: 0.0
        if (!(q > 0)) { vm.say("Miktarı yaz"); return@Pill }
        val amt = if (gold) hasGrams(q, unit, karat) else q
        val l = Lot(ex?.id ?: newId(), kind, cur, qty = q, unit = if (gold) unit else null, karat = if (gold) karat else null, amt = amt,
            cost = if (kind == "buy") parseNum(cost)?.takeIf { it > 0 } else null, date = date, note = note.trim().ifEmpty { null })
        vm.update { st -> st.copy(hold = st.hold.copy(lots = if (ex != null) st.hold.lots.map { if (it.id == l.id) l else it } else st.hold.lots + l)) }
        vm.sheet = null; vm.refresh(); vm.say("Kaydedildi")
    }
}

/* ================= gönderimler ================= */
@Composable
private fun SendsScreen(vm: Vm) {
    val list = vm.s.sends
    Column(Modifier.fillMaxSize().background(K.bg).verticalScroll(rememberScrollState())) {
        TopBar("Gönderimler", "Gönderdiğin paralar ve kur kaybı", onBack = { vm.back() }) {
            IconBtn(Icons.Rounded.Add, "Ekle") { vm.sheet = Sheet.SendS(null) }
        }
        if (list.isEmpty()) {
            Text("Türkiye'ye ya da başka yere gönderdiğin parayı ekle. Eline geçen tutarı o günkü piyasa kuruyla karşılaştırırım, ne kadar kaybettiğini görürsün.", style = T.body, color = K.sub, modifier = Modifier.padding(16.dp))
            Box(Modifier.padding(horizontal = 16.dp)) { Pill("Gönderim ekle") { vm.sheet = Sheet.SendS(null) } }
        } else {
            val withLoss = list.filter { it.mkt != null && it.recv != null && it.amount > 0 }
            val byTo = withLoss.groupBy { it.to }
            Panel {
                Text("Toplam ${list.size} gönderim", style = T.smallB, color = K.sub)
                list.groupBy { it.from }.forEach { (c, l) -> Text("${fmt(l.sumOf { it.amount }, 0)} ${code(c)} gönderildi", style = T.h3, color = K.text) }
                byTo.forEach { (c, l) ->
                    val loss = l.sumOf { it.mkt!! * it.amount - it.recv!! }
                    Text("Kur ve masraf kaybı: ${fmt(loss, 0)} ${code(c)}", style = T.bodyB, color = if (loss > 0) K.down else K.up, modifier = Modifier.padding(top = 4.dp))
                }
            }
            SectionHead("Liste")
            list.sortedByDescending { it.date }.forEach { x ->
                Row(Modifier.fillMaxWidth().clickable { vm.sheet = Sheet.SendS(x.id) }.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FlagPair(x.from, x.to, 26.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${fmt(x.amount, 2)} ${code(x.from)} → ${x.recv?.let { fmt(it, 2) } ?: "?"} ${code(x.to)}", style = T.bodyB, color = K.text, maxLines = 1)
                        val eff = x.recv?.let { it / x.amount }
                        val loss = if (eff != null && x.mkt != null) (x.mkt - eff) / x.mkt * 100 else null
                        Text(dateTxt(x.date) + (eff?.let { " · kur ${fmt(it)}" } ?: "") + (loss?.let { " · kayıp %${fmt(it, 2)}" } ?: ""), style = T.small, color = K.sub, maxLines = 1)
                    }
                    DelBtn { vm.update { st -> st.copy(sends = st.sends.filter { it.id != x.id }) } }
                }
            }
        }
        Spacer(Modifier.navigationBarsPadding().height(32.dp))
    }
}

@Composable
fun ColumnScope.SendSheet(vm: Vm, id: String?) {
    val ex = vm.s.sends.find { it.id == id }
    var from by remember { mutableStateOf(ex?.from ?: "EUR") }
    var to by remember { mutableStateOf(ex?.to ?: "TRY") }
    var amt by remember { mutableStateOf(ex?.amount?.let { fmt(it, 2) } ?: "") }
    var recv by remember { mutableStateOf(ex?.recv?.let { fmt(it, 2) } ?: "") }
    var fee by remember { mutableStateOf(ex?.fee?.let { fmt(it, 2) } ?: "") }
    var date by remember { mutableStateOf(ex?.date ?: today()) }
    var mkt by remember { mutableStateOf(ex?.mkt) }
    LaunchedEffect(from, to, date) { if (from != to) mkt = vm.rateOn(CurPairOf(from, to), date) }
    Title(if (ex == null) "Gönderim ekle" else "Gönderimi düzenle")
    Label("Gönderdiğin para"); CurPicker(from, listOf("EUR", "PLN", "USD", "TRY")) { from = it }
    Spacer(Modifier.height(10.dp))
    Label("Karşı tarafa geçen para"); CurPicker(to, listOf("TRY", "EUR", "PLN", "USD")) { to = it }
    Spacer(Modifier.height(12.dp)); Label("Tarih"); DateField(date) { date = it }
    Spacer(Modifier.height(12.dp)); Label("Gönderdiğin tutar"); Field(amt, { amt = it }, Modifier.fillMaxWidth(), hint = "500", number = true, suffix = code(from))
    Spacer(Modifier.height(12.dp)); Label("Karşı tarafa geçen tutar"); Field(recv, { recv = it }, Modifier.fillMaxWidth(), hint = "25.000", number = true, suffix = code(to))
    Spacer(Modifier.height(12.dp)); Label("Ödediğin masraf (isteğe bağlı)"); Field(fee, { fee = it }, Modifier.fillMaxWidth(), hint = "0", number = true, suffix = code(from))
    val a = parseNum(amt) ?: 0.0; val r = parseNum(recv) ?: 0.0; val m = mkt
    if (a > 0 && r > 0 && m != null) {
        val fair = a * m; val loss = fair - r
        ResBox(listOf("Piyasa kuru" to fmt(m), "Senin kurun" to fmt(r / a), "Piyasa kuruyla olması gereken" to "${fmt(fair, 2)} ${code(to)}"), "Kayıp" to "${fmt(loss, 2)} ${code(to)} (%${fmt(loss / fair * 100, 2)})")
    } else Spacer(Modifier.height(12.dp))
    Pill("Kaydet", Modifier.fillMaxWidth()) {
        if (!(a > 0)) { vm.say("Gönderdiğin tutarı yaz"); return@Pill }
        val x = Send(ex?.id ?: newId(), date, from, to, a, parseNum(fee)?.takeIf { it > 0 }, r.takeIf { it > 0 }, m)
        vm.update { st -> st.copy(sends = if (ex != null) st.sends.map { if (it.id == x.id) x else it } else (listOf(x) + st.sends).take(300)) }
        vm.sheet = null; vm.say("Gönderim kaydedildi")
    }
}

/* ================= maaş ================= */
@Composable
private fun SalaryScreen(vm: Vm) {
    val sal = vm.s.salary
    var range by rememberSaveable { mutableStateOf("1Y") }
    var pts by remember { mutableStateOf<List<Pt>>(emptyList()) }
    var year by remember { mutableStateOf<List<Pt>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var scrub by remember { mutableStateOf<Pt?>(null) }
    val pair = sal?.takeIf { it.cur != "TRY" }?.let { CurPairOf(it.cur, "TRY") }
    LaunchedEffect(sal, range) { if (pair != null && sal != null) { loading = true; pts = vm.series(pair, range).pts.map { Pt(it.t, it.v * sal.amt) }; loading = false } }
    LaunchedEffect(sal) { if (pair != null && sal != null) { year = vm.series(pair, "1Y").pts.map { Pt(it.t, it.v * sal.amt) }; vm.ensure(pair) } }
    Column(Modifier.fillMaxSize().background(K.bg).verticalScroll(rememberScrollState())) {
        TopBar("Maaşım", "Maaşının bugünkü TL karşılığı", onBack = { vm.back() }) {
            Text(if (sal == null) "Gir" else "Değiştir", style = T.smallB, color = K.accent, modifier = Modifier.clip(K.pill).clickable { vm.sheet = Sheet.Sal }.padding(10.dp))
        }
        if (sal == null) {
            Text("Maaşını Euro, Zloti ya da başka bir para biriminde gir. Bugün kaç TL ettiğini ve aylar içinde nasıl değiştiğini gösteririm.", style = T.body, color = K.sub, modifier = Modifier.padding(16.dp))
            Box(Modifier.padding(horizontal = 16.dp)) { Pill("Maaşımı gir") { vm.sheet = Sheet.Sal } }
        } else {
            val rate = if (sal.cur == "TRY") 1.0 else vm.q["${sal.cur}/TRY"]?.v
            Panel {
                Text("${fmt(sal.amt, 0)} ${code(sal.cur)} maaş, bugün", style = T.smallB, color = K.sub)
                val sc = scrub
                if (sc != null) { Text(tl0(sc.v), style = T.hero, color = K.text); Text(ptTime(sc.t, range), style = T.small, color = K.sub) }
                else RollNumber(rate?.let { it * sal.amt }, T.hero, decimals = 0, suffix = " TL", secret = true)
                Text("Maaş günü her ayın ${sal.day}'i", style = T.small, color = K.sub)
            }
            if (pair != null) {
                Spacer(Modifier.height(12.dp))
                TvChart(pts, loading, "", range, "area", height = 240.dp, decimals = 0) { scrub = it }
                ChartControls(range, listOf("1A", "3A", "1Y", "5Y"), "area", { range = it }) { }
                SectionHead("Aynı maaş geçmişte")
                val now = rate?.let { it * sal.amt }
                listOf(30 to "1 ay önce", 91 to "3 ay önce", 182 to "6 ay önce", 365 to "1 yıl önce").forEach { (d, l) ->
                    val t = System.currentTimeMillis() - d * 86_400_000L
                    val v = year.firstOrNull { it.t >= t }?.v
                    Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp)) {
                        Text(l, style = T.body, color = K.sub, modifier = Modifier.weight(1f))
                        Text(v?.let { tl0(it) } ?: "-", style = T.bodyB, color = K.text)
                        if (v != null && now != null) Text("  " + signed(now - v) + " TL", style = T.smallB, color = if (now >= v) K.up else K.down)
                    }
                }
            }
        }
        Spacer(Modifier.navigationBarsPadding().height(32.dp))
    }
}

@Composable
fun ColumnScope.SalarySheet(vm: Vm) {
    val ex = vm.s.salary
    var cur by remember { mutableStateOf(ex?.cur ?: "EUR") }
    var amt by remember { mutableStateOf(ex?.amt?.let { fmt(it, 0) } ?: "") }
    var day by remember { mutableStateOf("${ex?.day ?: 10}") }
    Title("Maaşım")
    CurPicker(cur, listOf("EUR", "PLN", "USD", "TRY")) { cur = it }
    Spacer(Modifier.height(12.dp)); Label("Aylık net maaş"); Field(amt, { amt = it }, Modifier.fillMaxWidth(), hint = "3.000", number = true, suffix = code(cur))
    Spacer(Modifier.height(12.dp)); Label("Maaş günü"); Field(day, { day = it.filter { c -> c.isDigit() }.take(2) }, Modifier.fillMaxWidth(), hint = "10", number = true)
    Spacer(Modifier.height(16.dp))
    Pill("Kaydet", Modifier.fillMaxWidth()) {
        val a = parseNum(amt) ?: 0.0
        if (!(a > 0)) { vm.say("Maaşı yaz"); return@Pill }
        vm.update { it.copy(salary = Salary(a, cur, (day.toIntOrNull() ?: 10).coerceIn(1, 31))) }
        vm.sheet = null; vm.refresh()
    }
    if (ex != null) { Spacer(Modifier.height(10.dp)); Pill("Maaşı kaldır", Modifier.fillMaxWidth(), primary = false) { vm.update { it.copy(salary = null) }; vm.sheet = null } }
}

/* ================= karşılaştırma ================= */
private val CMP_COLORS = listOf(Color(0xFF2962FF), Color(0xFFF7A600), Color(0xFFE040FB), Color(0xFF00BCD4))

@Composable
private fun CompareScreen(vm: Vm) {
    val sel = vm.s.cmp.filter { id -> vm.s.pairs.any { it.id == id } }.ifEmpty { vm.s.pairs.take(3).map { it.id } }
    var range by rememberSaveable { mutableStateOf("1Y") }
    val data = remember { mutableStateMapOf<String, List<Pt>>() }
    var loading by remember { mutableStateOf(true) }
    val tick = haptic()
    LaunchedEffect(sel, range) {
        loading = true; data.clear()
        sel.forEach { id -> vm.s.pairs.find { it.id == id }?.let { p -> data[id] = vm.series(p, range).pts } }
        loading = false
    }
    Column(Modifier.fillMaxSize().background(K.bg).verticalScroll(rememberScrollState())) {
        TopBar("Karşılaştır", "Kurların yüzde değişimi aynı grafikte", onBack = { vm.back() })
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            vm.s.pairs.forEach { p ->
                val i = sel.indexOf(p.id)
                Row(
                    Modifier.clip(K.pill).background(if (i >= 0) CMP_COLORS[i % 4].copy(alpha = 0.18f) else K.elev)
                        .then(if (i >= 0) Modifier.border(1.dp, CMP_COLORS[i % 4], K.pill) else Modifier)
                        .clickable {
                            tick(false)
                            val n = if (i >= 0) sel - p.id else (sel + p.id).takeLast(4)
                            if (n.isNotEmpty()) vm.update { it.copy(cmp = n) }
                        }.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (i >= 0) { Box(Modifier.size(8.dp).clip(CircleShape).background(CMP_COLORS[i % 4])); Spacer(Modifier.width(6.dp)) }
                    Text(sym(p), style = T.smallB, color = K.text)
                }
            }
        }
        CmpChart(sel.mapIndexed { i, id -> Triple(vm.s.pairs.find { it.id == id }?.let { sym(it) } ?: id, CMP_COLORS[i % 4], data[id].orEmpty()) }, loading)
        ChartControls(range, RANGES.map { it.id }.filter { it != "1G" }, "line", { range = it }) { }
        SectionHead("Sonuç")
        sel.forEachIndexed { i, id ->
            val p = data[id].orEmpty()
            val ch = if (p.size >= 2) (p.last().v - p.first().v) / p.first().v * 100 else null
            Row(Modifier.fillMaxWidth().padding(16.dp, 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(CMP_COLORS[i % 4]))
                Spacer(Modifier.width(10.dp))
                Text(vm.s.pairs.find { it.id == id }?.let { sym(it) } ?: id, style = T.bodyB, color = K.text, modifier = Modifier.weight(1f))
                ChangeText(ch, T.bodyB)
            }
        }
        Text("En az 1, en fazla 4 kur seçebilirsin. Hepsi aralığın başında %0'dan başlar.", style = T.small, color = K.sub, modifier = Modifier.padding(16.dp))
        Spacer(Modifier.navigationBarsPadding().height(24.dp))
    }
}

@Composable
private fun CmpChart(series: List<Triple<String, Color, List<Pt>>>, loading: Boolean) {
    val k = K
    val tm = rememberTextMeasurer()
    val norm = series.filter { it.third.size >= 2 }.map { (l, c, p) -> Triple(l, c, p.map { Pt(it.t, (it.v - p.first().v) / p.first().v * 100) }) }
    Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
        if (norm.isEmpty()) { Text(if (loading) "Grafik yükleniyor" else "Veri yok", style = T.small, color = k.sub); return@Box }
        Canvas(Modifier.fillMaxSize()) {
            val axisW = 52.dp.toPx(); val pw = size.width - axisW; val top = 10.dp.toPx(); val bot = size.height - 10.dp.toPx()
            val t0 = norm.minOf { it.third.first().t }; val t1 = norm.maxOf { it.third.last().t }
            var lo = norm.minOf { s -> s.third.minOf { it.v } }; var hi = norm.maxOf { s -> s.third.maxOf { it.v } }
            lo = minOf(lo, 0.0); hi = maxOf(hi, 0.0)
            val pad = max((hi - lo) * 0.08, 0.2); lo -= pad; hi += pad
            fun y(v: Double) = (bot - (v - lo) / (hi - lo) * (bot - top)).toFloat()
            fun x(t: Long) = ((t - t0).toFloat() / max(1L, t1 - t0)) * pw
            val st = T.axis.copy(color = k.sub)
            for (i in 0..4) {
                val v = lo + (hi - lo) * i / 4
                drawLine(k.hi.copy(alpha = 0.4f), Offset(0f, y(v)), Offset(pw, y(v)), 1f)
                val r = tm.measure("%" + fmt(v, 1), st)
                drawText(r, topLeft = Offset(pw + 6.dp.toPx(), y(v) - r.size.height / 2))
            }
            drawLine(k.sub, Offset(0f, y(0.0)), Offset(pw, y(0.0)), 1.2f)
            norm.forEach { (_, c, p) ->
                val path = Path()
                p.forEachIndexed { i, pt -> if (i == 0) path.moveTo(x(pt.t), y(pt.v)) else path.lineTo(x(pt.t), y(pt.v)) }
                drawPath(path, c, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/* ================= kuyumcu fiyatları ================= */
@Composable
private fun JewScreen(vm: Vm) {
    val g = vm.q[GOLD.id]?.v
    Column(Modifier.fillMaxSize().background(K.bg).verticalScroll(rememberScrollState())) {
        TopBar("Kuyumcu fiyatları", "Kuyumcunun söylediği fiyatlar ve fark", onBack = { vm.back() }) {
            IconBtn(Icons.Rounded.Add, "Ekle") { vm.sheet = Sheet.Jew }
        }
        Panel {
            Text("Bugün saf altın (24 ayar)", style = T.smallB, color = K.sub)
            Text(g?.let { fmt(it, 2) + " TL" } ?: "-", style = T.h1, color = K.text)
            if (g != null) Text("22 ayar saf karşılığı ${fmt(g * 0.916, 2)} TL", style = T.small, color = K.sub)
        }
        if (vm.s.jew.isEmpty()) Text("Kuyumcuya gittiğinde ya da sorduğunda gram satış fiyatını buraya yaz. Kuyumcu farkını hesaplar, altın borçlarına uygularım.", style = T.body, color = K.sub, modifier = Modifier.padding(16.dp))
        else SectionHead("Kayıtlar")
        vm.s.jew.sortedByDescending { it.date }.forEach { j ->
            val pr = j.pure?.let { (j.price / (it * (KARAT[j.karat] ?: 0.916)) - 1) * 100 }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Flag("XAUG", 30.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("${j.karat} ayar ${fmt(j.price, 2)} TL", style = T.bodyB, color = K.text)
                    Text(listOfNotNull(dateTxt(j.date), j.shop, pr?.let { "fark %${fmt(it, 1)}" }).joinToString(" · "), style = T.small, color = K.sub)
                }
                DelBtn { vm.update { st -> st.copy(jew = st.jew.filter { it.id != j.id }) } }
            }
        }
        Box(Modifier.padding(16.dp)) { Pill("Fiyat ekle") { vm.sheet = Sheet.Jew } }
        Spacer(Modifier.navigationBarsPadding().height(24.dp))
    }
}

@Composable
fun ColumnScope.JewSheet(vm: Vm) {
    val g = vm.q[GOLD.id]?.v
    var karat by remember { mutableStateOf(22) }
    var price by remember { mutableStateOf("") }
    var shop by remember { mutableStateOf(vm.s.jew.lastOrNull()?.shop ?: "") }
    var apply by remember { mutableStateOf(true) }
    val golds = vm.s.debts.filter { it.isGold }
    LaunchedEffect(Unit) { if (g == null) vm.ensure(GOLD) }
    Title("Kuyumcu fiyatı", "Kuyumcunun bugünkü gram satış fiyatı")
    Seg(listOf(22, 24, 18, 14).map { "$it" to "$it ayar" }, "$karat") { karat = it.toInt() }
    Field(price, { price = it }, Modifier.fillMaxWidth(), hint = g?.let { fmt(it * (KARAT[karat] ?: 0.916) * 1.05, 2) } ?: "", number = true, suffix = "TL")
    Spacer(Modifier.height(12.dp)); Label("Kuyumcu (isteğe bağlı)"); Field(shop, { shop = it.take(30) }, Modifier.fillMaxWidth(), hint = "Örneğin: Kapalıçarşı")
    val p = parseNum(price) ?: 0.0
    val prem = if (g != null && p > 0) max(0.0, (p / (g * (KARAT[karat] ?: 0.916)) - 1) * 100) else null
    if (prem != null) ResBox(listOf("Saf karşılığı" to "${fmt(g!! * (KARAT[karat] ?: 0.916), 2)} TL"), "Kuyumcu farkı" to "%${fmt(prem, 2)}") else Spacer(Modifier.height(12.dp))
    if (golds.isNotEmpty()) SwitchRowCompact("Altın borçlarına uygula", "${golds.size} altın borcunun kuyumcu farkı %${prem?.let { fmt(it, 2) } ?: "-"} olur", apply) { apply = it }
    Spacer(Modifier.height(12.dp))
    Pill("Kaydet", Modifier.fillMaxWidth()) {
        if (!(p > 0)) { vm.say("Fiyatı yaz"); return@Pill }
        val j = JewPrice(newId(), today(), karat, p, shop.trim().ifEmpty { null }, g)
        vm.update { st ->
            st.copy(jew = (st.jew + j).takeLast(100), debts = if (apply && prem != null) st.debts.map { if (it.isGold) it.copy(prem = minOf(30.0, prem)) else it } else st.debts)
        }
        vm.sheet = null; vm.say(if (apply && prem != null && golds.isNotEmpty()) "Kaydedildi, borçlar güncellendi" else "Kaydedildi")
    }
}

/* ================= ödeme planı ================= */
@Composable
fun ColumnScope.PlanSheet(vm: Vm, debtId: String) {
    val d = vm.s.debts.find { it.id == debtId } ?: return
    val ex = d.plan
    val gold = d.isGold
    var qty by remember { mutableStateOf(ex?.qty?.let { fmt(it, if (it % 1.0 == 0.0) 0 else 2) } ?: "") }
    var unit by remember { mutableStateOf(ex?.unit ?: "ceyrek") }
    var karat by remember { mutableStateOf(ex?.karat ?: 22) }
    var day by remember { mutableStateOf("${ex?.day ?: 5}") }
    var remind by remember { mutableStateOf(ex?.remind ?: true) }
    Title("Ödeme planı", "Her ay ne kadar ödeyeceğin. Bitiş tarihini hesaplarım, o gün hatırlatırım.")
    if (gold) {
        Seg(listOf("g" to "Gram", "ceyrek" to "Çeyrek", "yarim" to "Yarım", "tam" to "Tam", "ata" to "Ata"), unit) { unit = it }
        Field(qty, { qty = it }, Modifier.fillMaxWidth(), hint = "1", number = true, suffix = if (unit == "g") "gr" else "adet")
        if (unit == "g") { Spacer(Modifier.height(10.dp)); Seg(listOf(24, 22, 18, 14).map { "$it" to "$it ayar" }, "$karat") { karat = it.toInt() } }
    } else Field(qty, { qty = it }, Modifier.fillMaxWidth(), hint = "200", number = true, suffix = code(d.cur!!))
    Spacer(Modifier.height(12.dp)); Label("Her ayın kaçında"); Field(day, { day = it.filter { c -> c.isDigit() }.take(2) }, Modifier.fillMaxWidth(), hint = "5", number = true)
    SwitchRowCompact("O gün hatırlat", "Saat 10:00'da bildirim gelir", remind) { remind = it }
    val q = parseNum(qty) ?: 0.0
    val plan = Plan(q, if (gold) unit else "g", if (gold && unit == "g") karat else 22, (day.toIntOrNull() ?: 5).coerceIn(1, 28), remind)
    if (q > 0) d.copy(plan = plan).planEnd()?.let { (n, end) -> ResBox(listOf("Aylık" to (d.copy(plan = plan).planTxt() ?: "")), "Bitiş" to "$n ay, ${dateTxt(end.toString())}") }
    Spacer(Modifier.height(12.dp))
    Pill("Planı kaydet", Modifier.fillMaxWidth()) {
        if (!(q > 0)) { vm.say("Aylık miktarı yaz"); return@Pill }
        vm.update { st -> st.copy(debts = st.debts.map { if (it.id == debtId) it.copy(plan = plan) else it }) }
        if (remind) vm.askNotif = true
        vm.sheet = null; vm.say("Plan kaydedildi")
    }
    if (ex != null) { Spacer(Modifier.height(10.dp)); Pill("Planı kaldır", Modifier.fillMaxWidth(), primary = false) { vm.update { st -> st.copy(debts = st.debts.map { if (it.id == debtId) it.copy(plan = null) else it }) }; vm.sheet = null } }
}

/* ================= kur notu ================= */
@Composable
fun ColumnScope.NoteSheet(vm: Vm, pair: String) {
    var t by remember { mutableStateOf(vm.s.notes[pair] ?: "") }
    Title("Not", vm.s.pairs.find { it.id == pair }?.let { sym(it) })
    Field(t, { t = it.take(200) }, Modifier.fillMaxWidth().heightIn(min = 90.dp), hint = "Örneğin: Mart'ta 1000 Euro bozacağım", singleLine = false)
    Spacer(Modifier.height(16.dp))
    Pill("Kaydet", Modifier.fillMaxWidth()) {
        vm.update { st -> st.copy(notes = if (t.isBlank()) st.notes - pair else st.notes + (pair to t.trim())) }
        vm.sheet = null
    }
}

/* ================= çevirici masrafı ================= */
@Composable
fun ColumnScope.FeeSheet(vm: Vm) {
    val c = vm.s.conv
    var p by remember { mutableStateOf(if (c.fee.p > 0) fmt(c.fee.p, 2) else "") }
    var f by remember { mutableStateOf(if (c.fee.f > 0) fmt(c.fee.f, 2) else "") }
    Title("Masraf", "Banka ya da Wise gibi aracının kestiği. Eline net geçeni gösteririm.")
    Label("Kur farkı / komisyon"); Field(p, { p = it }, Modifier.fillMaxWidth(), hint = "0,5", number = true, suffix = "%")
    Spacer(Modifier.height(12.dp)); Label("Sabit ücret"); Field(f, { f = it }, Modifier.fillMaxWidth(), hint = "0", number = true, suffix = code(c.b))
    Spacer(Modifier.height(16.dp))
    Pill("Kaydet", Modifier.fillMaxWidth()) {
        vm.update { it.copy(conv = it.conv.copy(fee = Fee(max(0.0, parseNum(p) ?: 0.0), max(0.0, parseNum(f) ?: 0.0)))) }
        vm.sheet = null
    }
    if (c.fee.p > 0 || c.fee.f > 0) { Spacer(Modifier.height(10.dp)); Pill("Masrafı kaldır", Modifier.fillMaxWidth(), primary = false) { vm.update { it.copy(conv = it.conv.copy(fee = Fee())) }; vm.sheet = null } }
}
