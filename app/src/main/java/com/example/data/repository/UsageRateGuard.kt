package com.example.data.repository

import com.example.data.model.DailyUsageRecord
import com.example.data.model.UsageCategory
import com.example.data.model.VipMembershipPolicy
import com.example.data.model.VipTier
import kotlin.math.ceil

data class RateLimitPolicy(
    val minIntervalMs: Long,
    val maxPerMinute: Int,
    val maxPerFiveMinutes: Int
)

data class RateGuardDecision(
    val allowed: Boolean,
    val retryAfterSeconds: Int = 0,
    val reason: String? = null
)

/**
 * Per-user in-memory sliding-window burst limiter and optimistic daily counter floor.
 * Prevents rapid-fire abuse on shared provider keys while keeping Admin accounts exempt.
 */
object UsageRateGuard {

    private const val ONE_MINUTE_MS = 60_000L
    private const val FIVE_MINUTES_MS = 300_000L

    private val requestTimestampsByUser = mutableMapOf<String, ArrayDeque<Long>>()
    private val optimisticDailyCountsByUser = mutableMapOf<String, DailyUsageRecord>()

    fun policyForTier(tier: VipTier): RateLimitPolicy = when (tier) {
        VipTier.FREE -> RateLimitPolicy(
            minIntervalMs = 1_500L,
            maxPerMinute = 4,
            maxPerFiveMinutes = 12
        )
        VipTier.VIP_V1 -> RateLimitPolicy(
            minIntervalMs = 800L,
            maxPerMinute = 10,
            maxPerFiveMinutes = 35
        )
        VipTier.VIP_V2 -> RateLimitPolicy(
            minIntervalMs = 600L,
            maxPerMinute = 15,
            maxPerFiveMinutes = 55
        )
        VipTier.VIP_V3 -> RateLimitPolicy(
            minIntervalMs = 400L,
            maxPerMinute = 25,
            maxPerFiveMinutes = 90
        )
    }

    @Synchronized
    fun effectiveDailyUsage(
        userId: String,
        firestoreUsage: DailyUsageRecord,
        nowMs: Long = System.currentTimeMillis()
    ): DailyUsageRecord {
        val today = VipMembershipPolicy.todayDateKey(nowMs)
        val normalizedFirestore = if (firestoreUsage.dateKey == today) {
            firestoreUsage
        } else {
            DailyUsageRecord(dateKey = today)
        }
        val local = optimisticDailyCountsByUser[userId]
        if (local == null || local.dateKey != today) {
            return normalizedFirestore
        }
        return normalizedFirestore.copy(
            chatCount = maxOf(normalizedFirestore.chatCount, local.chatCount),
            voiceCount = maxOf(normalizedFirestore.voiceCount, local.voiceCount),
            videoCount = maxOf(normalizedFirestore.videoCount, local.videoCount),
            recapCount = maxOf(normalizedFirestore.recapCount, local.recapCount)
        )
    }

    @Synchronized
    fun recordOptimisticUsage(
        userId: String,
        category: UsageCategory,
        baseline: DailyUsageRecord,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (userId.isBlank() || category == UsageCategory.IMAGE) return
        val today = VipMembershipPolicy.todayDateKey(nowMs)
        val current = effectiveDailyUsage(userId, baseline, nowMs)
        val updated = when (category) {
            UsageCategory.CHAT -> current.copy(dateKey = today, chatCount = current.chatCount + 1)
            UsageCategory.VOICE -> current.copy(dateKey = today, voiceCount = current.voiceCount + 1)
            UsageCategory.VIDEO -> current.copy(dateKey = today, videoCount = current.videoCount + 1)
            UsageCategory.RECAP -> current.copy(dateKey = today, recapCount = current.recapCount + 1)
            UsageCategory.IMAGE -> current
        }
        optimisticDailyCountsByUser[userId] = updated
    }

    @Synchronized
    fun checkAndReserve(
        userId: String,
        tier: VipTier,
        isAdminUser: Boolean,
        category: UsageCategory,
        nowMs: Long = System.currentTimeMillis()
    ): RateGuardDecision {
        if (isAdminUser) {
            return RateGuardDecision(allowed = true)
        }
        val key = userId.ifBlank { "anonymous" }
        val policy = policyForTier(tier)
        val history = requestTimestampsByUser.getOrPut(key) { ArrayDeque() }

        while (history.isNotEmpty() && nowMs - history.first() >= FIVE_MINUTES_MS) {
            history.removeFirst()
        }

        val lastTimestamp = history.lastOrNull()
        if (lastTimestamp != null) {
            val elapsed = nowMs - lastTimestamp
            if (elapsed in 0L until policy.minIntervalMs) {
                val waitSec = ceil((policy.minIntervalMs - elapsed) / 1000.0).toInt().coerceAtLeast(1)
                return RateGuardDecision(
                    allowed = false,
                    retryAfterSeconds = waitSec,
                    reason = "Please wait ${waitSec}s between requests."
                )
            }
        }

        val recentOneMinute = history.filter { nowMs - it < ONE_MINUTE_MS }
        if (recentOneMinute.size >= policy.maxPerMinute) {
            val oldestInMinute = recentOneMinute.first()
            val waitMs = (ONE_MINUTE_MS - (nowMs - oldestInMinute)).coerceAtLeast(1_000L)
            val waitSec = ceil(waitMs / 1000.0).toInt().coerceAtLeast(1)
            val catHint = if (category == UsageCategory.VOICE) "voice turns" else "requests"
            return RateGuardDecision(
                allowed = false,
                retryAfterSeconds = waitSec,
                reason = "${tier.displayName} rate limit reached (${policy.maxPerMinute} $catHint/min). Try again in ${waitSec}s."
            )
        }

        if (history.size >= policy.maxPerFiveMinutes) {
            val oldestInFiveMin = history.first()
            val waitMs = (FIVE_MINUTES_MS - (nowMs - oldestInFiveMin)).coerceAtLeast(1_000L)
            val waitSec = ceil(waitMs / 1000.0).toInt().coerceAtLeast(1)
            return RateGuardDecision(
                allowed = false,
                retryAfterSeconds = waitSec,
                reason = "${tier.displayName} burst limit reached (${policy.maxPerFiveMinutes} requests / 5 min). Please wait ${waitSec}s."
            )
        }

        history.addLast(nowMs)
        return RateGuardDecision(allowed = true)
    }

    @Synchronized
    fun clearForUser(userId: String) {
        requestTimestampsByUser.remove(userId)
        optimisticDailyCountsByUser.remove(userId)
    }

    @Synchronized
    fun resetAll() {
        requestTimestampsByUser.clear()
        optimisticDailyCountsByUser.clear()
    }
}
