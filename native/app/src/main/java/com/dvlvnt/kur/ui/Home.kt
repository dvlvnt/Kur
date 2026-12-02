package com.dvlvnt.kur.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import kotlin.math.max
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ShowChart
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dvlvnt.kur.data.CurPair
import com.dvlvnt.kur.data.Debt
import com.dvlvnt.kur.data.GOLD
import com.dvlvnt.kur.data.amountTxt
import com.dvlvnt.kur.data.code
import com.dvlvnt.kur.data.curName
import com.dvlvnt.kur.data.fmt
import com.dvlvnt.kur.data.parseNum
import com.dvlvnt.kur.data.premOf
import com.dvlvnt.kur.data.remaining
import com.dvlvnt.kur.data.title
import com.dvlvnt.kur.data.valueTl
import com.dvlvnt.kur.data.isGold
import com.dvlvnt.kur.data.has0
import com.dvlvnt.kur.data.amount
import com.dvlvnt.kur.data.remTxt
import com.dvlvnt.kur.data.remOwnTxt

/** TradingView'deki gibi sembol: "EURTRY" yerine okunur "EUR/TL" */
fun sym(p: CurPair) = "${code(p.b)}/${code(p.q)}"

@Composable
fun HomeScreen(vm: Vm) {
    Column(Modifier.fillMaxSize().background(K.bg)) {
        Box(Modifier.weight(1f)) {
            when (vm.tab) {
                "conv" -> ConvTab(vm)
                "debts" -> DebtsTab(vm)
                "alarms" -> AlarmsScreen(vm)
                "menu" -> SettingsScreen(vm)
                else -> Watchlist(vm)
            }
        }
        BottomNav(vm)
    }
}

@Composable
private fun BottomNav(vm: Vm) {
    val tick = haptic()
    val n = vm.s.alarms.count { it.active }
    Column(Modifier.fillMaxWidth().background(K.bg)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(K.hi))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(58.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(
                Triple("list", "Liste", Icons.Rounded.ShowChart),
                Triple("conv", "Çevir", Icons.Rounded.CurrencyExchange),
                Triple("debts", "Borç", Icons.Rounded.AccountBalanceWallet),
                Triple("alarms", "Alarmlar", Icons.Rounded.NotificationsNone),
                Triple("menu", "Menü", Icons.Rounded.Menu),
            ).forEach { (id, label, icon) ->
                val sel = vm.tab == id
                Column(
                    Modifier.weight(1f).fillMaxSize().clickable { tick(false); vm.tab = id },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Box {
                        Icon(icon, label, tint = if (sel) K.text else K.sub, modifier = Modifier.size(24.dp))
                        if (id == "alarms" && n > 0) Box(
                            Modifier.align(Alignment.TopEnd).offset(8.dp, (-4).dp).size(15.dp).clip(CircleShape).background(K.accent),
                            contentAlignment = Alignment.Center,
                        ) { Text("$n", style = T.tiny.copy(fontSize = 9.sp), color = K.onAccent) }
                    }
                    Text(label, style = T.tiny, color = if (sel) K.text else K.sub, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
    }
}

@Composable
fun TabHeader(title: String, sub: String? = null, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = T.h1, color = K.text)
            if (sub != null) Text(sub, style = T.small, color = K.sub)
        }
        actions()
    }
}

