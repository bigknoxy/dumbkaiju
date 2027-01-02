package io.github.bigknoxy.dumbkaiju.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class IntelFeedCacheTest {

    private fun sampleItems() = listOf(
        IntelFeedItem(
            title = "Kaiju Sighted Off Coast",
            source = "WIRE",
            link = "https://example.com/kaiju",
            pubDate = "5M AGO",
            imageUrl = "https://example.com/kaiju.jpg",
            summary = "Giant monster reported near the harbor.",
            category = "WORLD",
            publishedAtLabel = "5M AGO",
            publishedEpochMs = 1_700_000_000_000L
        ),
        IntelFeedItem(
            title = "Mecha Program Announced",
            source = "BBC WORLD",
            link = "https://example.com/mecha",
            pubDate = "2H AGO",
            imageUrl = null,
            summary = "New defense initiative details.",
            category = "TECH",
            publishedAtLabel = "2H AGO",
            publishedEpochMs = 1_700_000_500_000L
        )
    )

    @Test
    fun serializeAndDeserialize_roundTripsAllFields() {
        val savedAt = 1_700_001_000_000L
        val original = sampleItems()

        val json = serializeFeedItems(original, savedAt)
        val restored = deserializeFeedItems(json)

        assertTrue(json.contains("publishedAtLabel"))
        assertTrue(json.contains("publishedEpochMs"))
        assertEquals(CachedFeedPayload(savedAt, original), restored)
    }

    @Test
    fun deserializeFeedItems_ignoresEmptyOrCorruptJson() {
        assertNull(deserializeFeedItems(""))
        assertNull(deserializeFeedItems("   "))
        assertNull(deserializeFeedItems("not valid json"))
        assertNull(deserializeFeedItems("{}"))
        assertNull(deserializeFeedItems("{\"items\":\"not-an-array\"}"))
    }

    @Test
    fun deserializeFeedItems_handlesEmptyItemList() {
        val payload = deserializeFeedItems(serializeFeedItems(emptyList(), 42L))
        assertEquals(CachedFeedPayload(42L, emptyList()), payload)
    }

    @Test
    fun saveAndLoadFile_roundTripsAndHandlesMissingOrCorruptFile() {
        val file = File.createTempFile("intel_feed_cache", ".json")
        try {
            val original = sampleItems()
            saveToFile(file, original, 123L)
            assertEquals(CachedFeedPayload(123L, original), loadFromFile(file))

            file.writeText("corrupt{{{")
            assertNull(loadFromFile(file))

            file.delete()
            assertNull(loadFromFile(file))
        } finally {
            file.delete()
        }
    }
}
