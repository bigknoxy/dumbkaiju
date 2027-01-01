package io.github.bigknoxy.dumbkaiju.data

import org.junit.Assert.assertEquals
import org.junit.Test

class IntelFeedParserHelperTest {

    @Test
    fun cleanHtmlSummary_stripsHtmlTagsAndDecodesEntities() {
        val raw = "<p>Kaiju &amp; friends &quot;attack&quot; &#39;again&#39; &apos;now&apos; &lt;soon&gt;</p>"
        assertEquals(
            "Kaiju & friends \"attack\" 'again' 'now' <soon>",
            cleanHtmlSummary(raw)
        )
    }

    @Test
    fun cleanHtmlSummary_collapsesWhitespaceAndTrims() {
        val raw = "  <div>Hello\n\n   <b>world</b>\t &nbsp;  again </div>  "
        assertEquals("Hello world again", cleanHtmlSummary(raw))
    }

    @Test
    fun cleanHtmlSummary_respectsMaxChars() {
        val raw = "<p>" + "a".repeat(50) + "</p>"
        val result = cleanHtmlSummary(raw, maxChars = 10)
        assertEquals(10, result.length)
        assertEquals("a".repeat(10), result)
    }

    @Test
    fun cleanHtmlSummary_handlesEmptyInput() {
        assertEquals("", cleanHtmlSummary(""))
        assertEquals("", cleanHtmlSummary("   <br/>  "))
    }
}
