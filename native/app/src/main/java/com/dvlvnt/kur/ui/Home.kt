package com.dvlvnt.kur.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dvlvnt.kur.data.CurPair
import com.dvlvnt.kur.data.Debt
import com.dvlvnt.kur.data.GOLD
import com.dvlvnt.kur.data.amountTxt
import com.dvlvnt.kur.data.code
import com.dvlvnt.kur.data.curName
import com.dvlvnt.kur.data.fmt
import com.dvlvnt.kur.data.parseNum
import com.dvlvnt.kur.data.pname
import com.dvlvnt.kur.data.premOf
import com.dvlvnt.kur.data.remaining
import com.dvlvnt.kur.data.title
import java.time.LocalTime

@Composable
fun HomeScreen(vm: Vm) {
    val s = vm.s
    val tick = haptic()
    LazyColumn(Modifier.fillMaxSize().background(K.bg)) {
        item {
            Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(K.head, K.bg), endY = 900f))) {
                Column(Modifier.statusBarsPadding().padding(top = 8.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(greeting(), style = T.h1, color = K.text)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(if (vm.live) K.accent else K.sub))
                                Spacer(Modifier.width(6.dp))
                                Text(vm.status, style = T.small, color = K.sub)
                            }
                        }
                        val n = s.alarms.count { it.active }
                        Box {
                            IconBtn(Icons.Rounded.NotificationsNone, "Alarmlar") { tick(false); vm.go(Scr.Alarms) }
                            if (n > 0) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(16.dp).clip(CircleShape).background(K.accent), contentAlignment = Alignment.Center) {
                                Text("$n", style = T.tiny, color = K.onAccent)
                            }
                        }
                        IconBtn(Icons.Rounded.Settings, "Ayarlar") { tick(false); vm.go(Scr.Settings) }
                    }
                    Converter(vm)
                }
            }
        }
        if (s.debts.isNotEmpty()) {
            item { SectionHead("Altın borçların", "Borç ekle") { vm.sheet = Sheet.DebtEdit(null) } }
            item {
                LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(s.debts, key = { it.id }) { d -> DebtCard(vm, d) }
                }
            }
        }
        item { SectionHead("Kurların", "Kur ekle") { tick(false); vm.sheet = Sheet.AddPair } }
        items(s.pairs, key = { it.id }) { p -> PairRow(vm, p) }
        item {
            Row(Modifier.fillMaxWidth().padding(16.dp, 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill("Kur ekle", primary = false, small = true) { vm.sheet = Sheet.AddPair }
                if (s.debts.isEmpty()) Pill("Altın borcu ekle", primary = false, small = true) { vm.sheet = Sheet.DebtEdit(null) }
            }
        }
        item { Spacer(Modifier.navigationBarsPadding().height(24.dp)) }
    }
}

private fun greeting(): String {
    val h = LocalTime.now().hour
    return when { h < 5 -> "İyi geceler"; h < 12 -> "Günaydın"; h < 18 -> "İyi günler"; h < 22 -> "İyi akşamlar"; else -> "İyi geceler" }
}

@Composable
private fun Converter(vm: Vm) {
    val c = vm.s.conv
    var txt by remember { mutableStateOf(fmt(c.amt, if (c.amt % 1.0 == 0.0) 0 else 2)) }
    val rate = if (c.b == c.q) 1.0 else vm.q["${c.b}/${c.q}"]?.v
    val amt = parseNum(txt) ?: 0.0
    val tick = haptic()
    Column(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(K.surface.copy(alpha = 0.85f)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CurButton(c.b) { vm.sheet = Sheet.Pick("b") }
            Spacer(Modifier.width(12.dp))
            Field(txt, { v -> txt = v.filter { it.isDigit() || it == ',' || it == '.' }; parseNum(txt)?.let { a -> vm.update { it.copy(conv = it.conv.copy(amt = a)) } } },
                Modifier.weight(1f), hint = "100", number = true, style = T.h2)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(1.dp).background(K.hi))
            Box(Modifier.padding(horizontal = 10.dp).size(36.dp).clip(CircleShape).background(K.elev).clickable {
                tick(false); vm.update { it.copy(conv = it.conv.copy(b = it.conv.q, q = it.conv.b)) }; vm.refresh()
            }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.SwapVert, "Çevir", tint = K.text) }
            Box(Modifier.weight(1f).height(1.dp).background(K.hi))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            CurButton(c.q) { vm.sheet = Sheet.Pick("q") }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                RollNumber(rate?.let { amt * it }, T.h2, decimals = 2, fromZero = false)
            }
        }
        if (rate != null && c.b != c.q) Text("1 ${code(c.b)} = ${fmt(rate)} ${code(c.q)}", style = T.small, color = K.sub, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun CurButton(c: String, onClick: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        CurTile(c, code(c).take(4), 36.dp)
        Spacer(Modifier.width(8.dp))
        Text(code(c), style = T.bodyB, color = K.text, modifier = Modifier.width(52.dp), maxLines = 1)
    }
}

@Composable
private fun PairRow(vm: Vm, p: CurPair) {
    val q = vm.q[p.id]
    val spark = vm.sparks[p.id].orEmpty()
    val tick = haptic()
    Row(
        Modifier.fillMaxWidth().clickable { tick(false); vm.go(Scr.Pair(p.id)) }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CurTile(p.b, code(p.b).take(4))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(pname(p), style = T.bodyB, color = K.text, maxLines = 1)
            Text(curName(p.b), style = T.small, color = K.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (spark.size > 1) {
            val up = spark.last().v >= spark.first().v
            Spark(spark, Modifier.width(56.dp).height(26.dp), if (up) K.up else K.down)
            Spacer(Modifier.width(12.dp))
        }
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(96.dp)) {
            RollNumber(q?.v, T.num)
            ChangeText(q?.change)
        }
    }
}

@Composable
private fun DebtCard(vm: Vm, d: Debt) {
    val g = vm.q[GOLD.id]?.v
    val rem = d.remaining()
    Column(Modifier.width(156.dp).clip(RoundedCornerShape(6.dp)).clickable { vm.go(Scr.DebtS(d.id)) }) {
        Box(
            Modifier.size(156.dp).clip(RoundedCornerShape(6.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF7A5512), K.gold))).padding(12.dp),
        ) {
            if (K.night) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.3f)))
            Column(Modifier.align(Alignment.BottomStart)) {
                if (rem < 0.005) Text("Ödendi", style = T.h2, color = Color.White)
                else {
                    RollNumber(g?.let { rem * it * d.premOf() }, T.h2.copy(color = Color.White), color = Color.White, decimals = 0, suffix = " TL")
                    Text("${fmt(rem, 2)} gr saf altın", style = T.small, color = Color.White.copy(alpha = 0.85f))
                }
            }
        }
        Text(d.title(), style = T.bodyB, color = K.text, maxLines = 1, modifier = Modifier.padding(top = 8.dp))
        Text(amountTxt(d.qty ?: 0.0, d.unit, d.karat), style = T.small, color = K.sub, maxLines = 1)
    }
}
