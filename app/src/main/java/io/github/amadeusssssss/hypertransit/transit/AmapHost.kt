package io.github.amadeusssssss.hypertransit.transit

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.location.Location
import android.os.Handler
import android.os.Looper
import android.os.Process
import io.github.amadeusssssss.hypertransit.BuildConfig
import io.github.amadeusssssss.hypertransit.TransitContract
import io.github.amadeusssssss.hypertransit.Xp
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Host entry inside 高德地图 (`com.autonavi.minimap`).
 *
 * Captures 高德's Application context and class loader, loads initial preferences from
 * RemotePreferences, registers the module's probe / exit / settings-sync receiver, and
 * installs [AmapTransitShare].
 */
internal object AmapHost {

    private const val TAG = "HTHost: "
    private val registered = AtomicBoolean(false)

    @Volatile private var appCtx: Context? = null
    @Volatile private var appLoader: ClassLoader? = null
    @Volatile private var allowMockLocation = false

    fun context(): Context? = appCtx
    fun loader(): ClassLoader? = appLoader

    fun handle(cl: ClassLoader) {
        appLoader = cl
        try {
            val instr = Xp.findClass("android.app.Instrumentation", cl)
            Xp.hookAll("ht.host.app_create", instr, "callApplicationOnCreate") { chain ->
                val out = chain.proceed()
                try {
                    val app = chain.args[0] as Application
                    if (Application.getProcessName() == TransitContract.PKG_AMAP) {
                        onAppReady(app)
                    }
                } catch (t: Throwable) {
                    Xp.w(TAG + "application hook callback failed: $t")
                }
                out
            }
        } catch (t: Throwable) {
            Xp.w(TAG + "application hook failed: $t")
        }
        installMockLocationBypass()
        AmapTransitShare.handle(cl)
    }

    private fun installMockLocationBypass() {
        for (method in arrayOf("isMock", "isFromMockProvider")) {
            try {
                Xp.hookAll("ht.host.$method", Location::class.java, method) { chain ->
                    if (allowMockLocation) false else chain.proceed()
                }
            } catch (t: Throwable) {
                Xp.d(TAG + "$method hook skipped: $t")
            }
        }
    }

    private fun onAppReady(app: Application) {
        appCtx = app
        applyInitialPrefs()
        if (!registered.compareAndSet(false, true)) return
        val filter = IntentFilter().apply {
            addAction(TransitContract.ACTION_AMAP_PROBE)
            addAction(TransitContract.ACTION_RIDE_EXIT)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                when (i.action) {
                    TransitContract.ACTION_RIDE_EXIT -> {
                        val why = i.getStringExtra("why") ?: "exit"
                        AmapTransitShare.probe("exited", why)
                    }
                    TransitContract.ACTION_AMAP_PROBE -> {
                        handleProbe(i, this)
                    }
                }
            }
        }
        app.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        Xp.log(TAG + "receiver registered in ${TransitContract.PKG_AMAP}")
    }

    private fun applyInitialPrefs() {
        val prefs = Xp.prefs() ?: return
        runCatching {
            val enabled = prefs.getBoolean(TransitContract.KEY_ENABLED, true)
            val waitCountdown = prefs.getBoolean(TransitContract.KEY_WAIT_COUNTDOWN, false)
            val takeoverHmc = prefs.getBoolean(TransitContract.KEY_TAKEOVER_HMC, true)
            val forwardHmc = prefs.getBoolean(TransitContract.KEY_FORWARD_HMC, true)
            AmapTransitIsland.takeoverHmc = takeoverHmc
            AmapTransitShare.forwardHmcLockscreen = forwardHmc
            AmapTransitFocus.waitCountdownInPill = waitCountdown
            if (!enabled) AmapTransitShare.setEnabled(false)
        }.onFailure { t -> Xp.w(TAG + "failed to read prefs: $t") }
    }

    private fun handleProbe(i: Intent, receiver: BroadcastReceiver) {
        if (i.hasExtra(TransitContract.KEY_ENABLED)) {
            AmapTransitShare.setEnabled(i.getBooleanExtra(TransitContract.KEY_ENABLED, true))
        }
        if (i.hasExtra(TransitContract.KEY_WAIT_COUNTDOWN)) {
            AmapTransitShare.setWaitCountdown(i.getBooleanExtra(TransitContract.KEY_WAIT_COUNTDOWN, false))
        }
        if (i.hasExtra(TransitContract.KEY_TAKEOVER_HMC)) {
            AmapTransitIsland.takeoverHmc = i.getBooleanExtra(TransitContract.KEY_TAKEOVER_HMC, true)
        }
        if (i.hasExtra(TransitContract.KEY_FORWARD_HMC)) {
            AmapTransitShare.forwardHmcLockscreen = i.getBooleanExtra(TransitContract.KEY_FORWARD_HMC, true)
        }
        val op = i.getStringExtra("transit")
        val out = when (op) {
            "ping" -> "ok|${BuildConfig.VERSION_NAME}|pid=${Process.myPid()}"
            "log" -> {
                val grep = i.getStringExtra("grep") ?: ""
                val max = i.getIntExtra("max", 40)
                Xp.tail(grep, max)
            }
            "mock_allow" -> {
                if (i.hasExtra("on")) {
                    allowMockLocation = i.getBooleanExtra("on", false)
                    Xp.log(TAG + "mock_allow=$allowMockLocation")
                }
                "mock_allow=$allowMockLocation"
            }
            "status" -> statusSummary()
            null -> statusSummary()
            else -> AmapTransitShare.probe(op, i.getStringExtra("json") ?: "")
        }
        if (receiver.isOrderedBroadcast) receiver.setResultData(out)
    }

    private fun statusSummary(): String = buildString {
        append("version=").append(BuildConfig.VERSION_NAME)
        append(" pid=").append(Process.myPid())
        append(" takeoverHmc=").append(AmapTransitIsland.takeoverHmc)
        append(" forwardHmc=").append(AmapTransitShare.forwardHmcLockscreen)
        append(" waitCountdown=").append(AmapTransitFocus.waitCountdownInPill)
        append('\n').append(AmapTransitShare.describe())
    }

    fun mainHandler(): Handler = Handler(Looper.getMainLooper())
}
