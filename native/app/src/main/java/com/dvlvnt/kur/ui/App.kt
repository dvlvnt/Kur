package com.dvlvnt.kur.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun App(vm: Vm) {
    var minute by remember { mutableStateOf(java.time.LocalTime.now().let { it.hour * 60 + it.minute }) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); minute = java.time.LocalTime.now().let { it.hour * 60 + it.minute } } }
    val st = vm.s
    val night = st.autoNight && (if (st.nightFrom <= st.nightTo) minute in st.nightFrom until st.nightTo else minute >= st.nightFrom || minute < st.nightTo)
    KurTheme(if (night) "gece" else st.theme) {
        CompositionLocalProvider(LocalHapticOn provides vm.s.haptic, LocalHide provides vm.s.hide) {
            val notifL = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
            LaunchedEffect(vm.askNotif) {
                if (vm.askNotif) { vm.askNotif = false; if (Build.VERSION.SDK_INT >= 33) notifL.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
            val act = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
            LaunchedEffect(vm.s.secure) {
                if (vm.s.secure) act?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                else act?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
            BackHandler(enabled = vm.stack.size > 1 || vm.sheet != null) { vm.back() }

            Box(Modifier.fillMaxSize().background(K.bg)) {
                val depth = vm.stack.size
                var lastDepth by remember { mutableStateOf(depth) }
                val forward = depth >= lastDepth
                LaunchedEffect(depth) { lastDepth = depth }
                AnimatedContent(
                    targetState = vm.top,
                    transitionSpec = {
                        if (forward) (slideInHorizontally(tween(280)) { it } + fadeIn(tween(200))) togetherWith (slideOutHorizontally(tween(280)) { -it / 4 } + fadeOut(tween(220)))
                        else (slideInHorizontally(tween(280)) { -it / 4 } + fadeIn(tween(200))) togetherWith (slideOutHorizontally(tween(280)) { it } + fadeOut(tween(220)))
                    },
                    label = "scr",
                ) { scr ->
                    when (scr) {
                        Scr.Home -> HomeScreen(vm)
                        is Scr.Pair -> PairScreen(vm, scr.id)
                        is Scr.DebtS -> DebtScreen(vm, scr.id)
                        is Scr.Tool -> ToolScreen(vm, scr.id)
                    }
                }
                Banner(vm)
                Toast(vm)
                SheetHost(vm)
                val sensitive = vm.s.lockScope == "all" || vm.tab == "debts" || vm.top is Scr.DebtS || vm.top is Scr.Tool
                if (vm.locked && sensitive) LockScreen(vm)
            }
        }
    }
}

@Composable
private fun Toast(vm: Vm) {
    val t = vm.toast
    LaunchedEffect(t) { if (t != null) { delay(2600); vm.toast = null } }
    Box(Modifier.fillMaxSize().navigationBarsPadding().padding(16.dp, 24.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(t != null, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            Text(t ?: "", style = T.bodyB, color = K.bg, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(K.text).padding(16.dp, 12.dp))
        }
    }
}

@Composable
private fun Banner(vm: Vm) {
    val b = vm.banner
    LaunchedEffect(b) { if (b != null) { delay(6000); vm.banner = null } }
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(12.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(b != null, enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
            Text(b ?: "", style = T.bodyB, color = K.onAccent, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(K.accent).clickable { vm.banner = null }.padding(16.dp, 14.dp))
        }
    }
}

@Composable
private fun LockScreen(vm: Vm) {
    LaunchedEffect(Unit) { vm.auth?.invoke { vm.locked = false } }
    androidx.compose.foundation.layout.Column(
        Modifier.fillMaxSize().background(K.bg).clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {},
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Fingerprint, null, tint = K.accent, modifier = Modifier.padding(bottom = 16.dp).size(64.dp))
        Text("Kur kilitli", style = T.h1, color = K.text)
        Text("Açmak için parmak izini kullan", style = T.body, color = K.sub, modifier = Modifier.padding(top = 6.dp, bottom = 24.dp))
        Pill("Kilidi aç") { vm.auth?.invoke { vm.locked = false } }
    }
}
