package com.example.media

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class DownloadedVideoResult(
    val file: File,
    val title: String,
    val platform: String,
    val sourceUrl: String
)

class VideoLinkDownloader(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun detectPlatform(url: String): String {
        val lower = url.lowercase()
        return when {
            "tiktok.com" in lower -> "TikTok"
            "youtube.com" in lower || "youtu.be" in lower -> "YouTube"
            "instagram.com" in lower -> "Instagram Reels"
            "facebook.com" in lower || "fb.watch" in lower -> "Facebook"
            "x.com" in lower || "twitter.com" in lower -> "X"
            else -> "Direct Video"
        }
    }

    suspend fun downloadVideoFromUrl(
        rawUrl: String,
        onProgress: (Float, String) -> Unit
    ): DownloadedVideoResult = withContext(Dispatchers.IO) {
        val cleanUrl = rawUrl.trim()
        require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
            "Please enter a valid http/https video link."
        }
        val platform = detectPlatform(cleanUrl)
        val outputDir = File(context.filesDir, "studio_videos").apply { mkdirs() }
        val targetFile = File(outputDir, "import_${System.currentTimeMillis()}.mp4")

        onProgress(0.08f, "Resolving $platform stream…")

        // 1. Direct MP4/MOV/WEBM stream URL
        if (cleanUrl.substringBefore("?").lowercase().let {
                it.endsWith(".mp4") || it.endsWith(".mov") || it.endsWith(".webm")
            }
        ) {
            downloadStreamWithRetries(cleanUrl, targetFile) { frac ->
                onProgress(0.15f + frac * 0.85f, "Downloading MP4 (${(frac * 100).toInt()}%)…")
            }
            return@withContext DownloadedVideoResult(
                file = targetFile,
                title = "Imported $platform Clip",
                platform = platform,
                sourceUrl = cleanUrl
            )
        }

        // 2. TikTok watermark-free public resolver
        if (platform == "TikTok") {
            val encoded = URLEncoder.encode(cleanUrl, "UTF-8")
            val apiReq = Request.Builder()
                .url("https://www.tikwm.com/api/?url=$encoded&hd=1")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            val (streamUrl, title) = client.newCall(apiReq).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throw IllegalStateException("TikTok resolver returned HTTP ${res.code}.")
                }
                val json = JSONObject(raw)
                val data = json.optJSONObject("data")
                    ?: throw IllegalStateException(
                        json.optString("msg").ifBlank {
                            "Could not resolve TikTok stream. Try uploading the video directly via '+'."
                        }
                    )
                val hdPlay = data.optString("hdplay").ifBlank { data.optString("play") }
                if (hdPlay.isBlank()) {
                    throw IllegalStateException("No watermark-free video stream found in TikTok response.")
                }
                hdPlay to data.optString("title", "TikTok Recap Clip")
            }
            downloadStreamWithRetries(streamUrl, targetFile) { frac ->
                onProgress(0.2f + frac * 0.8f, "Downloading TikTok HD (${(frac * 100).toInt()}%)…")
            }
            return@withContext DownloadedVideoResult(
                file = targetFile,
                title = title.take(120).ifBlank { "TikTok Recap Clip" },
                platform = platform,
                sourceUrl = cleanUrl
            )
        }

        // 3. X / Twitter public stream resolver via FixTwitter API
        if (platform == "X") {
            val resolvedX = resolveXStream(cleanUrl)
            if (resolvedX != null) {
                downloadStreamWithRetries(resolvedX.first, targetFile) { frac ->
                    onProgress(0.2f + frac * 0.8f, "Downloading X video (${(frac * 100).toInt()}%)…")
                }
                return@withContext DownloadedVideoResult(
                    file = targetFile,
                    title = resolvedX.second.ifBlank { "X Video Clip" },
                    platform = platform,
                    sourceUrl = cleanUrl
                )
            }
        }

        // 4. Generic OpenGraph / JSON-LD / HTML5 <video> extraction
        val resolvedStream = extractDirectOrOpenGraphStream(cleanUrl)
        if (resolvedStream != null) {
            downloadStreamWithRetries(resolvedStream.first, targetFile) { frac ->
                onProgress(0.2f + frac * 0.8f, "Downloading $platform video (${(frac * 100).toInt()}%)…")
            }
            return@withContext DownloadedVideoResult(
                file = targetFile,
                title = resolvedStream.second.ifBlank { "$platform Video" },
                platform = platform,
                sourceUrl = cleanUrl
            )
        }

        throw IllegalStateException(
            "Could not extract a direct playable video stream from this $platform link. Please use a direct MP4 link or upload the video file via '+'."
        )
    }

    private fun resolveXStream(tweetUrl: String): Pair<String, String>? {
        return runCatching {
            val path = tweetUrl.substringAfter("://").substringAfter("/")
            val req = Request.Builder()
                .url("https://api.fxtwitter.com/$path")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@runCatching null
                val json = JSONObject(res.body?.string().orEmpty())
                val tweet = json.optJSONObject("tweet") ?: return@runCatching null
                val videoUrl = tweet.optJSONObject("media")
                    ?.optJSONArray("videos")
                    ?.optJSONObject(0)
                    ?.optString("url")
                    .orEmpty()
                if (videoUrl.isBlank()) return@runCatching null
                val title = tweet.optString("text", "X Video").take(120)
                videoUrl to title
            }
        }.getOrNull()
    }

    private fun extractDirectOrOpenGraphStream(pageUrl: String): Pair<String, String>? {
        val req = Request.Builder()
            .url(pageUrl)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return null
            val contentType = res.header("Content-Type").orEmpty().lowercase()
            if (contentType.startsWith("video/")) {
                return pageUrl to "Direct Video"
            }
            val html = res.body?.string().orEmpty()
            val ogVideo = Regex(
                """<meta[^>]+property=["']og:video(?::secure_url)?["'][^>]+content=["']([^"']+)["']""",
                RegexOption.IGNORE_CASE
            ).find(html)?.groupValues?.getOrNull(1)
                ?: Regex(
                    """"contentUrl"\s*:\s*"(https?://[^"]+\.mp4[^"]*)"""",
                    RegexOption.IGNORE_CASE
                ).find(html)?.groupValues?.getOrNull(1)
                ?: Regex(
                    """<video[^>]+src=["'](https?://[^"']+)["']""",
                    RegexOption.IGNORE_CASE
                ).find(html)?.groupValues?.getOrNull(1)
            val ogTitle = Regex(
                """<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""",
                RegexOption.IGNORE_CASE
            ).find(html)?.groupValues?.getOrNull(1).orEmpty()
            return if (!ogVideo.isNullOrBlank()) {
                ogVideo.replace("&amp;", "&").replace("\\u002F", "/") to ogTitle.take(120)
            } else {
                null
            }
        }
    }

    private suspend fun downloadStreamWithRetries(
        streamUrl: String,
        targetFile: File,
        onProgress: (Float) -> Unit
    ) {
        var lastError: Exception? = null
        for (attempt in 0..2) {
            try {
                val req = Request.Builder()
                    .url(streamUrl)
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) {
                        throw IllegalStateException("Media download failed (HTTP ${res.code})")
                    }
                    val body = res.body ?: throw IllegalStateException("Empty media body")
                    val totalBytes = body.contentLength()
                    body.byteStream().use { input ->
                        FileOutputStream(targetFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var downloaded = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (totalBytes > 0) {
                                    onProgress((downloaded.toFloat() / totalBytes).coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
                }
                if (targetFile.length() < 1024L) {
                    throw IllegalStateException("Downloaded file is too small or invalid.")
                }
                onProgress(1f)
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt < 2) delay(700L * (attempt + 1))
            }
        }
        throw lastError ?: IllegalStateException("Video download failed after retries.")
    }

    private companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
