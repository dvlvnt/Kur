package com.dvlvnt.kur

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.dvlvnt.kur.ui.App
import com.dvlvnt.kur.ui.Scr
import com.dvlvnt.kur.ui.Vm

class MainActivity : FragmentActivity() {
    private val vm: Vm by viewModels()
    private var prompting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        vm.auth = { ok -> authenticate(ok) }
        vm.bioError = {
            when (BiometricManager.from(this).canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)) {
                BiometricManager.BIOMETRIC_SUCCESS -> null
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "Telefonda kayıtlı parmak izi ya da ekran kilidi yok"
                else -> "Bu telefonda parmak izi kullanılamıyor"
            }
        }
        handle(intent)
        setContent { App(vm) }
    }

    private fun authenticate(ok: () -> Unit) {
        if (prompting) return
        prompting = true
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { prompting = false; ok() }
            override fun onAuthenticationError(code: Int, msg: CharSequence) { prompting = false }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Kur")
            .setSubtitle("Devam etmek için parmak izini kullan")
            .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
            .build()
        runCatching { prompt.authenticate(info) }.onFailure { prompting = false }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        val p = i?.getStringExtra("pair")?.takeIf { it.isNotEmpty() } ?: return
        i.removeExtra("pair")
        vm.stack.clear(); vm.stack.add(Scr.Home)
        if (p.startsWith("tab:")) { vm.tab = p.removePrefix("tab:"); return }
        if (p.startsWith("debt:")) vm.go(Scr.DebtS(p.removePrefix("debt:"))) else vm.go(Scr.Pair(p))
    }

    override fun onStart() {
        super.onStart()
        if (vm.s.lock && vm.hiddenAt > 0 && System.currentTimeMillis() - vm.hiddenAt >= vm.s.lockAfter * 1000L) vm.locked = true
        vm.start()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) vm.hiddenAt = System.currentTimeMillis()
        vm.stop()
    }
}
