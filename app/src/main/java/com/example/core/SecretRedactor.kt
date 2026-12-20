package com.example.core

/**
 * Centralized secret redaction and user-safe error sanitizer so API keys,
 * Bearer tokens, and authorization headers are never exposed in logs, chat UI,
 * or error cards.
 */
object SecretRedactor {

    private val tokenPatterns = listOf(
        // Google / Gemini keys
        Regex("""AIza[0-9A-Za-z_\-]{12,}"""),
        // Firebase / Google AQ keys & similar long opaque tokens
        Regex("""AQ\.[0-9A-Za-z_\-]{12,}"""),
        // OpenAI / OpenRouter / Kilo / Stripe / Anthropic / Grok / ElevenLabs / Tavily / Supabase / HuggingFace / Groq
        Regex("""sk-(?:or-|ant-|proj-|svcacct-)?[0-9A-Za-z_\-]{10,}"""),
        Regex("""sk_[0-9A-Za-z_\-]{10,}"""),
        Regex("""tvly-[0-9A-Za-z_\-]{8,}"""),
        Regex("""sbp_[0-9A-Za-z_\-]{8,}"""),
        Regex("""gsk_[0-9A-Za-z_\-]{8,}"""),
        Regex("""xai-[0-9A-Za-z_\-]{8,}"""),
        Regex("""hf_[0-9A-Za-z_\-]{8,}"""),
        Regex("""r8_[0-9A-Za-z_\-]{8,}"""),
        Regex("""Key\s+[0-9A-Za-z_\-:]{10,}""", RegexOption.IGNORE_CASE),
        Regex("""Bearer\s+[0-9A-Za-z._\-:/=+]{10,}""", RegexOption.IGNORE_CASE),
        Regex("""([?&](?:key|api_key|token|access_token)=)[^&\s]+""", RegexOption.IGNORE_CASE),
        Regex("""(x-goog-api-key|xi-api-key|x-api-key|authorization)\s*[:=]\s*\S+""", RegexOption.IGNORE_CASE)
    )

    fun maskKey(rawKey: String?): String {
        val clean = rawKey?.trim().orEmpty()
        if (clean.isEmpty()) return ""
        return if (clean.length <= 10) {
            "••••••••"
        } else {
            "${clean.take(4)}••••${clean.takeLast(4)}"
        }
    }

    fun sanitize(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var out: String = raw
        tokenPatterns.forEachIndexed { idx, rx ->
            out = when (idx) {
                12 -> rx.replace(out) { "${it.groupValues[1]}[REDACTED]" }
                13 -> rx.replace(out) { "${it.groupValues[1]}: [REDACTED]" }
                else -> rx.replace(out, "[REDACTED]")
            }
        }
        return out
            .replace("Gateway API Key", "API Key", ignoreCase = true)
            .trim()
    }

    /**
     * Produces a safe, clear error message:
     * - Admins receive redacted provider diagnostics (zero raw keys).
     * - Regular users receive concise non-technical status copy without key or provider internals.
     */
    fun sanitizeForUser(raw: String?, isAdminUser: Boolean): String {
        val safe = sanitize(raw)
        if (isAdminUser) {
            return safe.ifBlank { "Unable to complete request. Tap Retry to try again." }
        }
        val lower = safe.lowercase()
        return when {
            "timed out" in lower || "timeout" in lower || "408" in lower || "504" in lower ->
                "Request timed out. Please tap Retry to try again."
            "429" in lower || "quota" in lower || "rate limit" in lower || "busy" in lower ->
                "Service is temporarily busy right now. Please tap Retry in a moment."
            "no active api key" in lower || "unavailable: no active" in lower || "locked" in lower ->
                "Service is temporarily unavailable right now. Please tap Retry later."
            "network" in lower || "connect" in lower || "unable to resolve host" in lower ->
                "Connection issue detected. Please check your internet and tap Retry."
            "video" in lower && ("fail" in lower || "unavailable" in lower || "402" in lower || "404" in lower) ->
                "Video generation could not complete right now. Please tap Retry to try again."
            "image" in lower && ("fail" in lower || "unavailable" in lower) ->
                "Image generation could not complete right now. Please tap Retry to try again."
            else ->
                "Request could not complete right now. Please tap Retry to try again."
        }
    }
}
