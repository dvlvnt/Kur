package com.dvlvnt.kur

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.dvlvnt.kur.ui.App
import com.dvlvnt.kur.ui.Scr
import com.dvlvnt.kur.ui.Vm

class MainActivity : ComponentActivity() {
    private val vm: Vm by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        handle(intent)
        setContent { App(vm) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        val p = i?.getStringExtra("pair") ?: return
        i.removeExtra("pair")
        vm.stack.clear(); vm.stack.add(Scr.Home)
        if (p.startsWith("debt:")) vm.go(Scr.DebtS(p.removePrefix("debt:"))) else vm.go(Scr.Pair(p))
    }

    override fun onStart() { super.onStart(); vm.start() }
    override fun onStop() { super.onStop(); vm.stop() }
}
