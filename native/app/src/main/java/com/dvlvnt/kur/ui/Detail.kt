package com.dvlvnt.kur.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.NotificationAdd
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.AreaChart
import androidx.compose.foundation.border
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.dvlvnt.kur.data.Alarm
import com.dvlvnt.kur.data.AlarmState
import com.dvlvnt.kur.data.CurPair
import com.dvlvnt.kur.data.Pt
import com.dvlvnt.kur.data.RANGES
import com.dvlvnt.kur.data.Series
import com.dvlvnt.kur.data.alarmText
import com.dvlvnt.kur.data.code
import com.dvlvnt.kur.data.curName
import com.dvlvnt.kur.data.fmt
import com.dvlvnt.kur.data.pct
import com.dvlvnt.kur.data.pname
import com.dvlvnt.kur.data.target
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun ptTime(t: Long, range: String): String {
    val z = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault())
    val p = when (range) { "1G" -> "HH:mm"; "1H" -> "d MMM HH:mm"; else -> "d MMM yyyy" }
    return z.format(DateTimeFormatter.ofPattern(p, com.dvlvnt.kur.data.TR))
}

@Composable
fun TopBar(title: String, sub: String? = null, onBack: () -> Unit, lead: (@Composable () -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Geri", onClick = onBack)
        if (lead != null) { lead(); Spacer(Modifier.width(8.dp)) }
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(title, style = T.h3, color = K.text, maxLines = 1)
            if (sub != null) Text(sub, style = T.small, color = K.sub, maxLines = 1)
        }
        actions()
    }
}

@Composable
fun alarmLines(vm: Vm, target: String): List<ChartLine> {
    val c = K.gold
    return vm.s.alarms.filter { it.pair == target && it.active && it.type != "chg" }.map { a ->
        ChartLine(a.value, a.name?.takeIf { it.isNotBlank() }?.take(18) ?: when (a.type) { "up" -> "Alarm: üstü"; "down" -> "Alarm: altı"; else -> "Alarm" }, c)
    }
}

@Composable
fun ChartControls(range: String, ranges: List<String>, type: String, onRange: (String) -> Unit, onType: (String) -> Unit) {
    val tick = haptic()
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            ranges.forEach { r ->
                val sel = r == range
                Text(r, style = T.smallB, color = if (sel) K.text else K.sub,
                    modifier = Modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(4.dp)).background(if (sel) K.elev else K.bg).clickable { tick(false); onRange(r) }.padding(horizontal = 12.dp, vertical = 10.dp))
            }
        }
        Box(Modifier.width(1.dp).height(20.dp).background(K.hi))
        listOf("candle" to Icons.Rounded.CandlestickChart, "line" to Icons.Rounded.ShowChart, "area" to Icons.Rounded.AreaChart).forEach { (id, ic) ->
            IconBtn(ic, when (id) { "candle" -> "Mum grafik"; "line" -> "Çizgi grafik"; else -> "Alan grafik" }, tint = if (type == id) K.accent else K.sub) { tick(false); onType(id) }
        }
    }
}

