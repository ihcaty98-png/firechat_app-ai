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
        tagline = "Starter daily access"
    ),
    VIP_V1(
        id = "VIP_V1",
        displayName = "Vip v1",
        defaultPriceMmk = 45_000L,
        badge = "VIP v1",
        tagline = "30 day · Chat Pro · 500 Credit · AI chat 500K · Burmese Live Voice · 35 Recap video"
    ),
    VIP_V2(
        id = "VIP_V2",
        displayName = "Vip v2",
        defaultPriceMmk = 75_000L,
        badge = "VIP v2",
        tagline = "30 day · 1pro Advisor · prompt · 950 Credit · AI chat 1000K · Burmese Live Voice · 59 Recap video"
    ),
    VIP_V3(
        id = "VIP_V3",
        displayName = "Vip v3",
        defaultPriceMmk = 250_000L,
        badge = "VIP v3",
        tagline = "30 day · Chat Pro · 1pro Advisor · prompt idea · 1900 Credit · AI chat 100M · Burmese Live Voice · 100 Recap video"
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
    val dailyCreditAllocation: Int = when (tier) {
        VipTier.FREE -> 25
        VipTier.VIP_V1 -> 500
        VipTier.VIP_V2 -> 950
        VipTier.VIP_V3 -> 1900
    },
    val dailyChatLimit: Int = when (tier) {
        VipTier.FREE -> 25
        VipTier.VIP_V1 -> 500_000
        VipTier.VIP_V2 -> 1_000_000
        VipTier.VIP_V3 -> 100_000_000
    },
    val dailyVoiceLimit: Int = when (tier) {
        VipTier.FREE -> 5
        VipTier.VIP_V1 -> 120
        VipTier.VIP_V2 -> 300
        VipTier.VIP_V3 -> 1000
    },
    val dailyVideoLimit: Int = when (tier) {
        VipTier.FREE -> 2
        VipTier.VIP_V1 -> 35
        VipTier.VIP_V2 -> 59
        VipTier.VIP_V3 -> 100
    },
    val dailyRecapLimit: Int = when (tier) {
        VipTier.FREE -> 2
        VipTier.VIP_V1 -> 35
        VipTier.VIP_V2 -> 59
        VipTier.VIP_V3 -> 100
    },
    // Internal capability gate: VIP_V1..VIP_V3 do not include image generation in policy checks.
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
        dailyCreditAllocation = dailyCreditAllocation.coerceIn(0, 100_000),
        dailyChatLimit = dailyChatLimit.coerceIn(1, 200_000_000),
        dailyVoiceLimit = dailyVoiceLimit.coerceIn(0, 50_000),
        dailyVideoLimit = dailyVideoLimit.coerceIn(0, 50_000),
        dailyRecapLimit = dailyRecapLimit.coerceIn(0, 10_000),
        allowsImageGeneration = if (tier == VipTier.FREE) allowsImageGeneration else false
    )

    fun summaryFeatureLines(): List<String> = when (tier) {
        VipTier.FREE -> listOf(
            "Starter AI chat",
            "$dailyCreditAllocation Credit",
            "$dailyRecapLimit Recap video"
        )
        VipTier.VIP_V1 -> listOf(
            "${durationDays.coerceAtLeast(30)} day",
            "Chat Pro",
            "${dailyCreditAllocation} Credit",
            "AI chat ${formatCompactTokenCount(dailyChatLimit)}",
            "Burmese Live Voice",
            "$dailyRecapLimit Recap video"
        )
        VipTier.VIP_V2 -> listOf(
            "${durationDays.coerceAtLeast(30)} day",
            "1pro Advisor",
            "prompt",
            "${dailyCreditAllocation} Credit",
            "AI chat ${formatCompactTokenCount(dailyChatLimit)}",
            "Burmese Live Voice",
            "$dailyRecapLimit Recap video"
        )
        VipTier.VIP_V3 -> listOf(
            "${durationDays.coerceAtLeast(30)} day",
            "Chat Pro",
            "1pro Advisor",
            "prompt idea",
            "${dailyCreditAllocation} Credit",
            "AI chat ${formatCompactTokenCount(dailyChatLimit)}",
            "Burmese Live Voice",
            "$dailyRecapLimit Recap video"
        )
    }

    private fun formatCompactTokenCount(count: Int): String = when {
        count >= 1_000_000 -> "${count / 1_000_000}M"
        count >= 1_000 -> "${count / 1_000}K"
        else -> count.toString()
    }
}

