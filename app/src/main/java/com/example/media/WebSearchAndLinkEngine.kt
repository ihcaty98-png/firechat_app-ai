package com.example.media

import com.example.data.model.WebImageResult
import com.example.data.model.WebLinkCardInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WebDiscoveryBundle(
    val images: List<WebImageResult>,
    val links: List<WebLinkCardInfo>,
    val contextSummary: String
)

/**
 * Real web search, OpenGraph webpage reader, and public Wikimedia/Wikipedia image finder
 * with strict HTTP verification so broken or hotlink-blocked URLs are never shown.
 */
object WebSearchAndLinkEngine {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private const val USER_AGENT =
        "FirechatAi/1.0 (Android; +https://firechatai.app)"

    fun extractUrls(text: String): List<String> =
        Regex("""https?://[^\s<>"')\]]+""")
            .findAll(text)
            .map { it.value.trimEnd('.', ',', ';', ')') }
            .distinct()
            .toList()

    fun extractDomain(url: String): String =
        runCatching { URI(url).host?.removePrefix("www.").orEmpty() }
            .getOrDefault("")
            .ifBlank { url.substringAfter("://").substringBefore("/").removePrefix("www.") }

    fun faviconUrlForDomain(domain: String): String {
        val clean = domain.trim().removePrefix("https://").removePrefix("http://").substringBefore("/")
        if (clean.isBlank()) return ""
        val enc = URLEncoder.encode(clean, "UTF-8")
        return "https://www.google.com/s2/favicons?domain=$enc&sz=64"
    }

    suspend fun inspectWebsiteUrl(rawUrl: String): WebLinkCardInfo? =
        fetchReadableWebPage(rawUrl)?.first