@Composable
fun PairScreen(vm: Vm, id: String) {
    val p = vm.s.pairs.find { it.id == id } ?: CurPair(id, id.substringBefore('/'), id.substringAfter('/'))
    val q = vm.q[id]
    var range by rememberSaveable { mutableStateOf("1A") }
    var ser by remember { mutableStateOf(Series(emptyList())) }
    var year by remember { mutableStateOf<List<Pt>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var scrub by remember { mutableStateOf<Pt?>(null) }
    val tick = haptic()
    LaunchedEffect(id, range) { loading = true; ser = vm.series(p, range); loading = false }
    var q3 by remember { mutableStateOf<List<Pt>>(emptyList()) }
    LaunchedEffect(id) { year = vm.series(p, "1Y").pts; q3 = vm.series(p, "3A").pts }
    val lines = alarmLines(vm, id)

    Column(Modifier.fillMaxSize().background(K.bg).verticalScroll(rememberScrollState())) {
        TopBar(sym(p), "${curName(p.b)} / ${curName(p.q)}", onBack = { vm.back() }, lead = { FlagPair(p.b, p.q, 30.dp) }) {
            IconBtn(Icons.Rounded.NotificationAdd, "Alarm kur") { tick(false); vm.sheet = Sheet.AlarmEdit(id, null) }
        }
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp), verticalAlignment = Alignment.Bottom) {
            val sc = scrub
            if (sc != null) Text(fmt(sc.v), style = T.hero, color = K.text, maxLines = 1)
            else RollNumber(q?.v, T.hero)
            Text(" ${code(p.q)}", style = T.smallB, color = K.sub, modifier = Modifier.padding(bottom = 7.dp))
        }
        Row(Modifier.padding(start = 16.dp, top = 2.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val sc = scrub
            if (sc != null) Text(ptTime(sc.t, range), style = T.smallB, color = K.sub)
            else if (q != null) {
                val ch = q.change
                if (ch != null && q.prev != null) {
                    val d = q.v - q.prev
                    Text("${if (d >= 0) "+" else "−"}${fmt(kotlin.math.abs(d))} (${pct(ch)})", style = T.bodyB, color = if (ch >= 0) K.up else K.down)
                    Spacer(Modifier.width(10.dp))
                }
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (q.src == "ff") K.sub else K.up))
                Spacer(Modifier.width(5.dp))
                Text(if (q.src == "ff") "Resmi günlük kur" else "Canlı", style = T.small, color = K.sub)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(K.hi))
        TvChart(ser.pts, loading, ser.note, range, vm.s.chart, lines) { scrub = it }
        if (ser.note.isNotEmpty() && ser.pts.size >= 2) Text(ser.note, style = T.small, color = K.sub, modifier = Modifier.padding(horizontal = 16.dp))
        ChartControls(range, RANGES.map { it.id }, vm.s.chart, { range = it }) { t -> vm.update { it.copy(chart = t) } }
        Box(Modifier.fillMaxWidth().height(1.dp).background(K.hi))
        ScoreCard(p, q?.v, q3)
        NoteCard(vm, id)
        Performance(year, q?.change)
        Stats(ser.pts, range, q)
        AlarmSection(vm, id)
        SectionHead("Liste")
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill("Yukarı", primary = false, small = true) { vm.movePair(id, -1); tick(false) }
            Pill("Aşağı", primary = false, small = true) { vm.movePair(id, 1); tick(false) }
            Pill("Listeden kaldır", primary = false, small = true) { vm.removePair(id); vm.back(); vm.say("${sym(p)} kaldırıldı") }
        }
        Spacer(Modifier.navigationBarsPadding().height(40.dp))
    }
}

/** TradingView "Performans" kutuları */
@Composable
private fun Performance(year: List<Pt>, day: Double?) {
    SectionHead("Performans")
    fun since(days: Long): Double? {
        if (year.size < 2) return null
        val t = System.currentTimeMillis() - days * 86_400_000L
        val base = year.firstOrNull { it.t >= t } ?: return null
        return (year.last().v - base.v) / base.v * 100
    }
    val items = listOf("1G" to day, "1H" to since(7), "1A" to since(30), "3A" to since(91), "6A" to since(182), "1Y" to since(365))
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (l, v) ->
                    val c = when { v == null -> K.elev; v >= 0 -> K.up.copy(alpha = 0.16f); else -> K.down.copy(alpha = 0.16f) }
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).background(c).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(v?.let { pct(it) } ?: "-", style = T.bodyB, color = when { v == null -> K.sub; v >= 0 -> K.up; else -> K.down })
                        Text(l, style = T.tiny, color = K.sub)
                    }
                }
            }
        }
    }
}

@Composable
private fun Stats(pts: List<Pt>, range: String, q: com.dvlvnt.kur.data.Quote?) {
    SectionHead("Önemli istatistikler")
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(1.dp, K.hi, RoundedCornerShape(8.dp))) {
        q?.prev?.let { InfoRow("Önceki kapanış", fmt(it)) }
        if (pts.size >= 2) {
            val lo = pts.minOf { it.v }; val hi = pts.maxOf { it.v }
            InfoRow("$range aralığı", "${fmt(lo)} – ${fmt(hi)}")
            InfoRow("$range başı", fmt(pts.first().v))
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("$range değişim", style = T.body, color = K.sub, modifier = Modifier.weight(1f))
                ChangeText((pts.last().v - pts.first().v) / pts.first().v * 100, T.bodyB)
            }
        }
        q?.let { InfoRow("Kaynak", when (it.src) { "td" -> "Twelve Data"; "bn" -> "Binance"; else -> "Avrupa Merkez Bankası" }) }
    }
}

@Composable
fun AlarmSection(vm: Vm, target: String) {
    val list = vm.s.alarms.filter { it.pair == target }
    SectionHead("Alarmlar", "Alarm ekle") { vm.sheet = Sheet.AlarmEdit(target, null) }
    if (list.isEmpty()) Text("Fiyat belirlediğin yere gelince bildirim gelir.", style = T.small, color = K.sub, modifier = Modifier.padding(horizontal = 16.dp))
    list.forEach { a -> AlarmRow(vm, a) }
}

