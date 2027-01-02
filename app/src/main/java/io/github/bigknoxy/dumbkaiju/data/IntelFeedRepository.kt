package io.github.bigknoxy.dumbkaiju.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.util.Xml
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val GOOGLE_TOP_HEADLINES_RSS_URL = "https://news.google.com/rss?hl=en-US&gl=US&ceid=US:en"
private const val BBC_WORLD_RSS_URL = "https://feeds.bbci.co.uk/news/world/rss.xml"

private val TOPIC_RSS_URLS: Map<String, String> = mapOf(
    "TECH" to "https://news.google.com/rss/headlines/section/topic/TECHNOLOGY?hl=en-US&gl=US&ceid=US:en",
    "SCIENCE" to "https://news.google.com/rss/headlines/section/topic/SCIENCE?hl=en-US&gl=US&ceid=US:en",
    "BUSINESS" to "https://news.google.com/rss/headlines/section/topic/BUSINESS?hl=en-US&gl=US&ceid=US:en",
    "SPORTS" to "https://news.google.com/rss/headlines/section/topic/SPORTS?hl=en-US&gl=US&ceid=US:en",
    "GAMING" to "https://news.google.com/rss/search?q=video+games&hl=en-US&gl=US&ceid=US:en",
    "ENTERTAINMENT" to "https://news.google.com/rss/headlines/section/topic/ENTERTAINMENT?hl=en-US&gl=US&ceid=US:en",
    "WORLD" to "https://news.google.com/rss/headlines/section/topic/WORLD?hl=en-US&gl=US&ceid=US:en"
)

fun sanitizeCustomFeedUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val lower = trimmed.lowercase(Locale.US)
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) return null
    val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return null
    val host = parsed.host?.trim().orEmpty()
    return if (host.isNotEmpty()) trimmed else null
}

fun buildFeedUrls(
    topics: Set<String>,
    keywords: List<String>,
    customUrls: List<String>
): List<String> {
    val normalizedTopics = topics
        .map { it.trim().uppercase(Locale.US) }
        .filter { it in TOPIC_RSS_URLS }
        .toSet()

    val urls = buildList {
        TOPIC_RSS_URLS.forEach { (topicKey, feedUrl) ->
            if (topicKey in normalizedTopics) {
                add(feedUrl)
            }
        }
        keywords.forEach { rawKeyword ->
            val trimmedKeyword = rawKeyword.trim()
            if (trimmedKeyword.isNotEmpty()) {
                val encoded = URLEncoder.encode(trimmedKeyword, "UTF-8")
                add("https://news.google.com/rss/search?q=$encoded&hl=en-US&gl=US&ceid=US:en")
            }
        }
        customUrls.forEach { rawUrl ->
            sanitizeCustomFeedUrl(rawUrl)?.let { add(it) }
        }
    }.distinct()

    return urls.ifEmpty {
        listOf(GOOGLE_TOP_HEADLINES_RSS_URL, BBC_WORLD_RSS_URL)
    }
}

data class IntelFeedItem(
    val title: String,
    val source: String,
    val link: String,
    val pubDate: String,
    val imageUrl: String? = null,
    val summary: String = "",
    val category: String = "",
    val publishedAtLabel: String = pubDate,
    val publishedEpochMs: Long = 0L
)

private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
private val HTML_WHITESPACE_REGEX = Regex("""\s+""")
private val HTML_ENTITY_REGEX = Regex(
    """&(amp|lt|gt|quot|apos|#39|nbsp);""",
    RegexOption.IGNORE_CASE
)
private val TITLE_DATE_SUFFIX_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
private val MARKDOWN_SOURCE_LINK_REGEX = Regex(
    """Source:\s*\[[^\]]*\]\([^)]*\)""",
    RegexOption.IGNORE_CASE
)
private val MARKDOWN_LINK_REGEX = Regex("""\[([^\]]+)\]\(https?://[^)]+\)""")
private val RAW_URL_REGEX = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
private val DATE_PREFIX_REGEX = Regex(
    """Date:\s*\d{4}[-/ ]\d{2}[-/ ]\d{2}""",
    RegexOption.IGNORE_CASE
)
private val TAGS_PREFIX_REGEX = Regex(
    """Tags:\s*(?:[a-z0-9_-]+(?:,\s*|\s+))*?[a-z0-9_-]+(?:\s+|$)(?=(?:[A-Z][A-Za-z]*:|arXiv:|[A-Z][A-Za-z]*\s+[a-z])|$)"""
)
private const val MIN_SUMMARY_LENGTH = 12

