package com.dvlvnt.kur.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.StackedLineChart
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dvlvnt.kur.data.Store
import com.dvlvnt.kur.data.today
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(vm: Vm) {
    val s = vm.s
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf(s.key) }
    var testing by remember { mutableStateOf(false) }
    var restore by remember { mutableStateOf<String?>(null) }
    var bPass by remember { mutableStateOf("") }
    var bKey by remember { mutableStateOf(false) }
    var rPass by remember { mutableStateOf("") }
    val tick = haptic()

    val exportL = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.openOutputStream(uri)!!.use { it.write(vm.backupText(bPass.ifEmpty { null }, bKey).toByteArray()) }
            vm.say("Yedek kaydedildi")
        }.onFailure { vm.say("Yedek kaydedilemedi") }
    }
    val importL = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
        }.onSuccess { restore = it }.onFailure { vm.say("Dosya okunamadı") }
    }

    Column(Modifier.fillMaxSize().background(K.bg).verticalScroll(rememberScrollState())) {
        TabHeader("Menü")

        SectionHead("Araçlar")
        listOf(
            Triple("hold", "Birikim", "Elindeki para ve altının değeri, kâr/zarar"),
            Triple("salary", "Maaşım", "Maaşının bugünkü TL karşılığı"),
            Triple("sends", "Gönderimler", "Gönderdiğin paralar ve kur kaybı"),
            Triple("cmp", "Karşılaştır", "Kurları aynı grafikte yüzde olarak gör"),
            Triple("jew", "Kuyumcu fiyatları", "Kuyumcunun fiyatı ve fark kaydı"),
        ).forEach { (id, t, sub) ->
            Row(Modifier.fillMaxWidth().clickable { tick(false); vm.go(Scr.Tool(id)) }.padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(K.elev), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Icon(when (id) {
                        "hold" -> androidx.compose.material.icons.Icons.Rounded.AccountBalance
                        "salary" -> androidx.compose.material.icons.Icons.Rounded.Payments
                        "sends" -> androidx.compose.material.icons.Icons.AutoMirrored.Rounded.Send
                        "cmp" -> androidx.compose.material.icons.Icons.Rounded.StackedLineChart
                        else -> androidx.compose.material.icons.Icons.Rounded.Diamond
                    }, null, tint = K.accent)
                }
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(t, style = T.bodyB, color = K.text)
                    Text(sub, style = T.small, color = K.sub)
                }
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = K.sub)
            }
        }

        Text("Ayarlar", style = T.h1, color = K.text, modifier = Modifier.padding(start = 16.dp, top = 36.dp, bottom = 0.dp))
        SectionHead("Görünüm")
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ThemeCard(Modifier.weight(1f), "TradingView", "Lacivert, mavi", TvColors, s.theme == "tv") { tick(false); vm.update { it.copy(theme = "tv") } }
            ThemeCard(Modifier.weight(1f), "Spotify", "Koyu gri, yeşil", SpotifyColors, s.theme == "spot") { tick(false); vm.update { it.copy(theme = "spot") } }
            ThemeCard(Modifier.weight(1f), "Gece", "Loş, göz yormaz", GeceColors, s.theme == "gece") { tick(false); vm.update { it.copy(theme = "gece") } }
        }

        SwitchRow("Gece temasına otomatik geç", "${hm(s.nightFrom)} ile ${hm(s.nightTo)} arası Gece teması", s.autoNight) { on -> vm.update { it.copy(autoNight = on) } }
        if (s.autoNight) {
            TimeRow("Başlangıç", s.nightFrom) { t -> vm.update { it.copy(nightFrom = t) } }
            TimeRow("Bitiş", s.nightTo) { t -> vm.update { it.copy(nightTo = t) } }
        }

        SectionHead("Güvenlik")
        SwitchRow("Parmak iziyle kilit", "Açılışta ve arka planda kaldıktan sonra parmak izi ya da ekran kilidi sorar", s.lock) { on ->
            if (on) {
                val err = vm.bioError()
                if (err != null) vm.say(err)
                else vm.auth?.invoke { vm.update { it.copy(lock = true) }; vm.say("Kilit açıldı") }
            } else vm.auth?.invoke { vm.update { it.copy(lock = false) }; vm.say("Kilit kapatıldı") }
        }

        if (s.lock) {
            Text("Ne zaman kilitlensin", style = T.small, color = K.sub, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            ChipRow(listOf("0" to "Hemen", "60" to "1 dakika", "300" to "5 dakika"), "${s.lockAfter}", Modifier.padding(horizontal = 16.dp)) { v -> vm.update { it.copy(lockAfter = v.toInt()) } }
            Text("Neresi kilitli", style = T.small, color = K.sub, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp))
            ChipRow(listOf("all" to "Bütün uygulama", "debts" to "Sadece borçlar ve araçlar"), s.lockScope, Modifier.padding(horizontal = 16.dp)) { v -> vm.update { it.copy(lockScope = v) } }
            Spacer(Modifier.height(8.dp))
        }
        SwitchRow("Gizli mod", "Tutarlar ••• olarak görünür. Listedeki göz simgesiyle de açıp kapatabilirsin", s.hide) { on -> vm.update { it.copy(hide = on) } }
        SwitchRow("Widget'ta borç tutarını gizle", "Ana ekrandaki borç widget'ında tutar yerine ••• yazar", s.wHide) { on -> vm.update { it.copy(wHide = on) } }
        SwitchRow("Ekran görüntüsünü engelle", "Ekran görüntüsü ve kayıt alınamaz. Son uygulamalar ekranında içerik her zaman gizli", s.secure) { on -> vm.update { it.copy(secure = on) } }
        Text("Veriler telefonda Android'in donanım anahtarıyla şifreli saklanıyor. Bildirimlerde tutarlar kilit ekranında gizli.", style = T.small, color = K.sub, modifier = Modifier.padding(16.dp, 8.dp))

        SectionHead("Canlı kur")
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("Twelve Data anahtarı dakikalık kur sağlar. Anahtar yalnızca bu telefonda saklanır.", style = T.small, color = K.sub, modifier = Modifier.padding(bottom = 10.dp))
            Field(key, { key = it.trim() }, Modifier.fillMaxWidth(), hint = "API anahtarı", password = true)
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill(if (testing) "Deneniyor" else "Kaydet ve dene", small = true, enabled = !testing && key.isNotBlank()) {
                    testing = true
                    scope.launch {
                        runCatching { vm.market.testKey(key) }
                            .onSuccess { vm.update { it.copy(key = key) }; vm.say("Anahtar çalışıyor") }
                            .onFailure { vm.say(it.message ?: "Anahtar doğrulanamadı") }
                        testing = false
                    }
                }
                if (s.key.isNotBlank()) Pill("Anahtarı sil", primary = false, small = true) { key = ""; vm.update { it.copy(key = "") } }
            }
            Text("Bugün kullanılan: ${vm.used()} / ${Store.DAILY}", style = T.small, color = K.sub, modifier = Modifier.padding(top = 10.dp))
        }
        SectionHead("Yenileme")
        ChipRow(listOf("1" to "Otomatik", "5" to "5 dk", "15" to "15 dk", "30" to "30 dk"), "${if (s.every <= 1) 1 else s.every}", Modifier.padding(horizontal = 16.dp)) { v ->
            tick(false); vm.update { it.copy(every = v.toInt()) }
        }
        Text(if (s.key.isBlank()) "Anahtar yokken resmi günlük kurlar 10 dakikada bir yenilenir." else if (s.every <= 1) "Otomatik: kalan günlük hakka göre ayarlanır, hak gün sonuna kadar yeter. Şu an ${vm.nextMin} dakikada bir." else "Uygulama açıkken bu aralıkla yenilenir.", style = T.small, color = K.sub, modifier = Modifier.padding(16.dp, 10.dp))
        SwitchRow("Titreşim", "Dokununca hafif titreşim", s.haptic) { on -> vm.update { it.copy(haptic = on) } }

        SectionHead("Bildirimler")
        SwitchRow("Sabah özeti", "Her gün ${hm(s.summary.h * 60 + s.summary.m)}'de kurlar ve borç toplamı", s.summary.on) { on -> vm.update { it.copy(summary = it.summary.copy(on = on)) }; if (on) vm.askNotif = true }
        if (s.summary.on) TimeRow("Saat", s.summary.h * 60 + s.summary.m) { t -> vm.update { it.copy(summary = it.summary.copy(h = t / 60, m = t % 60)) } }
        SwitchRow("Haftalık rapor", "${DAYS[s.weekly.d - 1]} ${hm(s.weekly.h * 60 + s.weekly.m)}'de haftanın değişimi", s.weekly.on) { on -> vm.update { it.copy(weekly = it.weekly.copy(on = on)) }; if (on) vm.askNotif = true }
        if (s.weekly.on) {
            Row(Modifier.padding(horizontal = 16.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DAYS.forEachIndexed { i, d -> Chip(d.take(3), s.weekly.d == i + 1) { vm.update { it.copy(weekly = it.weekly.copy(d = i + 1)) } } }
            }
            TimeRow("Saat", s.weekly.h * 60 + s.weekly.m) { t -> vm.update { it.copy(weekly = it.weekly.copy(h = t / 60, m = t % 60)) } }
        }
        SwitchRow("Zirve uyarısı", "Bir kur son 30 günün en yükseğini ya da en düşüğünü görünce", s.peakOn) { on -> vm.update { it.copy(peakOn = on) }; if (on) vm.askNotif = true }

        SectionHead("Widget")
        Text("Tek kur widget'ında görünecek kur", style = T.small, color = K.sub, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        ChipRow(s.pairs.map { it.id to sym(it) }, s.mini.ifEmpty { s.pairs.firstOrNull()?.id ?: "" }, Modifier.padding(horizontal = 16.dp).horizontalScroll(rememberScrollState())) { v -> vm.update { it.copy(mini = v) } }
        Text("Ana ekrana uzun bas → Widget'lar → Kur N. Kur listesi, Tek kur ve Borç toplamı var.", style = T.small, color = K.sub, modifier = Modifier.padding(16.dp, 10.dp))

        SectionHead("Yedek")
        Text("Bütün kurlar, alarmlar, borçlar ve ayarlar tek dosyada. Eski Kur uygulamasının yedeği de buradan yüklenir.", style = T.small, color = K.sub, modifier = Modifier.padding(horizontal = 16.dp))
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            Label("Yedek şifresi (önerilir)")
            Field(bPass, { bPass = it }, Modifier.fillMaxWidth(), hint = "Boş bırakırsan şifresiz", password = true)
            Text(if (bPass.isEmpty()) "Şifresiz yedeği açan herkes borçlarını görebilir." else "Şifreyi unutursan yedek açılamaz, bir yere not et.", style = T.small, color = if (bPass.isEmpty()) K.down else K.sub, modifier = Modifier.padding(top = 6.dp))
        }
        SwitchRow("API anahtarını yedeğe ekle", "Kapalıysa anahtar yedekte olmaz, geri yükleyince mevcut anahtar kalır", bKey) { bKey = it }
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill("Yedek al", small = true) { exportL.launch("kur-yedek-${today()}.json") }
            Pill("Yedekten geri yükle", primary = false, small = true) { importL.launch(arrayOf("application/json", "text/plain", "*/*")) }
        }
        restore?.let { text ->
            Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(K.elev).padding(16.dp)) {
                Text("Şu anki bilgilerin yerine yedektekiler gelecek.", style = T.bodyB, color = K.text)
                val locked = vm.isLockedBackup(text)
                if (locked) {
                    Spacer(Modifier.height(10.dp))
                    Field(rPass, { rPass = it }, Modifier.fillMaxWidth(), hint = "Yedek şifresi", password = true)
                }
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill("Geri yükle", small = true) {
                        when (vm.importBackup(text, rPass.ifEmpty { null })) {
                            0 -> { restore = null; rPass = ""; vm.say("Yedek geri yüklendi") }
                            1 -> vm.say("Şifre yanlış")
                            else -> { restore = null; vm.say("Bu dosya bir Kur yedeği değil") }
                        }
                    }
                    Pill("Vazgeç", primary = false, small = true) { restore = null; rPass = "" }
                }
            }
        }
        Text("Kur N · sürüm 2.0 (Kotlin)", style = T.small, color = K.sub, modifier = Modifier.padding(16.dp, 28.dp))
        Spacer(Modifier.navigationBarsPadding().height(16.dp))
    }
}

