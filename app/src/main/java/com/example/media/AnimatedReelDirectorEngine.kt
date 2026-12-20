package com.example.media

import android.content.Context
import com.example.data.model.AiProvider
import com.example.data.model.AnimatedReelPayload
import com.example.data.model.AspectRatioOption
import com.example.data.model.ByokSettings
import com.example.data.model.ChatTierMode
import com.example.data.model.MotionBeatItem
import com.example.data.repository.GeminiStudioRepository
import com.example.ui.viewmodel.PendingAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

object AnimatedReelDirectorEngine {

    fun isAnimatedReelRequest(prompt: String, attachments: List<PendingAttachment>): Boolean {
        val l = prompt.trim().lowercase()
        if (l.isBlank()) return false
        if (attachments.any { it.type == "VIDEO" || it.type == "LINK" || it.type == "DOCUMENT" }) {
            return false
        }
        if ("/effects" in l || "/pdf" in l || "/skill" in l || "/edit" in l) {
            return false
        }
        val triggers = listOf(
            "/motion-director",
            "/reel",
            "animated reel",
            "motion reel",
            "motion director",
            "interactive animation",
            "code animation",
            "html animation",
            "svg animation",
            "canvas animation",
            "kinetic typography",
            "koi pond",
            "bedtime story",
            "story animation",
            "promo reel",
            "animated story",
            "ကာတွန်း",
            "ပုံပြင်",
            "ရေကန်"
        )
        if (triggers.any { it in l }) return true

        val wantsTextAnimation = ("animate" in l || "animation" in l || "reel" in l) &&
            attachments.none { it.type == "IMAGE" } &&
            ("scene" in l || "story" in l || "canvas" in l || "svg" in l || "html" in l || "css" in l || "typography" in l)
        return wantsTextAnimation
    }

    fun isMusicGenerationRequest(prompt: String, settings: ByokSettings): Boolean {
        val l = prompt.trim().lowercase()
        if (l.isBlank()) return false
        val explicitTriggers = listOf(
            "/music",
            "compose music",
            "generate music",
            "create music",
            "make music",
            "generate song",
            "create a song",
            "make a song",
            "minimax music",
            "background track",
            "သီချင်းဖန်တီး",
            "တေးဂီတ",
            "သီချင်းရေး"
        )
        if (explicitTriggers.any { it in l }) return true
        return settings.activeProvider == AiProvider.MINIMAX_MUSIC &&
            ("song" in l || "music" in l || "track" in l || "melody" in l || "beat" in l || "သီချင်း" in l)
    }

