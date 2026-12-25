package com.example

import com.example.data.model.AgentTeamTopology
import com.example.data.model.AiProvider
import com.example.data.model.ByokSettings
import com.example.data.model.buildInteractiveGuideForTopic
import com.example.data.model.detectManualCheckpointReason
import com.example.data.model.extractRoutineVariables
import com.example.data.model.isAllowedBrowserUrl
import com.example.data.model.normalizeBrowserUrl
import com.example.data.model.resolveRoutineVariables
import com.example.data.model.RecapTransformConfig
import com.example.data.model.DailyUsageRecord
import com.example.data.model.UsageCategory
import com.example.data.model.VideoColorGrade
import com.example.data.model.VipActivationSource
import com.example.data.model.VipEntitlement
import com.example.data.model.VipKeyRecord
import com.example.data.model.VipKeyStatus
import com.example.data.model.VipMembershipPolicy
import com.example.data.model.VipTier
import com.example.core.NetworkSecurityHelper
import com.example.core.mergeStreamingChunk
import com.example.core.parseStructuredVisual
import com.example.data.model.MyanmarPaymentConfig
import com.example.data.repository.GeminiStudioRepository
import com.example.data.repository.GoogleWorkspacePluginsRepository
import com.example.data.repository.MissingOrInvalidApiKeyException
import com.example.data.repository.UsageRateGuard
import javax.net.ssl.SSLHandshakeException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirechatPureJvmUnitTest {

    @Test
    fun `OpenRouter image defaults strictly use google gemini-nano-banana-3 without restricted models`() {
        assertTrue(AiProvider.OPENROUTER.presetModels.contains("google/gemini-nano-banana-3"))
        assertFalse(AiProvider.OPENROUTER.presetModels.any { ByokSettings.isRestrictedOpenRouterImageDefault(it) })
        assertTrue(ByokSettings.isRestrictedOpenRouterImageDefault("google/gemini-2.5-flash-image"))
        assertTrue(ByokSettings.isRestrictedOpenRouterImageDefault("google/gemini-3.1-flash-image-preview"))
        assertTrue(ByokSettings.isRestrictedOpenRouterImageDefault("black-forest-labs/flux.2-pro"))
        assertTrue(ByokSettings.isRestrictedOpenRouterImageDefault("black-forest-labs/flux.2-flex"))
        assertFalse(ByokSettings.isRestrictedOpenRouterImageDefault("google/gemini-nano-banana-3"))
    }

    @Test
    fun `gpt-6_3-astra always routes through Experiential Labs v1 endpoint`() {
        assertTrue(ByokSettings.isExperientialAstraModel("gpt-6.3-astra"))
        assertTrue(ByokSettings.isExperientialAstraModel("openai/gpt-6.3-astra"))
        assertFalse(ByokSettings.isExperientialAstraModel("gpt-4o"))
        assertEquals("https://api.experientiallabs.ai/v1", ByokSettings.EXPERIENTIAL_LABS_V1_BASE)

        val repo = GeminiStudioRepository()
        val explabsKey = ByokSettings.builtinExplabsKeyOrNull()
        if (explabsKey != null) {
            val route = repo.resolveChatRouteConfig(
                provider = AiProvider.OPENAI,
                selectedModelId = "gpt-6.3-astra",
                customEndpoint = "",
                candidateKey = "sk-ignored"
            )
            assertEquals("https://api.experientiallabs.ai/v1", route.baseUrl)
            assertEquals("gpt-6.3-astra", route.modelId)
            assertEquals(explabsKey, route.bearerKey)
            assertTrue(route.isAstraRoute)
        } else {
            var threw = false
            try {
                repo.resolveChatRouteConfig(
                    provider = AiProvider.OPENAI,
                    selectedModelId = "gpt-6.3-astra",
                    customEndpoint = "",
                    candidateKey = "sk-ignored"
                )
            } catch (e: MissingOrInvalidApiKeyException) {
                threw = e.message?.contains("EXPLABS_API_KEY") == true
            }
            assertTrue(threw)
        }
    }

    @Test
    fun `Recap duration helpers format clock and minutes plus seconds in English and Burmese`() {
        assertEquals("00:45", GeminiStudioRepository.formatDurationClock(45_000L))
        assertEquals("12:34", GeminiStudioRepository.formatDurationClock(754_000L))
        assertEquals("01:02:05", GeminiStudioRepository.formatDurationClock(3_725_000L))

        val formatted = GeminiStudioRepository.formatDurationMinutesSeconds(754_000L)
        assertTrue(formatted.contains("12:34"))
        assertTrue(formatted.contains("12m 34s"))
        assertTrue(formatted.contains("၁၂ မိနစ် ၃၄ စက္ကန့်"))
    }

    @Test
    fun `RecapTransformConfig holds sensible transform defaults`() {
        val cfg = RecapTransformConfig()
        assertTrue(cfg.enableBurmeseDubbing)
        assertTrue(cfg.enableBurmeseSubtitles)
        assertTrue(cfg.enableWatermarkBlurBox)
        assertTrue(cfg.enableMovingAntiCopyWatermark)
        assertTrue(cfg.antiCopyrightTransformEnabled)
        assertEquals("Firechatai", cfg.watermarkText)
        assertEquals("1080p", cfg.resolution)
        assertEquals(VideoColorGrade.CRISP_STUDIO, cfg.colorGrade)
    }

    @Test
    fun `VIP MMK plans strictly enforce default MMK prices and VIP No Image Generation policy`() {
        val plans = VipMembershipPolicy.defaultPlans()
        assertEquals(0L, VipMembershipPolicy.planFor(VipTier.FREE, plans).priceMmk)
        assertEquals(45_000L, VipMembershipPolicy.planFor(VipTier.VIP_V1, plans).priceMmk)
        assertEquals(75_000L, VipMembershipPolicy.planFor(VipTier.VIP_V2, plans).priceMmk)
        assertEquals(250_000L, VipMembershipPolicy.planFor(VipTier.VIP_V3, plans).priceMmk)

        // Even if someone passes allowsImageGeneration = true on a paid VIP plan, sanitized() forces false
        val tampered = plans.map { it.copy(allowsImageGeneration = true) }
        val sanitized = VipMembershipPolicy.sanitizePlans(tampered)
        assertTrue(VipMembershipPolicy.planFor(VipTier.FREE, sanitized).allowsImageGeneration)
        assertFalse(VipMembershipPolicy.planFor(VipTier.VIP_V1, sanitized).allowsImageGeneration)
        assertFalse(VipMembershipPolicy.planFor(VipTier.VIP_V2, sanitized).allowsImageGeneration)
        assertFalse(VipMembershipPolicy.planFor(VipTier.VIP_V3, sanitized).allowsImageGeneration)
    }

    @Test
    fun `VIP gating blocks images on VIP tiers, blocks video on VIP v1, and preserves Free and Admin image access`() {
        val nowMs = 1_700_000_000_000L
        val plans = VipMembershipPolicy.defaultPlans()
        val futureMs = nowMs + 10L * 86_400_000L

        val v1Ent = VipEntitlement(userId = "u1", vipTier = VipTier.VIP_V1.id, vipExpiresAtMs = futureMs)
        val v2Ent = VipEntitlement(userId = "u2", vipTier = VipTier.VIP_V2.id, vipExpiresAtMs = futureMs)
        val v3Ent = VipEntitlement(userId = "u3", vipTier = VipTier.VIP_V3.id, vipExpiresAtMs = futureMs)
        val freeEnt = VipEntitlement(userId = "u0", vipTier = VipTier.FREE.id, vipExpiresAtMs = 0L)
        val zeroUsage = DailyUsageRecord(dateKey = "2026-12-15")

        // Paid VIP tiers NEVER allow image generation
        for (ent in listOf(v1Ent, v2Ent, v3Ent)) {
            val imgDecision = VipMembershipPolicy.evaluateCapabilityAccess(
                category = UsageCategory.IMAGE,
                isAdminUser = false,
                entitlement = ent,
                plans = plans,
                dailyUsage = zeroUsage,
                nowMs = nowMs
            )
            assertFalse(imgDecision.allowed)
            assertEquals(VipMembershipPolicy.VIP_NO_IMAGE_NOTICE, imgDecision.reason)
        }

        // Free & Admin retain image generation
        assertTrue(
            VipMembershipPolicy.evaluateCapabilityAccess(
                category = UsageCategory.IMAGE,
                isAdminUser = false,
                entitlement = freeEnt,
                plans = plans,
                dailyUsage = zeroUsage,
                nowMs = nowMs
            ).allowed
        )
        assertTrue(
            VipMembershipPolicy.evaluateCapabilityAccess(
                category = UsageCategory.IMAGE,
                isAdminUser = true,
                entitlement = v3Ent,
                plans = plans,
                dailyUsage = zeroUsage,
                nowMs = nowMs
            ).allowed
        )

        // VIP v1 blocks AI Video, VIP v2/v3 allow AI Video
        assertFalse(
            VipMembershipPolicy.evaluateCapabilityAccess(
                category = UsageCategory.VIDEO,
                isAdminUser = false,
                entitlement = v1Ent,
                plans = plans,
                dailyUsage = zeroUsage,
                nowMs = nowMs
            ).allowed
        )
        assertTrue(
            VipMembershipPolicy.evaluateCapabilityAccess(
                category = UsageCategory.VIDEO,
                isAdminUser = false,
                entitlement = v2Ent,
                plans = plans,
                dailyUsage = zeroUsage,
                nowMs = nowMs
            ).allowed
        )

        // Expired VIP reverts cleanly to FREE and blocks Free daily quota when exhausted
        val expiredEnt = VipEntitlement(
            userId = "u_exp",
            vipTier = VipTier.VIP_V3.id,
            vipExpiresAtMs = nowMs - 1_000L,
            vipActivationSource = VipActivationSource.ADMIN_APPROVAL.name
        )
        assertEquals(VipTier.FREE, expiredEnt.effectiveTier(nowMs))
        assertTrue(expiredEnt.isExpired(nowMs))
        val freeExhausted = DailyUsageRecord(dateKey = "2026-12-15", chatCount = 25)
        val exhaustedDecision = VipMembershipPolicy.evaluateCapabilityAccess(
            category = UsageCategory.CHAT,
            isAdminUser = false,
            entitlement = expiredEnt,
            plans = plans,
            dailyUsage = freeExhausted,
            nowMs = nowMs
        )
        assertFalse(exhaustedDecision.allowed)
        assertEquals(VipTier.FREE, exhaustedDecision.effectiveTier)
    }

    @Test
    fun `VIP key formatting, normalization, and status validation catch redeemed revoked and expired keys`() {
        val nowMs = 1_700_000_000_000L
        val code = VipMembershipPolicy.generateFormattedKeyCode(VipTier.VIP_V2, "a1b2c3d4")
        assertEquals("FC-V2-A1B2-C3D4", code)
        assertEquals("FC-V2-A1B2-C3D4", VipMembershipPolicy.normalizeKeyCode(" fc-v2-a1b2-c3d4 "))

        val activeKey = VipKeyRecord(
            code = code,
            tier = VipTier.VIP_V2.id,
            durationDays = 30,
            status = VipKeyStatus.ACTIVE.name,
            expiresAtMs = 0L
        )
        assertNull(VipMembershipPolicy.validateKeyForRedemption(activeKey, nowMs))
        assertNotNull(VipMembershipPolicy.validateKeyForRedemption(activeKey.copy(status = VipKeyStatus.REDEEMED.name), nowMs))
        assertNotNull(VipMembershipPolicy.validateKeyForRedemption(activeKey.copy(status = VipKeyStatus.REVOKED.name), nowMs))
        assertNotNull(VipMembershipPolicy.validateKeyForRedemption(activeKey.copy(expiresAtMs = nowMs - 1L), nowMs))

        // Unicode dashes, underscores, spaces, and hyphenless key normalization
        assertEquals("FC-V1-ABCD-1234", VipMembershipPolicy.normalizeKeyCode(" fc\u2013v1\u2014abcd\u22121234 "))
        assertEquals("FC-V3-ZX99-QWER", VipMembershipPolicy.normalizeKeyCode("FC_V3_zx99_qwer"))
        assertEquals("FC-V1-ABCD-1234", VipMembershipPolicy.normalizeKeyCode("fcv1abcd1234"))
        assertEquals("FC-V2-A1B2-C3D4", VipMembershipPolicy.normalizeKeyCode("FCV2A1B2C3D4"))
    }

    @Test
    fun `Email entitlement doc ID hashing is deterministic, normalized, and enforces VIP No Image Generation`() {
        assertEquals("", VipMembershipPolicy.emailEntitlementDocId("   "))
        val docId1 = VipMembershipPolicy.emailEntitlementDocId("  Alice.User@Example.COM ")
        val docId2 = VipMembershipPolicy.emailEntitlementDocId("alice.user@example.com")
        assertEquals(docId1, docId2)
        assertTrue(docId1.startsWith("em_"))
        assertTrue(docId1.matches(Regex("^[a-zA-Z0-9_\\-]+$")))

        val nowMs = 1_700_000_000_000L
        val activeEmailEntitlement = VipEntitlement(
            id = docId1,
            userId = docId1,
            email = VipMembershipPolicy.normalizeEmail("Alice.User@Example.COM"),
            vipTier = VipTier.VIP_V2.id,
            vipExpiresAtMs = nowMs + 86_400_000L,
            vipActivationSource = VipActivationSource.ADMIN_DIRECT.name
        )
        assertEquals(VipTier.VIP_V2, activeEmailEntitlement.effectiveTier(nowMs))
        val imgDecision = VipMembershipPolicy.evaluateCapabilityAccess(
            category = UsageCategory.IMAGE,
            isAdminUser = false,
            entitlement = activeEmailEntitlement,
            plans = VipMembershipPolicy.defaultPlans(),
            dailyUsage = DailyUsageRecord(dateKey = "2026-12-16"),
            nowMs = nowMs
        )
        assertFalse(imgDecision.allowed)
        assertEquals(VipMembershipPolicy.VIP_NO_IMAGE_NOTICE, imgDecision.reason)

        val expiredEmailEntitlement = activeEmailEntitlement.copy(vipExpiresAtMs = nowMs - 1L)
        assertEquals(VipTier.FREE, expiredEmailEntitlement.effectiveTier(nowMs))
        assertTrue(expiredEmailEntitlement.isExpired(nowMs))
    }

    @Test
    fun `Routine variable extraction and resolution handle blanks and preserve missing keys`() {
        val template = "Summarize {{topic}} for {{audience}} and repeat {{topic}} in {{ language }}"
        val vars = extractRoutineVariables(template)
        assertEquals(listOf("topic", "audience", "language"), vars)

        val resolved = resolveRoutineVariables(template, mapOf("topic" to "AI Safety", "audience" to "Founders"))
        assertEquals("Summarize AI Safety for Founders and repeat AI Safety in {{ language }}", resolved)
    }

    @Test
    fun `Embedded browser URL validation blocks unsafe schemes and detects manual checkpoints`() {
        assertTrue(isAllowedBrowserUrl("https://developer.android.com"))
        assertTrue(isAllowedBrowserUrl("http://127.0.0.1:8787/health"))
        assertTrue(isAllowedBrowserUrl("example.com/docs"))
        assertFalse(isAllowedBrowserUrl("javascript:alert(1)"))
        assertFalse(isAllowedBrowserUrl("file:///etc/passwd"))
        assertFalse(isAllowedBrowserUrl("content://media/external/images/media/1"))
        assertFalse(isAllowedBrowserUrl("data:text/html,<script>alert(1)</script>"))
        assertFalse(isAllowedBrowserUrl("intent://scan/#Intent;end"))

        assertNotNull(detectManualCheckpointReason("https://accounts.google.com/o/oauth2/auth", "Sign in"))
        assertNotNull(detectManualCheckpointReason("https://example.com/challenge", "CAPTCHA verification"))
        assertNull(detectManualCheckpointReason("https://developer.android.com/compose", "Jetpack Compose"))
    }

    @Test
    fun `Interactive guide builder and team topologies return valid structured steps`() {
        val vipGuide = buildInteractiveGuideForTopic("vip membership")
        assertTrue(vipGuide.steps.size >= 3)
        assertTrue(vipGuide.steps.any { it.description.contains("No image generation", ignoreCase = true) })

        val teamGuide = buildInteractiveGuideForTopic("multi-agent teams")
        assertTrue(teamGuide.steps.size >= 3)

        assertEquals(3, AgentTeamTopology.entries.size)
        assertEquals("https://example.com", normalizeBrowserUrl("example.com"))
    }

    @Test
    fun `UsageRateGuard enforces tier burst caps, cooldowns, admin bypass, and optimistic daily floor`() {
        UsageRateGuard.resetAll()
        val baseTime = 1_700_000_000_000L

        // Free tier: min interval 1500ms, max 4/min, max 12/5min
        assertTrue(UsageRateGuard.checkAndReserve("u_free", VipTier.FREE, false, UsageCategory.CHAT, baseTime).allowed)
        val tooFast = UsageRateGuard.checkAndReserve("u_free", VipTier.FREE, false, UsageCategory.CHAT, baseTime + 500L)
        assertFalse(tooFast.allowed)
        assertTrue(tooFast.retryAfterSeconds >= 1)

        assertTrue(UsageRateGuard.checkAndReserve("u_free", VipTier.FREE, false, UsageCategory.CHAT, baseTime + 2_000L).allowed)
        assertTrue(UsageRateGuard.checkAndReserve("u_free", VipTier.FREE, false, UsageCategory.CHAT, baseTime + 4_000L).allowed)
        assertTrue(UsageRateGuard.checkAndReserve("u_free", VipTier.FREE, false, UsageCategory.CHAT, baseTime + 6_000L).allowed)

        // 5th request inside 1 minute is blocked
        val perMinuteBlocked = UsageRateGuard.checkAndReserve("u_free", VipTier.FREE, false, UsageCategory.CHAT, baseTime + 8_000L)
        assertFalse(perMinuteBlocked.allowed)
        assertTrue(perMinuteBlocked.reason?.contains("rate limit reached") == true)

        // After 1 minute passes, requests resume up to 5-min window cap
        assertTrue(UsageRateGuard.checkAndReserve("u_free", VipTier.FREE, false, UsageCategory.CHAT, baseTime + 65_000L).allowed)

        // Admin always bypasses rate limits regardless of burst frequency
        for (i in 0 until 30) {
            assertTrue(UsageRateGuard.checkAndReserve("u_admin", VipTier.FREE, true, UsageCategory.CHAT, baseTime + i * 50L).allowed)
        }

        // VIP_V2 allows at least 15 requests/min
        for (i in 0 until 15) {
            assertTrue(UsageRateGuard.checkAndReserve("u_vip2", VipTier.VIP_V2, false, UsageCategory.CHAT, baseTime + i * 700L).allowed)
        }
        assertFalse(UsageRateGuard.checkAndReserve("u_vip2", VipTier.VIP_V2, false, UsageCategory.CHAT, baseTime + 15 * 700L).allowed)

        // Optimistic daily usage prevents rapid double-submit race before Firestore roundtrip
        val today = VipMembershipPolicy.todayDateKey(baseTime)
        val baseline = DailyUsageRecord(dateKey = today, chatCount = 24)
        UsageRateGuard.recordOptimisticUsage("u_quota", UsageCategory.CHAT, baseline, baseTime)
        val merged = UsageRateGuard.effectiveDailyUsage("u_quota", baseline, baseTime)
        assertEquals(25, merged.chatCount)

        UsageRateGuard.clearForUser("u_quota")
        assertEquals(24, UsageRateGuard.effectiveDailyUsage("u_quota", baseline, baseTime).chatCount)
        UsageRateGuard.resetAll()
    }

    @Test
    fun `NetworkSecurityHelper enforces HTTPS for external URLs and classifies TLS and offline errors cleanly`() {
        assertTrue(NetworkSecurityHelper.isLoopbackOrPrivateHost("127.0.0.1"))
        assertTrue(NetworkSecurityHelper.isLoopbackOrPrivateHost("localhost"))
        assertTrue(NetworkSecurityHelper.isLoopbackOrPrivateHost("100.64.10.2"))
        assertFalse(NetworkSecurityHelper.isLoopbackOrPrivateHost("api.openai.com"))

        assertEquals("https://api.example.com/v1/chat", NetworkSecurityHelper.enforceHttpsExternalUrl("http://api.example.com/v1/chat"))
        assertEquals("http://127.0.0.1:48912/oauth2callback", NetworkSecurityHelper.enforceHttpsExternalUrl("http://127.0.0.1:48912/oauth2callback"))
        assertEquals("http://localhost:8787/health", NetworkSecurityHelper.enforceHttpsExternalUrl("http://localhost:8787/health"))

        val sslMsg = NetworkSecurityHelper.classifyFriendlyNetworkError(
            SSLHandshakeException("Chain validation failed"),
            isOfflineNow = false,
            isAdmin = false
        )
        assertTrue(sslMsg.contains("TLS", ignoreCase = true))

        val offlineMsg = NetworkSecurityHelper.classifyFriendlyNetworkError(
            UnknownHostException("generativelanguage.googleapis.com"),
            isOfflineNow = true,
            isAdmin = false
        )
        assertTrue(offlineMsg.contains("internet", ignoreCase = true) || offlineMsg.contains("offline", ignoreCase = true))

        val timeoutMsg = NetworkSecurityHelper.classifyFriendlyNetworkError(
            SocketTimeoutException("timeout"),
            isOfflineNow = false,
            isAdmin = false
        )
        assertTrue(timeoutMsg.contains("timed out", ignoreCase = true))

        val cleartextMsg = NetworkSecurityHelper.classifyFriendlyNetworkError(
            IllegalStateException("CLEARTEXT communication to example.com not permitted by network security policy"),
            isOfflineNow = false,
            isAdmin = false
        )
        assertTrue(cleartextMsg.contains("TLS security policy", ignoreCase = true))
    }

    @Test
    fun `VIP daily credits sync for active plans, reset on new Yangon date, and stop on expiry`() {
        val nowMs = 1_700_000_000_000L
        val nextDayMs = nowMs + 86_400_000L
        val plans = VipMembershipPolicy.defaultPlans()

        val v1 = VipEntitlement(
            userId = "u1",
            vipTier = VipTier.VIP_V1.id,
            vipExpiresAtMs = nowMs + 10L * 86_400_000L
        ).syncDailyCredits(nowMs, plans)
        assertEquals(500, v1.dailyCreditAllocation)
        assertEquals(500, v1.remainingCredits)

        val consumed = v1.consumeDailyCredits(12, nowMs, plans)
        assertEquals(488, consumed.remainingCredits)

        val refreshedNextDay = consumed.syncDailyCredits(nextDayMs, plans)
        assertEquals(500, refreshedNextDay.remainingCredits)

        val expired = refreshedNextDay.copy(vipExpiresAtMs = nowMs - 1L).syncDailyCredits(nowMs, plans)
        assertEquals(0, expired.remainingCredits)
        assertEquals(0, expired.dailyCreditAllocation)
    }

    @Test
    fun `Myanmar payment receiver defaults to KBZPay 09 672804206 DAW OHNMAR WIN and feature lines omit No Image Gen`() {
        val blankConfig = MyanmarPaymentConfig(kbzPayName = "", kbzPayNumber = "")
        val resolved = blankConfig.effectiveWithDefaults()
        assertEquals("09 672804206", resolved.kbzPayNumber)
        assertEquals("DAW OHNMAR WIN", resolved.kbzPayName)
        assertTrue(resolved.hasConfiguredAccounts())

        val plans = VipMembershipPolicy.defaultPlans()
        for (tier in listOf(VipTier.VIP_V1, VipTier.VIP_V2, VipTier.VIP_V3)) {
            val lines = VipMembershipPolicy.planFor(tier, plans).summaryFeatureLines()
            assertTrue(lines.none { it.contains("image", ignoreCase = true) })
        }
        assertTrue(VipMembershipPolicy.planFor(VipTier.VIP_V2, plans).summaryFeatureLines().contains("950 Credit"))
        assertTrue(VipMembershipPolicy.planFor(VipTier.VIP_V3, plans).summaryFeatureLines().contains("1900 Credit"))
    }

    @Test
    fun `OAuth canonicalizeRedirectUri enforces loopback default and strips query fragments`() {
        assertEquals("http://127.0.0.1:48912/oauth2callback", GoogleWorkspacePluginsRepository.canonicalizeRedirectUri(""))
        assertEquals("http://127.0.0.1:48912/oauth2callback", GoogleWorkspacePluginsRepository.canonicalizeRedirectUri("invalid-uri"))
        assertEquals(
            "http://127.0.0.1:48912/oauth2callback",
            GoogleWorkspacePluginsRepository.canonicalizeRedirectUri(" http://127.0.0.1:48912/oauth2callback?foo=1#bar ")
        )
    }

    @Test
    fun `mergeStreamingChunk preserves monotonic text and parseStructuredVisual extracts tables, charts, and diffs`() {
        val s1 = mergeStreamingChunk("", "Hello")
        assertEquals("Hello", s1)
        val s2 = mergeStreamingChunk(s1, "Hello World")
        assertEquals("Hello World", s2)
        val s3 = mergeStreamingChunk(s2, "Hello")
        assertEquals("Hello World", s3)
        val s4 = mergeStreamingChunk("Alpha Beta Gamma", "Beta Gamma Delta")
        assertEquals("Alpha Beta Gamma Delta", s4)

        val markdown = """
            | Plan | Price MMK | Credits |
            | --- | --- | --- |
            | Vip v1 | 45000 | 500 |
            | Vip v2 | 75000 | 950 |
            | Vip v3 | 250000 | 1900 |

            ```diff
            - val old = 1
            + val next = 2
            ```
        """.trimIndent()

        val visual = parseStructuredVisual(markdown)
        assertTrue(visual.hasAnyVisual)
        assertEquals(1, visual.tables.size)
        assertEquals(3, visual.tables.first().rows.size)
        assertEquals(1, visual.charts.size)
        assertEquals(1, visual.diffs.size)
        assertEquals(2, visual.diffs.first().lines.size)
    }
}