@Composable
private fun ThemeCard(m: Modifier, name: String, sub: String, c: KurColors, sel: Boolean, onClick: () -> Unit) {
    Column(
        m.clip(RoundedCornerShape(8.dp)).background(c.surface)
            .then(if (sel) Modifier.border(2.dp, c.accent, RoundedCornerShape(8.dp)) else Modifier)
            .clickable(onClick = onClick).padding(10.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(4.dp)).background(Brush.verticalGradient(listOf(c.head, c.bg)))) {
            Box(Modifier.align(Alignment.BottomStart).padding(10.dp).size(width = 30.dp, height = 12.dp).clip(c.pill).background(c.accent))
            Text("12,34", style = T.h3, color = c.up, modifier = Modifier.align(Alignment.TopEnd).padding(10.dp))
        }
        Text(name, style = T.smallB, color = c.text, modifier = Modifier.padding(top = 10.dp), maxLines = 1)
        Text(sub, style = T.small, color = c.sub)
    }
}

private val DAYS = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")
private fun hm(t: Int) = "%02d:%02d".format(t / 60, t % 60)

/** Saat seçici satırı: dokununca saat penceresi açılır */
@Composable
private fun TimeRow(label: String, t: Int, onPick: (Int) -> Unit) {
    val ctx = LocalContext.current
    Row(
        Modifier.fillMaxWidth().clickable {
            android.app.TimePickerDialog(ctx, { _, h, m -> onPick(h * 60 + m) }, t / 60, t % 60, true).show()
        }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = T.body, color = K.sub, modifier = Modifier.weight(1f))
        Text(hm(t), style = T.h3, color = K.accent, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(K.elev).padding(horizontal = 14.dp, vertical = 8.dp))
    }
}
