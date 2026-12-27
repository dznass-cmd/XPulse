package com.xpulse.wear.data.parser

import com.xpulse.wear.data.model.FeedUrlValidator
import com.xpulse.wear.data.model.TweetItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.security.MessageDigest
import javax.xml.parsers.DocumentBuilderFactory

class FeedParseException(message: String, cause: Throwable? = null) : Exception(message, cause)

object FeedParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val handleInPathRegex = Regex("/([A-Za-z0-9_]{1,15})/status/\\d+")
    private val rtPrefixRegex = Regex("^(RT\\s+by\\s+@?([A-Za-z0-9_]{1,15})\\s*[:\\-]\\s*|RT\\s+@([A-Za-z0-9_]{1,15})\\s*[:\\-]\\s*)", RegexOption.IGNORE_CASE)
    private val replyPrefixRegex = Regex("^(R\\s+to\\s+@([A-Za-z0-9_]{1,15})\\s*[:\\-]?\\s*|Reply\\s+to\\s+@([A-Za-z0-9_]{1,15})\\s*[:\\-]?\\s*)", RegexOption.IGNORE_CASE)
    private val handleInTextRegex = Regex("(?:^|[\\s(])@([A-Za-z0-9_]{1,15})")

    fun parse(rawContent: String, sourceUrl: String, nowMillis: Long = System.currentTimeMillis()): List<TweetItem> {
        val trimmed = rawContent.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        if (trimmed.isEmpty()) {
            throw FeedParseException("Empty feed response")
        }
        val feedLabel = FeedUrlValidator.shortLabel(sourceUrl)
        return when {
            trimmed.startsWith("{") || trimmed.startsWith("[") -> parseJson(trimmed, sourceUrl, feedLabel, nowMillis)
            trimmed.startsWith("<") -> parseXml(trimmed, sourceUrl, feedLabel, nowMillis)
            else -> throw FeedParseException("Unsupported feed format (expected RSS, Atom, or JSON)")
        }
    }

    private fun parseXml(
        xml: String,
        sourceUrl: String,
        feedLabel: String,
        nowMillis: Long
    ): List<TweetItem> {
        val doc = try {
            parseSecureXmlDocument(xml)
        } catch (e: Exception) {
            throw FeedParseException("Invalid XML feed", e)
        }

        val root = doc.documentElement ?: throw FeedParseException("Missing XML root element")
        val rootName = localNameOf(root).lowercase()

        return when (rootName) {
            "rss", "rdf" -> parseRss(root, sourceUrl, feedLabel, nowMillis)
            "feed" -> parseAtom(root, sourceUrl, feedLabel, nowMillis)
            else -> {
                val items = parseRss(root, sourceUrl, feedLabel, nowMillis)
                if (items.isNotEmpty()) items else parseAtom(root, sourceUrl, feedLabel, nowMillis)
            }
        }
    }

    private val hexChars = "0123456789abcdef".toCharArray()
    private val digestThreadLocal = ThreadLocal.withInitial { MessageDigest.getInstance("SHA-256") }
    private val xmlFactoryThreadLocal = ThreadLocal.withInitial {
        DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isExpandEntityReferences = false
            isValidating = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        }
    }

    private fun parseSecureXmlDocument(xml: String): Document {
        val builder = xmlFactoryThreadLocal.get()!!.newDocumentBuilder()
        builder.setEntityResolver { _, _ -> InputSource(StringReader("")) }
        return builder.parse(InputSource(StringReader(xml)))
    }

    private fun parseRss(
        root: Element,
        sourceUrl: String,
        feedLabel: String,
        nowMillis: Long
    ): List<TweetItem> {
        val channel = firstChildElement(root, "channel")
        val channelTitle = channel?.let { firstChildText(it, "title") }?.trim().orEmpty()
        val effectiveFeedLabel = cleanFeedLabel(channelTitle, feedLabel)
        val channelHandle = extractHandleFromUrl(sourceUrl)
            ?: extractHandleFromText(channelTitle)

        val itemElements = childElementsByLocalName(channel ?: root, "item")
        return itemElements.mapNotNull { item ->
            val rawTitle = firstChildText(item, "title").orEmpty()
            val rawDesc = firstChildText(item, "description").orEmpty()
            val rawContentEncoded = firstChildText(item, "encoded").orEmpty()
            val link = firstChildText(item, "link").orEmpty().trim()
            val guid = firstChildText(item, "guid").orEmpty().trim()
            val creator = firstChildText(item, "creator")
                ?: firstChildText(item, "author")
                ?: ""
            val pubDate = firstChildText(item, "pubDate")
                ?: firstChildText(item, "date")
                ?: firstChildText(item, "updated")

            val bestRawBody = when {
                rawContentEncoded.isNotBlank() -> rawContentEncoded
                rawDesc.isNotBlank() -> rawDesc
                else -> rawTitle
            }

            val hasMedia = HtmlTextCleaner.containsMediaHint(bestRawBody) ||
                childElementsByLocalName(item, "enclosure").isNotEmpty() ||
                childElementsByLocalName(item, "content").any { el ->
                    el.getAttribute("url").isNotBlank()
                }

            val bodyCleaned = HtmlTextCleaner.clean(bestRawBody)
            val titleCleaned = HtmlTextCleaner.clean(rawTitle)

            val isRetweet = rtPrefixRegex.containsMatchIn(titleCleaned) ||
                rtPrefixRegex.containsMatchIn(bodyCleaned) ||
                titleCleaned.startsWith("RT ", ignoreCase = true)
            val isReply = replyPrefixRegex.containsMatchIn(titleCleaned)

            val cleanedText = chooseTweetText(titleCleaned, bodyCleaned)
            if (cleanedText.isBlank()) return@mapNotNull null

            val handle = extractHandleFromText(creator)
                ?: extractHandleFromUrl(link)
                ?: extractHandleFromText(titleCleaned)
                ?: channelHandle
                ?: "feed"
            val authorName = resolveAuthorName(creator, channelTitle, handle)
            val idSeed = guid.ifBlank { link.ifBlank { "$handle:$cleanedText:$pubDate" } }

            TweetItem(
                id = stableId(sourceUrl, idSeed),
                authorName = authorName,
                handle = handle.removePrefix("@"),
                text = cleanedText,
                publishedAtMillis = DateParser.parseToMillis(pubDate, nowMillis),
                url = link,
                feedLabel = effectiveFeedLabel,
                sourceUrl = sourceUrl,
                isRetweet = isRetweet,
                isReply = isReply,
                hasMedia = hasMedia
            )
        }
    }

    private fun parseAtom(
        root: Element,
        sourceUrl: String,
        feedLabel: String,
        nowMillis: Long
    ): List<TweetItem> {
        val feedTitle = firstChildText(root, "title").orEmpty().trim()
        val effectiveFeedLabel = cleanFeedLabel(feedTitle, feedLabel)
        val feedHandle = extractHandleFromUrl(sourceUrl) ?: extractHandleFromText(feedTitle)

        val entries = childElementsByLocalName(root, "entry")
        return entries.mapNotNull { entry ->
            val id = firstChildText(entry, "id").orEmpty().trim()
            val rawTitle = firstChildText(entry, "title").orEmpty()
            val rawContent = firstChildText(entry, "content").orEmpty()
            val rawSummary = firstChildText(entry, "summary").orEmpty()
            val authorEl = firstChildElement(entry, "author")
            val authorNameRaw = authorEl?.let { firstChildText(it, "name") }.orEmpty()
            val link = childElementsByLocalName(entry, "link")
                .firstOrNull { el ->
                    val rel = el.getAttribute("rel")
                    rel.isBlank() || rel.equals("alternate", ignoreCase = true)
                }
                ?.getAttribute("href")
                .orEmpty()
                .trim()
            val published = firstChildText(entry, "published")
                ?: firstChildText(entry, "updated")

            val bestRawBody = when {
                rawContent.isNotBlank() -> rawContent
                rawSummary.isNotBlank() -> rawSummary
                else -> rawTitle
            }

            val hasMedia = HtmlTextCleaner.containsMediaHint(bestRawBody) ||
                childElementsByLocalName(entry, "link").any { el ->
                    el.getAttribute("rel").equals("enclosure", ignoreCase = true)
                }

            val bodyCleaned = HtmlTextCleaner.clean(bestRawBody)
            val titleCleaned = HtmlTextCleaner.clean(rawTitle)
            val cleanedText = chooseTweetText(titleCleaned, bodyCleaned)
            if (cleanedText.isBlank()) return@mapNotNull null

            val isRetweet = rtPrefixRegex.containsMatchIn(titleCleaned) ||
                titleCleaned.startsWith("RT ", ignoreCase = true)
            val isReply = replyPrefixRegex.containsMatchIn(titleCleaned)

            val handle = extractHandleFromText(authorNameRaw)
                ?: extractHandleFromUrl(link)
                ?: extractHandleFromText(titleCleaned)
                ?: feedHandle
                ?: "feed"
            val authorName = resolveAuthorName(authorNameRaw, feedTitle, handle)
            val idSeed = id.ifBlank { link.ifBlank { "$handle:$cleanedText:$published" } }

            TweetItem(
                id = stableId(sourceUrl, idSeed),
                authorName = authorName,
                handle = handle.removePrefix("@"),
                text = cleanedText,
                publishedAtMillis = DateParser.parseToMillis(published, nowMillis),
                url = link,
                feedLabel = effectiveFeedLabel,
                sourceUrl = sourceUrl,
                isRetweet = isRetweet,
                isReply = isReply,
                hasMedia = hasMedia
            )
        }
    }

    private fun parseJson(
        rawJson: String,
        sourceUrl: String,
        feedLabel: String,
        nowMillis: Long
    ): List<TweetItem> {
        val root = try {
            json.parseToJsonElement(rawJson)
        } catch (e: Exception) {
            throw FeedParseException("Invalid JSON feed", e)
        }

        val effectiveFeedLabel: String
        val array: JsonArray
        when (root) {
            is JsonArray -> {
                effectiveFeedLabel = feedLabel
                array = root
            }
            is JsonObject -> {
                val title = root.stringField("title").orEmpty()
                effectiveFeedLabel = cleanFeedLabel(title, feedLabel)
                array = (root["items"] ?: root["tweets"] ?: root["data"] ?: root["posts"])
                    ?.let { runCatching { it.jsonArray }.getOrNull() }
                    ?: throw FeedParseException("JSON feed missing items array")
            }
            else -> throw FeedParseException("Unexpected JSON structure")
        }

        val fallbackHandle = extractHandleFromUrl(sourceUrl)
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null

            val rawHtml = obj.stringField("content_html").orEmpty()
            val rawText = obj.stringField("content_text")
                ?: obj.stringField("text")
                ?: obj.stringField("full_text")
                ?: obj.stringField("summary")
                ?: obj.stringField("description")
                ?: ""
            val title = obj.stringField("title").orEmpty()

            val bodyCleaned = HtmlTextCleaner.clean(rawText.ifBlank { rawHtml })
            val titleCleaned = HtmlTextCleaner.clean(title)
            val cleanedText = chooseTweetText(titleCleaned, bodyCleaned)
            if (cleanedText.isBlank()) return@mapNotNull null

            val url = obj.stringField("url")
                ?: obj.stringField("external_url")
                ?: obj.stringField("link")
                ?: ""
            val idRaw = obj.stringField("id")
                ?: obj.stringField("guid")
                ?: url

            val authorObj = extractFirstAuthorObject(obj)
            val authorNameRaw = authorObj?.stringField("name")
                ?: obj.stringField("author")
                ?: obj.stringField("author_name")
                ?: obj.stringField("user_name")
                ?: ""
            val handleRaw = obj.stringField("handle")
                ?: obj.stringField("username")
                ?: obj.stringField("screen_name")
                ?: extractHandleFromText(authorNameRaw)
                ?: extractHandleFromUrl(url)
                ?: fallbackHandle
                ?: "feed"
            val authorName = resolveAuthorName(authorNameRaw, effectiveFeedLabel, handleRaw)

            val dateRaw = obj.stringField("date_published")
                ?: obj.stringField("published_at")
                ?: obj.stringField("created_at")
                ?: obj.stringField("pubDate")
                ?: obj.stringField("date_modified")

            val attachments = obj["attachments"] as? JsonArray
            val hasMedia = (attachments != null && attachments.isNotEmpty()) ||
                obj.stringField("image")?.isNotBlank() == true ||
                obj.stringField("banner_image")?.isNotBlank() == true ||
                HtmlTextCleaner.containsMediaHint(rawHtml)

            val isRetweet = obj.boolField("is_retweet") == true ||
                cleanedText.startsWith("RT ", ignoreCase = true) ||
                rtPrefixRegex.containsMatchIn(titleCleaned)
            val isReply = obj.boolField("is_reply") == true ||
                replyPrefixRegex.containsMatchIn(titleCleaned)

            TweetItem(
                id = stableId(sourceUrl, idRaw.ifBlank { "$handleRaw:$cleanedText:$dateRaw" }),
                authorName = authorName,
                handle = handleRaw.removePrefix("@"),
                text = cleanedText,
                publishedAtMillis = DateParser.parseToMillis(dateRaw, nowMillis),
                url = url,
                feedLabel = effectiveFeedLabel,
                sourceUrl = sourceUrl,
                isRetweet = isRetweet,
                isReply = isReply,
                hasMedia = hasMedia
            )
        }
    }

    private fun chooseTweetText(title: String, body: String): String {
        val cleanTitle = rtPrefixRegex.replace(title, "").let { replyPrefixRegex.replace(it, "") }.trim()
        val cleanBody = rtPrefixRegex.replace(body, "").let { replyPrefixRegex.replace(it, "") }.trim()
        return when {
            cleanBody.isBlank() -> cleanTitle
            cleanTitle.isBlank() -> cleanBody
            cleanBody.length >= cleanTitle.length -> cleanBody
            cleanBody.startsWith(cleanTitle.take(24), ignoreCase = true) -> cleanBody
            else -> "$cleanTitle\n$cleanBody"
        }
    }

    private fun cleanFeedLabel(rawTitle: String, fallback: String): String {
        val cleaned = HtmlTextCleaner.clean(rawTitle)
            .replace(" / Twitter", "", ignoreCase = true)
            .replace(" / X", "", ignoreCase = true)
            .trim()
        return when {
            cleaned.isBlank() -> fallback
            cleaned.length > 26 -> cleaned.take(25) + "…"
            else -> cleaned
        }
    }

    private fun resolveAuthorName(rawAuthor: String, feedTitle: String, handle: String): String {
        val cleanAuthor = HtmlTextCleaner.clean(rawAuthor).trim()
        if (cleanAuthor.isNotBlank()) {
            // Strip trailing (@handle) if present for cleaner display name on small watch screen
            val withoutParenHandle = cleanAuthor.replace(Regex("\\s*\\(@?[A-Za-z0-9_]{1,15}\\)\\s*$"), "").trim()
            if (withoutParenHandle.isNotBlank()) return withoutParenHandle.take(32)
            return cleanAuthor.take(32)
        }
        val cleanFeed = cleanFeedLabel(feedTitle, "")
        if (cleanFeed.isNotBlank()) return cleanFeed
        return "@${handle.removePrefix("@")}"
    }

    private fun extractHandleFromUrl(url: String): String? {
        return handleInPathRegex.find(url)?.groupValues?.getOrNull(1)
    }

    private fun extractHandleFromText(text: String): String? {
        return handleInTextRegex.find(text)?.groupValues?.getOrNull(1)
    }

    private fun extractFirstAuthorObject(obj: JsonObject): JsonObject? {
        (obj["author"] as? JsonObject)?.let { return it }
        val authors = obj["authors"] as? JsonArray ?: return null
        return authors.firstOrNull() as? JsonObject
    }

    private fun JsonObject.stringField(key: String): String? {
        val el: JsonElement = this[key] ?: return null
        return (el as? JsonPrimitive)?.contentOrNull
    }

    private fun JsonObject.boolField(key: String): Boolean? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        return primitive.contentOrNull?.toBooleanStrictOrNull()
    }

    private fun stableId(sourceUrl: String, seed: String): String {
        val md = digestThreadLocal.get()!!
        md.reset()
        md.update(sourceUrl.toByteArray(Charsets.UTF_8))
        md.update('|'.code.toByte())
        val bytes = md.digest(seed.toByteArray(Charsets.UTF_8))
        val out = CharArray(24)
        for (i in 0 until 12) {
            val b = bytes[i].toInt() and 0xFF
            out[i * 2] = hexChars[b ushr 4]
            out[i * 2 + 1] = hexChars[b and 0x0F]
        }
        return String(out)
    }

    private fun localNameOf(node: Node): String {
        return node.localName ?: node.nodeName.substringAfter(':')
    }

    private fun firstChildElement(parent: Element, localName: String): Element? {
        val nodes = parent.childNodes
        for (i in 0 until nodes.length) {
            val child = nodes.item(i)
            if (child is Element && localNameOf(child).equals(localName, ignoreCase = true)) {
                return child
            }
        }
        return null
    }

    private fun childElementsByLocalName(parent: Element, localName: String): List<Element> {
        val results = mutableListOf<Element>()
        val nodes = parent.childNodes
        for (i in 0 until nodes.length) {
            val child = nodes.item(i)
            if (child is Element && localNameOf(child).equals(localName, ignoreCase = true)) {
                results.add(child)
            }
        }
        return results
    }

    private fun firstChildText(parent: Element, localName: String): String? {
        return firstChildElement(parent, localName)?.textContent
    }
}
