package site.nnetwork.nlaws.webview

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import site.nnetwork.nlaws.security.TrustedDomains

interface NLawsWebClientHost {
    fun onPageLoadStarted()
    fun onFirstFrameCommitted()
    fun onPageLoadFinished(url: String?)
    fun onMainFrameNetworkError()
    fun onOpenExternalHttp(uri: Uri)
    fun onOpenExternalScheme(uri: Uri)
    fun onRendererCrashed()
}

class NLawsWebViewClient(
    private val host: NLawsWebClientHost
) : WebViewClient() {

    override fun shouldOverrideUrlLoading(
        view: WebView?,
        request: WebResourceRequest?
    ): Boolean {
        val uri = request?.url ?: return false
        val scheme = uri.scheme?.lowercase() ?: return true

        if (TrustedDomains.isBlockedScheme(scheme)) {
            return true
        }

        if (scheme == "https" || scheme == "http") {
            if (TrustedDomains.isInternalHttpsUri(uri)) {
                return false
            }
            host.onOpenExternalHttp(uri)
            return true
        }

        // mailto:, tel:, zalo://, intent://
        host.onOpenExternalScheme(uri)
        return true
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        host.onPageLoadStarted()
    }

    override fun onPageCommitVisible(view: WebView?, url: String?) {
        super.onPageCommitVisible(view, url)
        host.onFirstFrameCommitted()
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        host.onFirstFrameCommitted()
        host.onPageLoadFinished(url)
        if (view != null && TrustedDomains.isAllowedBridgeOrigin(url)) {
            injectNativeSyncScript(view)
        }
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?
    ) {
        if (request?.isForMainFrame == true) {
            host.onMainFrameNetworkError()
        }
    }

    override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
        host.onRendererCrashed()
        return true
    }

    /**
     * Đồng bộ hai chiều gọn nhẹ giữa Web NLaws và Android Native:
     * 1. Tự khóa SwipeRefreshLayout khi mở Modal/Drawer/Sheet (dứt điểm lỗi kẹt reload khi cuộn modal).
     * 2. Đồng bộ màu Status Bar / Navigation Bar theo class `.dark` của web.
     * 3. Chuyển tiếp link tải `blob:` (DOCX/PDF xuất từ client) sang FileDownloadHelper native.
     */
    private fun injectNativeSyncScript(webView: WebView) {
        val script = """
            (function() {
              if (window.__nlawsNativeSynced) return;
              window.__nlawsNativeSynced = true;
              var bridge = window.AndroidBridge || window.NLawsAndroid;
              if (!bridge) return;

              var modalSyncScheduled = false;
              function isVisibleModal(el) {
                if (!el) return false;
                var st = window.getComputedStyle(el);
                if (st.display === 'none' || st.visibility === 'hidden' || st.opacity === '0') return false;
                var r = el.getBoundingClientRect();
                return r.width > 0 && r.height > 0;
              }
              function syncModalStateNow() {
                modalSyncScheduled = false;
                try {
                  var bodyLocked = (document.body && document.body.dataset.nlawsModalOpen === '1') ||
                    document.documentElement.classList.contains('nlaws-modal-locked');
                  var dialogs = document.querySelectorAll('[role="dialog"], [aria-modal="true"]');
                  var hasVisibleDialog = false;
                  for (var i = 0; i < dialogs.length; i++) {
                    if (isVisibleModal(dialogs[i])) {
                      hasVisibleDialog = true;
                      break;
                    }
                  }
                  var isOpen = bodyLocked || hasVisibleDialog;
                  if (typeof bridge.setPullToRefreshEnabled === 'function') {
                    bridge.setPullToRefreshEnabled(!isOpen);
                  }
                } catch (e) {}
              }
              function syncModalState() {
                if (modalSyncScheduled) return;
                modalSyncScheduled = true;
                window.requestAnimationFrame(syncModalStateNow);
              }

              function syncThemeState() {
                try {
                  var isDark = document.documentElement.classList.contains('dark');
                  if (typeof bridge.setThemeMode === 'function') {
                    bridge.setThemeMode(isDark);
                  }
                } catch (e) {}
              }

              syncModalState();
              syncThemeState();

              window.addEventListener('nlaws-modal-toggle', syncModalState);

              try {
                new MutationObserver(syncModalState).observe(document.body, {
                  attributes: true,
                  attributeFilter: ['data-nlaws-modal-open', 'style'],
                  childList: true,
                  subtree: true
                });
                new MutationObserver(function() {
                  syncThemeState();
                  syncModalState();
                }).observe(document.documentElement, {
                  attributes: true,
                  attributeFilter: ['class']
                });
              } catch (e) {}

              document.addEventListener('click', function(ev) {
                try {
                  var a = ev.target && ev.target.closest ? ev.target.closest('a[href^="blob:"]') : null;
                  if (!a || typeof bridge.saveBase64File !== 'function') return;
                  var href = a.getAttribute('href');
                  if (!href || href.indexOf('blob:') !== 0) return;
                  ev.preventDefault();
                  var fileName = a.getAttribute('download') || 'nlaws-document.docx';
                  fetch(href).then(function(r) { return r.blob(); }).then(function(blob) {
                    var reader = new FileReader();
                    reader.onloadend = function() {
                      if (typeof reader.result === 'string') {
                        bridge.saveBase64File(reader.result, fileName, blob.type || '');
                      }
                    };
                    reader.readAsDataURL(blob);
                  }).catch(function() {});
                } catch (e) {}
              }, true);
            })();
        """.trimIndent()
        webView.evaluateJavascript(script, null)
    }
}