/* ---------- izleme listesi ---------- */
@Composable
private fun Watchlist(vm: Vm) {
    val s = vm.s
    val tick = haptic()
    var filter by remember { mutableStateOf("all") }
    fun kind(p: CurPair) = when { p.b in setOf("XAUG", "XAGG") || p.q in setOf("XAUG", "XAGG") -> "gold"; p.b in setOf("BTC", "ETH") || p.q in setOf("BTC", "ETH") -> "crypto"; else -> "fx" }
    val kinds = s.pairs.map { kind(it) }.toSet()
    val shown = if (filter == "all") s.pairs else s.pairs.filter { kind(it) == filter }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            TabHeader("İzleme listesi") {
                EyeBtn(vm)
                IconBtn(Icons.Rounded.Add, "Kur ekle") { tick(false); vm.sheet = Sheet.AddPair }
            }
            Row(Modifier.padding(start = 16.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (vm.offline) K.down else if (vm.live) K.up else K.sub))
                Spacer(Modifier.width(6.dp))
                Text(if (vm.offline) "Bağlantı yok" + (vm.lastOk?.let { ", fiyatlar $it'den" } ?: "") else vm.status, style = T.small, color = if (vm.offline) K.down else K.sub)
            }
            TodayStrip(vm)
            if (kinds.size > 1) Row(Modifier.padding(start = 16.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (listOf("all" to "Tümü") + listOf("fx" to "Döviz", "gold" to "Altın", "crypto" to "Kripto").filter { it.first in kinds }).forEach { (id, l) ->
                    Chip(l, filter == id) { tick(false); filter = id }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("Sembol", style = T.tiny, color = K.sub, modifier = Modifier.weight(1f))
                Text("Son", style = T.tiny, color = K.sub, modifier = Modifier.widthIn(min = 92.dp), textAlign = TextAlign.End)
                Text("Değ%", style = T.tiny, color = K.sub, modifier = Modifier.widthIn(min = 76.dp).padding(end = 18.dp), textAlign = TextAlign.End)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(K.hi))
        }
        items(shown, key = { it.id }) { p -> WatchRow(vm, p) }
        item {
            Row(
                Modifier.fillMaxWidth().clickable { vm.sheet = Sheet.AddPair }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Add, null, tint = K.accent)
                Spacer(Modifier.width(8.dp))
                Text("Sembol ekle", style = T.bodyB, color = K.accent)
            }
        }
    }
}

@Composable
private fun WatchRow(vm: Vm, p: CurPair) {
    val q = vm.q[p.id]
    val tick = haptic()
    val ch = q?.change
    Column(Modifier.fillMaxWidth().clickable { tick(false); vm.go(Scr.Pair(p.id)) }) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            FlagPair(p.b, p.q, 28.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(sym(p), style = T.bodyB, color = K.text, maxLines = 1)
                val note = vm.s.notes[p.id]
                Text(note ?: "${curName(p.b)} / ${curName(p.q)}", style = T.small, color = if (note != null) K.gold else K.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.widthIn(min = 84.dp).padding(start = 8.dp), contentAlignment = Alignment.CenterEnd) { RollNumber(q?.v, T.num, color = if (vm.offline) K.sub else K.text) }
            Box(Modifier.widthIn(min = 76.dp), contentAlignment = Alignment.CenterEnd) {
                if (ch != null) Text(
                    (if (ch >= 0) "+" else "−") + fmt(kotlin.math.abs(ch), 2) + "%", style = T.smallB.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = Color.White, maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 68.dp).clip(RoundedCornerShape(5.dp)).background(if (ch >= 0) K.upBg else K.downBg).padding(horizontal = 6.dp, vertical = 5.dp),
                )
                else Text("-", style = T.num, color = K.sub)
            }
        }
        Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(K.hi.copy(alpha = 0.5f)))
    }
}

