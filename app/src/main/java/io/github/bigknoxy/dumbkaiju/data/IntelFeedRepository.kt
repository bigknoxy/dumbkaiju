package io.github.bigknoxy.dumbkaiju.data

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class IntelFeedItem(
    val title: String,
    val source: String,
    val link: String,
    val pubDate: String
)

sealed interface IntelFeedUiState {
    data object Loading : IntelFeedUiState
    data class Ready(val items: List<IntelFeedItem>) : IntelFeedUiState
    data class Error(val message: String) : IntelFeedUiState
}

class IntelFeedRepository {

    private val cacheLock = Any()
    private var cachedItems: List<IntelFeedItem>? = null
    private var cachedAtMs: Long = 0L

    suspend fun getFeed(forceRefresh: Boolean = false): IntelFeedUiState = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cachedSnapshot = synchronized(cacheLock) {
            val existing = cachedItems
            if (!forceRefresh && existing != null && (now - cachedAtMs) < CACHE_TTL_MS) {
                return@withContext IntelFeedUiState.Ready(existing)
            }
            existing
        }

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(RSS_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext cachedSnapshot
                    ?.takeIf { !forceRefresh }
                    ?.let { IntelFeedUiState.Ready(it) }
                    ?: IntelFeedUiState.Error("HTTP $code")
            }

            val parsed = connection.inputStream.use { stream ->
                parseRssFeed(stream)
            }

            synchronized(cacheLock) {
                cachedItems = parsed
                cachedAtMs = System.currentTimeMillis()
            }
            IntelFeedUiState.Ready(parsed)
        } catch (e: Exception) {
            cachedSnapshot
                ?.takeIf { !forceRefresh }
                ?.let { IntelFeedUiState.Ready(it) }
                ?: IntelFeedUiState.Error(
                    e.message?.uppercase(Locale.US)?.take(32) ?: "OFFLINE"
                )
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseRssFeed(inputStream: InputStream): List<IntelFeedItem> {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(inputStream, null)
        }

        val items = ArrayList<IntelFeedItem>(MAX_ITEMS)
        var insideItem = false
        var currentTag: String? = null
        val titleBuilder = StringBuilder()
        val linkBuilder = StringBuilder()
        val pubDateBuilder = StringBuilder()
        val sourceBuilder = StringBuilder()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name
                    if (name.equals("item", ignoreCase = true)) {
                        insideItem = true
                        titleBuilder.clear()
                        linkBuilder.clear()
                        pubDateBuilder.clear()
                        sourceBuilder.clear()
                        currentTag = null
                    } else if (insideItem) {
                        currentTag = name
                    }
                }

                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    if (insideItem && currentTag != null) {
                        val text = parser.text ?: ""
                        when {
                            currentTag.equals("title", ignoreCase = true) -> titleBuilder.append(text)
                            currentTag.equals("link", ignoreCase = true) -> linkBuilder.append(text)
                            currentTag.equals("pubDate", ignoreCase = true) -> pubDateBuilder.append(text)
                            currentTag.equals("source", ignoreCase = true) -> sourceBuilder.append(text)
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    val name = parser.name
                    if (name.equals("item", ignoreCase = true) && insideItem) {
                        buildCleanItem(
                            rawTitle = titleBuilder.toString(),
                            rawSource = sourceBuilder.toString(),
                            rawLink = linkBuilder.toString(),
                            rawPubDate = pubDateBuilder.toString()
                        )?.let { item ->
                            items.add(item)
                            if (items.size >= MAX_ITEMS) {
                                return items
                            }
                        }
                        insideItem = false
                        currentTag = null
                    } else if (insideItem && name.equals(currentTag, ignoreCase = true)) {
                        currentTag = null
                    }
                }
            }
            eventType = parser.next()
        }
        return items
    }

    private fun buildCleanItem(
        rawTitle: String,
        rawSource: String,
        rawLink: String,
        rawPubDate: String
    ): IntelFeedItem? {
        val trimmedTitle = rawTitle.trim()
        val trimmedLink = rawLink.trim()
        if (trimmedTitle.isEmpty() || trimmedLink.isEmpty()) return null

        var source = rawSource.trim()
        var title = trimmedTitle
        if (source.isNotEmpty()) {
            val suffix = " - $source"
            if (title.endsWith(suffix, ignoreCase = true) && title.length > suffix.length) {
                title = title.dropLast(suffix.length).trim()
            }
        } else {
            val sepIndex = title.lastIndexOf(" - ")
            if (sepIndex > 0 && sepIndex < title.length - 3) {
                source = title.substring(sepIndex + 3).trim()
                title = title.substring(0, sepIndex).trim()
            } else {
                source = DEFAULT_SOURCE
            }
        }

        return IntelFeedItem(
            title = title,
            source = source.ifEmpty { DEFAULT_SOURCE },
            link = trimmedLink,
            pubDate = formatPubDate(rawPubDate.trim())
        )
    }

    private fun formatPubDate(raw: String): String {
        if (raw.isEmpty()) return "--"
        val parsedDate = parseRssDate(raw) ?: return raw.uppercase(Locale.US).take(18)
        val diffMs = System.currentTimeMillis() - parsedDate.time
        return when {
            diffMs < 0L -> SimpleDateFormat("HH:mm", Locale.US).format(parsedDate)
            diffMs < 60L * 60L * 1000L -> "${maxOf(1L, diffMs / 60_000L)}M AGO"
            diffMs < 24L * 60L * 60L * 1000L -> "${diffMs / 3_600_000L}H AGO"
            else -> SimpleDateFormat("MMM dd HH:mm", Locale.US)
                .format(parsedDate)
                .uppercase(Locale.US)
        }
    }

    private fun parseRssDate(raw: String): Date? {
        for (pattern in RSS_DATE_PATTERNS) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).parse(raw)
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    companion object {
        private const val RSS_URL = "https://news.google.com/rss?hl=en-US&gl=US&ceid=US:en"
        private const val CACHE_TTL_MS = 30L * 60L * 1000L
        private const val MAX_ITEMS = 15
        private const val USER_AGENT = "DumbKaiju-Android"
        private const val DEFAULT_SOURCE = "WIRE"

        private val RSS_DATE_PATTERNS = listOf(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "dd MMM yyyy HH:mm:ss zzz"
        )
    }
}
