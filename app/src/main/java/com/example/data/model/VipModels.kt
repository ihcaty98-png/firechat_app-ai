package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Serializable
enum class VipTier(
    val id: String,
    val displayName: String,
    val defaultPriceMmk: Long,
    val badge: String,
    val tagline: String
) {
    FREE(
        id = "FREE",
        displayName = "Free",
        defaultPriceMmk = 0L,
        badge = "Free",
        tagline = "Standard daily starter quotas"
    ),
    VIP_V1(
        id = "VIP_V1",
        displayName = "VIP v1",
        defaultPriceMmk = 45_000L,
        badge = "VIP v1",
        tagline = "Chat, Burmese Voice & Standard Recap workflows"
    ),
    VIP_V2(
        id = "VIP_V2",
        displayName = "VIP v2",
        defaultPriceMmk = 75_000L,
        badge = "VIP v2",
        tagline = "Higher quotas + AI Video, Music Studio & Extended Recap"
    ),
    VIP_V3(
        id = "VIP_V3",
        displayName = "VIP v3",
        defaultPriceMmk = 250_000L,
        badge = "VIP v3",
        tagline = "Full-access Pro VIP: MakeCode, Live Artifacts, Multi-Hour Recap, Voice & Video"
    );

    companion object {
        fun fromRaw(raw: String?): VipTier {
            val clean = raw?.trim()?.uppercase()?.replace(" ", "_").orEmpty()
            return when (clean) {
                "VIP_V1", "V1", "VIPV1" -> VIP_V1
                "VIP_V2", "V2", "VIPV2" -> VIP_V2
                "VIP_V3", "V3", "VIPV3" -> VIP_V3
                else -> entries.firstOrNull { it.id == clean || it.name == clean } ?: FREE
            }
        }
    }
}

@Serializable
data class VipPlanConfig(
    val tier: VipTier,
    val title: String = tier.displayName,
    val priceMmk: Long = tier.defaultPriceMmk,
    val durationDays: Int = if (tier == VipTier.FREE) 0 else 30,
    val dailyChatLimit: Int = when (tier) {
        VipTier.FREE -> 25
        VipTier.VIP_V1 -> 300
        VipTier.VIP_V2 -> 800
        VipTier.VIP_V3 -> 5000
    },
    val dailyVoiceLimit: Int = when (tier) {
        VipTier.FREE -> 5
        VipTier.VIP_V1 -> 60
        VipTier.VIP_V2 -> 180
        VipTier.VIP_V3 -> 1000
    },
    val dailyVideoLimit: Int = when (tier) {
        VipTier.FREE -> 2
        VipTier.VIP_V1 -> 0
        VipTier.VIP_V2 -> 40
        VipTier.VIP_V3 -> 300
    },
    val dailyRecapLimit: Int = when (tier) {
        VipTier.FREE -> 2
        VipTier.VIP_V1 -> 20
        VipTier.VIP_V2 -> 60
        VipTier.VIP_V3 -> 500
    },
    // Strict VIP No Image Generation policy: VIP_V1, VIP_V2, VIP_V3 NEVER allow image generation.
    val allowsImageGeneration: Boolean = tier == VipTier.FREE,
    val allowsVideoAndMusic: Boolean = tier != VipTier.VIP_V1,
    val allowsMultiHourRecap: Boolean = tier == VipTier.VIP_V3,
    val allowsProAndMakeCode: Boolean = true,
    val description: String = tier.tagline
) {
    fun sanitized(): VipPlanConfig = copy(
        title = title.trim().ifBlank { tier.displayName }.take(40),
        priceMmk = if (tier == VipTier.FREE) 0L else priceMmk.coerceAtLeast(1_000L),
        durationDays = if (tier == VipTier.FREE) 0 else durationDays.coerceIn(1, 3650),
        dailyChatLimit = dailyChatLimit.coerceIn(1, 50_000),
        dailyVoiceLimit = dailyVoiceLimit.coerceIn(0, 10_000),
        dailyVideoLimit = dailyVideoLimit.coerceIn(0, 10_000),
        dailyRecapLimit = dailyRecapLimit.coerceIn(0, 10_000),
        allowsImageGeneration = if (tier == VipTier.FREE) allowsImageGeneration else false
    )
}

@Serializable
data class MyanmarPaymentConfig(
    val kbzPayName: String = "",
    val kbzPayNumber: String = "",
    val wavePayName: String = "",
    val wavePayNumber: String = "",
    val bankName: String = "",
    val bankAccountName: String = "",
    val bankAccountNumber: String = "",
    val qrImageBase64: String = "",
    val instructions: String = "Transfer the exact MMK amount to KBZPay or WavePay above, enter your transaction reference ID, upload your receipt screenshot, and submit for Admin approval."
) {
    fun hasConfiguredAccounts(): Boolean =
        kbzPayNumber.isNotBlank() || wavePayNumber.isNotBlank() || bankAccountNumber.isNotBlank()
}