/* ---------- çevirici ---------- */
@Composable
private fun ConvTab(vm: Vm) {
    val c = vm.s.conv
    var txt by remember { mutableStateOf(fmt(c.amt, if (c.amt % 1.0 == 0.0) 0 else 2)) }
    val rate = if (c.b == c.q) 1.0 else vm.q["${c.b}/${c.q}"]?.v
    val amt = parseNum(txt) ?: 0.0
    val tick = haptic()
    var more by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TabHeader("Çevirici", vm.status)
        Column(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(K.surface).border(1.dp, K.hi, RoundedCornerShape(8.dp)).padding(16.dp)) {
            Label("Tutar")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Field(txt, { v -> txt = v.filter { it.isDigit() || it == ',' || it == '.' }; parseNum(txt)?.let { a -> vm.update { it.copy(conv = it.conv.copy(amt = a)) } } },
                    Modifier.weight(1f), hint = "100", number = true, style = T.h2)
                Spacer(Modifier.width(10.dp))
                CurButton(c.b) { vm.sheet = Sheet.Pick("b") }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(1.dp).background(K.hi))
                Box(Modifier.padding(horizontal = 10.dp).size(38.dp).clip(K.pill).background(K.elev).clickable {
                    tick(false); vm.update { it.copy(conv = it.conv.copy(b = it.conv.q, q = it.conv.b)) }; vm.refresh()
                }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.SwapVert, "Çevir", tint = K.text) }
                Box(Modifier.weight(1f).height(1.dp).background(K.hi))
            }
            Label("Karşılığı")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).background(K.elev).padding(14.dp, 12.dp)) {
                    RollNumber(rate?.let { amt * it }, T.h2, decimals = 2, fromZero = false)
                }
                Spacer(Modifier.width(10.dp))
                CurButton(c.q) { vm.sheet = Sheet.Pick("q") }
            }
        }
        val fee = c.fee
        if (rate != null && c.b != c.q && amt > 0) {
            val net = max(0.0, amt * (1 - fee.p / 100) - fee.f) * rate
            Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(K.surface).clickable { vm.sheet = Sheet.Fee }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (fee.p > 0 || fee.f > 0) "Masraf sonrası eline geçen" else "Masraf ekle", style = T.smallB, color = K.sub)
                    if (fee.p > 0 || fee.f > 0) Text("${fmt(net, 2)} ${code(c.q)}", style = T.h3, color = K.text)
                    Text(if (fee.p > 0 || fee.f > 0) "%${fmt(fee.p, 2)}" + (if (fee.f > 0) " + ${fmt(fee.f, 2)} ${code(c.b)}" else "") + " · kayıp ${fmt(amt * rate - net, 2)} ${code(c.q)}" else "Banka ya da Wise komisyonunu ekleyip net tutarı gör", style = T.small, color = K.sub)
                }
                Text(if (fee.p > 0 || fee.f > 0) "Değiştir" else "Ekle", style = T.smallB, color = K.accent)
            }
        }
        SectionHead("Diğer para birimlerinde", "Düzenle") { more = !more }
        if (more) Box(Modifier.padding(horizontal = 16.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("TRY", "EUR", "USD", "PLN", "GBP", "CHF", "XAUG").filter { it != c.b }.forEach { x ->
                    Chip(code(x), x in c.more) {
                        vm.update { st -> st.copy(conv = st.conv.copy(more = if (x in st.conv.more) st.conv.more - x else st.conv.more + x)) }; vm.refresh()
                    }
                }
            }
        }
        c.more.filter { it != c.b && it != c.q }.forEach { x ->
            val r = if (x == c.b) 1.0 else vm.q["${c.b}/$x"]?.v
            Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Flag(x, 26.dp); Spacer(Modifier.width(10.dp))
                Text(curName(x), style = T.body, color = K.sub, modifier = Modifier.weight(1f))
                Text(r?.let { fmt(amt * it, 2) + " " + code(x) } ?: "-", style = T.bodyB, color = K.text)
            }
        }
        if (c.more.isEmpty() && !more) Text("Aynı tutarı başka para birimlerinde de görmek için Düzenle'ye dokun.", style = T.small, color = K.sub, modifier = Modifier.padding(horizontal = 16.dp))
        if (rate != null && c.b != c.q) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                InfoRowPlain("1 ${code(c.b)}", "${fmt(rate)} ${code(c.q)}")
                InfoRowPlain("1 ${code(c.q)}", "${fmt(1 / rate)} ${code(c.b)}")
            }
        }
    }
}

@Composable
private fun InfoRowPlain(a: String, b: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(a, style = T.body, color = K.sub, modifier = Modifier.weight(1f)); Text(b, style = T.bodyB, color = K.text)
    }
}

@Composable
private fun CurButton(c: String, onClick: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(6.dp)).background(K.elev).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Flag(c, 24.dp)
        Spacer(Modifier.width(8.dp))
        Text(code(c), style = T.bodyB, color = K.text, modifier = Modifier.width(46.dp), maxLines = 1)
    }
}

