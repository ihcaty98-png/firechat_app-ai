package com.example.telegram

import android.content.Context
import com.example.core.SecretRedactor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class TelegramBotInfo(
    val id: Long,
    val username: String,
    val firstName: String
)

data class TelegramPhotoSize(
    val fileId: String,
    val width: Int,
    val height: Int
)

data class TelegramMessage(
    val messageId: Long,
    val chatId: Long,
    val fromDisplay: String,
    val text: String,
    val caption: String,
    val photos: List<TelegramPhotoSize>,
    val documentFileId: String?,
    val documentName: String?,
    val voiceFileId: String?
)

data class TelegramUpdate(
    val updateId: Long,
    val message: TelegramMessage?
)

object TelegramBotEngine {

    private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
    private val OCTET_TYPE = "application/octet-stream".toMediaType()

    private val shortClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(35, TimeUnit.SECONDS)
            .build()
    }

    private val pollClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private fun baseUrl(token: String): String =
        "https://api.telegram.org/bot${token.trim()}"

    private fun parseTelegramError(raw: String, httpCode: Int): String {
        val desc = runCatching { JSONObject(raw).optString("description") }.getOrDefault("").trim()
        return if (desc.isNotBlank()) "Telegram HTTP $httpCode: $desc" else "Telegram HTTP $httpCode"
    }

    suspend fun testBotConnection(token: String): Result<TelegramBotInfo> = withContext(Dispatchers.IO) {
        val clean = token.trim()
        if (clean.isBlank() || !clean.contains(":")) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid Telegram Bot Token (e.g. 123456:ABC...)."))
        }
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl(clean)}/getMe")
                .get()
                .build()
            shortClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throw IllegalStateException(parseTelegramError(raw, res.code))
                }
                val root = JSONObject(raw)
                if (!root.optBoolean("ok", false)) {
                    throw IllegalStateException(root.optString("description").ifBlank { "Telegram getMe returned ok=false" })
                }
                val result = root.getJSONObject("result")
                TelegramBotInfo(
                    id = result.optLong("id"),
                    username = result.optString("username").trim(),
                    firstName = result.optString("first_name").ifBlank { "Bot" }
                )
            }
        }
    }

    suspend fun fetchUpdates(
        token: String,
        offset: Long,
        timeoutSec: Int = 25
    ): Result<List<TelegramUpdate>> = withContext(Dispatchers.IO) {
        val clean = token.trim()
        if (clean.isBlank()) return@withContext Result.failure(IllegalArgumentException("Missing Telegram bot token"))
        runCatching {
            val allowed = JSONArray(listOf("message", "edited_message"))
            val url = "${baseUrl(clean)}/getUpdates?offset=$offset&timeout=${timeoutSec.coerceIn(5, 30)}&allowed_updates=$allowed"
            val req = Request.Builder().url(url).get().build()
            pollClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    throw IllegalStateException(parseTelegramError(raw, res.code))
                }
                val root = JSONObject(raw)
                if (!root.optBoolean("ok", false)) {
                    throw IllegalStateException(root.optString("description").ifBlank { "Telegram getUpdates error" })
                }
                val arr = root.optJSONArray("result") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        val upd = arr.optJSONObject(i) ?: continue
                        val updateId = upd.optLong("update_id")
                        val msgObj = upd.optJSONObject("message") ?: upd.optJSONObject("edited_message")
                        val parsedMsg = msgObj?.let { parseMessage(it) }
                        add(TelegramUpdate(updateId = updateId, message = parsedMsg))
                    }
                }
            }
        }
    }

    private fun parseMessage(obj: JSONObject): TelegramMessage? {
        val chatObj = obj.optJSONObject("chat") ?: return null
        val chatId = chatObj.optLong("id")
        val fromObj = obj.optJSONObject("from")
        val fromDisplay = listOfNotNull(
            fromObj?.optString("first_name")?.takeIf { it.isNotBlank() },
            fromObj?.optString("username")?.takeIf { it.isNotBlank() }?.let { "@$it" }
        ).joinToString(" ").ifBlank { "Telegram User" }

        val photosArr = obj.optJSONArray("photo") ?: JSONArray()
        val photos = buildList {
            for (i in 0 until photosArr.length()) {
                val p = photosArr.optJSONObject(i) ?: continue
                val fid = p.optString("file_id").trim()
                if (fid.isNotEmpty()) {
                    add(TelegramPhotoSize(fid, p.optInt("width"), p.optInt("height")))
                }
            }
        }

        val docObj = obj.optJSONObject("document")
        val docMime = docObj?.optString("mime_type").orEmpty()
        val docFileId = docObj?.optString("file_id")?.takeIf { it.isNotBlank() }
        val docName = docObj?.optString("file_name")?.takeIf { it.isNotBlank() }
        val treatedPhotos = if (photos.isEmpty() && docFileId != null && docMime.startsWith("image/", ignoreCase = true)) {
            listOf(TelegramPhotoSize(docFileId, 0, 0))
        } else {
            photos
        }

        val voiceObj = obj.optJSONObject("voice") ?: obj.optJSONObject("audio")
        val voiceFileId = voiceObj?.optString("file_id")?.takeIf { it.isNotBlank() }

        return TelegramMessage(
            messageId = obj.optLong("message_id"),
            chatId = chatId,
            fromDisplay = fromDisplay,
            text = obj.optString("text").trim(),
            caption = obj.optString("caption").trim(),
            photos = treatedPhotos,
            documentFileId = if (docMime.startsWith("image/", ignoreCase = true)) null else docFileId,
            documentName = docName,
            voiceFileId = voiceFileId
        )
    }

    suspend fun downloadFileToLocal(
        context: Context,
        token: String,
        fileId: String,
        suffix: String = ".jpg"
    ): Result<File> = withContext(Dispatchers.IO) {
        val clean = token.trim()
        runCatching {
            val infoReq = Request.Builder()
                .url("${baseUrl(clean)}/getFile?file_id=$fileId")
                .get()
                .build()
            val filePath = shortClient.newCall(infoReq).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw IllegalStateException(parseTelegramError(raw, res.code))
                val root = JSONObject(raw)
                if (!root.optBoolean("ok", false)) {
                    throw IllegalStateException(root.optString("description").ifBlank { "Telegram getFile failed" })
                }
                root.getJSONObject("result").optString("file_path").trim()
                    .takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Telegram returned empty file_path")
            }
            val dlUrl = "https://api.telegram.org/file/bot$clean/$filePath"
            val dir = File(context.cacheDir, "telegram_downloads").apply { mkdirs() }
            val ext = filePath.substringAfterLast('.', suffix.trimStart('.')).take(8)
            val outFile = File(dir, "tg_${System.currentTimeMillis()}.$ext")
            shortClient.newCall(Request.Builder().url(dlUrl).get().build()).execute().use { dl ->
                if (!dl.isSuccessful) throw IllegalStateException("Telegram file download HTTP ${dl.code}")
                val bytes = dl.body?.bytes() ?: throw IllegalStateException("Empty Telegram file stream")
                outFile.writeBytes(bytes)
            }
            outFile
        }
    }

    suspend fun sendChatAction(token: String, chatId: Long, action: String = "typing") =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject()
                    .put("chat_id", chatId)
                    .put("action", action)
                    .toString()
                val req = Request.Builder()
                    .url("${baseUrl(token)}/sendChatAction")
                    .post(payload.toRequestBody(JSON_TYPE))
                    .build()
                shortClient.newCall(req).execute().close()
            }
        }

    suspend fun sendMessage(
        token: String,
        chatId: Long,
        text: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val sanitized = SecretRedactor.sanitizeForUser(text.trim(), isAdminUser = false)
            .ifBlank { "Completed." }
        runCatching {
            val chunks = sanitized.chunked(3800)
            chunks.forEach { chunk ->
                val payload = JSONObject()
                    .put("chat_id", chatId)
                    .put("text", chunk)
                    .toString()
                val req = Request.Builder()
                    .url("${baseUrl(token)}/sendMessage")
                    .post(payload.toRequestBody(JSON_TYPE))
                    .build()
                shortClient.newCall(req).execute().use { res ->
                    val raw = res.body?.string().orEmpty()
                    if (!res.isSuccessful) throw IllegalStateException(parseTelegramError(raw, res.code))
                }
            }
        }
    }

    suspend fun sendPhoto(
        token: String,
        chatId: Long,
        file: File,
        caption: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val safeCaption = SecretRedactor.sanitizeForUser(caption.trim(), isAdminUser = false).take(950)
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", chatId.toString())
                .apply {
                    if (safeCaption.isNotBlank()) addFormDataPart("caption", safeCaption)
                }
                .addFormDataPart("photo", file.name, file.asRequestBody("image/*".toMediaType()))
                .build()
            val req = Request.Builder().url("${baseUrl(token)}/sendPhoto").post(body).build()
            shortClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw IllegalStateException(parseTelegramError(raw, res.code))
            }
        }
    }

    suspend fun sendAudio(
        token: String,
        chatId: Long,
        file: File,
        caption: String = "",
        title: String = "Firechat ai",
        performer: String = "Firechat ai"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val safeCaption = SecretRedactor.sanitizeForUser(caption.trim(), isAdminUser = false).take(950)
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", chatId.toString())
                .addFormDataPart("title", title)
                .addFormDataPart("performer", performer)
                .apply {
                    if (safeCaption.isNotBlank()) addFormDataPart("caption", safeCaption)
                }
                .addFormDataPart("audio", file.name, file.asRequestBody("audio/*".toMediaType()))
                .build()
            val req = Request.Builder().url("${baseUrl(token)}/sendAudio").post(body).build()
            shortClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw IllegalStateException(parseTelegramError(raw, res.code))
            }
        }
    }

    suspend fun sendDocument(
        token: String,
        chatId: Long,
        file: File,
        caption: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val safeCaption = SecretRedactor.sanitizeForUser(caption.trim(), isAdminUser = false).take(950)
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("chat_id", chatId.toString())
                .apply {
                    if (safeCaption.isNotBlank()) addFormDataPart("caption", safeCaption)
                }
                .addFormDataPart("document", file.name, file.asRequestBody(OCTET_TYPE))
                .build()
            val req = Request.Builder().url("${baseUrl(token)}/sendDocument").post(body).build()
            shortClient.newCall(req).execute().use { res ->
                val raw = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw IllegalStateException(parseTelegramError(raw, res.code))
            }
        }
    }
}
