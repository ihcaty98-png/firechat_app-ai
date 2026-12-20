package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import com.example.data.model.DiagnosticMetricItem
import com.example.data.model.ProDiagnosticPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

enum class ProCategory {
    FACE_STYLING,
    DIAGNOSTIC,
    PHOTO_EDIT,
    ON_DEVICE_PIXEL
}

enum class ProCapability(
    val title: String,
    val category: ProCategory,
    val promptGuidance: String,
    val defaultFollowUps: List<String>
) {
    // 1 - 15: Face, Styling, Beauty & Portrait
    AGE_PROGRESSION(
        "Age Progression",
        ProCategory.FACE_STYLING,
        "Apply photorealistic age progression or de-aging as requested while strictly preserving bone structure, eye color, and recognizable facial identity.",
        listOf("Show at age 70", "Show at age 20", "Convert to B&W portrait", "Turn into 9:16 Video")
    ),
    EYEBROW_FILTER(
        "Eyebrow Filter",
        ProCategory.FACE_STYLING,
        "Reshape, fill, or adjust eyebrows naturally with individual hair strokes matching skin tone and face identity.",
        listOf("Try thicker natural brows", "Try arched editorial brows", "Add subtle makeup", "Compare Before/After")
    ),
    AI_BABY_GENERATOR(
        "AI Baby Generator",
        ProCategory.FACE_STYLING,
        "Synthesize an adorable photorealistic portrait of a future baby/toddler naturally blending facial features, skin tone, eyes, nose, and hair traits from the provided parent photo(s).",
        listOf("Show as 3-year-old toddler", "Try smiling portrait", "Generate warm studio photo", "Animate into Video")
    ),
    MULTIPLE_FACE_SWAP(
        "Multiple Face Swap",
        ProCategory.FACE_STYLING,
        "Accurately swap faces from the reference photo(s) onto the target scene with seamless skin-tone matching, lighting, and perspective.",
        listOf("Match cinematic lighting", "Apply Crisp Studio grade", "Unblur & sharpen faces", "Download HD")
    ),
    NO_BEARD_FILTER(
        "No Beard Filter",
        ProCategory.FACE_STYLING,
        "Cleanly remove all facial hair, beard, and mustache to reveal a natural clean-shaven jawline and realistic skin texture matching the subject.",
        listOf("Add subtle light stubble", "Try AI Headshot suit", "Run Face Symmetry Test", "Compare Before/After")
    ),
    AI_SMILE_GENERATOR(
        "AI Smile Generator",
        ProCategory.FACE_STYLING,
        "Add a warm, natural, genuine smile with realistic teeth, lip curvature, and matching cheek/eye crinkles while preserving identity.",
        listOf("Soft natural closed smile", "Warm studio headshot", "Remove harsh shadows", "Turn into Video")
    ),
    GOTH_FILTER(
        "Goth Filter",
        ProCategory.FACE_STYLING,
        "Transform styling into dark gothic editorial fashion: smoky dramatic eye makeup, deep plum/black lip tone, silver jewelry, and moody chiaroscuro lighting while keeping the face recognizable.",
        listOf("Try dark burgundy hair", "Switch to Noir B&W", "Add gothic cathedral backdrop", "Turn into Video")
    ),
    BRACES_FILTER(
        "Braces Filter",
        ProCategory.FACE_STYLING,
        "Add realistic dental orthodontic braces with fine metallic or ceramic brackets and wire onto the subject's smiling teeth naturally.",
        listOf("Try clear ceramic braces", "Enhance smile brightness", "Studio portrait lighting", "Compare Before/After")
    ),
    HAIR_COLOR_CHANGER(
        "AI Hair Color Changer",
        ProCategory.FACE_STYLING,
        "Recolor ONLY the hair with realistic strand highlights, roots, and shine according to the requested shade while keeping skin tone and clothing unchanged.",
        listOf("Try ash blonde balayage", "Try copper auburn hair", "Try jet black gloss", "Try Buzz Cut Filter")
    ),
    BUZZ_CUT_FILTER(
        "Buzz Cut Filter",
        ProCategory.FACE_STYLING,
        "Transform hairstyle into a realistic crisp buzz cut / fade matching natural hairline and skull shape cleanly.",
        listOf("Try textured crop fade", "Apply No Beard Filter", "Try dark studio headshot", "Compare Before/After")
    ),
    MAKEUP_GENERATOR(
        "AI Makeup Generator",
        ProCategory.FACE_STYLING,
        "Apply refined editorial or soft-glam makeup (eyeliner, lashes, blush, natural lip tint) matching undertone and lighting without altering bone structure.",
        listOf("Soft Korean natural glam", "Bold red lip editorial", "Run Seasonal Color Analysis", "Studio portrait")
    ),
    HEADSHOT_GENERATOR(
        "AI Headshot Generator",
        ProCategory.FACE_STYLING,
        "Create an executive LinkedIn-ready studio headshot: tailored blazer/suit, soft key + rim lighting, shallow depth-of-field neutral studio backdrop, 100% preserved facial identity.",
        listOf("Switch to navy tailored suit", "Dark charcoal studio backdrop", "Unblur & sharpen", "Download HD")
    ),
    INFLUENCER_GENERATOR(
        "AI Influencer Generator",
        ProCategory.FACE_STYLING,
        "Keep cohesive character identity from Photo 1 while placing the persona into an authentic lifestyle creator shot with candid lighting and trendy wardrobe.",
        listOf("Cafe lifestyle shot", "Tokyo street night neon", "Generate matching 9:16 Reel", "Make transparent PNG")
    ),
    CARICATURE_GENERATOR(
        "AI Caricature Generator",
        ProCategory.FACE_STYLING,
        "Create an expressive hand-drawn editorial caricature exaggerating signature facial traits playfully while remaining clearly recognizable.",
        listOf("Turn into anime illustration", "Make transparent PNG sticker", "Try vintage ink sketch", "Download HD")
    ),
    INVERTED_PHOTO(
        "Inverted Photo Filter",
        ProCategory.ON_DEVICE_PIXEL,
        "Real pixel-accurate RGB color inversion.",
        listOf("Revert / Compare Before & After", "Convert to Noir B&W", "Photo to Sketch", "Download HD")
    ),

    // 16 - 21: Diagnostics
    RATE_MY_FACE(
        "Rate My Face",
        ProCategory.DIAGNOSTIC,
        "Objective facial aesthetics & harmony breakdown.",
        listOf("Run Golden Ratio Test (1.618)", "Run Face Symmetry Test", "Try AI Headshot upgrade", "Seasonal Color Analysis")
    ),
    FACE_SYMMETRY_TEST(
        "Face Symmetry Test",
        ProCategory.DIAGNOSTIC,
        "3-panel Left-Mirrored / Right-Mirrored / Original symmetry diagnostic.",
        listOf("Run Golden Ratio (1.618) Test", "Try Best Haircut for My Face", "Generate Studio Headshot", "Compare Before/After")
    ),
    GOLDEN_RATIO_TEST(
        "Golden Ratio (1.618) Test",
        ProCategory.DIAGNOSTIC,
        "Phi 1.618 facial proportions and neoclassical thirds analysis.",
        listOf("Run Face Symmetry Test", "Seasonal Color Analysis", "Celebrity Look Alike", "AI Makeup Enhancement")
    ),
    SEASONAL_COLOR_ANALYSIS(
        "Seasonal AI Color Analysis",
        ProCategory.DIAGNOSTIC,
        "12-season undertone, contrast, and personal palette curation.",
        listOf("Dress me in my best palette", "Try flattering hair color", "Soft glam in my palette", "Celebrity Look Alike")
    ),
    BODY_TYPE_TEST(
        "Body Type & Styling Analysis",
        ProCategory.DIAGNOSTIC,
        "Silhouette proportions and tailored outfit recommendations.",
        listOf("Show tailored outfit edit", "Try monochrome smart casual", "Seasonal Color Analysis", "AI Headshot")
    ),
    CELEBRITY_LOOK_ALIKE(
        "Celebrity Look Alike",
        ProCategory.DIAGNOSTIC,
        "Top celebrity facial resemblance matches with shared feature breakdown.",
        listOf("Style me like top match", "Run Golden Ratio Test", "Try AI Headshot", "Create Editorial Caricature")
    ),

    // 22 - 33: Pro Photo Editing
    PHOTO_EDITOR(
        "AI Photo Editor",
        ProCategory.PHOTO_EDIT,
        "Execute precise photorealistic photo edits preserving subject identity and natural lighting.",
        listOf("Unblur & sharpen", "Remove harsh shadows", "Remove background (PNG)", "Turn into Video")
    ),
    UNBLUR_PHOTO(
        "Unblur & Sharpen Photo",
        ProCategory.PHOTO_EDIT,
        "Restore crisp micro-detail, sharp eyes, clear skin pores, and clean edges to de-blur and upscale the attached photo without plastic artifacts.",
        listOf("Restore as Old Photo Colorized", "Remove harsh shadows", "Make Studio Headshot", "Download HD")
    ),
    EDIT_TEXT_IN_IMAGE(
        "Edit Text in Image",
        ProCategory.PHOTO_EDIT,
        "Replace or edit the requested text inside the image while matching the exact original font weight, perspective, color, texture, and lighting.",
        listOf("Remove remaining watermarks", "Sharpen text clarity", "Extend image to 9:16", "Download HD")
    ),
    IMAGE_COMBINER(
        "AI Image Combiner",
        ProCategory.PHOTO_EDIT,
        "Combine Photo 1 and Photo 2 into one cohesive photorealistic scene with matched lighting, perspective, shadows, and color grading.",
        listOf("Match warm sunset lighting", "Remove background into PNG", "Extend to 16:9", "Turn into Video")
    ),
    PHOTO_COLORIZER(
        "AI Photo Colorizer",
        ProCategory.PHOTO_EDIT,
        "Colorize this black-and-white or faded photo into vivid, historically accurate, natural true-to-life color with realistic skin tones and fabrics.",
        listOf("Also unblur & restore scratches", "Make Studio Portrait", "Download HD", "Animate into Video")
    ),
    ILLUSTRATION_SKETCH(
        "Photo to Illustration & Sketch",
        ProCategory.PHOTO_EDIT,
        "Transform the photo into refined artwork (detailed graphite pencil sketch, watercolor, anime, or editorial ink illustration) while keeping composition and likeness clear.",
        listOf("Try graphite pencil sketch", "Try Studio Ghibli watercolor", "Make transparent PNG sticker", "Download HD")
    ),
    SHADOW_REMOVER(
        "Shadow Remover",
        ProCategory.PHOTO_EDIT,
        "Even out harsh cast shadows across the face, eyes, or background while preserving natural 3D depth and realistic lighting.",
        listOf("Unblur & enhance detail", "Switch to studio headshot", "Remove background (PNG)", "Compare Before/After")
    ),
    BACKGROUND_REMOVER(
        "AI Background Remover",
        ProCategory.PHOTO_EDIT,
        "Isolate the primary foreground subject cleanly against a pure uniform solid white (#FFFFFF) studio cutout backdrop with crisp hair and garment edges and zero background props.",
        listOf("Save Transparent PNG", "Place on Paris street backdrop", "Studio executive headshot", "Extend to 9:16")
    ),
    WATERMARK_REMOVER(
        "AI Watermark Remover",
        ProCategory.PHOTO_EDIT,
        "Cleanly remove distracting watermarks, overlaid text, or corner stamps while seamlessly inpainting the underlying texture.",
        listOf("Unblur & sharpen", "Remove harsh shadows", "Extend frame cleanly", "Download HD")
    ),
    PNG_MAKER(
        "PNG Maker",
        ProCategory.PHOTO_EDIT,
        "Isolate the main subject cleanly on a pure solid flat white (#FFFFFF) background with clean crisp silhouette and no drop shadows so alpha cutout produces a crisp transparent PNG.",
        listOf("Edit Hair Color", "Place on studio background", "Create Sticker Caricature", "Download Transparent PNG")
    ),
    IMAGE_EXTENDER(
        "AI Image Extender",
        ProCategory.PHOTO_EDIT,
        "Seamlessly outpaint and extend the scene beyond the original frame boundaries matching perspective, lighting, architecture/nature, and depth of field.",
        listOf("Extend to 16:9 Widescreen", "Extend to 9:16 Vertical", "Unblur & sharpen", "Turn into Video")
    ),
    OLD_PHOTO_FILTER(
        "Old Photo Filter",
        ProCategory.PHOTO_EDIT,
        "Apply authentic analog film / vintage heirloom grain, warm sepia/Kodachrome patina, or restore damaged vintage print cleanly as requested.",
        listOf("Colorize to vivid modern HD", "Unblur faces", "Try Noir B&W film", "Compare Before/After")
    ),
    LOGO_DESIGN(
        "AI Logo & Brand Mark",
        ProCategory.PHOTO_EDIT,
        "Design a crisp, iconic, vector-clean brand logo mark or wordmark with balanced geometry, high-contrast negative space, and cohesive minimalist styling. Keep the emblem centered on a clean uniform background unless specified otherwise.",
        listOf("Create 3 minimalist variations", "Try gold emblem on matte obsidian", "Clean wordmark typography version", "Make Transparent PNG")
    ),
    VISUAL_DESIGN(
        "Graphic & Visual Design",
        ProCategory.PHOTO_EDIT,
        "Create a polished modern graphic design composition (poster, banner, flyer, thumbnail, or editorial card) with deliberate visual hierarchy, cohesive color palette, crisp typography layout, and studio contrast.",
        listOf("Try bold editorial poster typography", "Switch to 16:9 widescreen banner", "Vibrant neon gradient remix", "Download HD")
    )
}

