package com.example.data.repository

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Thread-safe round-robin scheduler & 60-second cooldown tracker for the
 * Unified Combined API Key Pool so load spreads evenly across keys and
 * rate-limited/overloaded keys cool down automatically while healthy keys continue.
 */
object ApiKeyPoolScheduler {

    private val cooldownUntilMs = ConcurrentHashMap<String, Long>()
    private val cooldownReasons = ConcurrentHashMap<String, String>()
    private val keyModelCooldownUntilMs = ConcurrentHashMap<String, Long>()
    private val roundRobinCursor = AtomicInteger(0)

    private fun modelPairKey(apiKey: String, modelId: String): String =
        "${apiKey.trim()}::${modelId.trim().lowercase()}"

    fun prioritizeKeys(rawKeys: List<String>): List<String> {
        val clean = rawKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (clean.size <= 1) return clean

        val now = System.currentTimeMillis()
        val healthy = mutableListOf<String>()
        val cooling = mutableListOf<Pair<String, Long>>()

        for (k in clean) {
            val until = cooldownUntilMs[k] ?: 0L
            if (until <= now) {
                cooldownUntilMs.remove(k)
                cooldownReasons.remove(k)
                healthy.add(k)
            } else {
                cooling.add(k to until)
            }
        }

        val orderedHealthy = if (healthy.size > 1) {
            val offset = (roundRobinCursor.getAndIncrement() and Int.MAX_VALUE) % healthy.size
            List(healthy.size) { idx -> healthy[(idx + offset) % healthy.size] }
        } else {
            healthy
        }

        val orderedCooling = cooling.sortedBy { it.second }.map { it.first }
        return orderedHealthy + orderedCooling
    }

    fun markKeyCooldown(apiKey: String, durationMs: Long = 60_000L, reason: String = "") {
        val clean = apiKey.trim()
        if (clean.isEmpty()) return
        cooldownUntilMs[clean] = System.currentTimeMillis() + durationMs
        if (reason.isNotBlank()) {
            cooldownReasons[clean] = reason
        }
    }

    fun markKeyModelCooldown(apiKey: String, modelId: String, durationMs: Long = 120_000L) {
        val clean = apiKey.trim()
        val cleanModel = modelId.trim()
        if (clean.isEmpty() || cleanModel.isEmpty()) return
        keyModelCooldownUntilMs[modelPairKey(clean, cleanModel)] = System.currentTimeMillis() + durationMs
    }

    fun isKeyModelCooling(apiKey: String, modelId: String): Boolean {
        val k = modelPairKey(apiKey, modelId)
        val until = keyModelCooldownUntilMs[k] ?: return false
        if (until <= System.currentTimeMillis()) {
            keyModelCooldownUntilMs.remove(k)
            return false
        }
        return true
    }

    fun clearKeyModelCooldown(apiKey: String, modelId: String) {
        keyModelCooldownUntilMs.remove(modelPairKey(apiKey, modelId))
    }

    fun recordKeySuccess(apiKey: String) {
        val clean = apiKey.trim()
        if (clean.isEmpty()) return
        cooldownUntilMs.remove(clean)
        cooldownReasons.remove(clean)
        val prefix = "$clean::"
        keyModelCooldownUntilMs.keys.removeIf { it.startsWith(prefix) }
    }

    fun remainingCooldownSeconds(apiKey: String): Int {
        val until = cooldownUntilMs[apiKey.trim()] ?: return 0
        val diff = until - System.currentTimeMillis()
        if (diff <= 0L) {
            cooldownUntilMs.remove(apiKey.trim())
            cooldownReasons.remove(apiKey.trim())
            return 0
        }
        return ((diff + 999L) / 1000L).toInt()
    }

    fun cooldownReason(apiKey: String): String? = cooldownReasons[apiKey.trim()]

    fun clearAllCooldowns() {
        cooldownUntilMs.clear()
        cooldownReasons.clear()
        keyModelCooldownUntilMs.clear()
        roundRobinCursor.set(0)
    }
}
