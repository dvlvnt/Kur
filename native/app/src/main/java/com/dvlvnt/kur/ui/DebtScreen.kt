package com.dvlvnt.kur.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.NotificationAdd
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.dvlvnt.kur.data.GOLD
import com.dvlvnt.kur.data.Pt
import com.dvlvnt.kur.data.Series
import com.dvlvnt.kur.data.amountTxt
import com.dvlvnt.kur.data.dateTxt
import com.dvlvnt.kur.data.fmt
import com.dvlvnt.kur.data.k
import com.dvlvnt.kur.data.premOf
import com.dvlvnt.kur.data.premPct
import com.dvlvnt.kur.data.remaining
import com.dvlvnt.kur.data.title
import com.dvlvnt.kur.data.isGold
import com.dvlvnt.kur.data.ratePair
import com.dvlvnt.kur.data.amount
import com.dvlvnt.kur.data.remTxt
import com.dvlvnt.kur.data.remOwnTxt
import com.dvlvnt.kur.data.code
import com.dvlvnt.kur.data.has0
import com.dvlvnt.kur.data.grams
import com.dvlvnt.kur.data.planEnd
import com.dvlvnt.kur.data.planTxt
import com.dvlvnt.kur.data.tl
import kotlinx.coroutines.delay

@Composable
fun DebtScreen(vm: Vm, id: String) {
    val d = vm.s.debts.find { it.id == id }
    if (d == null) { LaunchedEffect(Unit) { vm.back() }; return }
    val g = vm.q[GOLD.id]?.v
    val rem = d.remaining(); val paid = rem < 0.005
    val gold = d.isGold
    val prem = if (gold) d.premOf() else 1.0
    val cpair = if (gold) GOLD else d.ratePair()
    val rate = if (gold) g else if (d.cur == "TRY") 1.0 else vm.q[cpair?.id]?.v
    val unitS = if (gold) "gr" else code(d.cur!!)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // borç alındığı günün fiyatı: bir kez hesaplanıp kaydedilir
    LaunchedEffect(d.id, d.date, d.cur) {
        if (d.p0 == null && cpair != null) vm.rateOn(cpair, d.date)?.let { p -> vm.update { st -> st.copy(debts = st.debts.map { if (it.id == d.id) it.copy(p0 = p) else it }) } }
    }
    var range by rememberSaveable { mutableStateOf("1A") }
    var ser by remember { mutableStateOf(Series(emptyList())) }
    var loading by remember { mutableStateOf(true) }
    var scrub by remember { mutableStateOf<Pt?>(null) }
    val tick = haptic()
    LaunchedEffect(range) { loading = true; ser = cpair?.let { vm.series(it, range) } ?: Series(emptyList(), "TL borcunun değeri değişmez"); loading = false }
    val pts = remember(ser, rem, prem) { ser.pts.map { Pt(it.t, it.v * rem * prem) } }

    Column(Modifier.fillMaxSize().background(K.bg).verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().background(K.bg)) {
            Column {
                TopBar(d.title(), "${d.amount()} · ${dateTxt(d.date)}", onBack = { vm.back() }) {
                    IconBtn(Icons.Rounded.Share, "Paylaş") { tick(false); shareDebt(ctx, d, rate?.let { rem * it * prem }) }
                    if (!paid) IconBtn(Icons.Rounded.NotificationAdd, "Alarm kur") { tick(false); vm.sheet = Sheet.AlarmEdit("debt:$id", null) }
                    IconBtn(Icons.Rounded.Edit, "Düzenle") { tick(false); vm.sheet = Sheet.DebtEdit(id) }
                }
                StartCard(d, rate, prem)
                Column(Modifier.padding(16.dp, 12.dp)) {
                    Text("Bugün", style = T.smallB, color = K.sub)
                    if (paid) {
                        Text("Ödendi", style = T.hero, color = K.up)
                        Text("Borç kapandı", style = T.body, color = K.sub)
                    } else {
                        val sc = scrub
                        if (sc != null) {
                            Text(fmt(sc.v, 0) + " TL", style = T.hero, color = K.text)
                            Text(ptTime(sc.t, range), style = T.smallB, color = K.sub)
                        } else {
                            RollNumber(rate?.let { rem * it * prem }, T.hero, decimals = 0, suffix = " TL")
                            Text(if (gold) "Kuyumcu fiyatıyla bugün ödemen gereken yaklaşık tutar" else "Kalan ${d.remTxt()}, bugünkü kurla TL karşılığı", style = T.body, color = K.sub)
                        }
                    }
                }
            }
        }
        if (!paid && gold) {
            Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TwoBox(Modifier.weight(1f), "Kuyumcu fiyatıyla", g?.let { tl(rem * it * prem) } ?: "-", "işçilik dahil, +%${fmt(d.premPct(), 1)}", true)
                TwoBox(Modifier.weight(1f), "Saf altın fiyatıyla", g?.let { tl(rem * it) } ?: "-", "has altın × ${d.k()} ayar", false)
            }
        }
        if (!paid && cpair != null) {
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(K.hi))
            TvChart(pts, loading, ser.note, range, vm.s.chart, alarmLines(vm, "debt:$id"), height = 280.dp, decimals = 0) { scrub = it }
            if (ser.note.isNotEmpty() && pts.size >= 2) Text(ser.note, style = T.small, color = K.sub, modifier = Modifier.padding(horizontal = 16.dp))
            ChartControls(range, listOf("1H", "1A", "3A", "1Y", "5Y"), vm.s.chart, { range = it }) { t -> vm.update { it.copy(chart = t) } }
            Box(Modifier.fillMaxWidth().height(1.dp).background(K.hi))
            Spacer(Modifier.height(12.dp))
        }
        Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(K.surface).padding(vertical = 6.dp)) {
            if (gold) {
                InfoRow("Kalan", d.remOwnTxt())
                InfoRow("Kalan saf altın", "${fmt(rem, 3)} gr")
                if (g != null) {
                    InfoRow("Gram saf altın", tl2(g))
                    InfoRow("Gram, kuyumcu fiyatıyla", tl2(g * prem))
                }
                InfoRow("Kuyumcu farkı", "%${fmt(d.premPct(), 1)}", "Değiştir") { vm.sheet = Sheet.Prem(id) }
            } else {
                InfoRow("Kalan", d.remTxt())
                InfoRow("Ödenen", "${fmt(d.payments.sumOf { it.has }, 2)} $unitS")
                if (d.cur != "TRY" && rate != null) InfoRow("1 $unitS", tl2(rate))
            }
            d.recv?.let { InfoRow("Borç alınırken", tl(it)) }
        }
        if (!paid) AlarmSection(vm, "debt:$id")
        if (!paid) {
            SectionHead("Ödeme planı", if (d.plan == null) "Plan yap" else "Düzenle") { vm.sheet = Sheet.PlanS(id) }
            val end = d.planEnd()
            if (d.plan == null || end == null) Text("Her ay ne kadar ödeyeceğini gir, bitiş tarihini hesaplayayım ve o gün hatırlatayım.", style = T.small, color = K.sub, modifier = Modifier.padding(horizontal = 16.dp))
            else Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(K.surface).padding(vertical = 6.dp)) {
                InfoRow("Her ayın ${d.plan.day}'inde", d.planTxt() ?: "")
                InfoRow("Kalan taksit", "${end.first} ay")
                InfoRow("Tahmini bitiş", dateTxt(end.second.toString()))
                if (d.plan.remind) InfoRow("Hatırlatma", "Açık, saat 10:00")
            }
        }
        SectionHead("Ödemeler", if (paid) null else "Ödeme ekle") { tick(false); vm.sheet = Sheet.Pay(id) }
        if (d.payments.isEmpty()) Text("Henüz ödeme yok.", style = T.small, color = K.sub, modifier = Modifier.padding(horizontal = 16.dp))
        d.payments.reversed().forEach { p ->
            var sure by remember(p.id) { mutableStateOf(false) }
            LaunchedEffect(sure) { if (sure) { delay(2500); sure = false } }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(when (p.kind) { "gold" -> amountTxt(p.qty ?: 0.0, p.unit, p.karat); "cur" -> "${fmt(p.qty ?: 0.0, 2)} $unitS"; else -> tl(p.tl ?: 0.0) }, style = T.bodyB, color = K.text)
                    Text(dateTxt(p.date) + (if (p.kind == "tl" && p.price != null && d.cur != "TRY") (if (gold) " · gram ${tl(p.price)}" else " · kur ${fmt(p.price)}") else ""), style = T.small, color = K.sub)
                }
                Text("−${fmt(p.has, if (gold) 3 else 2)} $unitS", style = T.bodyB, color = K.up)
                IconBtn(Icons.Rounded.Delete, "Sil", tint = if (sure) K.down else K.sub) {
                    if (!sure) { sure = true; tick(true); vm.say("Silmek için tekrar dokun") }
                    else vm.update { st -> st.copy(debts = st.debts.map { x -> if (x.id == id) x.copy(payments = x.payments.filter { it.id != p.id }) else x }) }
                }
            }
        }
        if (!paid) Box(Modifier.padding(16.dp)) { Pill("Ödeme ekle") { vm.sheet = Sheet.Pay(id) } }
        if (gold) Text(
            "Büyük rakam saf altın fiyatına kuyumcu farkı (%${fmt(d.premPct(), 1)}) eklenerek hesaplanır. Alarmlar ve grafik de bu rakamla çalışır. Kuyumcunun bugünkü 22 ayar satış fiyatına göre farkı \"Değiştir\"den ayarlayabilirsin.",
            style = T.small, color = K.sub, modifier = Modifier.padding(16.dp),
        )
        Spacer(Modifier.navigationBarsPadding().height(32.dp))
    }
}

