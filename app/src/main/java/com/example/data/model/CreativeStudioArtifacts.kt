package com.example.data.model

import kotlinx.serialization.Serializable

@Serializable
data class AcetateLayerItem(
    val id: String,
    val zLabel: String, // e.g. "Z0", "Z1", "Z2"
    val label: String,
    val filePath: String,
    val isBaseLayer: Boolean = false,
    val visible: Boolean = true,
    val widthPx: Int = 0,
    val heightPx: Int = 0
)

@Serializable
data class AcetateLightTablePayload(
    val id: String,
    val title: String = "Acetate Light Table",
    val originalImagePath: String,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val layers: List<AcetateLayerItem> = emptyList(),
    val originalLayers: List<AcetateLayerItem> = emptyList(),
    val activeModelUsed: String = "gemini-nano-banana-3",
    val selectedResolution: String = "1K", // "1K" or "2K"
    val lastBackgroundPrompt: String = ""
)

@Serializable
data class StickerItem(
    val id: String,
    val label: String,
    val rawPngPath: String,
    val borderedPngPath: String = "",
    val widthPx: Int = 0,
    val heightPx: Int = 0
)

@Serializable
data class StickerPressPayload(
    val id: String,
    val title: String = "Sticker Press Studio",
    val sourceImagePath: String,
    val stickers: List<StickerItem> = emptyList(),
    val sheetCleanPath: String = "",
    val sheetGuidesPath: String = "",
    val activeModelUsed: String = "gemini-nano-banana-3"
)

@Serializable
enum class OmniTransitionTechnique(
    val label: String,
    val promptCue: String
) {
    OBJECT_PORTAL(
        label = "Object Portal",
        promptCue = "Pass the camera smoothly through a central foreground object as an optical portal morphing seamlessly from the first frame into the last frame"
    ),
    WHIP_PAN(
        label = "Whip Pan",
        promptCue = "Execute a high-energy horizontal motion-blurred whip pan bridging the first frame cleanly into the last frame"
    ),
    MATCH_MORPH(
        label = "Match Morph",
        promptCue = "Align key geometric silhouettes and smoothly morph forms, lighting, and textures from the first frame into the last frame"
    ),
    SKY_CHOP(
        label = "Sky Chop",
        promptCue = "Tilt upward swiftly across the upper sky/ceiling plane and sweep down smoothly to reveal the last frame"
    ),
    FOREGROUND_WIPE(
        label = "Foreground Wipe",
        promptCue = "Glide behind a passing foreground silhouette wipe that clears away to reveal the final frame scene"
    ),
    TIME_MACHINE(
        label = "Time Machine",
        promptCue = "Lock camera framing while light, atmosphere, weather, and subject state evolve continuously in real time from first frame to last frame"
    )
}

@Serializable
data class OmniTransitionTake(
    val takeNumber: Int,
    val label: String, // e.g. "TAKE 01 (TRANSITION)"
    val videoPath: String,
    val durationSec: Int = 10,
    val providerName: String = "Gemini Omni Flash",
    val modelId: String = "gemini-omni-1.2-flash",
    val interactionId: String = "",
    val technique: OmniTransitionTechnique = OmniTransitionTechnique.OBJECT_PORTAL,
    val directionNote: String = ""
)

@Serializable
data class OmniTransitionPayload(
    val id: String,
    val title: String = "Omni Transition Studio",
    val firstFramePath: String,
    val lastFramePath: String,
    val aspectRatio: String = "16:9",
    val selectedTechnique: OmniTransitionTechnique = OmniTransitionTechnique.OBJECT_PORTAL,
    val directionNote: String = "",
    val takes: List<OmniTransitionTake> = emptyList(),
    val activeTakeIndex: Int = 0
)
