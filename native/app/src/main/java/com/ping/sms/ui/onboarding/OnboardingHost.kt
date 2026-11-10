package com.ping.sms.ui.onboarding

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ping.sms.AppGraph
import com.ping.sms.data.settings.PingFlags
import com.ping.sms.data.settings.PingSettings
import com.ping.sms.platform.PermGroup
import com.ping.sms.platform.SetupPermissions
import com.ping.sms.platform.SetupStatus
import com.ping.sms.ui.info.PolicyInfo
import com.ping.sms.ui.info.PrivacyHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private tailrec fun Context.findActivity(): Activity? = when (this) { is Activity -> this; is ContextWrapper -> baseContext.findActivity(); else -> null }

/**
 * The first-launch setup as the app shows it (`OnboardingFlow`): fades in over everything, opens on the first run and again from Settings
 * ("Setup guide"). Every permission is re-read whenever the app comes back to the foreground (from the system dialog or Android settings).
 */
@Composable
fun OnboardingHost(graph: AppGraph, open: Boolean, onFinish: () -> Unit) {
    AnimatedVisibility(open, enter = fadeIn(tween(250)), exit = fadeOut(tween(250))) { OnboardingFlow(graph, onFinish) }
}

@Composable
private fun OnboardingFlow(graph: AppGraph, onFinish: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val scope = rememberCoroutineScope()
    val perms = remember { SetupPermissions(context) }
    val settings by graph.settings.settings.collectAsState(PingSettings())
    val flags by graph.settings.flags.collectAsState(PingFlags())
    val flagsRef = rememberUpdatedFlags(flags)

    var status by remember { mutableStateOf<SetupStatus?>(null) }
    var initial by remember { mutableStateOf<SetupStatus?>(null) }
    var busy by remember { mutableStateOf(false) }
    var stepId by remember { mutableStateOf(StepId.Welcome) }
    var dir by remember { mutableStateOf(1) }
    var policyOpen by remember { mutableStateOf(false) }
    val reduceMotion = remember { runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }

    fun refresh() {
        val s = perms.status(activity, flagsRef.value.askedGroups)
        status = s
        if (initial == null) initial = s
    }
    LaunchedEffect(flags.askedGroups) { refresh() }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) refresh() }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    val showRestricted = OnboardingRules.showRestricted(status?.sdkInt ?: 0)
    val steps = remember(showRestricted) { OnboardingRules.steps(showRestricted) }
    fun goTo(to: StepId) { dir = OnboardingRules.direction(steps, stepId, to); stepId = to }
    fun goNext() { OnboardingRules.next(steps, stepId)?.let(::goTo) }
    fun goPrev() { OnboardingRules.prev(steps, stepId)?.let(::goTo) }

    var pendingGroup by remember { mutableStateOf<PermGroup?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refresh()
        busy = false
        val g = pendingGroup
        pendingGroup = null
        if (g != null && status?.granted(g) == true) {
            val grantedOn = stepId
            scope.launch { delay(OnboardingRules.AutoAdvanceMs); if (stepId == grantedOn) goNext() }
        }
    }

    fun grant(group: PermGroup) {
        if (busy) return
        val needed = perms.permissionsOf(group)
        // nothing to ask (notifications below Android 13) or already granted: just re-read
        if (needed.isEmpty() || status?.granted(group) == true) { refresh(); return }
        busy = true
        pendingGroup = group
        scope.launch { graph.settings.updateFlags { it.copy(askedGroups = it.askedGroups + group.key) } }
        launcher.launch(needed)
    }

    fun finish() {
        val init = initial
        val latest = perms.status(activity, flagsRef.value.askedGroups)
        scope.launch {
            graph.settings.updateFlags { it.copy(setupDone = true) }
            onFinish()
            // permissions that were just granted: load the inbox / contacts now instead of at the next app start
            if (OnboardingRules.shouldSyncAfterFinish(init, latest) || graph.sync.canReadSms()) graph.sync.start()
        }
    }

    BackHandler(true) { if (stepId != StepId.Welcome) goPrev() else activity?.moveTaskToBack(true) }
    // registered after the step handler, so it wins while the policy is open
    BackHandler(policyOpen) { policyOpen = false }

    val ui = OnboardingUi(settings, status, flags.restrictedAck, busy, reduceMotion)
    val cb = remember(steps, stepId) {
        OnboardingCallbacks(
            onNext = ::goNext, onPrev = ::goPrev, onGoTo = ::goTo, onGrant = ::grant,
            onOpenSettings = { notifications -> perms.openSettings(notifications) },
            onAcceptPrivacy = { scope.launch { graph.settings.update { it.copy(privacyAcceptedVersion = PolicyInfo.Version) } } },
            onToggleLinks = { on -> scope.launch { graph.settings.update { it.copy(tappableLinks = on) } } },
            onSelectTheme = { mode -> scope.launch { graph.settings.update { it.copy(themeMode = mode) } } },
            onReadPolicy = { policyOpen = true },
            onDecline = { activity?.moveTaskToBack(true) },
            onRestrictedDone = { scope.launch { graph.settings.updateFlags { it.copy(restrictedAck = true) } } },
            onFinish = ::finish,
        )
    }
    Box(Modifier.fillMaxSize()) {
        OnboardingContent(stepId, dir, ui, cb)
        PrivacyHost(policyOpen) { policyOpen = false }
    }
}

@Composable
private fun rememberUpdatedFlags(flags: PingFlags) = androidx.compose.runtime.rememberUpdatedState(flags)