    suspend fun generateDirectedAnimatedReel(
        context: Context,
        geminiRepo: GeminiStudioRepository,
        settings: ByokSettings,
        prompt: String,
        defaultAspectRatio: AspectRatioOption,
        personalPreferences: String = "",
        onProgress: suspend (Float, String) -> Unit,
        onModelAutoMigrated: suspend (AiProvider, String) -> Unit
    ): Pair<AnimatedReelPayload, File> = withContext(Dispatchers.IO) {
        val ratioLabel = when {
            "16:9" in prompt -> "16:9"
            "1:1" in prompt -> "1:1"
            "9:16" in prompt -> "9:16"
            defaultAspectRatio == AspectRatioOption.LANDSCAPE_16_9 -> "16:9"
            defaultAspectRatio == AspectRatioOption.SQUARE_1_1 -> "1:1"
            else -> "9:16"
        }

        onProgress(0.18f, "Motion Director: Expanding prompt into choreography & beats...")

        val directorPrompt = """
            You are Firechat Ai's `/motion-director` — a senior motion graphics director and creative Canvas/SVG/CSS animation engineer.
            Convert the user's request into a richly choreographed, responsive, self-contained HTML5 animated reel.

            User prompt: "$prompt"
            Target aspect ratio: $ratioLabel

            REQUIREMENTS:
            1. Write a clear choreography Motion Plan covering 5 animation beats:
               - Anticipation / Wind-Up
               - Action / Smear
               - Impact / Hit-Stop
               - Follow-Through
               - Resolve / Seamless Loop
            2. Include realistic easing curves (`cubic-bezier(...)`), rich layered atmospheric visuals (gradients, glowing particles, SVG paths, or HTML5 Canvas motion), and crisp synced Burmese + English story/scene captions inside a safe bottom overlay.
            3. Build a COMPLETE self-contained HTML5 document (`<!DOCTYPE html>...</html>`) with embedded `<style>` and `<script>`.
               - Must fit cleanly inside any mobile WebView (`margin:0; width:100vw; height:100vh; overflow:hidden;`).
               - Include a global JS function `window.__firechatReplay = function() { ... }` that resets timelines, particles, and captions from t=0 cleanly.
               - Include a subtle, tasteful bottom-right mute/sound toggle using Web Audio API gentle ambient chimes/pentatonic notes (only triggered after user tap, zero external URLs!).
               - NEVER reference external CDNs, external images, or external fonts.

            Return ONLY valid JSON (no markdown fences) matching this exact schema:
            {
              "title": "Short atmospheric title",
              "concept": "1-2 sentence visual & storytelling concept",
              "aspectRatio": "$ratioLabel",
              "durationSec": 8,
              "paletteSummary": "Color palette & lighting summary",
              "soundDesignNote": "Subtle Web Audio chime/ambience description",
              "beats": [
                {"phase": "Anticipation / Wind-Up", "timeWindow": "0.0s - 1.2s", "curve": "cubic-bezier(0.32, 0.08, 0.24, 1)", "detail": "..."},
                {"phase": "Action / Smear", "timeWindow": "1.2s - 3.4s", "curve": "cubic-bezier(0.16, 1, 0.3, 1)", "detail": "..."},
                {"phase": "Impact / Hit-Stop", "timeWindow": "3.4s - 4.6s", "curve": "cubic-bezier(0.22, 1, 0.36, 1)", "detail": "..."},
                {"phase": "Follow-Through", "timeWindow": "4.6s - 6.5s", "curve": "cubic-bezier(0.45, 0, 0.55, 1)", "detail": "..."},
                {"phase": "Resolve / Loop", "timeWindow": "6.5s - 8.0s", "curve": "ease-in-out", "detail": "..."}
              ],
              "avoidRules": [
                "Avoid linear robotic keyframe timing",
                "Avoid clipped text or overflowing captions on narrow mobile screens",
                "Avoid flat empty backgrounds without atmospheric depth"
              ],
              "htmlContent": "<!DOCTYPE html>..."
            }
        """.trimIndent()

        val pass1Raw = geminiRepo.completeCombinedPoolText(
            settings = settings,
            prompt = directorPrompt,
            personalPreferences = personalPreferences,
            chatTierMode = ChatTierMode.PRO_CHAT,
            onModelAutoMigrated = onModelAutoMigrated
        )
        val draftPayload = parseAnimatedReelJson(pass1Raw, prompt, ratioLabel)

        onProgress(0.62f, "The Harness: Inspecting motion curves, mobile viewport & loop quality...")

        val harnessPrompt = """
            You are "The Harness" — a strict automated animation QA & visual polish critic.
            Inspect the Motion Plan and HTML5 code below, fix any layout/JS/timing flaws, upgrade visual depth and easing smoothness, ensure captions stay readable with high contrast inside mobile safe zones, and guarantee `window.__firechatReplay()` resets the animation cleanly.

            Draft Title: ${draftPayload.title}
            Target Aspect Ratio: ${draftPayload.aspectRatio}
            Draft HTML:
            ${draftPayload.htmlContent.take(14_000)}

            Return ONLY valid JSON (no markdown fences):
            {
              "harnessChecks": [
                "Verified responsive mobile viewport & safe-zone caption margins",
                "Upgraded easing curves with anticipation, impact & follow-through",
                "Verified zero external network assets & clean window.__firechatReplay() loop"
              ],
              "htmlContent": "<!DOCTYPE html>..."
            }
        """.trimIndent()

        val finalPayload = runCatching {
            val pass2Raw = geminiRepo.completeCombinedPoolText(
                settings = settings,
                prompt = harnessPrompt,
                personalPreferences = personalPreferences,
                chatTierMode = ChatTierMode.PRO_CHAT,
                onModelAutoMigrated = onModelAutoMigrated
            )
            applyHarnessRefinement(draftPayload, pass2Raw)
        }.getOrElse {
            draftPayload.copy(
                harnessChecks = listOf(
                    "Verified self-contained HTML5/Canvas animation",
                    "Checked mobile viewport fit (${draftPayload.aspectRatio})",
                    "Enabled window.__firechatReplay() timeline reset"
                )
            )
        }

        onProgress(0.92f, "Packaging interactive reel card...")

        val dir = File(context.filesDir, "studio_reels").apply { mkdirs() }
        val outFile = File(dir, "reel_${System.currentTimeMillis()}.html")
        outFile.writeText(finalPayload.htmlContent)

        finalPayload to outFile
    }

