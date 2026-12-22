package site.nnetwork.nlaws.webview

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView

interface NLawsChromeHost {
    fun onLoadProgressChanged(progress: Int)
    fun onLaunchFileChooser(intent: Intent, callback: ValueCallback<Array<Uri>>)
    fun onEnterFullscreen(view: View, callback: WebChromeClient.CustomViewCallback)
    fun onExitFullscreen()
}

class NLawsWebChromeClient(
    private val host: NLawsChromeHost
) : WebChromeClient() {

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        host.onLoadProgressChanged(newProgress)
    }

    override fun onShowFileChooser(
        webView: WebView?,
        callback: ValueCallback<Array<Uri>>?,
        fileChooserParams: FileChooserParams?
    ): Boolean {
        if (callback == null) return false
        return try {
            val intent = fileChooserParams?.createIntent()
                ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
            host.onLaunchFileChooser(intent, callback)
            true
        } catch (_: ActivityNotFoundException) {
            callback.onReceiveValue(null)
            false
        }
    }

    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view != null && callback != null) {
            host.onEnterFullscreen(view, callback)
        }
    }

    override fun onHideCustomView() {
        host.onExitFullscreen()
    }
}
