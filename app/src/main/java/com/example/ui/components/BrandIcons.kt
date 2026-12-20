package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AiProvider
import com.example.ui.theme.WarmGold

@DrawableRes
fun AiProvider.iconRes(): Int = when (this) {
    AiProvider.GEMINI -> R.drawable.ic_brand_gemini
    AiProvider.OPENAI -> R.drawable.ic_brand_openai
    AiProvider.APINEX -> R.drawable.ic_brand_apinex
    AiProvider.ANTHROPIC -> R.drawable.ic_brand_claude
    AiProvider.DEEPSEEK -> R.drawable.ic_brand_deepseek
    AiProvider.GROK -> R.drawable.ic_brand_grok
    AiProvider.OPENROUTER -> R.drawable.ic_brand_openrouter
    AiProvider.GROQ -> R.drawable.ic_brand_groq
    AiProvider.KILO -> R.drawable.ic_brand_kilo
    AiProvider.CLOUDFLARE -> R.drawable.ic_brand_cloudflare
    AiProvider.Z_AI -> R.drawable.ic_brand_zai
    AiProvider.KIMI -> R.drawable.ic_brand_kimi
    AiProvider.NANO_BANANA -> R.drawable.ic_brand_nanobanana
    AiProvider.SEEDREAM_ARK -> R.drawable.ic_brand_seedream
    AiProvider.KLING -> R.drawable.ic_brand_kling
    AiProvider.RUNWAY -> R.drawable.ic_brand_runway
    AiProvider.FAL_AI -> R.drawable.ic_brand_fal
    AiProvider.PIAPI_MINIMAX -> R.drawable.ic_brand_minimax
    AiProvider.MINIMAX_MUSIC -> R.drawable.ic_brand_minimax
    AiProvider.ATLASCLOUD -> R.drawable.ic_brand_atlascloud
    AiProvider.ELEVENLABS -> R.drawable.ic_brand_elevenlabs
    AiProvider.SEARCH_API -> R.drawable.ic_brand_search
    AiProvider.SUPABASE -> R.drawable.ic_brand_supabase
    AiProvider.PEXELS -> R.drawable.ic_brand_pexels
    AiProvider.PIXABAY -> R.drawable.ic_brand_pixabay
    AiProvider.FIRECRAWL -> R.drawable.ic_brand_firecrawl
    AiProvider.E2B -> R.drawable.ic_brand_e2b
    AiProvider.VERCEL -> R.drawable.ic_brand_vercel
    AiProvider.FREEMODEL -> R.drawable.ic_brand_freemodel
    AiProvider.FREEMODEL_VIDEO -> R.drawable.ic_brand_freemodel
    AiProvider.KIE_AI -> R.drawable.ic_brand_kie
    AiProvider.GEMINI_NANO_BANANA -> R.drawable.ic_brand_nanobanana
    AiProvider.GEMINI_OMNI_FLASH -> R.drawable.ic_brand_gemini
    AiProvider.GEMINI_AGENT -> R.drawable.ic_brand_gemini
    AiProvider.GATEWAY -> R.drawable.ic_brand_gemini
}

@Composable
fun BrandLogoImage(
    @DrawableRes resId: Int,
    contentDescription: String?,
    size: Dp = 20.dp,
    isCircular: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shape = if (isCircular) CircleShape else RoundedCornerShape((size.value * 0.28f).dp)
    Image(
        painter = painterResource(id = resId),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(shape)
    )
}

/**
 * Crisp custom gold Coin Icon Graphic paired with real coin balance.
 */
@Composable
fun GoldCoinGraphic(
    size: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val r = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFFE082),
                        Color(0xFFF5A623),
                        Color(0xFFC67C00)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(this.size.width, this.size.height)
                ),
                radius = r,
                center = center
            )
            drawCircle(
                color = Color(0xFFFFF3C4).copy(alpha = 0.78f),
                radius = r * 0.74f,
                center = center,
                style = Stroke(width = r * 0.13f)
            )
            // Center vertical coin bar / emblem
            val barW = r * 0.22f
            val barH = r * 0.74f
            drawRoundRect(
                color = Color(0xFF7A4B00),
                topLeft = Offset(center.x - barW / 2f, center.y - barH / 2f),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

/**
 * Crisp red folded-corner PDF emblem matching the editorial PDF badge style.
 */
@Composable
fun RedPdfEmblemIcon(
    size: Dp = 42.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val fold = w * 0.28f
            val radius = w * 0.12f

            val bodyPath = Path().apply {
                moveTo(radius, 0f)
                lineTo(w - fold, 0f)
                lineTo(w, fold)
                lineTo(w, h - radius)
                quadraticTo(w, h, w - radius, h)
                lineTo(radius, h)
                quadraticTo(0f, h, 0f, h - radius)
                lineTo(0f, radius)
                quadraticTo(0f, 0f, radius, 0f)
                close()
            }
            drawPath(bodyPath, color = Color(0xFFE51A1A))

            // Darker bottom PDF footer ribbon
            val ribbonTop = h * 0.60f
            drawRoundRect(
                color = Color(0xFFB71212),
                topLeft = Offset(0f, ribbonTop),
                size = Size(w, h - ribbonTop),
                cornerRadius = CornerRadius(radius, radius)
            )
            drawRect(
                color = Color(0xFFB71212),
                topLeft = Offset(0f, ribbonTop),
                size = Size(w, (h - ribbonTop) * 0.45f)
            )

            // Folded corner flap
            val foldPath = Path().apply {
                moveTo(w - fold, 0f)
                lineTo(w - fold, fold)
                lineTo(w, fold)
                close()
            }
            drawPath(foldPath, color = Color(0xFFB71212))

            // White mini document outline inside upper half
            val docW = w * 0.40f
            val docH = h * 0.36f
            val docX = (w - docW) * 0.45f
            val docY = h * 0.16f
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(docX, docY),
                size = Size(docW, docH),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
                style = Stroke(width = w * 0.055f)
            )
            val lineX1 = docX + docW * 0.2f
            val lineX2 = docX + docW * 0.8f
            drawLine(
                color = Color.White,
                start = Offset(lineX1, docY + docH * 0.34f),
                end = Offset(lineX2, docY + docH * 0.34f),
                strokeWidth = w * 0.05f
            )
            drawLine(
                color = Color.White,
                start = Offset(lineX1, docY + docH * 0.56f),
                end = Offset(lineX2, docY + docH * 0.56f),
                strokeWidth = w * 0.05f
            )
            drawLine(
                color = Color.White,
                start = Offset(lineX1, docY + docH * 0.78f),
                end = Offset(docX + docW * 0.6f, docY + docH * 0.78f),
                strokeWidth = w * 0.05f
            )
        }
        Text(
            text = "PDF",
            color = Color.White,
            fontSize = (size.value * 0.25f).sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.4.sp,
            modifier = Modifier.padding(bottom = (size.value * 0.05f).dp)
        )
    }
}

@Composable
fun StudioCoinBadge(
    coinCount: Int,
    label: String? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GoldCoinGraphic(size = 16.dp)
            Text(
                text = if (label.isNullOrBlank()) "$coinCount" else "$coinCount · $label",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(999.dp),
            color = WarmGold.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.42f)),
            modifier = modifier
        ) {
            content()
        }
    } else {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = WarmGold.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.42f)),
            modifier = modifier
        ) {
            content()
        }
    }
}
