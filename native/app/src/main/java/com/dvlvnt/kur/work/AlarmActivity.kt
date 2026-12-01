package com.dvlvnt.kur.work

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.dvlvnt.kur.MainActivity
import com.dvlvnt.kur.data.Store
import com.dvlvnt.kur.ui.K
import com.dvlvnt.kur.ui.KurTheme
import com.dvlvnt.kur.ui.Pill
import com.dvlvnt.kur.ui.T

/** Çalar saat gibi: kilit ekranında açılır, kapatana kadar (en fazla 2 dk) çalar */
class AlarmActivity : ComponentActivity() {
    private var ring: Ringtone? = null
    private var vib: Vibrator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        else @Suppress("DEPRECATION") window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val title = intent.getStringExtra("title") ?: "Kur alarmı"
        val body = intent.getStringExtra("body") ?: ""
        val pair = intent.getStringExtra("pair") ?: ""
        start()
        window.decorView.postDelayed({ stop() }, 120_000)
        val theme = runCatching { Store.get(this).load().theme }.getOrDefault("tv")
        setContent {
            KurTheme(theme) {
                Column(
                    Modifier.fillMaxSize().background(K.bg).systemBarsPadding().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.size(96.dp).background(K.accent.copy(alpha = 0.15f), RoundedCornerShape(48.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.NotificationsActive, null, tint = K.accent, modifier = Modifier.size(52.dp))
                    }
                    Text(title, style = T.h1, color = K.text, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 24.dp))
                    Text(body, style = T.h3, color = K.sub, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                    Spacer(Modifier.height(40.dp))
                    Pill("Alarmı kapat", Modifier.fillMaxWidth()) { finishAlarm() }
                    Spacer(Modifier.height(12.dp))
                    Pill("Kapat ve uygulamayı aç", Modifier.fillMaxWidth(), primary = false) {
                        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
                        if (Build.VERSION.SDK_INT >= 26) km.requestDismissKeyguard(this@AlarmActivity, null)
                        startActivity(Intent(this@AlarmActivity, MainActivity::class.java).putExtra("pair", pair).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        finishAlarm()
                    }
                }
            }
        }
    }

    private fun start() {
        runCatching {
            ring = RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))?.apply {
                audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
                if (Build.VERSION.SDK_INT >= 28) isLooping = true
                play()
            }
        }
        runCatching {
            @Suppress("DEPRECATION")
            vib = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 500), 0))
        }
    }

    private fun stop() { runCatching { ring?.stop() }; runCatching { vib?.cancel() } }

    private fun finishAlarm() {
        stop()
        NotificationManagerCompat.from(this).cancel(NID)
        finish()
    }

    override fun onDestroy() { stop(); super.onDestroy() }

    companion object { const val NID = 4999 }
}
