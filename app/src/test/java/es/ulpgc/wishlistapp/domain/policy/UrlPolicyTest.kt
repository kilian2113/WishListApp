package es.ulpgc.wishlistapp.domain.policy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlPolicyTest {

    @Test
    fun acceptsHttpAndHttpsUrlsWithAHost() {
        assertTrue(UrlPolicy.isValid("https://www.amazon.es/producto"))
        assertTrue(UrlPolicy.isValid("http://ejemplo.com"))
        assertTrue(UrlPolicy.isValid("HTTPS://EJEMPLO.COM"))
    }

    @Test
    fun rejectsUrlsWithoutAnHttpSchemeOrHost() {
        assertFalse(UrlPolicy.isValid(""))
        assertFalse(UrlPolicy.isValid("hola"))
        assertFalse(UrlPolicy.isValid("www.amazon.es"))
        assertFalse(UrlPolicy.isValid("ftp://ejemplo.com"))
        assertFalse(UrlPolicy.isValid("https://"))
        assertFalse(UrlPolicy.isValid("javascript:alert(1)"))
        assertFalse(UrlPolicy.isValid("https://ejemplo con espacios.com"))
    }
}
