package site.nnetwork.nlaws.webview

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import site.nnetwork.nlaws.security.TrustedDomains

interface NLawsBridgeHost {
    fun onPullToRefreshEnabledChanged(enabled: Boolean)
    fun onThemeModeChanged(isDark: Boolean)
    fun onShareRequested(title: String, text: String, url: String)
    fun onHapticTickRequested()
    fun onBase64FileDownloadRequested(base64Data: String, fileName: String, mimeType: String)
}

class NLawsJsBridge(
    private val webView: WebView,
    private val host: NLawsBridgeHost
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private inline fun runIfTrustedOrigin(crossinline action: () -> Unit) {
        mainHandler.post {
            if (TrustedDomains.isAllowedBridgeOrigin(webView.url)) {
                action()
            }
        }
    }

    @JavascriptInterface
    fun setPullToRefreshEnabled(enabled: Boolean) {
        runIfTrustedOrigin {
            host.onPullToRefreshEnabledChanged(enabled)
        }
    }

    @JavascriptInterface
    fun setThemeMode(isDark: Boolean) {
        runIfTrustedOrigin {
            host.onThemeModeChanged(isDark)
        }
    }

    @JavascriptInterface
    fun shareText(title: String?, text: String?, url: String?) {
        runIfTrustedOrigin {
            host.onShareRequested(
                title.orEmpty(),
                text.orEmpty(),
                url.orEmpty()
            )
        }
    }

    @JavascriptInterface
    fun hapticTick() {
        runIfTrustedOrigin {
            host.onHapticTickRequested()
        }
    }

    @JavascriptInterface
    fun saveBase64File(base64Data: String?, fileName: String?, mimeType: String?) {
        if (base64Data.isNullOrBlank()) return
        runIfTrustedOrigin {
            host.onBase64FileDownloadRequested(
                base64Data,
                fileName.orEmpty(),
                mimeType.orEmpty()
            )
        }
    }

    @JavascriptInterface
    fun getAppVersion(): String = "2.1.2"
}
