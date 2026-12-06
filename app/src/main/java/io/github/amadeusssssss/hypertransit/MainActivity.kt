package io.github.amadeusssssss.hypertransit

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

class MainActivity : ComponentActivity() {

    private var service: XposedService? = null
    private var remotePrefs: SharedPreferences? = null

    private var apiVersion by mutableIntStateOf(0)
    private var sysuiPing by mutableStateOf("")
    private var amapPing by mutableStateOf("")
    private var restartMessage by mutableStateOf("")

    private var enabled by mutableStateOf(true)
    private var waitCountdown by mutableStateOf(false)
    private var takeoverHmc by mutableStateOf(true)
    private var forwardHmc by mutableStateOf(true)

    private var showcaseIndex by mutableIntStateOf(-1)
    private var showcaseTotal by mutableIntStateOf(0)
    private var showcaseLabel by mutableStateOf("")
    private var showcaseError by mutableStateOf("")
    private var dumpResult by mutableStateOf("")

    private val listener = object : XposedServiceHelper.OnServiceListener {
        override fun onServiceBind(svc: XposedService) {
            service = svc
            runOnUiThread {
                apiVersion = svc.apiVersion
                val prefs = runCatching { svc.getRemotePreferences(TransitContract.PREFS_NAME) }.getOrNull()
                remotePrefs = prefs
                if (prefs != null) {
                    enabled = prefs.getBoolean(TransitContract.KEY_ENABLED, true)
                    waitCountdown = prefs.getBoolean(TransitContract.KEY_WAIT_COUNTDOWN, false)
                    takeoverHmc = prefs.getBoolean(TransitContract.KEY_TAKEOVER_HMC, true)
                    forwardHmc = prefs.getBoolean(TransitContract.KEY_FORWARD_HMC, true)
                }
            }
        }

        override fun onServiceDied(svc: XposedService) {
            runOnUiThread {
                service = null
                remotePrefs = null
                apiVersion = 0
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        XposedServiceHelper.registerListener(listener)
        refreshPings()

        val amapInstalled = isInstalled(TransitContract.PKG_AMAP)
        val hmcInstalled = isInstalled(TransitContract.PKG_HMC)

        setContent {
            val controller = remember { ThemeController(ColorSchemeMode.System) }
            val scope = rememberCoroutineScope()
            var restarting by remember { mutableStateOf(false) }

            val triggerRestart: () -> Unit = {
                if (!restarting) {
                    restarting = true
                    restartMessage = getString(R.string.restarting_scope)
                    scope.launch {
                        val ok = restartScope()
                        restartMessage = getString(
                            if (ok) R.string.restart_scope_ok else R.string.restart_scope_fail
                        )
                        restarting = false
                        delay(1500)
                        refreshPings()
                    }
                }
            }

            MiuixTheme(controller = controller) {
                TransitSettingsScreen(
                    apiVersion = apiVersion,
                    amapInstalled = amapInstalled,
                    hmcInstalled = hmcInstalled,
                    sysuiPing = sysuiPing,
                    amapPing = amapPing,
                    restartMessage = restartMessage,
                    restarting = restarting,
                    enabled = enabled,
                    waitCountdown = waitCountdown,
                    takeoverHmc = takeoverHmc,
                    forwardHmc = forwardHmc,
                    showcaseIndex = showcaseIndex,
                    showcaseTotal = showcaseTotal,
                    showcaseLabel = showcaseLabel,
                    showcaseError = showcaseError,
                    dumpResult = dumpResult,
                    onRefresh = { refreshPings() },
                    onRestartScope = triggerRestart,
                    onToggleEnabled = { v ->
                        enabled = v
                        saveAndSync(TransitContract.KEY_ENABLED, v)
                    },
                    onToggleWaitCountdown = { v ->
                        waitCountdown = v
                        saveAndSync(TransitContract.KEY_WAIT_COUNTDOWN, v)
                    },
                    onToggleTakeoverHmc = { v ->
                        takeoverHmc = v
                        saveAndSync(TransitContract.KEY_TAKEOVER_HMC, v)
                    },
                    onToggleForwardHmc = { v ->
                        forwardHmc = v
                        saveAndSync(TransitContract.KEY_FORWARD_HMC, v)
                    },
                    onStepShowcase = { delta -> stepShowcase(delta) },
                    onStopShowcase = { stopShowcase() },
                    onDumpCapture = { dumpCapture() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPings()
    }

    private fun isInstalled(pkg: String): Boolean = runCatching {
        packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
        true
    }.getOrDefault(false)

    private fun refreshPings() {
        sendOrdered(
            Intent(TransitContract.ACTION_SYSUI_PROBE)
                .setPackage(TransitContract.PKG_SYSUI)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                .putExtra("op", "ping")
        ) { res -> sysuiPing = res }
        sendOrdered(
            Intent(TransitContract.ACTION_AMAP_PROBE)
                .setPackage(TransitContract.PKG_AMAP)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                .putExtra("transit", "ping")
        ) { res -> amapPing = res }
    }

    private suspend fun restartScope(): Boolean = withContext(Dispatchers.IO) {
        val pkgs = listOf(TransitContract.PKG_AMAP, TransitContract.PKG_SYSUI)
        var allOk = true
        for (pkg in pkgs) {
            val ok = runCatching {
                val p = Runtime.getRuntime().exec(
                    arrayOf("su", "-c", "pkill -f '^$pkg($|:)' ; true")
                )
                p.waitFor() == 0
            }.getOrDefault(false)
            if (!ok) allOk = false
        }
        allOk
    }

    private fun saveAndSync(key: String, value: Boolean) {
        remotePrefs?.edit()?.putBoolean(key, value)?.apply()
        sendBroadcast(
            Intent(TransitContract.ACTION_AMAP_PROBE)
                .setPackage(TransitContract.PKG_AMAP)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                .putExtra(key, value)
        )
    }

    private fun stepShowcase(delta: Int) {
        val next = if (showcaseIndex < 0) 0 else (showcaseIndex + delta).coerceAtLeast(0)
        sendAmapProbe("showcase", next.toString()) { result ->
            if (result.startsWith("showcase|")) {
                val parts = result.split("|", limit = 3)
                val total = parts.getOrNull(1)?.toIntOrNull() ?: 15
                val label = parts.getOrNull(2).orEmpty()
                showcaseTotal = total
                showcaseIndex = next.coerceAtMost(total - 1)
                showcaseLabel = label
                showcaseError = ""
            } else {
                showcaseError = getString(R.string.showcase_unreached)
            }
        }
    }

    private fun stopShowcase() {
        showcaseIndex = -1
        showcaseLabel = ""
        showcaseError = ""
        sendAmapProbe("end", "") {}
    }

    private fun dumpCapture() {
        sendAmapProbe("dump", "") { result ->
            dumpResult = result.ifEmpty { getString(R.string.showcase_unreached) }
        }
    }

    private fun sendAmapProbe(op: String, json: String, onResult: (String) -> Unit) {
        val intent = Intent(TransitContract.ACTION_AMAP_PROBE)
            .setPackage(TransitContract.PKG_AMAP)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            .putExtra("transit", op)
            .putExtra("json", json)
        sendOrdered(intent, onResult)
    }

    private fun sendOrdered(intent: Intent, onResult: (String) -> Unit) {
        sendOrderedBroadcast(
            intent,
            null,
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    onResult(resultData.orEmpty())
                }
            },
            null,
            Activity.RESULT_OK,
            null,
            null,
        )
    }
}

@Composable
private fun TransitSettingsScreen(
    apiVersion: Int,
    amapInstalled: Boolean,
    hmcInstalled: Boolean,
    sysuiPing: String,
    amapPing: String,
    restartMessage: String,
    restarting: Boolean,
    enabled: Boolean,
    waitCountdown: Boolean,
    takeoverHmc: Boolean,
    forwardHmc: Boolean,
    showcaseIndex: Int,
    showcaseTotal: Int,
    showcaseLabel: String,
    showcaseError: String,
    dumpResult: String,
    onRefresh: () -> Unit,
    onRestartScope: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleWaitCountdown: (Boolean) -> Unit,
    onToggleTakeoverHmc: (Boolean) -> Unit,
    onToggleForwardHmc: (Boolean) -> Unit,
    onStepShowcase: (Int) -> Unit,
    onStopShowcase: () -> Unit,
    onDumpCapture: () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.app_name),
                scrollBehavior = scrollBehavior,
                actions = {
                    Button(
                        onClick = onRestartScope,
                        enabled = !restarting,
                        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Text(stringResource(R.string.btn_restart_scope))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .padding(horizontal = 12.dp),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (apiVersion > 0) {
                                stringResource(R.string.status_active, apiVersion)
                            } else {
                                stringResource(R.string.status_inactive)
                            }
                        )
                        Text(
                            text = stringResource(
                                R.string.status_sysui_format,
                                if (sysuiPing.startsWith("ok|")) {
                                    stringResource(R.string.status_injected, sysuiPing.removePrefix("ok|"))
                                } else {
                                    stringResource(R.string.status_not_injected)
                                }
                            )
                        )
                        Text(
                            text = stringResource(
                                R.string.status_amap_format,
                                if (amapPing.startsWith("ok|")) {
                                    stringResource(R.string.status_injected, amapPing.removePrefix("ok|"))
                                } else {
                                    stringResource(R.string.status_not_injected)
                                }
                            )
                        )
                        if (!amapInstalled) {
                            Text(text = stringResource(R.string.amap_missing))
                        }
                        if (hmcInstalled) {
                            Text(text = stringResource(R.string.hmc_detected))
                        }
                        if (restartMessage.isNotEmpty()) {
                            Text(text = restartMessage)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onRefresh) {
                                Text(stringResource(R.string.btn_refresh))
                            }
                            Button(
                                onClick = onRestartScope,
                                enabled = !restarting,
                                colors = ButtonDefaults.buttonColorsPrimary(),
                            ) {
                                Text(stringResource(R.string.btn_restart_scope))
                            }
                        }
                    }
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.section_core))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        SwitchPreference(
                            title = stringResource(R.string.pref_enabled),
                            summary = stringResource(R.string.pref_enabled_summary),
                            checked = enabled,
                            onCheckedChange = onToggleEnabled,
                        )
                        SwitchPreference(
                            title = stringResource(R.string.pref_wait_countdown),
                            summary = stringResource(R.string.pref_wait_countdown_summary),
                            checked = waitCountdown,
                            onCheckedChange = onToggleWaitCountdown,
                        )
                    }
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.section_coexist))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        SwitchPreference(
                            title = stringResource(R.string.pref_takeover_hmc),
                            summary = stringResource(R.string.pref_takeover_hmc_summary),
                            checked = takeoverHmc,
                            onCheckedChange = onToggleTakeoverHmc,
                        )
                        SwitchPreference(
                            title = stringResource(R.string.pref_forward_hmc),
                            summary = stringResource(R.string.pref_forward_hmc_summary),
                            checked = forwardHmc,
                            onCheckedChange = onToggleForwardHmc,
                        )
                    }
                }
            }

            item {
                SmallTitle(text = stringResource(R.string.section_demo))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        BasicComponent(
                            title = stringResource(R.string.showcase_title),
                            summary = when {
                                showcaseError.isNotEmpty() -> showcaseError
                                showcaseIndex >= 0 && showcaseTotal > 0 -> stringResource(
                                    R.string.showcase_progress,
                                    showcaseIndex + 1,
                                    showcaseTotal,
                                    showcaseLabel,
                                )
                                else -> stringResource(R.string.showcase_summary)
                            },
                            endActions = {
                                if (showcaseIndex < 0) {
                                    Button(
                                        onClick = { onStepShowcase(1) },
                                        colors = ButtonDefaults.buttonColorsPrimary(),
                                        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    ) {
                                        Text(stringResource(R.string.btn_start_demo))
                                    }
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Button(
                                            onClick = { onStepShowcase(-1) },
                                            enabled = showcaseIndex > 0,
                                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Text(stringResource(R.string.btn_prev_step))
                                        }
                                        Button(
                                            onClick = { onStepShowcase(1) },
                                            enabled = showcaseIndex + 1 < showcaseTotal,
                                            colors = ButtonDefaults.buttonColorsPrimary(),
                                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Text(stringResource(R.string.btn_next_step))
                                        }
                                        Button(
                                            onClick = onStopShowcase,
                                            insideMargin = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Text(stringResource(R.string.btn_stop_demo))
                                        }
                                    }
                                }
                            },
                        )
                        BasicComponent(
                            title = stringResource(R.string.restart_scope_title),
                            summary = restartMessage.ifEmpty { stringResource(R.string.restart_scope_summary) },
                            onClick = { if (!restarting) onRestartScope() },
                        )
                        BasicComponent(
                            title = stringResource(R.string.dump_capture_title),
                            summary = dumpResult.ifEmpty { stringResource(R.string.dump_capture_summary) },
                            onClick = onDumpCapture,
                        )
                    }
                }
            }
        }
    }
}