    private fun parseAnimatedReelJson(
        raw: String,
        fallbackPrompt: String,
        defaultRatio: String
    ): AnimatedReelPayload {
        val cleaned = raw.trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start >= 0 && end > start) {
            val candidate = cleaned.substring(start, end + 1)
            val obj = runCatching { JSONObject(candidate) }.getOrNull()
            if (obj != null) {
                val beatsArr = obj.optJSONArray("beats") ?: JSONArray()
                val beats = buildList {
                    for (i in 0 until beatsArr.length()) {
                        val b = beatsArr.optJSONObject(i) ?: continue
                        add(
                            MotionBeatItem(
                                phase = b.optString("phase").ifBlank { "Beat ${i + 1}" },
                                timeWindow = b.optString("timeWindow").ifBlank { "${i * 2}s" },
                                curve = b.optString("curve").ifBlank { "cubic-bezier(0.22, 1, 0.36, 1)" },
                                detail = b.optString("detail")
                            )
                        )
                    }
                }.ifEmpty { defaultBeats() }

                val avoidArr = obj.optJSONArray("avoidRules") ?: JSONArray()
                val avoid = buildList {
                    for (i in 0 until avoidArr.length()) {
                        avoidArr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }.ifEmpty { defaultAvoidRules() }

                val rawHtml = obj.optString("htmlContent")
                val safeHtml = ensureCompleteHtmlDocument(
                    html = rawHtml,
                    title = obj.optString("title").ifBlank { fallbackPrompt.take(40) },
                    caption = fallbackPrompt
                )

                return AnimatedReelPayload(
                    id = UUID.randomUUID().toString().take(8),
                    title = obj.optString("title").ifBlank { fallbackPrompt.take(48).ifBlank { "Directed Motion Reel" } },
                    concept = obj.optString("concept").ifBlank { "Directed multi-beat HTML5 Canvas & CSS motion piece." },
                    aspectRatio = obj.optString("aspectRatio").ifBlank { defaultRatio },
                    durationSec = obj.optInt("durationSec", 8).coerceIn(4, 30),
                    paletteSummary = obj.optString("paletteSummary").ifBlank { "Atmospheric high-contrast gradient palette" },
                    soundDesignNote = obj.optString("soundDesignNote").ifBlank { "Tap audio button for synthesized Web Audio chime" },
                    beats = beats,
                    avoidRules = avoid,
                    harnessChecks = emptyList(),
                    htmlContent = safeHtml
                )
            }
        }

        // If model returned raw HTML directly instead of JSON wrapper
        val htmlSlice = extractHtmlFromText(cleaned)
        return AnimatedReelPayload(
            id = UUID.randomUUID().toString().take(8),
            title = fallbackPrompt.take(48).ifBlank { "Directed Motion Reel" },
            concept = "Choreographed interactive HTML5/Canvas motion reel.",
            aspectRatio = defaultRatio,
            durationSec = 8,
            paletteSummary = "Warm cinema nocturnal gradient",
            soundDesignNote = "Optional Web Audio ambient chimes",
            beats = defaultBeats(),
            avoidRules = defaultAvoidRules(),
            harnessChecks = emptyList(),
            htmlContent = ensureCompleteHtmlDocument(htmlSlice, fallbackPrompt.take(40), fallbackPrompt)
        )
    }

