package io.github.amadeusssssss.hypertransit

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast

/**
 * Invisible hop for ride-code buttons that need more than one launch attempt.
 *
 * The notification card can only fire one PendingIntent, and WeChat's 乘车码 mini program has no
 * single scheme that works on every WeChat build: this activity tries the plaintext mini-program
 * scheme first, then the legacy jumpWxa scheme, and finally opens WeChat itself.
 *
 * Exported because the PendingIntent is created from Amap's process and must be allowed to start
 * this activity; it only forwards to fixed packages and takes no user data.
 */
class RideCodeGateActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val target = intent.getStringExtra(EXTRA_TARGET)
            ?: getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE)
                .getString(TransitContract.KEY_RIDE_CODE_APP, TransitContract.RIDE_CODE_ALIPAY)
            ?: TransitContract.RIDE_CODE_ALIPAY
        val ok = if (target == TransitContract.RIDE_CODE_WECHAT) openWechat() else openAlipay()
        if (ok) {
            // 告诉高德进程里的行程：刚跳转过乘车码（终点站终卡据此结束行程，不再 30 秒自动清除）。
            runCatching {
                sendBroadcast(
                    Intent(TransitContract.ACTION_RIDE_CODE_OPENED)
                        .setPackage(TransitContract.PKG_AMAP)
                        .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                        .putExtra("app", target)
                )
            }
        } else {
            Toast.makeText(this, R.string.ride_code_open_failed, Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    private fun openAlipay(): Boolean {
        if (!installed(ALIPAY_PKG)) return false
        val direct = Intent(Intent.ACTION_VIEW, Uri.parse(ALIPAY_RIDE_CODE))
            .setPackage(ALIPAY_PKG)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // 不先 resolveActivity：乘车码 scheme 的解析受包可见性影响，解析失败会误退到支付宝主界面。
        return tryStartDirect(direct) || tryStart(launchIntent(ALIPAY_PKG))
    }

    private fun tryStartDirect(intent: Intent): Boolean = try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    } catch (_: RuntimeException) {
        false
    }

    private fun openWechat(): Boolean {
        if (!hasWechat()) return false
        // 用户自定义的直达链接（例如从微信乘车码「添加到桌面」快捷方式或小程序菜单获得）优先。
        // 不指定 setPackage：让小米/厂商应用双开的「每次询问」生效，能选到分身微信。
        val custom = getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE)
            .getString(TransitContract.KEY_RIDE_CODE_WECHAT_SCHEME, "")
            .orEmpty().trim()
        if (custom.startsWith("weixin://") || custom.startsWith("https://")) {
            if (tryStart(viewIntent(custom))) return true
        }
        for (uri in WECHAT_RIDE_CODE_URIS) {
            if (tryStart(viewIntent(uri))) return true
        }
        // 兜底：拉起微信（同样不锁主包，交给系统双开选择），并明确提示后续路径，
        // 避免微信只打开主界面时看起来像「没有反应」。
        val opened = tryStart(viewIntent("weixin://")) ||
            wechatPackages().firstNotNullOfOrNull { launchIntent(it) }.let { tryStart(it) }
        if (opened) {
            Toast.makeText(this, R.string.ride_code_wechat_fallback, Toast.LENGTH_LONG).show()
        }
        return opened
    }

    private fun viewIntent(uri: String): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(uri))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun hasWechat(): Boolean =
        wechatPackages().isNotEmpty() || installed(WECHAT_PKG)

    /** Main WeChat plus any dual-app/cloned packages whose name starts with com.tencent.mm. */
    private fun wechatPackages(): List<String> = runCatching {
        @Suppress("DEPRECATION")
        packageManager.getInstalledPackages(0)
            .map { it.packageName }
            .filter { it == WECHAT_PKG || it.startsWith(WECHAT_PKG) }
    }.getOrDefault(emptyList())

    private fun installed(pkg: String): Boolean = runCatching {
        packageManager.getPackageInfo(pkg, 0)
        true
    }.getOrDefault(false)

    private fun launchIntent(pkg: String): Intent? =
        runCatching { packageManager.getLaunchIntentForPackage(pkg) }.getOrNull()
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun tryStart(intent: Intent?): Boolean {
        intent ?: return false
        return try {
            // Check first so one unsupported scheme does not stop the next candidate.
            if (intent.resolveActivity(packageManager) == null) return false
            startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }

    companion object {
        const val EXTRA_TARGET = "target"
        private const val MODULE_PKG = "io.github.amadeusssssss.hypertransit"
        private const val APP_PREFS_NAME = "ht_app_prefs"
        private const val ALIPAY_PKG = "com.eg.android.AlipayGphone"
        private const val ALIPAY_RIDE_CODE = "alipays://platformapi/startapp?appId=200011235"
        private const val WECHAT_PKG = "com.tencent.mm"
        // 微信「乘车码」小程序：appid wxbb68374c0cd267a6（原始 ID gh_3cf62f4f1d52）。
        // 微信已收紧第三方直达小程序，内置候选在部分版本只会拉起微信主界面；
        // 用户可在设置里填入自己分身微信可用的直达链接，优先于以下候选。
        private val WECHAT_RIDE_CODE_URIS = listOf(
            "weixin://app/wxd930ea5d5a258f4f/jumpWxa/?userName=gh_3cf62f4f1d52",
            "weixin://dl/business/?appid=wxbb68374c0cd267a6&path=pages/index/index&env_version=release",
        )

        /** Built by class name: the caller's Context lives in the hooked Amap process. */
        fun intent(target: String): Intent =
            Intent()
                .setClassName(MODULE_PKG, "io.github.amadeusssssss.hypertransit.RideCodeGateActivity")
                .putExtra(EXTRA_TARGET, target)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }
}
