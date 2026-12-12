package es.ulpgc.wishlistapp.domain.policy

import java.net.URL

object UrlPolicy {
    fun isValid(url: String): Boolean {
        return try {
            val urlObj = URL(url)
            val scheme = urlObj.protocol ?: return false
            val host = urlObj.host ?: return false

            (scheme.equals("http", ignoreCase = true) ||
                scheme.equals("https", ignoreCase = true)) &&
                host.isNotBlank() &&
                !url.contains(" ")
        } catch (_: Exception) {
            false
        }
    }
}