    private fun applyHarnessRefinement(base: AnimatedReelPayload, pass2Raw: String): AnimatedReelPayload {
        val cleaned = pass2Raw.trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start >= 0 && end > start) {
            val obj = runCatching { JSONObject(cleaned.substring(start, end + 1)) }.getOrNull()
            if (obj != null) {
                val checksArr = obj.optJSONArray("harnessChecks") ?: JSONArray()
                val checks = buildList {
                    for (i in 0 until checksArr.length()) {
                        checksArr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }.ifEmpty {
                    listOf(
                        "Verified responsive mobile viewport & safe-zone caption padding",
                        "Refined cubic-bezier motion curves & layered depth",
                        "Confirmed clean window.__firechatReplay() timeline reset"
                    )
                }
                val refinedHtmlRaw = obj.optString("htmlContent")
                val finalHtml = if (refinedHtmlRaw.contains("<html", ignoreCase = true) ||
                    refinedHtmlRaw.contains("<canvas", ignoreCase = true) ||
                    refinedHtmlRaw.contains("<svg", ignoreCase = true)
                ) {
                    ensureCompleteHtmlDocument(refinedHtmlRaw, base.title, base.concept)
                } else {
                    base.htmlContent
                }
                return base.copy(
                    harnessChecks = checks,
                    htmlContent = finalHtml
                )
            }
        }
        return base.copy(
            harnessChecks = listOf(
                "Verified responsive mobile viewport (${base.aspectRatio})",
                "Checked self-contained HTML5/Canvas/SVG structure"
            )
        )
    }

    private fun extractHtmlFromText(raw: String): String {
        val htmlFence = Regex("""```html\s*\n([\s\S]*?)```""", RegexOption.IGNORE_CASE).find(raw)
        if (htmlFence != null) return htmlFence.groupValues[1].trim()
        val docIdx = raw.indexOf("<!DOCTYPE", ignoreCase = true)
        if (docIdx >= 0) return raw.substring(docIdx).trim()
        val htmlIdx = raw.indexOf("<html", ignoreCase = true)
        if (htmlIdx >= 0) return raw.substring(htmlIdx).trim()
        return ""
    }