/* ---------- borçlar ---------- */
@Composable
private fun DebtsTab(vm: Vm) {
    val s = vm.s
    val g = vm.q[GOLD.id]?.v
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TabHeader("Borçlar", g?.let { "Gram altın ${fmt(it, 2)} TL" + (vm.lastOk?.let { t -> " · $t" } ?: "") }) {
            EyeBtn(vm)
            IconBtn(Icons.Rounded.Add, "Borç ekle") { vm.sheet = Sheet.DebtEdit(null) }
        }
        if (s.debts.isEmpty()) {
            Text("Altın, Euro, Dolar ya da TL olarak aldığın borcu ekle. Bugünkü TL karşılığını hesaplarım.", style = T.body, color = K.sub, modifier = Modifier.padding(16.dp))
            Box(Modifier.padding(16.dp)) { Pill("Borç ekle") { vm.sheet = Sheet.DebtEdit(null) } }
        } else {
            val open = s.debts.filter { it.remaining() >= 0.005 }
            val vals = open.map { it.valueTl(vm.q) }
            val total = if (vals.all { it != null }) vals.sumOf { it!! } else null
            val allGold = s.debts.all { it.isGold }
            val start = s.debts.sumOf { it.has0() }.takeIf { allGold && it > 0 }
            val paidRatio = start?.let { 1 - s.debts.sumOf { d -> d.remaining() } / it }
            Column(
                Modifier.padding(16.dp, 8.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(if (allGold) K.gold.copy(alpha = 0.16f) else K.accent.copy(alpha = 0.14f), K.surface)))
                    .border(1.dp, if (allGold) K.gold.copy(alpha = 0.25f) else K.hi, RoundedCornerShape(10.dp)).padding(16.dp),
            ) {
                Text("Kalan borç, bugünkü TL karşılığı", style = T.smallB, color = if (allGold) K.gold else K.sub)
                RollNumber(total, T.hero, decimals = 0, suffix = " TL", secret = true)
                Text("${open.size} açık borç" + (if (s.debts.size > open.size) " · ${s.debts.size - open.size} ödendi" else ""), style = T.small, color = K.sub)
                if (paidRatio != null && paidRatio > 0.0005) {
                    Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(K.elev)) {
                        Box(Modifier.fillMaxWidth(paidRatio.toFloat().coerceIn(0f, 1f)).height(6.dp).background(Brush.horizontalGradient(listOf(Color(0xFF9C6A0E), K.gold))))
                    }
                    Text("%${fmt(paidRatio * 100, 0)} ödendi", style = T.small, color = K.sub, modifier = Modifier.padding(top = 6.dp))
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(K.hi))
            s.debts.forEach { DebtRow(vm, it) }
        }
    }
}

@Composable
private fun DebtRow(vm: Vm, d: Debt) {
    val rem = d.remaining()
    Column(Modifier.fillMaxWidth().clickable { vm.go(Scr.DebtS(d.id)) }) {
        Row(Modifier.padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Flag(d.cur ?: "XAUG", 34.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(d.title(), style = T.bodyB, color = K.text, maxLines = 1)
                Text("${hv(d.amount())} · ${com.dvlvnt.kur.data.dateTxt(d.date)}", style = T.small, color = K.sub, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End) {
                if (rem < 0.005) Text("Ödendi", style = T.bodyB, color = K.up)
                else {
                    RollNumber(d.valueTl(vm.q), T.num, decimals = 0, suffix = " TL", secret = true)
                    Text(hv(d.remOwnTxt()), style = T.small, color = K.sub)
                }
            }
        }
        Box(Modifier.padding(start = 16.dp).fillMaxWidth().height(1.dp).background(K.hi.copy(alpha = 0.5f)))
    }
}

@Composable
fun EyeBtn(vm: Vm) {
    val h = vm.s.hide
    IconBtn(if (h) androidx.compose.material.icons.Icons.Rounded.VisibilityOff else androidx.compose.material.icons.Icons.Rounded.Visibility, if (h) "Tutarları göster" else "Tutarları gizle", tint = if (h) K.accent else K.text) {
        vm.update { it.copy(hide = !h) }
    }
}

/** Sabah tek bakış: borç toplamı ve gram altın, dokununca Borç sekmesi */
@Composable
private fun TodayStrip(vm: Vm) {
    val s = vm.s
    val g = vm.q[GOLD.id]
    val open = s.debts.filter { it.remaining() >= 0.005 }
    if (open.isEmpty() && g == null) return
    val vals = open.map { it.valueTl(vm.q) }
    val total = if (vals.isNotEmpty() && vals.all { it != null }) vals.sumOf { it!! } else null
    Row(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).border(1.dp, K.hi, RoundedCornerShape(8.dp))) {
        if (open.isNotEmpty()) {
            Column(Modifier.weight(1f).clickable { vm.tab = "debts" }.padding(12.dp)) {
                Text("Kalan borç", style = T.tiny, color = K.sub)
                RollNumber(total, T.h3, decimals = 0, suffix = " TL", secret = true, color = if (vm.offline) K.sub else K.text)
            }
            Box(Modifier.width(1.dp).height(56.dp).background(K.hi))
        }
        if (g != null) Column(Modifier.weight(1f).clickable { vm.go(Scr.Pair(GOLD.id)) }.padding(12.dp)) {
            Text("Gram altın", style = T.tiny, color = K.sub)
            Row(verticalAlignment = Alignment.Bottom) {
                RollNumber(g.v, T.h3, decimals = 2, color = if (vm.offline) K.sub else K.text)
                Spacer(Modifier.width(6.dp))
                ChangeText(g.change, T.tiny)
            }
        }
    }
}
