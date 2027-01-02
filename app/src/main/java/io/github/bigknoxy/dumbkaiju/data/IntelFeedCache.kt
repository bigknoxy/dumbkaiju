package io.github.bigknoxy.dumbkaiju.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class CachedFeedPayload(
    val savedAtMs: Long,
    val items: List<IntelFeedItem>
)

object IntelFeedCache {

    fun serializeFeedItems(items: List<IntelFeedItem>, savedAtMs: Long): String {
        val root = JSONObject()
        root.put("savedAtMs", savedAtMs)
        val itemsArray = JSONArray()
        items.forEach { item ->
            itemsArray.put(
                JSONObject().apply {
                    put("title", item.title)
                    put("link", item.link)
                    put("source", item.source)
                    put("pubDate", item.pubDate)
                    put("publishedAtLabel", item.publishedAtLabel)
                    put("publishedEpochMs", item.publishedEpochMs)
                    put("imageUrl", item.imageUrl ?: JSONObject.NULL)
                    put("summary", item.summary)
                    put("category", item.category)
                }
            )
        }
        root.put("items", itemsArray)
        return root.toString()
    }

    fun deserializeFeedItems(json: String): CachedFeedPayload? {
        if (json.isBlank()) return null
        return runCatching {
            val root = JSONObject(json)
            val itemsArray = root.optJSONArray("items") ?: return@runCatching null
            val items = ArrayList<IntelFeedItem>(itemsArray.length())
            for (index in 0 until itemsArray.length()) {
                val itemObject = itemsArray.optJSONObject(index) ?: continue
                deserializeFeedItem(itemObject)?.let { items.add(it) }
            }
            CachedFeedPayload(
                savedAtMs = root.optLong("savedAtMs", 0L),
                items = items
            )
        }.getOrNull()
    }

    fun saveToFile(file: File, items: List<IntelFeedItem>, savedAtMs: Long) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(serializeFeedItems(items, savedAtMs))
        }
    }

    fun loadFromFile(file: File): CachedFeedPayload? {
        if (!file.exists()) return null
        return runCatching {
            deserializeFeedItems(file.readText())
        }.getOrNull()
    }

    private fun deserializeFeedItem(itemObject: JSONObject): IntelFeedItem? {
        val title = itemObject.optString("title", "").trim()
        val link = itemObject.optString("link", "").trim()
        if (title.isEmpty() || link.isEmpty()) return null

        val publishedAtLabel = itemObject.optString("publishedAtLabel", "").ifBlank {
            itemObject.optString("pubDate", "--")
        }
        val pubDate = itemObject.optString("pubDate", "").ifBlank { publishedAtLabel }
        val imageUrl = if (itemObject.isNull("imageUrl")) {
            null
        } else {
            itemObject.optString("imageUrl", "").takeIf { it.isNotBlank() }
        }
        return IntelFeedItem(
            title = title,
            source = itemObject.optString("source", "WIRE"),
            link = link,
            pubDate = pubDate,
            imageUrl = imageUrl,
            summary = itemObject.optString("summary", ""),
            category = itemObject.optString("category", ""),
            publishedAtLabel = publishedAtLabel,
            publishedEpochMs = itemObject.optLong("publishedEpochMs", 0L)
        )
    }
}

fun serializeFeedItems(items: List<IntelFeedItem>, savedAtMs: Long): String =
    IntelFeedCache.serializeFeedItems(items, savedAtMs)

fun deserializeFeedItems(json: String): CachedFeedPayload? =
    IntelFeedCache.deserializeFeedItems(json)

fun saveToFile(file: File, items: List<IntelFeedItem>, savedAtMs: Long) =
    IntelFeedCache.saveToFile(file, items, savedAtMs)

fun loadFromFile(file: File): CachedFeedPayload? =
    IntelFeedCache.loadFromFile(file)