object ProStudioCapabilitiesEngine {

    fun detectCapability(prompt: String, attachmentCount: Int): ProCapability? {
        val l = prompt.lowercase()
        if (l.isBlank() && attachmentCount <= 0) return null

        return when {
            "inverted filter" in l || "invert photo" in l || "invert color" in l || "negative filter" in l -> ProCapability.INVERTED_PHOTO
            "symmetry" in l || "symmetrical" in l || "မညီမျှ" in l -> ProCapability.FACE_SYMMETRY_TEST
            "golden ratio" in l || "1.618" in l || "phi test" in l -> ProCapability.GOLDEN_RATIO_TEST
            "rate my face" in l || "attractiveness" in l || "face score" in l || "မျက်နှာအမှတ်" in l -> ProCapability.RATE_MY_FACE
            "color analysis" in l || "seasonal color" in l || "undertone" in l || "palette for me" in l -> ProCapability.SEASONAL_COLOR_ANALYSIS
            "body type" in l || "kibbe" in l || "outfit for my body" in l -> ProCapability.BODY_TYPE_TEST
            "celebrity look" in l || "look alike" in l || "lookalike" in l || "တူတဲ့ဆယ်လီ" in l -> ProCapability.CELEBRITY_LOOK_ALIKE

            "png maker" in l || "transparent png" in l || "make png" in l || "sticker png" in l -> ProCapability.PNG_MAKER
            "background remov" in l || "remove background" in l || "remove bg" in l || "cutout" in l || "နောက်ခံဖျက်" in l -> ProCapability.BACKGROUND_REMOVER
            "watermark" in l || "remove logo" in l || "erase logo" in l || "remove stamp" in l -> ProCapability.WATERMARK_REMOVER
            "logo" in l || "wordmark" in l || "monogram" in l || "emblem" in l || "brand mark" in l || "app icon" in l || "လိုဂို" in l -> ProCapability.LOGO_DESIGN
            "poster" in l || "banner" in l || "flyer" in l || "graphic design" in l || "visual design" in l ||
                "concept graphic" in l || "thumbnail design" in l || "card design" in l || "ပိုစတာ" in l || "ဘန်နာ" in l ||
                ("ဒီဇိုင်း" in l && "pdf" !in l && "video" !in l) -> ProCapability.VISUAL_DESIGN
            "shadow remov" in l || "remove shadow" in l || "အရိပ်ဖျက်" in l -> ProCapability.SHADOW_REMOVER
            "unblur" in l || "deblur" in l || "sharpen photo" in l || "fix blurry" in l || "ကြည်အောင်" in l -> ProCapability.UNBLUR_PHOTO
            "edit text in image" in l || "change text" in l || "replace text" in l || "စာသားပြင်" in l -> ProCapability.EDIT_TEXT_IN_IMAGE
            "combine" in l || "combiner" in l || "merge two" in l || "blend both" in l -> ProCapability.IMAGE_COMBINER
            "colorize" in l || "colorizer" in l || "b&w to color" in l || "အရောင်သွင်း" in l -> ProCapability.PHOTO_COLORIZER
            "sketch" in l || "illustration" in l || "pencil drawing" in l || "cartoonize" in l || "anime style" in l -> ProCapability.ILLUSTRATION_SKETCH
            "extend image" in l || "image extender" in l || "outpaint" in l || "uncrop" in l || "expand frame" in l -> ProCapability.IMAGE_EXTENDER
            "old photo" in l || "vintage filter" in l || "1990s film" in l || "sepia" in l -> ProCapability.OLD_PHOTO_FILTER

            "age progression" in l || "look older" in l || "look younger" in l || "age 70" in l || "အသက်ကြီး" in l -> ProCapability.AGE_PROGRESSION
            "eyebrow" in l || "မျက်ခုံး" in l -> ProCapability.EYEBROW_FILTER
            "baby generator" in l || "future baby" in l || "our baby" in l || "ကလေးပုံ" in l -> ProCapability.AI_BABY_GENERATOR
            "face swap" in l || "faceswap" in l || "swap face" in l || "မျက်နှာလဲ" in l -> ProCapability.MULTIPLE_FACE_SWAP
            "no beard" in l || "remove beard" in l || "clean shaven" in l || "မုတ်ဆိတ်ဖျက်" in l -> ProCapability.NO_BEARD_FILTER
            "smile" in l || "make smile" in l || "ပြုံးအောင်" in l -> ProCapability.AI_SMILE_GENERATOR
            "goth" in l -> ProCapability.GOTH_FILTER
            "braces" in l || "သွားညှိ" in l -> ProCapability.BRACES_FILTER
            "hair color" in l || "dye hair" in l || "blonde" in l || "auburn" in l || "ဆံပင်အရောင်" in l -> ProCapability.HAIR_COLOR_CHANGER
            "buzz cut" in l || "buzzcut" in l || "ကတုံးဆံတောက်" in l -> ProCapability.BUZZ_CUT_FILTER
            "makeup" in l || "glam" in l || "မိတ်ကပ်" in l -> ProCapability.MAKEUP_GENERATOR
            "headshot" in l || "linkedin" in l || "executive portrait" in l || "ပရိုဖိုင်ပုံ" in l -> ProCapability.HEADSHOT_GENERATOR
            "influencer" in l -> ProCapability.INFLUENCER_GENERATOR
            "caricature" in l -> ProCapability.CARICATURE_GENERATOR
            else -> null
        }
    }

