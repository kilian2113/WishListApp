package es.ulpgc.wishlistapp.domain.policy

import java.net.URI

object UrlPolicy {
    fun isValid(url: String): Boolean {
        return try {
            val uri = URI(url)
            val scheme = uri.scheme ?: return false
            val host = uri.host ?: return false

            (scheme.equals("http", ignoreCase = true) ||
                scheme.equals("https", ignoreCase = true)) &&
                host.isNotBlank()
        } catch (_: Exception) {
            false
        }
    }
}
