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
fun TopBar(title: String, sub: String? = null, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Geri", onClick = onBack)
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(title, style = T.h3, color = K.text, maxLines = 1)
            if (sub != null) Text(sub, style = T.small, color = K.sub, maxLines = 1)
        }
        actions()
    }
}

@Composable
fun PairScreen(vm: Vm, id: String) {
    val p = vm.s.pairs.find { it.id == id } ?: CurPair(id, id.substringBefore('/'), id.substringAfter('/'))
    val q = vm.q[id]
    var range by rememberSaveable { mutableStateOf("1A") }
    var ser by remember { mutableStateOf(Series(emptyList())) }
    var loading by remember { mutableStateOf(true) }
    var scrub by remember { mutableStateOf<Pt?>(null) }
    val tick = haptic()
    LaunchedEffect(id, range) { loading = true; ser = vm.series(p, range); loading = false }

    Column(Modifier.fillMaxSize().background(K.bg).verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(K.head, K.bg)))) {
            Column {
                TopBar(pname(p), "${curName(p.b)} → ${curName(p.q)}", onBack = { vm.back() }) {
                    IconBtn(Icons.Rounded.NotificationAdd, "Alarm kur") { tick(false); vm.sheet = Sheet.AlarmEdit(id, null) }
                }
                Row(Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    CurTile(p.b, code(p.b).take(4), 56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("1 ${code(p.b)}", style = T.small, color = K.sub)
                        val sc = scrub
                        if (sc != null) Text(fmt(sc.v) + " ${code(p.q)}", style = T.hero, color = K.text, maxLines = 1)
                        else RollNumber(q?.v, T.hero, suffix = " ${code(p.q)}")
                    }
                }
                Row(Modifier.padding(start = 86.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    val sc = scrub
                    if (sc != null) Text(ptTime(sc.t, range), style = T.smallB, color = K.sub)
                    else {
                        ChangeText(q?.change, T.bodyB)
                        if (q?.change != null) Text("  bugün", style = T.small, color = K.sub)
                        if (q?.src == "ff") Text("Resmi günlük kur", style = T.small, color = K.sub)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        LineChart(ser.pts, loading, ser.note) { scrub = it }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RANGES.forEach { r -> Chip(r.label, r.id == range) { tick(false); range = r.id } }
        }
        Stats(ser.pts, range)
        AlarmSection(vm, id)
        SectionHead("Liste")
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill("Yukarı", primary = false, small = true) { vm.movePair(id, -1); tick(false) }
            Pill("Aşağı", primary = false, small = true) { vm.movePair(id, 1); tick(false) }
            Pill("Listeden kaldır", primary = false, small = true) { vm.removePair(id); vm.back(); vm.say("${pname(p)} kaldırıldı") }
        }
        Spacer(Modifier.navigationBarsPadding().height(40.dp))
    }
}

@Composable
private fun Stats(pts: List<Pt>, range: String) {
    if (pts.size < 2) return
    val lo = pts.minOf { it.v }; val hi = pts.maxOf { it.v }
    val first = pts.first().v; val last = pts.last().v
    val lbl = when (range) { "1G" -> "Bugün"; "1H" -> "Bu hafta"; "1A" -> "Son 1 ay"; "3A" -> "Son 3 ay"; "1Y" -> "Son 1 yıl"; else -> "Son 5 yıl" }
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(K.surface).padding(vertical = 6.dp)) {
        Text(lbl, style = T.h3, color = K.text, modifier = Modifier.padding(16.dp, 10.dp))
        InfoRow("En düşük", fmt(lo))
        InfoRow("En yüksek", fmt(hi))
        InfoRow("Başlangıç", fmt(first))
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text("Değişim", style = T.body, color = K.sub, modifier = Modifier.weight(1f))
            ChangeText((last - first) / first * 100, T.bodyB)
        }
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
            else Text(if (a.type == "near") "≈" else "%", style = T.h3, color = K.accent)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (showTarget) Text(vm.s.target(a.pair).label, style = T.bodyB, color = if (a.active) K.text else K.sub)
            Text(vm.s.alarmText(a), style = if (showTarget) T.small else T.bodyB, color = if (a.active) (if (showTarget) K.sub else K.text) else K.sub)
            if (a.repeat) Text("Her seferinde", style = T.small, color = K.sub)
        }
        Switch(a.active, { on ->
            vm.update { st -> st.copy(alarms = st.alarms.map { if (it.id == a.id) it.copy(active = on) else it }, astate = st.astate + (a.id to AlarmState())) }
            if (on) vm.askNotif = true
        }, colors = SwitchDefaults.colors(checkedThumbColor = K.onAccent, checkedTrackColor = K.accent, uncheckedThumbColor = K.sub, uncheckedTrackColor = K.elev, uncheckedBorderColor = K.hi))
    }
}

@Composable
fun AlarmsScreen(vm: Vm) {
    Column(Modifier.fillMaxSize().background(K.bg).verticalScroll(rememberScrollState())) {
        TopBar("Alarmlar", "${vm.s.alarms.count { it.active }} açık", onBack = { vm.back() })
        if (vm.s.alarms.isEmpty()) {
            Text("Henüz alarm yok. Bir kura ya da altın borcuna girip zil düğmesine dokun.", style = T.body, color = K.sub, modifier = Modifier.padding(16.dp))
        }
        vm.s.alarms.forEach { AlarmRow(vm, it, showTarget = true) }
        Text("Uygulama kapalıyken alarmlar yaklaşık 15 dakikada bir kontrol edilir.", style = T.small, color = K.sub, modifier = Modifier.padding(16.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

