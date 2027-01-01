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

    @Test
    fun cleanHtmlSummary_stripsMarkdownSourceLinkAndDate() {
        val raw = "Source: [GitHub Trending](https://github.com/trending) Date: 2026 12 31 Real summary text here."
        assertEquals("Real summary text here.", cleanHtmlSummary(raw))
    }

    @Test
    fun cleanHtmlSummary_stripsRawUrlAndStandaloneMarkdownLink() {
        val raw = "Read [the report](https://example.com/report) at https://example.com/raw for details."
        assertEquals("Read the report at for details.", cleanHtmlSummary(raw))
    }

    @Test
    fun cleanHtmlSummary_stripsTagsPrefix() {
        val raw = "Tags: trends, investment, capital flows, github, trending OmniRoute aggregates multi-provider telemetry."
        assertEquals("OmniRoute aggregates multi-provider telemetry.", cleanHtmlSummary(raw))
    }

    @Test
    fun cleanHtmlSummary_stripsDuplicatedLeadingTitle() {
        val raw = "cheaper-inference / OmniRoute cuts inference costs for every team."
        assertEquals(
            "cuts inference costs for every team.",
            cleanHtmlSummary(raw, title = "cheaper inference / OmniRoute")
        )
    }

    @Test
    fun cleanHtmlSummary_returnsEmptyForBoilerplateOnly() {
        val raw = "Source: [GitHub Trending](https://github.com/trending) Date: 2026 12 31 https://github.com/trending"
        assertEquals("", cleanHtmlSummary(raw))
        assertEquals("", cleanHtmlSummary("https://example.com/only-a-link"))
        assertEquals("", cleanHtmlSummary("Source: [GitHub](https://github.com)"))
    }

    @Test
    fun groupFeedItemsByCategory_groupsPreservingOrderAndFallsBackToGeneral() {
        fun item(title: String, category: String) = IntelFeedItem(
            title = title,
            source = "WIRE",
            link = "https://example.com/$title",
            pubDate = "--",
            category = category
        )

        val items = listOf(
            item("a", "tech"),
            item("b", ""),
            item("c", "TECH"),
            item("d", " science "),
            item("e", "General")
        )

        val grouped = groupFeedItemsByCategory(items)

        assertEquals(listOf("TECH", "GENERAL", "SCIENCE"), grouped.map { it.first })
        assertEquals(listOf("a", "c"), grouped[0].second.map { it.title })
        assertEquals(listOf("b", "e"), grouped[1].second.map { it.title })
        assertEquals(listOf("d"), grouped[2].second.map { it.title })
    }
}
