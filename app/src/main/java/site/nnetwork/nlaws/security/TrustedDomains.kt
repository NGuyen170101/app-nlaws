package site.nnetwork.nlaws.security

import android.net.Uri

object TrustedDomains {
    const val HOME_URL = "https://nlaws.nnetwork.site/"

    private val INTERNAL_HOSTS = setOf(
        "nlaws.nnetwork.site",
        "nnetwork.site",
        "www.nnetwork.site"
    )

    private val BLOCKED_EXTERNAL_SCHEMES = setOf(
        "file",
        "content",
        "javascript",
        "data"
    )

    fun isInternalHttpsUri(uri: Uri?): Boolean {
        if (uri == null) return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "https") return false
        val host = uri.host?.lowercase() ?: return false
        return INTERNAL_HOSTS.contains(host)
    }

    fun isAllowedBridgeOrigin(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = try {
            Uri.parse(url)
        } catch (_: Exception) {
            return false
        }
        return isInternalHttpsUri(uri)
    }

    fun isBlockedScheme(scheme: String?): Boolean {
        val s = scheme?.lowercase() ?: return true
        return BLOCKED_EXTERNAL_SCHEMES.contains(s)
    }
}