@Serializable
data class MyanmarPaymentConfig(
    val kbzPayName: String = DEFAULT_KBZ_ACCOUNT_NAME,
    val kbzPayNumber: String = DEFAULT_KBZ_PHONE,
    val wavePayName: String = "",
    val wavePayNumber: String = "",
    val bankName: String = "",
    val bankAccountName: String = "",
    val bankAccountNumber: String = "",
    val qrImageBase64: String = "",
    val instructions: String = "Transfer the exact MMK amount to KBZPay or WavePay above, enter your transaction reference ID or attach your receipt screenshot, and submit for Admin activation."
) {
    fun effectiveWithDefaults(): MyanmarPaymentConfig = copy(
        kbzPayName = kbzPayName.trim().ifBlank { DEFAULT_KBZ_ACCOUNT_NAME },
        kbzPayNumber = kbzPayNumber.trim().ifBlank { DEFAULT_KBZ_PHONE },
        instructions = instructions.trim().ifBlank {
            "Transfer the exact MMK amount to KBZPay or WavePay above, enter your transaction reference ID or attach your receipt screenshot, and submit for Admin activation."
        }
    )

    fun hasConfiguredAccounts(): Boolean =
        effectiveWithDefaults().let {
            it.kbzPayNumber.isNotBlank() || it.wavePayNumber.isNotBlank() || it.bankAccountNumber.isNotBlank()
        }

    companion object {
        const val DEFAULT_PAYMENT_METHOD = "KBZPay"
        const val DEFAULT_KBZ_PHONE = "09 672804206"
        const val DEFAULT_KBZ_ACCOUNT_NAME = "DAW OHNMAR WIN"
    }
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
    val activatedAtMs: Long = 0L,
    val dailyCreditAllocation: Int = 0,
    val remainingCredits: Int = 0,
    val lastCreditResetDate: String = "",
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

    fun remainingDurationLabel(nowMs: Long = System.currentTimeMillis()): String {
        val tier = effectiveTier(nowMs)
        if (tier == VipTier.FREE) {
            return if (isExpired(nowMs)) "Expired" else "Free"
        }
        val remMs = (vipExpiresAtMs - nowMs).coerceAtLeast(0L)
        if (vipExpiresAtMs <= 0L) return "${tier.displayName} Active"
        val days = (remMs / 86_400_000L).toInt()
        val hours = ((remMs % 86_400_000L) / 3_600_000L).toInt()
        return when {
            days > 0 -> "${days}d left"
            hours > 0 -> "${hours}h left"
            else -> "<1h left"
        }
    }

    fun dailyCreditQuota(
        plans: List<VipPlanConfig> = VipMembershipPolicy.defaultPlans(),
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        val tier = effectiveTier(nowMs)
        if (tier == VipTier.FREE) return 0
        val planAlloc = VipMembershipPolicy.planFor(tier, plans).dailyCreditAllocation
        return if (dailyCreditAllocation > 0) dailyCreditAllocation else planAlloc
    }

    fun syncDailyCredits(
        nowMs: Long = System.currentTimeMillis(),
        plans: List<VipPlanConfig> = VipMembershipPolicy.defaultPlans()
    ): VipEntitlement {
        val tier = effectiveTier(nowMs)
        if (tier == VipTier.FREE) {
            return if (remainingCredits != 0 || dailyCreditAllocation != 0) {
                copy(
                    dailyCreditAllocation = 0,
                    remainingCredits = 0
                )
            } else this
        }
        val quota = dailyCreditQuota(plans, nowMs)
        val today = VipMembershipPolicy.todayDateKey(nowMs)
        return if (lastCreditResetDate != today) {
            copy(
                dailyCreditAllocation = quota,
                remainingCredits = quota,
                lastCreditResetDate = today
            )
        } else {
            copy(
                dailyCreditAllocation = quota,
                remainingCredits = remainingCredits.coerceIn(0, quota)
            )
        }
    }

    fun effectiveRemainingCredits(
        nowMs: Long = System.currentTimeMillis(),
        plans: List<VipPlanConfig> = VipMembershipPolicy.defaultPlans()
    ): Int = syncDailyCredits(nowMs, plans).remainingCredits

    fun consumeDailyCredits(
        cost: Int,
        nowMs: Long = System.currentTimeMillis(),
        plans: List<VipPlanConfig> = VipMembershipPolicy.defaultPlans()
    ): VipEntitlement {
        val synced = syncDailyCredits(nowMs, plans)
        if (synced.effectiveTier(nowMs) == VipTier.FREE) return synced
        val next = (synced.remainingCredits - cost.coerceAtLeast(0)).coerceAtLeast(0)
        return synced.copy(remainingCredits = next, updatedAtMs = nowMs)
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
        "Image generation is not included on active VIP tiers. " +
            "Your membership unlocks Chat Pro, AI Chat, Burmese Live Voice, Recap Video, and Studio workflows.\n\n" +
            "(VIP အကောင့်များတွင် ပုံထုတ်လုပ်ခြင်း မပါဝင်ပါ။ Chat Pro, မြန်မာအသံ နှင့် Recap များကို သုံးနိုင်ပါသည်။)"

    fun defaultPlans(): List<VipPlanConfig> = listOf(
        VipPlanConfig(
            tier = VipTier.FREE,
            title = "Free",
            priceMmk = 0L,
            durationDays = 0,
            dailyCreditAllocation = 25,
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
            title = "Vip v1",
            priceMmk = 45_000L,
            durationDays = 30,
            dailyCreditAllocation = 500,
            dailyChatLimit = 500_000,
            dailyVoiceLimit = 120,
            dailyVideoLimit = 0,
            dailyRecapLimit = 35,
            allowsImageGeneration = false,
            allowsVideoAndMusic = false,
            allowsMultiHourRecap = false,
            allowsProAndMakeCode = true,
            description = "30 day · Chat Pro · 500 Credit · AI chat 500K · Burmese Live Voice · 35 Recap video"
        ),
        VipPlanConfig(
            tier = VipTier.VIP_V2,
            title = "Vip v2",
            priceMmk = 75_000L,
            durationDays = 30,
            dailyCreditAllocation = 950,
            dailyChatLimit = 1_000_000,
            dailyVoiceLimit = 300,
            dailyVideoLimit = 59,
            dailyRecapLimit = 59,
            allowsImageGeneration = false,
            allowsVideoAndMusic = true,
            allowsMultiHourRecap = false,
            allowsProAndMakeCode = true,
            description = "30 day · 1pro Advisor · prompt · 950 Credit · AI chat 1000K · Burmese Live Voice · 59 Recap video"
        ),
        VipPlanConfig(
            tier = VipTier.VIP_V3,
            title = "Vip v3",
            priceMmk = 250_000L,
            durationDays = 30,
            dailyCreditAllocation = 1900,
            dailyChatLimit = 100_000_000,
            dailyVoiceLimit = 1000,
            dailyVideoLimit = 100,
            dailyRecapLimit = 100,
            allowsImageGeneration = false,
            allowsVideoAndMusic = true,
            allowsMultiHourRecap = true,
            allowsProAndMakeCode = true,
            description = "30 day · Chat Pro · 1pro Advisor · prompt idea · 1900 Credit · AI chat 100M · Burmese Live Voice · 100 Recap video"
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

        if (effectiveTier != VipTier.FREE && entitlement != null) {
            val creditsLeft = entitlement.effectiveRemainingCredits(nowMs, sanitizedPlans)
            if (creditsLeft <= 0) {
                return VipAccessDecision(
                    allowed = false,
                    reason = "${activePlan.title} daily Credits depleted (0/${activePlan.dailyCreditAllocation}). Credits refresh daily at 00:00 Yangon time while active.",
                    effectiveTier = effectiveTier,
                    activePlan = activePlan
                )
            }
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
                UsageCategory.CHAT -> "AI Chat"
                UsageCategory.VOICE -> "Burmese Live Voice"
                UsageCategory.VIDEO -> "Video"
                UsageCategory.RECAP -> "Recap video"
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