    /**
     * Real pixel RGB inversion (Inverted Photo Filter #15).
     */
    suspend fun applyInvertedColorFilter(source: Bitmap): Bitmap = withContext(Dispatchers.Default) {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val matrix = ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
        canvas.drawBitmap(source, 0f, 0f, paint)
        out
    }

    /**
     * Generates a clean 3-panel visual comparison composite for Face Symmetry Test (#17):
     * [Left-Mirrored] | [Original] | [Right-Mirrored].
     */
    suspend fun createFaceSymmetryComposite(context: Context, source: Bitmap): File = withContext(Dispatchers.Default) {
        val targetH = 620
        val ratio = source.width.toFloat() / source.height.coerceAtLeast(1)
        val panelW = (targetH * ratio).toInt().coerceIn(280, 520)
        val scaled = Bitmap.createScaledBitmap(source, panelW, targetH, true)

        val halfW = panelW / 2
        val leftHalf = Bitmap.createBitmap(scaled, 0, 0, halfW, targetH)
        val rightHalf = Bitmap.createBitmap(scaled, halfW, 0, panelW - halfW, targetH)

        val flipMatrix = Matrix().apply { preScale(-1f, 1f) }
        val leftMirroredRight = Bitmap.createBitmap(leftHalf, 0, 0, leftHalf.width, targetH, flipMatrix, true)
        val rightMirroredLeft = Bitmap.createBitmap(rightHalf, 0, 0, rightHalf.width, targetH, flipMatrix, true)

        val leftPanel = Bitmap.createBitmap(panelW, targetH, Bitmap.Config.ARGB_8888).also { bmp ->
            val c = Canvas(bmp)
            c.drawBitmap(leftHalf, 0f, 0f, null)
            c.drawBitmap(leftMirroredRight, halfW.toFloat(), 0f, null)
        }
        val rightPanel = Bitmap.createBitmap(panelW, targetH, Bitmap.Config.ARGB_8888).also { bmp ->
            val c = Canvas(bmp)
            c.drawBitmap(rightMirroredLeft, 0f, 0f, null)
            c.drawBitmap(rightHalf, (panelW - rightHalf.width).toFloat(), 0f, null)
        }

        val gap = 10
        val labelH = 44
        val totalW = panelW * 3 + gap * 2
        val totalH = targetH + labelH
        val out = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.rgb(20, 19, 18))