    suspend fun fetchReadableWebPage(rawUrl: String): Pair<WebLinkCardInfo, String>? = withContext(Dispatchers.IO) {
        val domain = extractDomain(rawUrl)
        runCatching {
            val req = Request.Builder()
                .url(rawUrl)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@runCatching null
                val contentType = res.header("Content-Type").orEmpty().lowercase()
                if ("text/html" !in contentType && "application/xhtml" !in contentType) {
                    val plainBody = if ("text/" in contentType || "json" in contentType || "xml" in contentType) {
                        res.body?.string()?.take(5000).orEmpty().trim()
                    } else ""
                    val card = WebLinkCardInfo(
                        url = rawUrl,
                        title = domain.ifBlank { rawUrl },
                        domain = domain,
                        summary = plainBody.take(200).ifBlank { contentType }
                    )
                    return@runCatching card to plainBody
                }
                val html = res.body?.string()?.take(240_000).orEmpty()
                val title = extractHtmlTitle(html).ifBlank { domain }
                val summary = extractMetaContent(html, "og:description")
                    .ifBlank { extractMetaContent(html, "description") }
                    .take(240)
                val ogImageRaw = extractMetaContent(html, "og:image")
                    .ifBlank { extractMetaContent(html, "twitter:image") }
                val resolvedImg = resolveAndVerifyImageUrl(rawUrl, ogImageRaw)
                val bodyText = extractVisibleHtmlText(html).take(6000)
                val card = WebLinkCardInfo(
                    url = rawUrl,
                    title = title,
                    domain = domain,
                    summary = summary.ifBlank { bodyText.take(200) },
                    previewImageUrl = resolvedImg
                )
                card to bodyText
            }
        }.getOrNull()
    }

    private fun extractVisibleHtmlText(html: String): String {
        val stripped = html
            .replace(Regex("""<script[\s\S]*?</script>""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""<style[\s\S]*?</style>""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""<noscript[\s\S]*?</noscript>""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""<svg[\s\S]*?</svg>""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""<(br|p|div|h1|h2|h3|h4|li|tr)[^>]*>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<[^>]+>"""), " ")
        return decodeHtmlEntities(stripped)
            .lines()
            .map { it.trim() }
            .filter { it.length >= 3 }
            .joinToString("\n")
    }

    suspend fun searchRealWebImages(
        query: String,
        maxResults: Int = 6
    ): WebDiscoveryBundle = withContext(Dispatchers.IO) {
        val cleanQuery = cleanImageSearchQuery(query)
        if (cleanQuery.isBlank()) return@withContext WebDiscoveryBundle(emptyList(), emptyList(), "")

        val images = mutableListOf<WebImageResult>()
        val links = mutableListOf<WebLinkCardInfo>()

        // 1. Query Wikimedia Commons & Wikipedia real public APIs (fast, reliable, real URLs & licenses)
        runCatching {
            val enc = URLEncoder.encode(cleanQuery, "UTF-8")
            val apiUrl =
                "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6" +
                    "&gsrsearch=$enc&gsrlimit=8&prop=imageinfo&iiprop=url|mime|extmetadata&iiurlwidth=720&format=json"
            val req = Request.Builder().url(apiUrl).header("User-Agent", USER_AGENT).get().build()
            client.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    val root = JSONObject(res.body?.string().orEmpty())
                    val pages = root.optJSONObject("query")?.optJSONObject("pages")
                    if (pages != null) {
                        val keys = pages.keys()
                        while (keys.hasNext() && images.size < maxResults) {
                            val p = pages.optJSONObject(keys.next()) ?: continue
                            val info = p.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                            val mime = info.optString("mime").lowercase()
                            if (!mime.startsWith("image/") || "svg" in mime) continue
                            val thumbUrl = info.optString("thumburl").ifBlank { info.optString("url") }
                            val pageUrl = info.optString("descriptionurl").ifBlank { thumbUrl }
                            val rawTitle = p.optString("title").removePrefix("File:").substringBeforeLast(".")
                            if (thumbUrl.startsWith("http") && isImageReachable(thumbUrl)) {
                                images.add(
                                    WebImageResult(
                                        imageUrl = thumbUrl,
                                        title = rawTitle.take(64),
                                        sourceDomain = "commons.wikimedia.org",
                                        sourcePageUrl = pageUrl
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Also fetch Wikipedia topic summary + real site card for context & extra verified photo
        runCatching {
            val enc = URLEncoder.encode(cleanQuery, "UTF-8")
            val searchUrl = "https://en.wikipedia.org/w/api.php?action=opensearch&search=$enc&limit=3&format=json"
            val req = Request.Builder().url(searchUrl).header("User-Agent", USER_AGENT).get().build()
            client.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    val arr = org.json.JSONArray(res.body?.string().orEmpty())
                    val titles = arr.optJSONArray(1)
                    val urls = arr.optJSONArray(3)
                    if (titles != null && urls != null) {
                        for (i in 0 until minOf(titles.length(), urls.length(), 2)) {
                            val pageUrl = urls.optString(i)
                            if (pageUrl.startsWith("http")) {
                                val card = inspectWebsiteUrl(pageUrl)
                                if (card != null) {
                                    links.add(card)
                                    val preview = card.previewImageUrl
                                    if (!preview.isNullOrBlank() &&
                                        images.none { it.imageUrl == preview } &&
                                        images.size < maxResults
                                    ) {
                                        images.add(
                                            0,
                                            WebImageResult(
                                                imageUrl = preview,
                                                title = card.title.take(64),
                                                sourceDomain = card.domain,
                                                sourcePageUrl = card.url
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val summary = buildString {
            if (images.isNotEmpty()) {
                appendLine("Verified Web Images found (${images.size}):")
                images.forEach { appendLine("- ${it.title} (${it.sourceDomain}): ${it.imageUrl}") }
            }
            if (links.isNotEmpty()) {
                appendLine("Verified Website Pages:")
                links.forEach { appendLine("- ${it.title} (${it.url}): ${it.summary}") }
            }
        }
        WebDiscoveryBundle(images.take(maxResults), links, summary)
    }

    suspend fun searchStockMedia(
        query: String,
        pexelsKeys: List<String>,
        pixabayKeys: List<String>,
        maxResults: Int = 6
    ): WebDiscoveryBundle = withContext(Dispatchers.IO) {
        val cleanQuery = cleanImageSearchQuery(query)
        if (cleanQuery.isBlank()) return@withContext WebDiscoveryBundle(emptyList(), emptyList(), "")

        val images = mutableListOf<WebImageResult>()
        val links = mutableListOf<WebLinkCardInfo>()
        val enc = URLEncoder.encode(cleanQuery, "UTF-8")

        for (rawKey in pexelsKeys) {
            val key = rawKey.trim()
            if (key.isEmpty() || images.size >= maxResults) continue
            runCatching {
                val req = Request.Builder()
                    .url("https://api.pexels.com/v1/search?query=$enc&per_page=$maxResults")
                    .addHeader("Authorization", key)
                    .addHeader("User-Agent", USER_AGENT)
                    .get()
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) return@use
                    val photos = JSONObject(res.body?.string().orEmpty()).optJSONArray("photos") ?: return@use
                    for (i in 0 until photos.length()) {
                        if (images.size >= maxResults) break
                        val p = photos.optJSONObject(i) ?: continue
                        val src = p.optJSONObject("src") ?: continue
                        val imgUrl = src.optString("large2x").ifBlank { src.optString("large") }.ifBlank { src.optString("medium") }
                        val pageUrl = p.optString("url").ifBlank { imgUrl }
                        val alt = p.optString("alt").ifBlank { p.optString("photographer", "Pexels Photo") }
                        if (imgUrl.startsWith("http") && images.none { it.imageUrl == imgUrl }) {
                            images.add(
                                WebImageResult(
                                    imageUrl = imgUrl,
                                    title = alt.take(64),
                                    sourceDomain = "pexels.com",
                                    sourcePageUrl = pageUrl
                                )
                            )
                            if (links.none { it.url == pageUrl }) {
                                links.add(
                                    WebLinkCardInfo(
                                        url = pageUrl,
                                        title = alt.take(80),
                                        domain = "pexels.com",
                                        summary = "Stock photo by ${p.optString("photographer", "Pexels")}",
                                        previewImageUrl = imgUrl
                                    )
                                )
                            }
                        }
                    }
                }
            }
            if (images.isNotEmpty()) break
        }

        for (rawKey in pixabayKeys) {
            val key = rawKey.trim()
            if (key.isEmpty() || images.size >= maxResults) continue
            runCatching {
                val encKey = URLEncoder.encode(key, "UTF-8")
                val req = Request.Builder()
                    .url("https://pixabay.com/api/?key=$encKey&q=$enc&image_type=photo&per_page=$maxResults")
                    .addHeader("User-Agent", USER_AGENT)
                    .get()
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) return@use
                    val hits = JSONObject(res.body?.string().orEmpty()).optJSONArray("hits") ?: return@use
                    for (i in 0 until hits.length()) {
                        if (images.size >= maxResults) break
                        val h = hits.optJSONObject(i) ?: continue
                        val imgUrl = h.optString("largeImageURL").ifBlank { h.optString("webformatURL") }
                        val pageUrl = h.optString("pageURL").ifBlank { imgUrl }
                        val tags = h.optString("tags").ifBlank { "Pixabay Photo" }
                        if (imgUrl.startsWith("http") && images.none { it.imageUrl == imgUrl }) {
                            images.add(
                                WebImageResult(
                                    imageUrl = imgUrl,
                                    title = tags.take(64),
                                    sourceDomain = "pixabay.com",
                                    sourcePageUrl = pageUrl
                                )
                            )
                            if (links.none { it.url == pageUrl }) {
                                links.add(
                                    WebLinkCardInfo(
                                        url = pageUrl,
                                        title = tags.take(80),
                                        domain = "pixabay.com",
                                        summary = "Stock photo by ${h.optString("user", "Pixabay")}",
                                        previewImageUrl = imgUrl
                                    )
                                )
                            }
                        }
                    }
                }
            }
            if (images.size >= maxResults) break
        }

        val summary = buildString {
            if (images.isNotEmpty()) {
                appendLine("Verified Stock Media found (${images.size}):")
                images.forEach { appendLine("- ${it.title} (${it.sourceDomain}): ${it.imageUrl}") }
            }
        }
        WebDiscoveryBundle(images.take(maxResults), links.take(maxResults), summary)
    }

    suspend fun searchWithAdminSearchApi(
        query: String,
        apiKeys: List<String>,
        customEndpoint: String = "",
        maxResults: Int = 5
    ): WebDiscoveryBundle = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim().take(240)
        if (cleanQuery.isBlank() || apiKeys.isEmpty()) {
            return@withContext WebDiscoveryBundle(emptyList(), emptyList(), "")
        }
        val jsonMedia = "application/json; charset=utf-8".toMediaType()
        val links = mutableListOf<WebLinkCardInfo>()
        val summarySb = StringBuilder()

        for (rawKey in apiKeys) {
            val key = rawKey.trim()
            if (key.isEmpty()) continue
            val isSerper = customEndpoint.contains("serper", ignoreCase = true) ||
                (!key.startsWith("tvly-") && customEndpoint.isBlank() && key.length in 30..48 && !key.contains("-"))
            val endpoint = customEndpoint.trim().takeIf { it.startsWith("http", ignoreCase = true) }?.trimEnd('/')
                ?: if (isSerper) "https://google.serper.dev" else "https://api.tavily.com"

            val ok = runCatching {
                val req = if (isSerper || endpoint.contains("serper", ignoreCase = true)) {
                    val body = JSONObject().put("q", cleanQuery).put("num", maxResults).toString()
                    Request.Builder()
                        .url("$endpoint/search")
                        .addHeader("X-API-KEY", key)
                        .addHeader("User-Agent", USER_AGENT)
                        .post(body.toRequestBody(jsonMedia))
                        .build()
                } else {
                    val body = JSONObject()
                        .put("api_key", key)
                        .put("query", cleanQuery)
                        .put("max_results", maxResults)
                        .put("include_answer", true)
                        .toString()
                    Request.Builder()
                        .url("$endpoint/search")
                        .addHeader("User-Agent", USER_AGENT)
                        .post(body.toRequestBody(jsonMedia))
                        .build()
                }
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) return@runCatching false
                    val root = JSONObject(res.body?.string().orEmpty())
                    val answer = root.optString("answer").trim()
                    if (answer.isNotEmpty()) {
                        summarySb.appendLine("Direct Search Answer: $answer")
                    }
                    val results = root.optJSONArray("results") ?: root.optJSONArray("organic")
                    if (results != null) {
                        for (i in 0 until minOf(results.length(), maxResults)) {
                            val item = results.optJSONObject(i) ?: continue
                            val url = item.optString("url").ifBlank { item.optString("link") }
                            val title = item.optString("title").ifBlank { extractDomain(url) }
                            val snippet = item.optString("content").ifBlank { item.optString("snippet") }.take(240)
                            if (url.startsWith("http", ignoreCase = true) && links.none { it.url == url }) {
                                links.add(
                                    WebLinkCardInfo(
                                        url = url,
                                        title = title.take(90),
                                        domain = extractDomain(url),
                                        summary = snippet
                                    )
                                )
                                summarySb.appendLine("- $title ($url): $snippet")
                            }
                        }
                    }
                    links.isNotEmpty() || answer.isNotEmpty()
                }
            }.getOrDefault(false)
            if (ok) break
        }

        WebDiscoveryBundle(emptyList(), links, summarySb.toString().trim())
    }

    fun isWebSearchIntent(prompt: String): Boolean {
        val l = prompt.lowercase()
        val signals = listOf(
            "latest", "today", "news", "current", "price of", "weather", "search web",
            "web search", "look up", "what happened", "2025", "2026", "release date",
            "နောက်ဆုံးရ", "သတင်း", "ရှာပေး", "ဒီနေ့", "ဈေးနှုန်း"
        )
        return signals.any { it in l }
    }

    fun isStockMediaRequest(prompt: String): Boolean {
        val l = prompt.lowercase()
        val stockKeywords = listOf(
            "stock photo", "stock photos", "stock media", "stock image", "stock images",
            "pexels", "pixabay", "b-roll", "royalty free photo", "royalty-free photo",
            "စတော့ပုံ", "စတော့ ဓာတ်ပုံ"
        )
        return stockKeywords.any { it in l } || isImageSearchRequest(prompt)
    }

    fun isImageSearchRequest(prompt: String): Boolean {
        val l = prompt.lowercase()
        val hasVisualAsk = listOf(
            "show me picture", "show me pictures", "show me photo", "show me photos",
            "show pictures", "show photos", "find image", "find pictures", "find photos",
            "search image", "web image", "real photo", "reference photo", "look like",
            "ပုံပြ", "ပုံတွေပြ", "ပုံရှာ", "ဓာတ်ပုံပြ", "ဓာတ်ပုံရှာ", "ပုံလေးတွေ"
        ).any { it in l }
        // Exclude AI creation keywords
        val isAiCreate = listOf("generate image", "create image", "draw ", "illustrate", "edit this", "ပုံဆွဲ", "ပုံထုတ်")
            .any { it in l }
        return hasVisualAsk && !isAiCreate
    }

    private fun cleanImageSearchQuery(raw: String): String {
        return raw.replace(
            Regex("""(?i)\b(show me|pictures of|photos of|picture of|photo of|images of|image of|stock photos of|stock photo of|stock images of|stock media of|pexels|pixabay|find|search|for|please)\b"""),
            " "
        )
            .replace("ပုံလေးတွေ", " ")
            .replace("ပုံတွေပြပေးပါ", " ")
            .replace("ပုံပြပေးပါ", " ")
            .replace("ဓာတ်ပုံရှာပေးပါ", " ")
            .replace("စတော့ပုံ", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(80)
    }

    private fun resolveAndVerifyImageUrl(baseUrl: String, candidate: String): String? {
        val clean = candidate.trim()
        if (clean.isBlank()) return null
        val abs = runCatching { URI(baseUrl).resolve(clean).toString() }.getOrNull() ?: return null
        if (!abs.startsWith("http://") && !abs.startsWith("https://")) return null
        return if (isImageReachable(abs)) abs else null
    }

    private fun isImageReachable(url: String): Boolean {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .head()
                .build()
            client.newCall(req).execute().use { res ->
                val ct = res.header("Content-Type").orEmpty().lowercase()
                res.isSuccessful && (ct.startsWith("image/") || ct.isBlank())
            }
        }.getOrDefault(false)
    }

    private fun extractHtmlTitle(html: String): String {
        val og = extractMetaContent(html, "og:title")
        if (og.isNotBlank()) return decodeHtmlEntities(og)
        val m = Regex("""<title[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE).find(html)
        return decodeHtmlEntities(m?.groupValues?.getOrNull(1)?.trim().orEmpty())
    }

    private fun extractMetaContent(html: String, key: String): String {
        val p1 = Regex(
            """<meta[^>]+(?:property|name)=["']${Regex.escape(key)}["'][^>]+content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        ).find(html)?.groupValues?.getOrNull(1)
        if (!p1.isNullOrBlank()) return decodeHtmlEntities(p1)
        val p2 = Regex(
            """<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']${Regex.escape(key)}["']""",
            RegexOption.IGNORE_CASE
        ).find(html)?.groupValues?.getOrNull(1)
        return decodeHtmlEntities(p2.orEmpty())
    }

    private fun decodeHtmlEntities(text: String): String {
        return text
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
