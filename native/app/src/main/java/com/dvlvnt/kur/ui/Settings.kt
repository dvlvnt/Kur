package com.dvlvnt.kur.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
    val tick = haptic()

    val exportL = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.openOutputStream(uri)!!.use { it.write(vm.backupText().toByteArray()) }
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

        SectionHead("Görünüm")
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ThemeCard(Modifier.weight(1f), "TradingView", "Lacivert, mavi", TvColors, s.theme == "tv") { tick(false); vm.update { it.copy(theme = "tv") } }
            ThemeCard(Modifier.weight(1f), "Spotify", "Koyu gri, yeşil", SpotifyColors, s.theme == "spot") { tick(false); vm.update { it.copy(theme = "spot") } }
            ThemeCard(Modifier.weight(1f), "Gece", "Loş, göz yormaz", GeceColors, s.theme == "gece") { tick(false); vm.update { it.copy(theme = "gece") } }
        }

        SectionHead("Güvenlik")
        SwitchRow("Parmak iziyle kilit", "Açılışta ve 1 dakikadan uzun arka planda kalınca parmak izi ya da ekran kilidi sorar", s.lock) { on ->
            if (on) {
                val err = vm.bioError()
                if (err != null) vm.say(err)
                else vm.auth?.invoke { vm.update { it.copy(lock = true) }; vm.say("Kilit açıldı") }
            } else vm.auth?.invoke { vm.update { it.copy(lock = false) }; vm.say("Kilit kapatıldı") }
        }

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
        ChipRow(listOf("1" to "1 dk", "5" to "5 dk", "15" to "15 dk", "30" to "30 dk"), "${s.every}", Modifier.padding(horizontal = 16.dp)) { v ->
            tick(false); vm.update { it.copy(every = v.toInt()) }
        }
        Text(if (s.key.isBlank()) "Anahtar yokken resmi günlük kurlar 10 dakikada bir yenilenir." else "Uygulama açıkken bu aralıkla yenilenir.", style = T.small, color = K.sub, modifier = Modifier.padding(16.dp, 10.dp))
        SwitchRow("Titreşim", "Dokununca hafif titreşim", s.haptic) { on -> vm.update { it.copy(haptic = on) } }

        SectionHead("Yedek")
        Text("Bütün kurlar, alarmlar, borçlar ve ayarlar tek dosyada. Eski Kur uygulamasının yedeği de buradan yüklenir.", style = T.small, color = K.sub, modifier = Modifier.padding(horizontal = 16.dp))
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Pill("Yedek al", small = true) { exportL.launch("kur-yedek-${today()}.json") }
            Pill("Yedekten geri yükle", primary = false, small = true) { importL.launch(arrayOf("application/json", "text/plain", "*/*")) }
        }
        restore?.let { text ->
            Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(K.elev).padding(16.dp)) {
                Text("Şu anki bilgilerin yerine yedektekiler gelecek.", style = T.bodyB, color = K.text)
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill("Geri yükle", small = true) {
                        val ok = vm.importBackup(text); restore = null
                        vm.say(if (ok) "Yedek geri yüklendi" else "Bu dosya bir Kur yedeği değil")
                    }
                    Pill("Vazgeç", primary = false, small = true) { restore = null }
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