private fun normalizeTitleKey(text: String): String =
    text.filter { it.isLetterOrDigit() }.lowercase(Locale.US)

private fun stripDuplicatedLeadingTitle(text: String, title: String): String {
    val normalizedTitle = normalizeTitleKey(title)
    if (normalizedTitle.isEmpty() || text.isEmpty()) return text
    val normalizedPrefix = StringBuilder(normalizedTitle.length)
    var cutIndex = -1
    for (index in text.indices) {
        val ch = text[index]
        if (ch.isLetterOrDigit()) {
            normalizedPrefix.append(ch.lowercaseChar())
            if (normalizedPrefix.length == normalizedTitle.length) {
                if (normalizedPrefix.toString() == normalizedTitle) {
                    cutIndex = index + 1
                }
                break
            }
        }
    }
    if (cutIndex < 0) return text
    val remainder = text.substring(cutIndex).trimStart { it.isWhitespace() || it in "-:|/\u2022\u00b7" }
    return remainder
}

fun cleanHtmlSummary(raw: String, title: String = "", maxChars: Int = 600): String {
    if (raw.isBlank() || maxChars <= 0) return ""
    val stripped = raw.replace(HTML_TAG_REGEX, " ")
    val decoded = HTML_ENTITY_REGEX.replace(stripped) { match ->
        when (match.groupValues[1].lowercase(Locale.US)) {
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            "quot" -> "\""
            "apos", "#39" -> "'"
            "nbsp" -> " "
            else -> match.value
        }
    }
    var cleaned = decoded
        .replace(MARKDOWN_SOURCE_LINK_REGEX, " ")
        .replace(MARKDOWN_LINK_REGEX, "$1")
        .replace(RAW_URL_REGEX, " ")
        .replace(DATE_PREFIX_REGEX, " ")
        .replace(TAGS_PREFIX_REGEX, " ")
    if (title.isNotBlank()) {
        cleaned = stripDuplicatedLeadingTitle(cleaned, title)
    }
    cleaned = cleaned.replace(HTML_WHITESPACE_REGEX, " ").trim()
    if (cleaned.length < MIN_SUMMARY_LENGTH || cleaned.none { it.isLetterOrDigit() }) {
        return ""
    }
    return if (cleaned.length > maxChars) cleaned.take(maxChars).trimEnd() else cleaned
}

fun groupFeedItemsByCategory(
    items: List<IntelFeedItem>
): List<Pair<String, List<IntelFeedItem>>> {
    val grouped = LinkedHashMap<String, MutableList<IntelFeedItem>>()
    items.forEach { item ->
        val category = item.category.trim().uppercase(Locale.US).ifBlank { "GENERAL" }
        grouped.getOrPut(category) { ArrayList() }.add(item)
    }
    return grouped.map { (category, groupItems) -> category to groupItems.toList() }
}

sealed interface IntelFeedUiState {
    data object Loading : IntelFeedUiState
    data class Ready(val items: List<IntelFeedItem>) : IntelFeedUiState
    data class Error(val message: String) : IntelFeedUiState
}

object FeedImageCache {

    private const val MAX_CACHED_IMAGES = 20
    private const val MAX_FAILED_URLS = 40
    private const val MAX_TARGET_WIDTH_PX = 320
    private const val CONNECT_TIMEOUT_MS = 5_000
    private const val READ_TIMEOUT_MS = 5_000
    private const val MAX_IMAGE_BYTES = 2 * 1024 * 1024
    private const val USER_AGENT = "DumbKaiju-Android"

    private val cache = LruCache<String, ImageBitmap>(MAX_CACHED_IMAGES)
    private val failedUrls = LruCache<String, Boolean>(MAX_FAILED_URLS)

    fun getCached(url: String): ImageBitmap? = cache.get(url)

    fun clearFailed() {
        failedUrls.evictAll()
    }