@Serializable
enum class VipActivationSource {
    NONE,
    ADMIN_APPROVAL,
    ADMIN_DIRECT,
    KEY_REDEMPTION;

    companion object {
        fun fromRaw(raw: String?): VipActivationSource =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class VipEntitlement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val vipTier: String = VipTier.FREE.id,
    val vipExpiresAtMs: Long = 0L,
    val vipActivationSource: String = VipActivationSource.NONE.name,
    val vipKeyCode: String = "",
    val activatedByEmail: String = "",
    val note: String = "",
    val updatedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveTier(nowMs: Long = System.currentTimeMillis()): VipTier {
        val parsed = VipTier.fromRaw(vipTier)
        if (parsed == VipTier.FREE) return VipTier.FREE
        if (vipExpiresAtMs in 1L until nowMs) return VipTier.FREE
        return parsed
    }

    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        val parsed = VipTier.fromRaw(vipTier)
        return parsed != VipTier.FREE && vipExpiresAtMs in 1L until nowMs
    }

    fun remainingDays(nowMs: Long = System.currentTimeMillis()): Int {
        if (effectiveTier(nowMs) == VipTier.FREE) return 0
        if (vipExpiresAtMs <= 0L) return 0
        val diff = (vipExpiresAtMs - nowMs).coerceAtLeast(0L)
        return ((diff + 86_399_999L) / 86_400_000L).toInt().coerceAtLeast(1)
    }
}

@Serializable
enum class VipKeyStatus {
    ACTIVE,
    REDEEMED,
    EXPIRED,
    REVOKED;

    companion object {
        fun fromRaw(raw: String?): VipKeyStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: REVOKED
    }
}

@Keep
@IgnoreExtraProperties
data class VipKeyRecord(
    @DocumentId val id: String = "",
    val code: String = "",
    val tier: String = VipTier.VIP_V1.id,
    val durationDays: Int = 30,
    val status: String = VipKeyStatus.ACTIVE.name,
    val expiresAtMs: Long = 0L,
    val note: String = "",
    val createdByEmail: String = "",
    val createdAtMs: Long = 0L,
    val redeemedByUid: String = "",
    val redeemedByEmail: String = "",
    val redeemedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveStatus(nowMs: Long = System.currentTimeMillis()): VipKeyStatus {
        val rawStatus = VipKeyStatus.fromRaw(status)
        if (rawStatus == VipKeyStatus.ACTIVE && expiresAtMs in 1L until nowMs) {
            return VipKeyStatus.EXPIRED
        }
        return rawStatus
    }
}

@Serializable
enum class VipPaymentRequestStatus {
    PENDING,
    APPROVED,
    REJECTED;