private fun tl2(v: Double) = fmt(v, 2) + " TL"

@Composable
private fun TwoBox(m: Modifier, label: String, value: String, sub: String, main: Boolean) {
    Column(m.clip(RoundedCornerShape(8.dp)).background(if (main) K.elev else K.surface).padding(14.dp)) {
        Text(label, style = T.small, color = K.sub)
        Text(value, style = T.h3, color = if (main) K.text else K.text.copy(alpha = 0.85f), maxLines = 1)
        Text(sub, style = T.tiny, color = K.sub)
    }
}


/** Borcun alındığı günün bütün bilgileri: sayfanın en üstünde */
@Composable
private fun StartCard(d: com.dvlvnt.kur.data.Debt, rateNow: Double?, prem: Double) {
    val gold = d.isGold
    val q = d.qty ?: 0.0
    val rows = mutableListOf<Pair<String, String>>()
    rows += "Aldığın gün" to dateTxt(d.date)
    rows += "Aldığın" to d.amount()
    var then: Double? = null
    if (gold) {
        val has = d.has0()
        if (d.unit != "g" || d.karat != 24) rows += "Saf altın karşılığı" to "${fmt(has, 3)} gr"
        d.recv?.let { r ->
            rows += "Sana gönderilen" to tl(r)
            val grams = d.grams()
            rows += "O gün gram fiyatın (${d.k()} ayar)" to tl2(r / grams)
            rows += "O gün 24 ayar karşılığı" to tl2(r / has)
            then = r
        }
        d.p0?.let { p ->
            rows += "O gün saf altın (piyasa)" to tl2(p)
            if (d.recv != null) rows += "Senin fiyatınla piyasa farkı" to "%" + fmt((d.recv / (has * p) - 1) * 100, 1)
            else { then = has * p * prem; rows += "O gün değeri (kuyumcu fiyatıyla)" to tl(then!!) }
        }
    } else {
        val c = d.cur!!
        if (c != "TRY") d.p0?.let { p ->
            rows += "O gün 1 ${code(c)}" to tl2(p)
            then = q * p
            rows += "O gün TL karşılığı" to tl(q * p)
        }
    }
    val now = rateNow?.let { d.has0() * it * prem }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(K.surface).border(1.dp, K.hi, RoundedCornerShape(10.dp)).padding(vertical = 8.dp)) {
        Text("Borcu aldığın gün", style = T.h3, color = K.text, modifier = Modifier.padding(16.dp, 6.dp))
        rows.forEach { (a, b) -> InfoRow(a, b) }
        val t = then
        if (t != null && now != null && (d.cur == null || d.cur != "TRY")) {
            val df = now - t
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Bugüne kadar değişim", style = T.body, color = K.sub, modifier = Modifier.weight(1f))
                Text("${if (df >= 0) "+" else "−"}${tl(kotlin.math.abs(df))} (${com.dvlvnt.kur.data.pct(df / t * 100)})", style = T.bodyB, color = if (df >= 0) K.down else K.up)
            }
            Text("Ödeme yapılmasaydı tüm borcun bugünkü değeri ${tl(now)}", style = T.small, color = K.sub, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        } else if (d.p0 == null && (d.cur == null || d.cur != "TRY")) Text("O günün fiyatı yükleniyor", style = T.small, color = K.sub, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        d.note?.takeIf { it.isNotBlank() }?.let { InfoRow("Not", it) }
    }
}

private fun shareDebt(ctx: android.content.Context, d: com.dvlvnt.kur.data.Debt, now: Double?) {
    val lines = mutableListOf(d.title())
    lines += "Alınan: ${d.amount()} (${dateTxt(d.date)})"
    d.recv?.let { lines += "Gönderilen para: ${tl(it)}" }
    lines += if (d.payments.isNotEmpty()) "Ödenen: ${d.payments.size} ödeme" else "Ödeme: henüz yok"
    lines += "Kalan: ${d.remTxt()}"
    now?.let { lines += "Bugünkü değeri: ${tl(it)}" + (if (d.isGold) " (kuyumcu fiyatıyla)" else "") }
    val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, lines.joinToString("\n"))
    ctx.startActivity(android.content.Intent.createChooser(i, "Borç durumunu paylaş").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
}