    suspend fun loadImage(url: String): ImageBitmap? {
        if (url.isBlank()) return null
        cache.get(url)?.let { return it }
        if (failedUrls.get(url) == true) return null

        return withContext(Dispatchers.IO) {
            cache.get(url)?.let { return@withContext it }
            val bitmap = fetchAndDecodeBitmap(url)
            if (bitmap != null) {
                bitmap.asImageBitmap().also { imageBitmap ->
                    cache.put(url, imageBitmap)
                }
            } else {
                failedUrls.put(url, true)
                null
            }
        }
    }

    private fun fetchAndDecodeBitmap(url: String): Bitmap? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (connection.responseCode !in 200..299) return null

            val bytes = connection.inputStream.use { readBoundedBytes(it, MAX_IMAGE_BYTES) }
                ?: return null
            if (bytes.isEmpty()) return null

            val boundsOpts = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(boundsOpts.outWidth, MAX_TARGET_WIDTH_PX)
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun readBoundedBytes(stream: InputStream, maxBytes: Int): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun calculateInSampleSize(rawWidth: Int, targetWidth: Int): Int {
        var sampleSize = 1
        while (rawWidth / sampleSize > targetWidth) {
            sampleSize *= 2
        }
        return sampleSize
    }
}

class IntelFeedRepository {

    private val cacheLock = Any()
    private var cachedItems: List<IntelFeedItem>? = null
    private var cachedSignature: String? = null
    private var cachedAtMs: Long = 0L

    private data class FeedFetchResult(
        val items: List<IntelFeedItem> = emptyList(),
        val errorMessage: String? = null
    )

    fun invalidateCache() {
        synchronized(cacheLock) {
            cachedItems = null
            cachedSignature = null
            cachedAtMs = 0L
        }
    }

    suspend fun getFeed(
        topics: Set<String> = LauncherSettings.DEFAULT_INTEL_TOPICS,
        keywords: List<String> = emptyList(),
        customUrls: List<String> = emptyList(),
        forceRefresh: Boolean = false
    ): IntelFeedUiState = withContext(Dispatchers.IO) {
        val urls = buildFeedUrls(topics, keywords, customUrls).take(MAX_FEED_URLS)
        val signature = urls.joinToString("|")
        val now = System.currentTimeMillis()
        val cachedSnapshot = synchronized(cacheLock) {
            val existing = cachedItems
            val matchesSignature = cachedSignature == signature
            if (!forceRefresh && existing != null && matchesSignature && (now - cachedAtMs) < CACHE_TTL_MS) {
                return@withContext IntelFeedUiState.Ready(existing)
            }
            if (matchesSignature) existing else null
        }

        if (forceRefresh) {
            FeedImageCache.clearFailed()
        }

        val results = coroutineScope {
            urls.map { url ->
                async { fetchFeed(url, defaultSourceForUrl(url)) }
            }.awaitAll()
        }

        val merged = mergeFeedItems(results.map { it.items })

        if (merged.isEmpty()) {
            val errorMsg = results.firstNotNullOfOrNull { it.errorMessage } ?: "OFFLINE"
            return@withContext cachedSnapshot
                ?.takeIf { !forceRefresh }
                ?.let { IntelFeedUiState.Ready(it) }
                ?: IntelFeedUiState.Error(errorMsg)
        }

        synchronized(cacheLock) {
            cachedItems = merged
            cachedSignature = signature
            cachedAtMs = System.currentTimeMillis()
        }
        IntelFeedUiState.Ready(merged)
    }

    private fun defaultSourceForUrl(url: String): String {
        val lower = url.lowercase(Locale.US)
        return when {
            "news.google.com" in lower -> DEFAULT_SOURCE
            "bbci.co.uk" in lower -> BBC_SOURCE
            else -> runCatching {
                URI(url).host
                    ?.removePrefix("www.")
                    ?.removePrefix("feeds.")
                    ?.uppercase(Locale.US)
                    ?.takeIf { it.isNotBlank() }
            }.getOrNull() ?: CUSTOM_RSS_SOURCE
        }
    }

