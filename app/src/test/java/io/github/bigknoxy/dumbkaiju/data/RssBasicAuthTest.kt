package io.github.bigknoxy.dumbkaiju.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Base64

class RssBasicAuthTest {

    @Test
    fun parseUrlWithBasicAuth_extractsCredentialsAndStripsFromUrl() {
        val (cleanUrl, authHeader) = parseUrlWithBasicAuth(
            "http://news:secretPass@192.168.8.226:31338/feed.xml?limit=20"
        )
        assertEquals("http://192.168.8.226:31338/feed.xml?limit=20", cleanUrl)
        val expected = "Basic " + Base64.getEncoder()
            .encodeToString("news:secretPass".toByteArray(Charsets.UTF_8))
        assertEquals(expected, authHeader)
    }

    @Test
    fun parseUrlWithBasicAuth_leavesPlainUrlUntouched() {
        val url = "https://example.com/rss.xml"
        val (cleanUrl, authHeader) = parseUrlWithBasicAuth(url)
        assertEquals(url, cleanUrl)
        assertNull(authHeader)
    }
}