@Composable
fun AlarmRow(vm: Vm, a: Alarm, showTarget: Boolean = false) {
    val icon = when (a.type) { "up" -> Icons.Rounded.KeyboardArrowUp; "down" -> Icons.Rounded.KeyboardArrowDown; else -> null }
    Row(
        Modifier.fillMaxWidth().clickable { vm.sheet = Sheet.AlarmEdit(a.pair, a.id) }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(4.dp)).background(K.elev), contentAlignment = Alignment.Center) {
            if (icon != null) androidx.compose.material3.Icon(icon, null, tint = if (a.type == "up") K.up else K.down)
            else androidx.compose.material3.Icon(if (a.type == "near") Icons.Rounded.GpsFixed else Icons.Rounded.Percent, null, tint = K.accent)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            val nm = a.name?.takeIf { it.isNotBlank() }
            val head = nm ?: if (showTarget) vm.s.target(a.pair).label else null
            if (head != null) Text(head, style = T.bodyB, color = if (a.active) K.text else K.sub, maxLines = 1)
            val sub = (if (nm != null && showTarget) vm.s.target(a.pair).label + " · " else "") + vm.s.alarmText(a) + (if (a.repeat) " · her seferinde" else "")
            Text(sub, style = if (head != null) T.small else T.bodyB, color = if (a.active) (if (head != null) K.sub else K.text) else K.sub)
        }
        androidx.compose.material3.Icon(Icons.Rounded.Edit, "Düzenle", tint = K.sub, modifier = Modifier.padding(horizontal = 6.dp).size(18.dp))
        Switch(a.active, { on ->
            vm.update { st -> st.copy(alarms = st.alarms.map { if (it.id == a.id) it.copy(active = on) else it }, astate = st.astate + (a.id to AlarmState())) }
            if (on) vm.askNotif = true
        }, colors = SwitchDefaults.colors(checkedThumbColor = K.onAccent, checkedTrackColor = K.accent, uncheckedThumbColor = K.sub, uncheckedTrackColor = K.elev, uncheckedBorderColor = K.hi))
    }
}

@Composable
fun AlarmsScreen(vm: Vm) {
    Column(Modifier.fillMaxSize().background(K.bg).verticalScroll(rememberScrollState())) {
        TabHeader("Alarmlar", "${vm.s.alarms.count { it.active }} açık")
        if (vm.s.alarms.isEmpty()) {
            Text("Henüz alarm yok. Bir kura ya da altın borcuna girip zil düğmesine dokun.", style = T.body, color = K.sub, modifier = Modifier.padding(16.dp))
        }
        vm.s.alarms.forEach { AlarmRow(vm, it, showTarget = true) }
        Text("Uygulama kapalıyken alarmlar yaklaşık 15 dakikada bir kontrol edilir.", style = T.small, color = K.sub, modifier = Modifier.padding(16.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}


/** Bozdurma zamanı puanı: bugünkü değer son 3 ayın neresinde */
@Composable
private fun ScoreCard(p: CurPair, v: Double?, pts: List<Pt>) {
    if (v == null) return
    val pc = com.dvlvnt.kur.data.percentile(pts, v) ?: return
    val (label, txt) = com.dvlvnt.kur.data.scoreTxt(pc, p.b)
    val col = when { pc >= 65 -> K.up; pc >= 35 -> K.gold; else -> K.down }
    SectionHead("Bozdurma zamanı")
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(1.dp, K.hi, RoundedCornerShape(8.dp)).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = T.h2, color = col, modifier = Modifier.weight(1f))
            Text("$pc / 100", style = T.bodyB, color = K.sub)
        }
        Box(Modifier.padding(vertical = 10.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
            .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(K.down, K.gold, K.up)))) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                Box(Modifier.padding(start = (maxWidth - 12.dp) * (pc / 100f)).size(12.dp, 8.dp).clip(RoundedCornerShape(2.dp)).background(K.text))
            }
        }
        Text(txt, style = T.small, color = K.sub)
        val lo = pts.minOf { it.v }; val hi = pts.maxOf { it.v }
        Text("3 ay aralığı: ${fmt(lo)} – ${fmt(hi)}", style = T.small, color = K.sub, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun NoteCard(vm: Vm, id: String) {
    val n = vm.s.notes[id]
    if (n == null) {
        Text("Not ekle", style = T.smallB, color = K.accent, modifier = Modifier.padding(start = 6.dp, top = 8.dp).minimumInteractiveComponentSize().clip(K.pill).clickable { vm.sheet = Sheet.Note(id) }.padding(horizontal = 10.dp, vertical = 10.dp))
        return
    }
    SectionHead("Not", "Düzenle") { vm.sheet = Sheet.Note(id) }
    Text(n, style = T.body, color = K.text, modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(K.gold.copy(alpha = 0.1f)).padding(14.dp))
}
