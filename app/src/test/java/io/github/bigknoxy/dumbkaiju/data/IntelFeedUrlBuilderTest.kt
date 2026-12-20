package io.github.bigknoxy.dumbkaiju.data

import org.junit.Assert.assertEquals
import org.junit.Test

class IntelFeedUrlBuilderTest {

    @Test
    fun buildFeedUrls_mapsAllKnownTopicsDeterministically() {
        val urls = buildFeedUrls(
            topics = setOf("WORLD", "TECH", "GAMING", "SCIENCE", "BUSINESS", "SPORTS", "ENTERTAINMENT"),
            keywords = emptyList(),
            customUrls = emptyList()
        )

        assertEquals(
            listOf(
                "https://news.google.com/rss/headlines/section/topic/TECHNOLOGY?hl=en-US&gl=US&ceid=US:en",
                "https://news.google.com/rss/headlines/section/topic/SCIENCE?hl=en-US&gl=US&ceid=US:en",
                "https://news.google.com/rss/headlines/section/topic/BUSINESS?hl=en-US&gl=US&ceid=US:en",
                "https://news.google.com/rss/headlines/section/topic/SPORTS?hl=en-US&gl=US&ceid=US:en",
                "https://news.google.com/rss/search?q=video+games&hl=en-US&gl=US&ceid=US:en",
                "https://news.google.com/rss/headlines/section/topic/ENTERTAINMENT?hl=en-US&gl=US&ceid=US:en",
                "https://news.google.com/rss/headlines/section/topic/WORLD?hl=en-US&gl=US&ceid=US:en"
            ),
            urls
        )
    }

    @Test
    fun buildFeedUrls_normalizesTopicsAndIgnoresUnknown() {
        val urls = buildFeedUrls(
            topics = setOf(" tech ", "gaming", "UNKNOWN_TOPIC"),
            keywords = emptyList(),
            customUrls = emptyList()
        )

        assertEquals(
            listOf(
                "https://news.google.com/rss/headlines/section/topic/TECHNOLOGY?hl=en-US&gl=US&ceid=US:en",
                "https://news.google.com/rss/search?q=video+games&hl=en-US&gl=US&ceid=US:en"
            ),
            urls
        )
    }

    @Test
    fun buildFeedUrls_encodesCustomKeywordsAndSkipsBlanks() {
        val urls = buildFeedUrls(
            topics = emptySet(),
            keywords = listOf("  kaiju movies  ", "", "   ", "AI & robotics"),
            customUrls = emptyList()
        )

        assertEquals(
            listOf(
                "https://news.google.com/rss/search?q=kaiju+movies&hl=en-US&gl=US&ceid=US:en",
                "https://news.google.com/rss/search?q=AI+%26+robotics&hl=en-US&gl=US&ceid=US:en"
            ),
            urls
        )
    }

    @Test
    fun buildFeedUrls_appendsValidCustomUrlsAndFiltersInvalid() {
        val urls = buildFeedUrls(
            topics = setOf("TECH"),
            keywords = listOf("godot"),
            customUrls = listOf(
                "  https://arstechnica.com/feed/  ",
                "http://feeds.example.org/tech.xml",
                "ftp://example.com/feed.xml",
                "javascript:alert(1)",
                "not a url",
                "https://",
                "https://example.com/has space.xml",
                "",
                "https://arstechnica.com/feed/"
            )
        )

        assertEquals(
            listOf(
                "https://news.google.com/rss/headlines/section/topic/TECHNOLOGY?hl=en-US&gl=US&ceid=US:en",
                "https://news.google.com/rss/search?q=godot&hl=en-US&gl=US&ceid=US:en",
                "https://arstechnica.com/feed/",
                "http://feeds.example.org/tech.xml"
            ),
            urls
        )
    }

    @Test
    fun buildFeedUrls_fallsBackToTopHeadlinesAndBbcWorldWhenEmpty() {
        val emptyUrls = buildFeedUrls(
            topics = emptySet(),
            keywords = emptyList(),
            customUrls = emptyList()
        )
        val invalidOnlyUrls = buildFeedUrls(
            topics = setOf("INVALID"),
            keywords = listOf("   "),
            customUrls = listOf("ftp://bad.example/rss", "not-a-url")
        )

        val expectedFallback = listOf(
            "https://news.google.com/rss?hl=en-US&gl=US&ceid=US:en",
            "https://feeds.bbci.co.uk/news/world/rss.xml"
        )
        assertEquals(expectedFallback, emptyUrls)
        assertEquals(expectedFallback, invalidOnlyUrls)
    }
}