        canvas.drawBitmap(leftPanel, 0f, 0f, null)
        canvas.drawBitmap(scaled, (panelW + gap).toFloat(), 0f, null)
        canvas.drawBitmap(rightPanel, ((panelW + gap) * 2).toFloat(), 0f, null)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(236, 232, 224)
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("LEFT MIRROR", panelW / 2f, targetH + 30f, labelPaint)
        canvas.drawText("ORIGINAL", panelW + gap + panelW / 2f, targetH + 30f, labelPaint)
        canvas.drawText("RIGHT MIRROR", (panelW + gap) * 2 + panelW / 2f, targetH + 30f, labelPaint)

        val dir = File(context.filesDir, "studio_images").apply { mkdirs() }
        val outFile = File(dir, "symmetry_3panel_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { out.compress(Bitmap.CompressFormat.PNG, 96, it) }
        outFile
    }

    /**
     * Real border-flood-fill alpha transparency converter for PNG Maker (#31) & Background Remover (#29).
     * Samples the edge background color and removes connected near-background pixels with soft anti-aliased feathering.
     */
    suspend fun convertWhiteBackdropToTransparentPng(source: Bitmap): Bitmap = withContext(Dispatchers.Default) {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        // Sample average border color (typically near pure white #FFFFFF after AI isolation)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0
        for (x in 0 until w step 4) {
            listOf(pixels[x], pixels[(h - 1) * w + x]).forEach { px ->
                rSum += Color.red(px)
                gSum += Color.green(px)
                bSum += Color.blue(px)
                count++
            }
        }
        val bgR = (rSum / count.coerceAtLeast(1)).toInt()
        val bgG = (gSum / count.coerceAtLeast(1)).toInt()
        val bgB = (bSum / count.coerceAtLeast(1)).toInt()

        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        fun colorDist(px: Int): Int {
            val dr = abs(Color.red(px) - bgR)
            val dg = abs(Color.green(px) - bgG)
            val db = abs(Color.blue(px) - bgB)
            return dr + dg + db
        }

        fun tryEnqueue(idx: Int) {
            if (!visited[idx] && colorDist(pixels[idx]) <= 68) {
                visited[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until w) {
            tryEnqueue(x)
            tryEnqueue((h - 1) * w + x)
        }
        for (y in 0 until h) {
            tryEnqueue(y * w)
            tryEnqueue(y * w + (w - 1))
        }

        while (head < tail) {
            val idx = queue[head++]
            val dist = colorDist(pixels[idx])
            val alpha = when {
                dist <= 32 -> 0
                else -> ((dist - 32) * 255 / 36).coerceIn(0, 220)
            }
            pixels[idx] = Color.argb(alpha, Color.red(pixels[idx]), Color.green(pixels[idx]), Color.blue(pixels[idx]))

            val x = idx % w
            val y = idx / w
            if (x > 0) tryEnqueue(idx - 1)
            if (x < w - 1) tryEnqueue(idx + 1)
            if (y > 0) tryEnqueue(idx - w)
            if (y < h - 1) tryEnqueue(idx + w)
        }

        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    fun buildDiagnosticPrompt(capability: ProCapability, userPrompt: String): String = when (capability) {
        ProCapability.GOLDEN_RATIO_TEST -> """
            Analyze the attached portrait using neoclassical facial geometry and the Golden Ratio (Phi = 1.618).
            User question: "$userPrompt"
            Respond ONLY with valid JSON:
            {
              "headlineBadge": "PHI 1.618 HARMONY",
              "overallScore": "e.g. 91.4 / 100 (Phi Match 93%)",
              "summary": "2-3 sentence encouraging, constructive editorial analysis in the user's language (Burmese Unicode if asked in Burmese, else English).",
              "metrics": [
                {"label": "Facial Thirds Balance", "score": "92%", "detail": "Forehead, midface & lower third ratio"},
                {"label": "Phi Mouth-to-Nose (1.618)", "score": "1.59 : 1", "detail": "Close to ideal Phi 1.618"},
                {"label": "Interocular Width Ratio", "score": "94%", "detail": "Balanced eye spacing"},
                {"label": "Jaw & Chin Proportion", "score": "90%", "detail": "Clean lower-third taper"}
              ],
              "paletteHexColors": [],
              "recommendationChips": ["Run Face Symmetry Test", "Seasonal Color Analysis", "Try AI Headshot"]
            }
        """.trimIndent()

        ProCapability.FACE_SYMMETRY_TEST -> """
            Inspect the attached 3-panel facial symmetry image ([Left Mirror] | [Original] | [Right Mirror]) and analyze bilateral symmetry honestly and constructively.
            User question: "$userPrompt"
            Respond ONLY with valid JSON:
            {
              "headlineBadge": "SYMMETRY DIAGNOSTIC",
              "overallScore": "e.g. 93% Balanced",
              "summary": "2-3 sentence observation comparing Left-Mirrored vs Right-Mirrored harmony and natural micro-asymmetry.",
              "metrics": [
                {"label": "Eye Axis Alignment", "score": "95%", "detail": "Canthal tilt & vertical level"},
                {"label": "Brow Arch Balance", "score": "91%", "detail": "Left vs right brow peak"},
                {"label": "Cheek & Jaw Symmetry", "score": "93%", "detail": "Midface fullness & jawline"},
                {"label": "Midline Nose & Lip Center", "score": "94%", "detail": "Alignment to central axis"}
              ],
              "paletteHexColors": [],
              "recommendationChips": ["Run Golden Ratio (1.618)", "Best Haircut for Symmetry", "Studio Headshot"]
            }
        """.trimIndent()

        ProCapability.SEASONAL_COLOR_ANALYSIS -> """
            Perform a professional 12-Season Personal Color Analysis (undertone, contrast level, hair/eye/skin harmony) on the attached photo.
            User question: "$userPrompt"
            Respond ONLY with valid JSON:
            {
              "headlineBadge": "e.g. DEEP AUTUMN / COOL WINTER",
              "overallScore": "Season Match · High Clarity",
              "summary": "2-3 sentence analysis of skin undertone, contrast, best metals (gold vs silver), and colors to avoid.",
              "metrics": [
                {"label": "Skin Undertone", "score": "Warm / Cool / Neutral", "detail": "Observed undertone depth"},
                {"label": "Contrast Level", "score": "High / Medium / Soft", "detail": "Hair-skin-eye contrast"},
                {"label": "Best Metals", "score": "Gold / Silver", "detail": "Jewelry & frames"}
              ],
              "paletteHexColors": ["#8B2635", "#2E473B", "#C89B3C", "#1F3A52", "#D97757", "#E6D5B8"],
              "recommendationChips": ["Dress me in my best colors", "Try ideal hair color", "Soft glam in my palette"]
            }
        """.trimIndent()

        ProCapability.BODY_TYPE_TEST -> """
            Analyze posture, shoulder-to-hip proportions, and styling silhouette from the attached photo to curate tailored outfit recommendations.
            User question: "$userPrompt"
            Respond ONLY with valid JSON:
            {
              "headlineBadge": "SILHOUETTE & STYLE",
              "overallScore": "Balanced Athletic / Inverted Triangle / Hourglass / Pear",
              "summary": "2-3 sentence constructive styling guidance on necklines, cuts, fabrics, and tailoring.",
              "metrics": [
                {"label": "Recommended Tops", "score": "Structured / V-Neck", "detail": "Frames shoulders cleanly"},
                {"label": "Trousers & Skirts", "score": "High-Rise Tailored", "detail": "Elongates leg line"},
                {"label": "Best Outer Layer", "score": "Single-Breasted Blazer", "detail": "Sharp vertical line"}
              ],
              "paletteHexColors": [],
              "recommendationChips": ["Show tailored outfit edit", "Seasonal Color Analysis", "Studio Headshot"]
            }
        """.trimIndent()

        ProCapability.CELEBRITY_LOOK_ALIKE -> """
            Analyze facial features in the attached portrait and identify top 3 public celebrity/actor look-alikes with specific shared facial traits.
            User question: "$userPrompt"
            Respond ONLY with valid JSON:
            {
              "headlineBadge": "CELEBRITY LOOK-ALIKE",
              "overallScore": "Top Match %",
              "summary": "2-3 sentence comparison of shared eye shape, brow, nose bridge, and smile.",
              "metrics": [
                {"label": "Celebrity Match #1", "score": "88% Match", "detail": "Shared jawline & eyes"},
                {"label": "Celebrity Match #2", "score": "83% Match", "detail": "Shared brow & smile"},
                {"label": "Celebrity Match #3", "score": "79% Match", "detail": "Shared vibe & bone structure"}
              ],
              "paletteHexColors": [],
              "recommendationChips": ["Style me like top match", "Run Golden Ratio Test", "Editorial Caricature"]
            }
        """.trimIndent()

        else -> """
            Evaluate facial aesthetics, grooming, skin clarity, and photogenic balance constructively as a beauty & styling coach.
            User question: "$userPrompt"
            Respond ONLY with valid JSON:
            {
              "headlineBadge": "ATTRACTIVENESS & HARMONY",
              "overallScore": "e.g. 8.9 / 10",
              "summary": "2-3 sentence encouraging review highlighting strongest features and 2 practical grooming/lighting upgrades.",
              "metrics": [
                {"label": "Facial Harmony", "score": "90/100", "detail": "Proportions & balance"},
                {"label": "Eye & Brow Expression", "score": "92/100", "detail": "Focus & framing"},
                {"label": "Skin & Lighting Clarity", "score": "88/100", "detail": "Tone & softness"},
                {"label": "Jawline Definition", "score": "89/100", "detail": "Lower-third angle"}
              ],
              "paletteHexColors": [],
              "recommendationChips": ["Run Golden Ratio (1.618)", "Try AI Headshot", "Seasonal Color Analysis"]
            }
        """.trimIndent()
    }

    fun parseDiagnosticPayload(
        capability: ProCapability,
        rawResponse: String,
        compositePath: String? = null
    ): ProDiagnosticPayload {
        val cleaned = rawResponse.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
            .let { str ->
                val s = str.indexOf('{')
                val e = str.lastIndexOf('}')
                if (s >= 0 && e > s) str.substring(s, e + 1) else str
            }

        val obj = runCatching { JSONObject(cleaned) }.getOrNull()
        if (obj != null) {
            val metrics = mutableListOf<DiagnosticMetricItem>()
            val mArr = obj.optJSONArray("metrics") ?: JSONArray()
            for (i in 0 until mArr.length()) {
                val m = mArr.optJSONObject(i) ?: continue
                val lbl = m.optString("label").trim()
                val sc = m.optString("score").trim()
                if (lbl.isNotBlank()) {
                    metrics.add(DiagnosticMetricItem(lbl, sc, m.optString("detail").trim()))
                }
            }
            val hexList = mutableListOf<String>()
            val cArr = obj.optJSONArray("paletteHexColors") ?: JSONArray()
            for (i in 0 until cArr.length()) {
                val hex = cArr.optString(i).trim()
                if (hex.startsWith("#")) hexList.add(hex)
            }
            val chips = mutableListOf<String>()
            val rArr = obj.optJSONArray("recommendationChips") ?: JSONArray()
            for (i in 0 until rArr.length()) {
                val chip = rArr.optString(i).trim()
                if (chip.isNotBlank()) chips.add(chip)
            }
            return ProDiagnosticPayload(
                capabilityTitle = capability.title,
                headlineBadge = obj.optString("headlineBadge").ifBlank { capability.title.uppercase() },
                overallScore = obj.optString("overallScore").ifBlank { "Complete" },
                summary = obj.optString("summary").ifBlank { rawResponse.take(360) },
                metrics = metrics,
                paletteHexColors = hexList,
                recommendationChips = if (chips.isNotEmpty()) chips else capability.defaultFollowUps,
                visualCompositePath = compositePath
            )
        }

        return ProDiagnosticPayload(
            capabilityTitle = capability.title,
            headlineBadge = capability.title.uppercase(),
            overallScore = "Analyzed",
            summary = rawResponse.trim().take(500),
            metrics = emptyList(),
            paletteHexColors = emptyList(),
            recommendationChips = capability.defaultFollowUps,
            visualCompositePath = compositePath
        )
    }

    fun contextualFollowUpsForChat(prompt: String, reply: String): List<String> {
        val l = prompt.lowercase()
        return when {
            "physics" in l || "chemistry" in l || "geometry" in l || "math" in l || "solve" in l || "homework" in l ->
                listOf("Verify step-by-step", "Give a practice problem", "Export to PDF")
            "pdf" in l || "translate" in l || "summarize" in l ->
                listOf("Translate to Burmese", "Make a 5-point summary", "Compile styled PDF")
            else -> emptyList()
        }
    }
}
