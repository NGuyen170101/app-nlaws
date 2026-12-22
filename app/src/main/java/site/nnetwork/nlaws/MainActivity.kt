package site.nnetwork.nlaws

import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.webkit.CookieManager
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.animation.doOnEnd
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import site.nnetwork.nlaws.nativeui.FileDownloadHelper
import site.nnetwork.nlaws.nativeui.NetworkMonitor
import site.nnetwork.nlaws.security.TrustedDomains
import site.nnetwork.nlaws.webview.NLawsBridgeHost
import site.nnetwork.nlaws.webview.NLawsChromeHost
import site.nnetwork.nlaws.webview.NLawsJsBridge
import site.nnetwork.nlaws.webview.NLawsWebChromeClient
import site.nnetwork.nlaws.webview.NLawsWebClientHost
import site.nnetwork.nlaws.webview.NLawsWebViewClient

class MainActivity : AppCompatActivity(),
    NLawsBridgeHost,
    NLawsWebClientHost,
    NLawsChromeHost {

    private lateinit var rootContainer: FrameLayout
    private lateinit var webView: WebView
    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var progressBar: ProgressBar
    private lateinit var networkBanner: TextView
    private lateinit var fullscreenContainer: FrameLayout
    private lateinit var offlineView: LinearLayout
    private lateinit var retryButton: Button

    private lateinit var networkMonitor: NetworkMonitor

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var customFullscreenView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    private var isFirstFrameReady = false
    private var launchTimestampMs = 0L
    private var isPullToRefreshAllowed = true
    private var lastBackPressedAt = 0L
    private var lastLoadedUrl: String = TrustedDomains.HOME_URL

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = filePathCallback ?: return@registerForActivityResult
        val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        callback.onReceiveValue(uris)
        filePathCallback = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        launchTimestampMs = SystemClock.elapsedRealtime()
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition {
            !isFirstFrameReady && (SystemClock.elapsedRealtime() - launchTimestampMs) < 1800L
        }
        splashScreen.setOnExitAnimationListener { splashProvider ->
            val fadeOut = ObjectAnimator.ofFloat(splashProvider.view, View.ALPHA, 1f, 0f).apply {
                duration = 220L
                interpolator = AccelerateInterpolator()
                doOnEnd { splashProvider.remove() }
            }
            fadeOut.start()
        }

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        rootContainer = findViewById(R.id.rootContainer)
        webView = findViewById(R.id.webView)
        swipeRefresh = findViewById(R.id.swipeRefresh)
        progressBar = findViewById(R.id.progressBar)
        networkBanner = findViewById(R.id.networkBanner)
        fullscreenContainer = findViewById(R.id.fullscreenContainer)
        offlineView = findViewById(R.id.offlineView)
        retryButton = findViewById(R.id.retryButton)

        setupWindowInsets()
        setupNetworkMonitor()
        setupWebView()
        setupSwipeRefresh()
        setupBackNavigation()

        retryButton.setOnClickListener {
            if (networkMonitor.isOnline()) {
                offlineView.visibility = View.GONE
                webView.settings.cacheMode = WebSettings.LOAD_DEFAULT
                if (webView.url.isNullOrBlank()) {
                    webView.loadUrl(lastLoadedUrl)
                } else {
                    webView.reload()
                }
            } else {
                Toast.makeText(this, getString(R.string.offline_title), Toast.LENGTH_SHORT).show()
            }
        }

        val initialUrl = extractDeepLinkUrl(intent) ?: TrustedDomains.HOME_URL
        lastLoadedUrl = initialUrl

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState)
            isFirstFrameReady = true
        } else {
            // Tận dụng cache nếu mở app khi mạng yếu/offline thay vì chặn cứng màn hình lỗi
            val online = networkMonitor.isOnline()
            webView.settings.cacheMode = if (online) {
                WebSettings.LOAD_DEFAULT
            } else {
                WebSettings.LOAD_CACHE_ELSE_NETWORK
            }
            if (!online) {
                networkBanner.visibility = View.VISIBLE
            }
            webView.loadUrl(initialUrl)
        }
    }

    override fun onStart() {
        super.onStart()
        networkMonitor.register()
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onPause() {
        webView.onPause()
        try {
            CookieManager.getInstance().flush()
        } catch (_: Exception) {
            // ignore
        }
        super.onPause()
    }

    override fun onStop() {
        networkMonitor.unregister()
        super.onStop()
    }

    override fun onDestroy() {
        filePathCallback?.onReceiveValue(null)
        filePathCallback = null
        webView.removeJavascriptInterface("AndroidBridge")
        webView.removeJavascriptInterface("NLawsAndroid")
        webView.stopLoading()
        webView.destroy()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val deepLink = extractDeepLinkUrl(intent)
        if (deepLink != null) {
            lastLoadedUrl = deepLink
            webView.loadUrl(deepLink)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(rootContainer) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            view.updatePadding(
                left = bars.left,
                top = bars.top,
                right = bars.right,
                bottom = bars.bottom
            )
            insets
        }
    }

    private fun setupNetworkMonitor() {
        networkMonitor = NetworkMonitor(this) { online ->
            if (online) {
                val wasOfflineBanner = networkBanner.visibility == View.VISIBLE
                networkBanner.visibility = View.GONE
                webView.settings.cacheMode = WebSettings.LOAD_DEFAULT
                if (offlineView.visibility == View.VISIBLE) {
                    offlineView.visibility = View.GONE
                    if (webView.url.isNullOrBlank()) {
                        webView.loadUrl(lastLoadedUrl)
                    } else {
                        webView.reload()
                    }
                } else if (wasOfflineBanner) {
                    Toast.makeText(this, getString(R.string.online_restored), Toast.LENGTH_SHORT).show()
                }
            } else {
                webView.settings.cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
                networkBanner.visibility = View.VISIBLE
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        // Bảo mật: tắt truy cập file hệ thống vì ứng dụng chỉ tải HTTPS tin cậy
        settings.allowFileAccess = false
        settings.allowContentAccess = true
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.builtInZoomControls = false
        settings.displayZoomControls = false
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.mediaPlaybackRequiresUserGesture = false
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.userAgentString = "${settings.userAgentString} NLawsAndroid/1.1"

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        val bridge = NLawsJsBridge(webView, this)
        webView.addJavascriptInterface(bridge, "AndroidBridge")
        webView.addJavascriptInterface(bridge, "NLawsAndroid")

        webView.webViewClient = NLawsWebViewClient(this)
        webView.webChromeClient = NLawsWebChromeClient(this)

        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            if (url.startsWith("http://") || url.startsWith("https://")) {
                FileDownloadHelper.downloadHttpFile(
                    context = this,
                    url = url,
                    userAgent = userAgent,
                    contentDisposition = contentDisposition,
                    mimeType = mimeType,
                    onFallbackExternal = { uri -> openExternalUri(uri) }
                )
            }
        }
    }

    private fun setupSwipeRefresh() {
        swipeRefresh.setColorSchemeResources(R.color.nlaws_blue, R.color.nlaws_navy)
        swipeRefresh.setOnChildScrollUpCallback { _, _ ->
            !isPullToRefreshAllowed || webView.scrollY > 0
        }
        swipeRefresh.setOnRefreshListener {
            if (!isPullToRefreshAllowed) {
                swipeRefresh.isRefreshing = false
                return@setOnRefreshListener
            }
            if (networkMonitor.isOnline()) {
                webView.settings.cacheMode = WebSettings.LOAD_DEFAULT
                webView.reload()
            } else {
                swipeRefresh.isRefreshing = false
                networkBanner.visibility = View.VISIBLE
                Toast.makeText(this, getString(R.string.offline_title), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (customFullscreenView != null) {
                    onExitFullscreen()
                    return
                }
                // Ưu tiên đóng Modal/Drawer đang mở trên giao diện web trước khi lùi trang
                if (!isPullToRefreshAllowed) {
                    webView.evaluateJavascript(
                        "(function(){window.dispatchEvent(new KeyboardEvent('keydown',{key:'Escape',bubbles:true}));return true;})();",
                        null
                    )
                    return
                }
                if (webView.canGoBack()) {
                    webView.goBack()
                    return
                }
                val now = System.currentTimeMillis()
                if (now - lastBackPressedAt < 2000L) {
                    finish()
                } else {
                    lastBackPressedAt = now
                    Toast.makeText(
                        this@MainActivity,
                        getString(R.string.press_back_again),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        })
    }

    // --- NLawsBridgeHost ---

    override fun onPullToRefreshEnabledChanged(enabled: Boolean) {
        isPullToRefreshAllowed = enabled
        swipeRefresh.isEnabled = enabled
        if (!enabled && swipeRefresh.isRefreshing) {
            swipeRefresh.isRefreshing = false
        }
    }

    override fun onThemeModeChanged(isDark: Boolean) {
        val statusBarColor = ContextCompat.getColor(
            this,
            if (isDark) R.color.nlaws_primary_dark else R.color.nlaws_surface
        )
        val navBarColor = ContextCompat.getColor(
            this,
            if (isDark) R.color.nlaws_surface_dark else R.color.nlaws_white
        )
        window.statusBarColor = statusBarColor
        window.navigationBarColor = navBarColor
        rootContainer.setBackgroundColor(statusBarColor)

        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !isDark
        controller.isAppearanceLightNavigationBars = !isDark
    }

    override fun onShareRequested(title: String, text: String, url: String) {
        val body = listOf(title, text, url).filter { it.isNotBlank() }.joinToString("\n")
        if (body.isBlank()) return
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title.ifBlank { getString(R.string.app_name) })
            putExtra(Intent.EXTRA_TEXT, body)
        }
        startActivity(Intent.createChooser(shareIntent, getString(R.string.share_chooser_title)))
    }

    override fun onHapticTickRequested() {
        webView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    override fun onBase64FileDownloadRequested(base64Data: String, fileName: String, mimeType: String) {
        FileDownloadHelper.saveBase64AndOpen(this, base64Data, fileName, mimeType)
    }

    // --- NLawsWebClientHost ---

    override fun onPageLoadStarted() {
        offlineView.visibility = View.GONE
        progressBar.visibility = View.VISIBLE
    }

    override fun onFirstFrameCommitted() {
        isFirstFrameReady = true
    }

    override fun onPageLoadFinished(url: String?) {
        if (!url.isNullOrBlank() && TrustedDomains.isAllowedBridgeOrigin(url)) {
            lastLoadedUrl = url
        }
        progressBar.visibility = View.GONE
        swipeRefresh.isRefreshing = false
    }

    override fun onMainFrameNetworkError() {
        isFirstFrameReady = true
        progressBar.visibility = View.GONE
        swipeRefresh.isRefreshing = false
        if (!networkMonitor.isOnline()) {
            offlineView.visibility = View.VISIBLE
        }
    }

    override fun onOpenExternalHttp(uri: Uri) {
        try {
            val colors = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(ContextCompat.getColor(this, R.color.nlaws_navy))
                .build()
            val customTabs = CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(colors)
                .setShowTitle(true)
                .setShareState(CustomTabsIntent.SHARE_STATE_ON)
                .build()
            customTabs.launchUrl(this, uri)
        } catch (_: Exception) {
            openExternalUri(uri)
        }
    }

    override fun onOpenExternalScheme(uri: Uri) {
        openExternalUri(uri)
    }

    override fun onRendererCrashed() {
        // Phục hồi mượt nếu Chromium renderer bị hệ điều hành thu hồi RAM ở nền
        if (!isFinishing && !isDestroyed) {
            recreate()
        }
    }

    // --- NLawsChromeHost ---

    override fun onLoadProgressChanged(progress: Int) {
        progressBar.progress = progress
        progressBar.visibility = if (progress in 1..99) View.VISIBLE else View.GONE
    }

    override fun onLaunchFileChooser(intent: Intent, callback: ValueCallback<Array<Uri>>) {
        filePathCallback?.onReceiveValue(null)
        filePathCallback = callback
        try {
            fileChooserLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            filePathCallback = null
            callback.onReceiveValue(null)
        }
    }

    override fun onEnterFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
        customFullscreenView?.let { fullscreenContainer.removeView(it) }
        customFullscreenView = view
        customViewCallback = callback
        fullscreenContainer.addView(view)
        fullscreenContainer.visibility = View.VISIBLE
        swipeRefresh.isEnabled = false
    }

    override fun onExitFullscreen() {
        customFullscreenView?.let { fullscreenContainer.removeView(it) }
        customFullscreenView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        fullscreenContainer.visibility = View.GONE
        swipeRefresh.isEnabled = isPullToRefreshAllowed
    }

    private fun openExternalUri(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Không tìm thấy ứng dụng hỗ trợ mở liên kết này.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun extractDeepLinkUrl(intent: Intent?): String? {
        val data = intent?.data ?: return null
        return if (TrustedDomains.isInternalHttpsUri(data)) data.toString() else null
    }
}