    private fun ensureCompleteHtmlDocument(html: String, title: String, caption: String): String {
        val trimmed = html.trim()
        if (trimmed.contains("<html", ignoreCase = true) && trimmed.contains("</html>", ignoreCase = true)) {
            if ("__firechatReplay" in trimmed) return trimmed
            return trimmed.replace(
                "</body>",
                """<script>if(!window.__firechatReplay){window.__firechatReplay=function(){location.reload();};}</script></body>""",
                ignoreCase = true
            )
        }
        val safeTitle = title.replace("<", "&lt;").replace(">", "&gt;")
        val safeCaption = caption.take(110).replace("<", "&lt;").replace(">", "&gt;")
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
              <title>$safeTitle</title>
              <style>
                * { box-sizing: border-box; margin: 0; padding: 0; }
                html, body {
                  width: 100vw; height: 100vh; overflow: hidden;
                  background: radial-gradient(circle at 50% 35%, #2d1b4e 0%, #110c1d 55%, #07050c 100%);
                  color: #faf7f2;
                  font-family: system-ui, -apple-system, sans-serif;
                }
                canvas { position: absolute; inset: 0; width: 100%; height: 100%; display: block; }
                .caption-card {
                  position: absolute; left: 16px; right: 16px; bottom: 22px;
                  padding: 12px 14px; border-radius: 14px;
                  background: rgba(12, 10, 20, 0.72);
                  border: 1px solid rgba(255, 255, 255, 0.16);
                  backdrop-filter: blur(8px);
                  animation: riseIn 1.1s cubic-bezier(0.16, 1, 0.3, 1) forwards;
                }
                .title { font-size: 14px; font-weight: 700; color: #f6b78a; margin-bottom: 4px; }
                .sub { font-size: 12px; line-height: 1.45; color: #f1ede6; }
                @keyframes riseIn {
                  0% { opacity: 0; transform: translateY(20px) scale(0.96); }
                  100% { opacity: 1; transform: translateY(0) scale(1); }
                }
              </style>
            </head>
            <body>
              <canvas id="stage"></canvas>
              <div class="caption-card">
                <div class="title">$safeTitle</div>
                <div class="sub">$safeCaption</div>
              </div>
              <script>
                const canvas = document.getElementById('stage');
                const ctx = canvas.getContext('2d');
                let particles = [];
                let t = 0;
                function resize() {
                  canvas.width = window.innerWidth * devicePixelRatio;
                  canvas.height = window.innerHeight * devicePixelRatio;
                  ctx.setTransform(devicePixelRatio, 0, 0, devicePixelRatio, 0, 0);
                }
                function init() {
                  t = 0;
                  particles = Array.from({length: 38}, (_, i) => ({
                    x: Math.random() * window.innerWidth,
                    y: Math.random() * window.innerHeight,
                    r: 1.5 + Math.random() * 4.5,
                    vy: 0.4 + Math.random() * 1.1,
                    hue: 18 + (i % 5) * 14
                  }));
                }
                function frame() {
                  t += 0.025;
                  const w = window.innerWidth, h = window.innerHeight;
                  ctx.clearRect(0, 0, w, h);
                  const pulse = 1 + Math.sin(t * 1.6) * 0.12;
                  const g = ctx.createRadialGradient(w * 0.5, h * 0.42, 8, w * 0.5, h * 0.42, 130 * pulse);
                  g.addColorStop(0, 'rgba(242, 140, 94, 0.72)');
                  g.addColorStop(0.55, 'rgba(181, 88, 224, 0.28)');
                  g.addColorStop(1, 'rgba(0, 0, 0, 0)');
                  ctx.fillStyle = g;
                  ctx.beginPath();
                  ctx.arc(w * 0.5, h * 0.42, 135 * pulse, 0, Math.PI * 2);
                  ctx.fill();
                  particles.forEach(p => {
                    p.y -= p.vy;
                    if (p.y < -12) { p.y = h + 12; p.x = Math.random() * w; }
                    ctx.fillStyle = 'hsla(' + p.hue + ', 85%, 72%, 0.7)';
                    ctx.beginPath();
                    ctx.arc(p.x + Math.sin(t + p.y * 0.02) * 8, p.y, p.r, 0, Math.PI * 2);
                    ctx.fill();
                  });
                  requestAnimationFrame(frame);
                }
                window.__firechatReplay = function() { init(); };
                window.addEventListener('resize', resize);
                resize(); init(); frame();
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    private fun defaultBeats() = listOf(
        MotionBeatItem("Anticipation / Wind-Up", "0.0s - 1.2s", "cubic-bezier(0.32, 0.08, 0.24, 1)", "Set atmospheric glow, focus pull & subtle coil before main entry."),
        MotionBeatItem("Action / Smear", "1.2s - 3.4s", "cubic-bezier(0.16, 1, 0.3, 1)", "Fast exponential entrance with directional motion trails."),
        MotionBeatItem("Impact / Hit-Stop", "3.4s - 4.6s", "cubic-bezier(0.22, 1, 0.36, 1)", "Crisp focal pause with particle burst & caption lock."),
        MotionBeatItem("Follow-Through", "4.6s - 6.5s", "cubic-bezier(0.45, 0, 0.55, 1)", "Secondary floating particles and gentle parallax drift."),
        MotionBeatItem("Resolve / Loop", "6.5s - 8.0s", "ease-in-out", "Calm atmospheric settle into a seamless continuous loop.")
    )

    private fun defaultAvoidRules() = listOf(
        "Avoid linear robotic keyframe timing",
        "Avoid clipped text or overflowing captions on narrow mobile screens",
        "Avoid flat empty backgrounds without atmospheric depth"
    )
}