    companion object {
        fun fromRaw(raw: String?): VipPaymentRequestStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class VipPaymentRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val requestedTier: String = VipTier.VIP_V1.id,
    val amountMmk: Long = 45_000L,
    val paymentMethod: String = "KBZPay",
    val transactionRef: String = "",
    val receiptBase64: String = "",
    val userNote: String = "",
    val status: String = VipPaymentRequestStatus.PENDING.name,
    val adminNote: String = "",
    val reviewedByEmail: String = "",
    val reviewedAtMs: Long = 0L,
    val grantedDurationDays: Int = 30,
    val createdAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Serializable
@Keep
@IgnoreExtraProperties
data class DailyUsageRecord(
    val dateKey: String = "",
    val chatCount: Int = 0,
    val voiceCount: Int = 0,
    val videoCount: Int = 0,
    val recapCount: Int = 0
)

enum class UsageCategory {
    CHAT,
    VOICE,
    VIDEO,
    RECAP,
    IMAGE
}

data class VipAccessDecision(
    val allowed: Boolean,
    val reason: String? = null,
    val effectiveTier: VipTier,
    val activePlan: VipPlanConfig
)

object VipMembershipPolicy {

    const val VIP_NO_IMAGE_NOTICE =
        "Image generation is not included in VIP plans (VIP No Image Generation policy). " +
            "Your VIP membership unlocks expanded Chat, Burmese Live Voice, AI Video, /recapvideo, Music Studio, Code & Artifacts.\n\n" +
            "(VIP အကောင့်များတွင် ပုံထုတ်လုပ်ခြင်း (Image Generation) မပါဝင်ပါ။ Chat, မြန်မာအသံ, ဗီဒီယို နှင့် Recap များကိုသာ သုံးနိုင်ပါသည်။)"

    fun defaultPlans(): List<VipPlanConfig> = listOf(
        VipPlanConfig(
            tier = VipTier.FREE,
            title = "Free",
            priceMmk = 0L,
            durationDays = 0,
            dailyChatLimit = 25,
            dailyVoiceLimit = 5,
            dailyVideoLimit = 2,
            dailyRecapLimit = 2,
            allowsImageGeneration = true,
            allowsVideoAndMusic = true,
            allowsMultiHourRecap = false,
            allowsProAndMakeCode = true,
            description = "Starter daily quotas before VIP upgrade"
        ),
        VipPlanConfig(
            tier = VipTier.VIP_V1,
            title = "VIP v1",
            priceMmk = 45_000L,
            durationDays = 30,
            dailyChatLimit = 300,
            dailyVoiceLimit = 60,
            dailyVideoLimit = 0,
            dailyRecapLimit = 20,
            allowsImageGeneration = false,
            allowsVideoAndMusic = false,
            allowsMultiHourRecap = false,
            allowsProAndMakeCode = true,
            description = "Unlocked daily Chat, Burmese Voice (\"Firechat ai\") & standard /recapvideo workflows · VIP No Image Generation"
        ),
        VipPlanConfig(
            tier = VipTier.VIP_V2,
            title = "VIP v2",
            priceMmk = 75_000L,
            durationDays = 30,
            dailyChatLimit = 800,
            dailyVoiceLimit = 180,
            dailyVideoLimit = 40,
            dailyRecapLimit = 60,
            allowsImageGeneration = false,
            allowsVideoAndMusic = true,
            allowsMultiHourRecap = false,
            allowsProAndMakeCode = true,
            description = "Higher quotas + AI Video generation, Music Studio (/musicstudio) & extended /recapvideo · VIP No Image Generation"
        ),
        VipPlanConfig(
            tier = VipTier.VIP_V3,
            title = "VIP v3",
            priceMmk = 250_000L,
            durationDays = 30,
            dailyChatLimit = 5000,
            dailyVoiceLimit = 1000,
            dailyVideoLimit = 300,
            dailyRecapLimit = 500,
            allowsImageGeneration = false,
            allowsVideoAndMusic = true,
            allowsMultiHourRecap = true,
            allowsProAndMakeCode = true,
            description = "Full-access Pro VIP: MakeCode, Live Artifacts, Code Interpreter, multi-hour /recapvideo, Live Voice, Advisor & Prompt Idea · VIP No Image Generation"
        )
    )

    fun sanitizePlans(rawPlans: List<VipPlanConfig>): List<VipPlanConfig> {
        val defaults = defaultPlans().associateBy { it.tier }
        return VipTier.entries.map { tier ->
            val found = rawPlans.firstOrNull { it.tier == tier } ?: defaults.getValue(tier)
            found.sanitized()
        }
    }

    fun planFor(tier: VipTier, plans: List<VipPlanConfig>): VipPlanConfig {
        val sanitized = sanitizePlans(plans)
        return sanitized.firstOrNull { it.tier == tier } ?: sanitized.first()
    }

    fun formatMmk(amount: Long): String {
        val nf = NumberFormat.getNumberInstance(Locale.US)
        return "${nf.format(amount.coerceAtLeast(0L))} MMK"
    }

    fun normalizeEmail(raw: String): String = raw.trim().lowercase(Locale.US)

    fun emailEntitlementDocId(rawEmail: String): String {
        val clean = normalizeEmail(rawEmail)
        if (clean.isBlank()) return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(clean.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "em_${hex.take(40)}"
    }

    fun normalizeKeyCode(raw: String): String {
        val replaced = raw.trim()
            .replace('\u2010', '-')
            .replace('\u2011', '-')
            .replace('\u2012', '-')
            .replace('\u2013', '-')
            .replace('\u2014', '-')
            .replace('\u2015', '-')
            .replace('\u2212', '-')
            .replace('_', '-')
            .uppercase(Locale.US)
        val filtered = replaced
            .filter { it in 'A'..'Z' || it in '0'..'9' || it == '-' }
            .replace(Regex("-+"), "-")
            .trim('-')
            .take(64)
        return if ('-' !in filtered && filtered.matches(Regex("^FC(V1|V2|V3|FR)[A-Z0-9]{8}$"))) {
            "FC-${filtered.substring(2, 4)}-${filtered.substring(4, 8)}-${filtered.substring(8, 12)}"
        } else {
            filtered
        }
    }

    fun generateFormattedKeyCode(tier: VipTier, randomHex8: String): String {
        val prefix = when (tier) {
            VipTier.VIP_V1 -> "V1"
            VipTier.VIP_V2 -> "V2"
            VipTier.VIP_V3 -> "V3"
            VipTier.FREE -> "FR"
        }
        val clean = randomHex8.uppercase(Locale.US)
            .filter { it in 'A'..'Z' || it in '0'..'9' }
            .padEnd(8, 'X')
            .take(8)
        return "FC-$prefix-${clean.substring(0, 4)}-${clean.substring(4, 8)}"
    }

    fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Yangon")
        }
        return sdf.format(Date(nowMs))
    }

    fun validateKeyForRedemption(record: VipKeyRecord?, nowMs: Long = System.currentTimeMillis()): String? {
        if (record == null || record.code.isBlank()) {
            return "Invalid VIP key code. Double-check the code from your Admin and try again."
        }
        return when (record.effectiveStatus(nowMs)) {
            VipKeyStatus.ACTIVE -> null
            VipKeyStatus.REDEEMED -> "This VIP key has already been redeemed."
            VipKeyStatus.REVOKED -> "This VIP key has been revoked by Admin."
            VipKeyStatus.EXPIRED -> "This VIP key has expired."
        }
    }

    fun evaluateCapabilityAccess(
        category: UsageCategory,
        isAdminUser: Boolean,
        entitlement: VipEntitlement?,
        plans: List<VipPlanConfig>,
        dailyUsage: DailyUsageRecord,
        nowMs: Long = System.currentTimeMillis()
    ): VipAccessDecision {
        val sanitizedPlans = sanitizePlans(plans)
        if (isAdminUser) {
            val adminPlan = sanitizedPlans.firstOrNull { it.tier == VipTier.VIP_V3 }
                ?.copy(allowsImageGeneration = true)
                ?: VipPlanConfig(tier = VipTier.VIP_V3, allowsImageGeneration = true)
            return VipAccessDecision(
                allowed = true,
                reason = null,
                effectiveTier = VipTier.VIP_V3,
                activePlan = adminPlan
            )
        }

        val effectiveTier = entitlement?.effectiveTier(nowMs) ?: VipTier.FREE
        val activePlan = planFor(effectiveTier, sanitizedPlans)

        if (category == UsageCategory.IMAGE) {
            if (effectiveTier != VipTier.FREE || !activePlan.allowsImageGeneration) {
                return VipAccessDecision(
                    allowed = false,
                    reason = VIP_NO_IMAGE_NOTICE,
                    effectiveTier = effectiveTier,
                    activePlan = activePlan
                )
            }
            return VipAccessDecision(
                allowed = true,
                reason = null,
                effectiveTier = effectiveTier,
                activePlan = activePlan
            )
        }

        if (category == UsageCategory.VIDEO && effectiveTier == VipTier.VIP_V1 && !activePlan.allowsVideoAndMusic) {
            val v2Price = formatMmk(planFor(VipTier.VIP_V2, sanitizedPlans).priceMmk)
            val v3Price = formatMmk(planFor(VipTier.VIP_V3, sanitizedPlans).priceMmk)
            return VipAccessDecision(
                allowed = false,
                reason = "VIP v1 focuses on Chat, Burmese Voice, and standard /recapvideo. Upgrade to VIP v2 ($v2Price) or VIP v3 ($v3Price) for AI Video & Music Studio.",
                effectiveTier = effectiveTier,
                activePlan = activePlan
            )
        }

        val currentCount = when (category) {
            UsageCategory.CHAT -> dailyUsage.chatCount
            UsageCategory.VOICE -> dailyUsage.voiceCount
            UsageCategory.VIDEO -> dailyUsage.videoCount
            UsageCategory.RECAP -> dailyUsage.recapCount
            UsageCategory.IMAGE -> 0
        }
        val limit = when (category) {
            UsageCategory.CHAT -> activePlan.dailyChatLimit
            UsageCategory.VOICE -> activePlan.dailyVoiceLimit
            UsageCategory.VIDEO -> activePlan.dailyVideoLimit
            UsageCategory.RECAP -> activePlan.dailyRecapLimit
            UsageCategory.IMAGE -> Int.MAX_VALUE
        }
        if (currentCount >= limit) {
            val categoryLabel = when (category) {
                UsageCategory.CHAT -> "Chat"
                UsageCategory.VOICE -> "Burmese Live Voice"
                UsageCategory.VIDEO -> "AI Video / Music"
                UsageCategory.RECAP -> "/recapvideo"
                UsageCategory.IMAGE -> "Image"
            }
            val upgradeHint = if (effectiveTier == VipTier.FREE) {
                "Upgrade via VIP Plans (MMK payment or VIP Key) to unlock higher daily limits."
            } else {
                "Daily quota resets tomorrow (Yangon time), or upgrade to a higher VIP tier."
            }
            return VipAccessDecision(
                allowed = false,
                reason = "${activePlan.title} daily $categoryLabel limit reached ($currentCount / $limit used today). $upgradeHint",
                effectiveTier = effectiveTier,
                activePlan = activePlan
            )
        }

        return VipAccessDecision(
            allowed = true,
            reason = null,
            effectiveTier = effectiveTier,
            activePlan = activePlan
        )
    }
}