    private fun fetchFeed(url: String, defaultSource: String): FeedFetchResult {
        var lastResult = FeedFetchResult(errorMessage = "OFFLINE")
        repeat(2) { attempt ->
            var connection: HttpURLConnection? = null
            try {
                val (cleanUrl, authHeader) = parseUrlWithBasicAuth(url)
                connection = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", USER_AGENT)
                    if (authHeader != null) {
                        setRequestProperty("Authorization", authHeader)
                    }
                }

                val code = connection.responseCode
                if (code !in 200..299) {
                    return FeedFetchResult(errorMessage = "HTTP $code")
                }

                val parsed = connection.inputStream.use { stream ->
                    parseRssFeed(stream, defaultSource)
                }
                return FeedFetchResult(items = parsed)
            } catch (e: SocketTimeoutException) {
                lastResult = FeedFetchResult(
                    errorMessage = e.message?.uppercase(Locale.US)?.take(32) ?: "TIMEOUT"
                )
            } catch (e: IOException) {
                lastResult = FeedFetchResult(
                    errorMessage = e.message?.uppercase(Locale.US)?.take(32) ?: "OFFLINE"
                )
            } catch (e: Exception) {
                return FeedFetchResult(
                    errorMessage = e.message?.uppercase(Locale.US)?.take(32) ?: "OFFLINE"
                )
            } finally {
                connection?.disconnect()
            }
            if (attempt == 0) {
                runCatching { Thread.sleep(RETRY_BACKOFF_MS) }
            }
        }
        return lastResult
    }

    private fun mergeFeedItems(feedLists: List<List<IntelFeedItem>>): List<IntelFeedItem> {
        val seenLinks = HashSet<String>(MAX_ITEMS * 2)
        val seenTitles = HashSet<String>(MAX_ITEMS * 2)

        fun tryClaim(item: IntelFeedItem): Boolean {
            val normLink = item.link.trim()
            val normTitle = item.title.lowercase(Locale.US).trim()
            return seenLinks.add(normLink) && seenTitles.add(normTitle)
        }

        val interleaved = ArrayList<IntelFeedItem>()
        val maxDepth = feedLists.maxOfOrNull { it.size } ?: 0
        for (index in 0 until maxDepth) {
            for (feed in feedLists) {
                if (index < feed.size) {
                    interleaved.add(feed[index])
                }
            }
        }

        val withImages = ArrayList<IntelFeedItem>(MAX_ITEMS)
        val withoutImages = ArrayList<IntelFeedItem>(MAX_ITEMS)
        for (item in interleaved) {
            if (item.imageUrl != null) withImages.add(item) else withoutImages.add(item)
        }

        val result = ArrayList<IntelFeedItem>(MAX_ITEMS)
        for (item in withImages) {
            if (result.size >= MAX_ITEMS) break
            if (tryClaim(item)) result.add(item)
        }
        for (item in withoutImages) {
            if (result.size >= MAX_ITEMS) break
            if (tryClaim(item)) result.add(item)
        }
        return result
    }

    private fun parseRssFeed(
        inputStream: InputStream,
        defaultSource: String
    ): List<IntelFeedItem> {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(inputStream, null)
        }

        val items = ArrayList<IntelFeedItem>(MAX_ITEMS_PER_FEED)
        var insideItem = false
        var capturingChannelTitle = false
        var categoryLocked = false
        var currentTag: String? = null
        val channelTitleBuilder = StringBuilder()
        val titleBuilder = StringBuilder()
        val linkBuilder = StringBuilder()
        val pubDateBuilder = StringBuilder()
        val sourceBuilder = StringBuilder()
        val creatorBuilder = StringBuilder()
        val categoryBuilder = StringBuilder()
        val descriptionBuilder = StringBuilder()
        val contentEncodedBuilder = StringBuilder()
        var itemImageUrl: String? = null

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name
                    if (name.equals("item", ignoreCase = true)) {
                        insideItem = true
                        capturingChannelTitle = false
                        titleBuilder.clear()
                        linkBuilder.clear()
                        pubDateBuilder.clear()
                        sourceBuilder.clear()
                        creatorBuilder.clear()
                        categoryBuilder.clear()
                        categoryLocked = false
                        descriptionBuilder.clear()
                        contentEncodedBuilder.clear()
                        itemImageUrl = null
                        currentTag = null
                    } else if (insideItem) {
                        currentTag = name
                        if (itemImageUrl == null) {
                            itemImageUrl = extractMediaImageUrl(parser, name)
                        }
                    } else if (name.equals("title", ignoreCase = true) && channelTitleBuilder.isEmpty()) {
                        capturingChannelTitle = true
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
                            currentTag.equals("creator", ignoreCase = true) ||
                                currentTag.equals("dc:creator", ignoreCase = true) ->
                                creatorBuilder.append(text)
                            currentTag.equals("category", ignoreCase = true) -> {
                                if (!categoryLocked) categoryBuilder.append(text)
                            }
                            currentTag.equals("description", ignoreCase = true) -> descriptionBuilder.append(text)
                            currentTag.equals("content:encoded", ignoreCase = true) ||
                                currentTag.equals("encoded", ignoreCase = true) ->
                                contentEncodedBuilder.append(text)
                        }
                    } else if (capturingChannelTitle) {
                        channelTitleBuilder.append(parser.text ?: "")
                    }
                }

                XmlPullParser.END_TAG -> {
                    val name = parser.name
                    if (name.equals("item", ignoreCase = true) && insideItem) {
                        val resolvedImageUrl = itemImageUrl
                            ?: extractImageUrlFromHtml(contentEncodedBuilder.toString())
                            ?: extractImageUrlFromHtml(descriptionBuilder.toString())
                        val rawSummary = descriptionBuilder.toString().ifBlank {
                            contentEncodedBuilder.toString()
                        }

                        buildCleanItem(
                            rawTitle = titleBuilder.toString(),
                            rawSource = sourceBuilder.toString(),
                            rawLink = linkBuilder.toString(),
                            rawPubDate = pubDateBuilder.toString(),
                            imageUrl = resolvedImageUrl,
                            rawCreator = creatorBuilder.toString(),
                            rawCategory = categoryBuilder.toString(),
                            channelTitle = channelTitleBuilder.toString(),
                            rawSummary = rawSummary,
                            defaultSource = defaultSource
                        )?.let { item ->
                            items.add(item)
                            if (items.size >= MAX_ITEMS_PER_FEED) {
                                return items
                            }
                        }
                        insideItem = false
                        currentTag = null
                    } else if (insideItem) {
                        if (name.equals("category", ignoreCase = true) &&
                            categoryBuilder.isNotBlank()
                        ) {
                            categoryLocked = true
                        }
                        if (name.equals(currentTag, ignoreCase = true)) {
                            currentTag = null
                        }
                    } else if (capturingChannelTitle && name.equals("title", ignoreCase = true)) {
                        capturingChannelTitle = false
                    }
                }
            }
            eventType = parser.next()
        }
        return items
    }

    private fun extractMediaImageUrl(parser: XmlPullParser, tagName: String): String? {
        return when {
            tagName.equals("media:content", ignoreCase = true) -> {
                val medium = parser.getAttributeValue(null, "medium")
                val type = parser.getAttributeValue(null, "type")
                val isImage = (medium == null || medium.equals("image", ignoreCase = true)) &&
                    (type == null || type.startsWith("image/", ignoreCase = true))
                if (isImage) sanitizeImageUrl(parser.getAttributeValue(null, "url")) else null
            }

            tagName.equals("media:thumbnail", ignoreCase = true) -> {
                sanitizeImageUrl(parser.getAttributeValue(null, "url"))
            }

            tagName.equals("enclosure", ignoreCase = true) -> {
                val type = parser.getAttributeValue(null, "type")
                val rawUrl = parser.getAttributeValue(null, "url")
                val isImage = type?.startsWith("image/", ignoreCase = true) == true ||
                    (type == null && rawUrl != null && IMAGE_EXT_REGEX.containsMatchIn(rawUrl))
                if (isImage) sanitizeImageUrl(rawUrl) else null
            }

            else -> null
        }
    }

    private fun extractImageUrlFromHtml(html: String): String? {
        if (html.isBlank()) return null
        for (match in IMG_TAG_REGEX.findAll(html)) {
            val tag = match.value
            if (TINY_DIM_REGEX.containsMatchIn(tag)) continue
            val candidate = sanitizeImageUrl(match.groupValues.getOrNull(2)) ?: continue
            if (TRACKING_PIXEL_REGEX.containsMatchIn(candidate)) continue
            return candidate
        }
        return null
    }

    private fun sanitizeImageUrl(raw: String?): String? {
        val cleaned = raw?.trim()?.replace("&amp;", "&")?.takeIf { it.isNotEmpty() } ?: return null
        return if (cleaned.startsWith("https://", ignoreCase = true) ||
            cleaned.startsWith("http://", ignoreCase = true)
        ) {
            cleaned
        } else {
            null
        }
    }

    private fun buildCleanItem(
        rawTitle: String,
        rawSource: String,
        rawLink: String,
        rawPubDate: String,
        imageUrl: String?,
        rawCreator: String,
        rawCategory: String,
        channelTitle: String,
        rawSummary: String,
        defaultSource: String
    ): IntelFeedItem? {
        val trimmedTitle = rawTitle.trim()
        val trimmedLink = rawLink.trim()
        if (trimmedTitle.isEmpty() || trimmedLink.isEmpty()) return null

        var title = trimmedTitle
        var titleSuffixSource = ""
        val sepIndex = title.lastIndexOf(" - ")
        if (sepIndex > 0 && sepIndex < title.length - 3) {
            val suffix = title.substring(sepIndex + 3).trim()
            if (suffix.isNotEmpty() && !TITLE_DATE_SUFFIX_REGEX.matches(suffix)) {
                titleSuffixSource = suffix
                title = title.substring(0, sepIndex).trim().ifEmpty { trimmedTitle }
            }
        }

        val resolvedSource = rawSource.trim()
            .ifEmpty { titleSuffixSource }
            .ifEmpty { rawCreator.trim() }
            .ifEmpty { rawCategory.trim() }
            .ifEmpty { channelTitle.trim() }
            .ifEmpty { defaultSource }
            .replace(HTML_WHITESPACE_REGEX, " ")
            .trim()
            .uppercase(Locale.US)
            .ifEmpty { defaultSource.uppercase(Locale.US) }

        val cleanedCategory = rawCategory
            .replace(HTML_WHITESPACE_REGEX, " ")
            .trim()
            .uppercase(Locale.US)

        return IntelFeedItem(
            title = title,
            source = resolvedSource,
            link = trimmedLink,
            pubDate = formatPubDate(rawPubDate.trim()),
            imageUrl = imageUrl,
            summary = cleanHtmlSummary(rawSummary, title = title),
            category = cleanedCategory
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
        private const val CACHE_TTL_MS = 30L * 60L * 1000L
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 25_000
        private const val RETRY_BACKOFF_MS = 1_000L
        private const val MAX_FEED_URLS = 6
        private const val MAX_ITEMS = 500
        private const val MAX_ITEMS_PER_FEED = 500
        private const val USER_AGENT = "DumbKaiju-Android"
        private const val DEFAULT_SOURCE = "WIRE"
        private const val BBC_SOURCE = "BBC WORLD"
        private const val CUSTOM_RSS_SOURCE = "RSS"

        private val IMG_TAG_REGEX = Regex(
            """<img\b[^>]*?\bsrc\s*=\s*(["'])([^"']+)\1[^>]*>""",
            RegexOption.IGNORE_CASE
        )
        private val TINY_DIM_REGEX = Regex(
            """\b(?:width|height)\s*=\s*["']?1["']?(?:\s|>|/)""",
            RegexOption.IGNORE_CASE
        )
        private val TRACKING_PIXEL_REGEX = Regex(
            """(?:pixel|tracking|spacer|1x1)""",
            RegexOption.IGNORE_CASE
        )
        private val IMAGE_EXT_REGEX = Regex(
            """\.(?:jpe?g|png|webp)(?:\?|$)""",
            RegexOption.IGNORE_CASE
        )

        private val RSS_DATE_PATTERNS = listOf(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "dd MMM yyyy HH:mm:ss zzz"
        )
    }
}

internal fun parseUrlWithBasicAuth(rawUrl: String): Pair<String, String?> {
    return try {
        val uri = URI(rawUrl)
        val rawUserInfo = uri.rawUserInfo
        if (rawUserInfo.isNullOrBlank()) {
            rawUrl to null
        } else {
            val decoded = java.net.URLDecoder.decode(rawUserInfo, "UTF-8")
            val encoded = java.util.Base64.getEncoder()
                .encodeToString(decoded.toByteArray(Charsets.UTF_8))
            val cleanUri = URI(
                uri.scheme,
                null,
                uri.host,
                uri.port,
                uri.rawPath,
                uri.rawQuery,
                uri.rawFragment
            )
            cleanUri.toASCIIString() to "Basic $encoded"
        }
    } catch (_: Exception) {
        rawUrl to null
    }
}
