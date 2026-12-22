package site.nnetwork.nlaws

import android.app.Application
import android.content.pm.ApplicationInfo
import android.webkit.CookieManager
import android.webkit.WebView

class NLawsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Khởi tạo sớm CookieManager để giảm trễ khi mở WebView lần đầu (Cold Start)
        try {
            CookieManager.getInstance().setAcceptCookie(true)
        } catch (_: Exception) {
            // Một số thiết bị hiếm khi WebView đang cập nhật nền
        }
        val isDebuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        WebView.setWebContentsDebuggingEnabled(isDebuggable)
    }
}
