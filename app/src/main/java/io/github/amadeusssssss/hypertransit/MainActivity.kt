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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import top.yukonga.miuix.kmp.basic.Button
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
    private var enabled by mutableStateOf(true)
    private var waitCountdown by mutableStateOf(false)
    private var takeoverHmc by mutableStateOf(true)
    private var forwardHmc by mutableStateOf(true)

    private var showcaseIndex by mutableIntStateOf(-1)
    private var showcaseStatus by mutableStateOf("")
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

        val amapInstalled = isInstalled(TransitContract.PKG_AMAP)
        val hmcInstalled = isInstalled(TransitContract.PKG_HMC)

        setContent {
            val controller = remember { ThemeController(ColorSchemeMode.System) }
            MiuixTheme(controller = controller) {
                TransitSettingsScreen(
                    apiVersion = apiVersion,
                    amapInstalled = amapInstalled,
                    hmcInstalled = hmcInstalled,
                    enabled = enabled,
                    waitCountdown = waitCountdown,
                    takeoverHmc = takeoverHmc,
                    forwardHmc = forwardHmc,
                    showcaseStatus = showcaseStatus,
                    dumpResult = dumpResult,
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

    private fun isInstalled(pkg: String): Boolean = runCatching {
        packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
        true
    }.getOrDefault(false)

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
        sendOrderedProbe("showcase", next.toString()) { result ->
            if (result.startsWith("showcase|")) {
                val parts = result.split("|", limit = 3)
                val total = parts.getOrNull(1)?.toIntOrNull() ?: 15
                val label = parts.getOrNull(2).orEmpty()
                showcaseIndex = next.coerceAtMost(total - 1)
                showcaseStatus = getString(R.string.demo_step_fmt, label, showcaseIndex + 1, total)
            } else {
                showcaseStatus = result.ifEmpty { "Amap not running" }
            }
        }
    }

    private fun stopShowcase() {
        showcaseIndex = -1
        showcaseStatus = ""
        sendOrderedProbe("end", "") {}
    }

    private fun dumpCapture() {
        sendOrderedProbe("dump", "") { result ->
            dumpResult = result.ifEmpty { "No response (open Amap first)" }
        }
    }

    private fun sendOrderedProbe(op: String, json: String, onResult: (String) -> Unit) {
        val intent = Intent(TransitContract.ACTION_AMAP_PROBE)
            .setPackage(TransitContract.PKG_AMAP)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            .putExtra("transit", op)
            .putExtra("json", json)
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
    enabled: Boolean,
    waitCountdown: Boolean,
    takeoverHmc: Boolean,
    forwardHmc: Boolean,
    showcaseStatus: String,
    dumpResult: String,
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
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Spacer(Modifier.height(4.dp))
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
                        if (!amapInstalled) {
                            Text(text = stringResource(R.string.amap_missing))
                        }
                        if (hmcInstalled) {
                            Text(text = stringResource(R.string.hmc_detected))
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
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = showcaseStatus.ifEmpty { stringResource(R.string.demo_idle) }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onStepShowcase(-1) }) {
                                Text(stringResource(R.string.btn_prev_step))
                            }
                            Button(onClick = { onStepShowcase(1) }) {
                                Text(stringResource(R.string.btn_next_step))
                            }
                            Button(onClick = onStopShowcase) {
                                Text(stringResource(R.string.btn_stop_demo))
                            }
                        }
                        Button(onClick = onDumpCapture) {
                            Text(stringResource(R.string.btn_dump_capture))
                        }
                        if (dumpResult.isNotEmpty()) {
                            Text(text = dumpResult)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
