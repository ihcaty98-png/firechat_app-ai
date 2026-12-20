package com.example.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class AgentTeamTopology(
    val label: String,
    val shortLabel: String,
    val description: String
) {
    LEADER_WORKERS(
        label = "Leader + Workers",
        shortLabel = "Leader",
        description = "Leader breaks down the task, specialist workers run in parallel, then Leader synthesizes."
    ),
    PIPELINE(
        label = "Pipeline",
        shortLabel = "Pipeline",
        description = "Sequential hand-off: Research → Architect → Finalize."
    ),
    DOER_CHECKER(
        label = "Doer + Checker",
        shortLabel = "Doer/Check",
        description = "Doer drafts the solution, Checker audits for accuracy and risks."
    )
}

@Serializable
enum class TeamMemberStatus {
    IDLE,
    THINKING,
    DONE,
    ERROR
}

@Serializable
data class TeamMemberState(
    val id: String,
    val name: String,
    val role: String,
    val colorHex: Long,
    val modelLabel: String = "",
    val status: TeamMemberStatus = TeamMemberStatus.IDLE,
    val output: String = "",
    val latencyMs: Long = 0L,
    val errorMessage: String = ""
)

@Serializable
data class TeamRunState(
    val topology: AgentTeamTopology = AgentTeamTopology.LEADER_WORKERS,
    val topic: String = "",
    val members: List<TeamMemberState> = emptyList(),
    val finalSummary: String = "",
    val isRunning: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class GuideStepItem(
    val id: String,
    val targetLabel: String,
    val title: String,
    val description: String,
    val actionHint: String
)

@Serializable
data class InteractiveGuidePayload(
    val topic: String,
    val steps: List<GuideStepItem>,
    val currentIndex: Int = 0,
    val isActive: Boolean = true
) {
    val currentStep: GuideStepItem? get() = steps.getOrNull(currentIndex)
    val isLastStep: Boolean get() = steps.isNotEmpty() && currentIndex >= steps.lastIndex
}

@Serializable
data class BrowserSessionState(
    val isOpen: Boolean = false,
    val currentUrl: String = "https://developer.android.com",
    val pageTitle: String = "Browser",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val requiresManualCheckpoint: Boolean = false,
    val checkpointReason: String = "",
    val errorMessage: String? = null
)

private val ROUTINE_VARIABLE_REGEX = Regex("""\{\{\s*([a-zA-Z0-9_]+)\s*\}\}""")

fun extractRoutineVariables(prompt: String): List<String> =
    ROUTINE_VARIABLE_REGEX.findAll(prompt)
        .map { it.groupValues[1].trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .toList()

fun resolveRoutineVariables(prompt: String, values: Map<String, String>): String =
    ROUTINE_VARIABLE_REGEX.replace(prompt) { match ->
        val key = match.groupValues[1].trim()
        values[key]?.trim().takeUnless { it.isNullOrBlank() } ?: match.value
    }

fun isAllowedBrowserUrl(rawUrl: String): Boolean {
    val normalized = rawUrl.trim()
    if (normalized.isEmpty()) return false
    val lower = normalized.lowercase()
    if (lower.startsWith("javascript:") ||
        lower.startsWith("file:") ||
        lower.startsWith("content:") ||
        lower.startsWith("data:") ||
        lower.startsWith("intent:")
    ) {
        return false
    }
    val candidate = if (lower.startsWith("http://") || lower.startsWith("https://")) {
        normalized
    } else {
        "https://$normalized"
    }
    return runCatching {
        val uri = java.net.URI(candidate)
        val scheme = uri.scheme?.lowercase()
        (scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()
    }.getOrDefault(false)
}

fun normalizeBrowserUrl(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    val lower = trimmed.lowercase()
    return when {
        trimmed.isBlank() -> "https://developer.android.com"
        lower.startsWith("http://") || lower.startsWith("https://") -> trimmed
        else -> "https://$trimmed"
    }
}

fun detectManualCheckpointReason(url: String, title: String): String? {
    val hay = "${url.lowercase()} ${title.lowercase()}"
    return when {
        "captcha" in hay || "recaptcha" in hay || "challenge" in hay || "turnstile" in hay ->
            "CAPTCHA / human verification detected — complete it directly in the browser."
        "oauth" in hay || "accounts.google" in hay || "/login" in hay || "signin" in hay || "sign-in" in hay ->
            "Sign-In / OAuth checkpoint — enter credentials manually. Firechat ai never stores or auto-fills passwords."
        "2fa" in hay || "mfa" in hay || "verify" in hay || "authenticator" in hay ->
            "Two-factor verification required — complete it manually before continuing."
        else -> null
    }
}

fun buildInteractiveGuideForTopic(rawTopic: String): InteractiveGuidePayload {
    val lower = rawTopic.lowercase()
    return when {
        "vip" in lower || "plan" in lower || "key" in lower || "membership" in lower -> InteractiveGuidePayload(
            topic = "VIP Plans & Duration Check",
            steps = listOf(
                GuideStepItem(
                    id = "vip_1",
                    targetLabel = "Top Header · VIP Pill",
                    title = "Locate the VIP Status Pill",
                    description = "Look in the top header bar (next to Admin Control for admins) or inside the navigation drawer.",
                    actionHint = "Tap the VIP pill to view your tier, remaining days, or expired status."
                ),
                GuideStepItem(
                    id = "vip_2",
                    targetLabel = "VIP Screen · Plans",
                    title = "Review MMK Tiers & Policy",
                    description = "Compare VIP v1 (45,000 MMK), VIP v2 (75,000 MMK), and VIP v3 (250,000 MMK). Note: No image generation is included inside VIP.",
                    actionHint = "Confirm your chosen tier and payment instructions."
                ),
                GuideStepItem(
                    id = "vip_3",
                    targetLabel = "VIP Screen · Redeem Key",
                    title = "Redeem Key or Submit Receipt",
                    description = "Enter an Admin-generated VIP key to activate immediately, or submit your KBZPay/WavePay transaction ID.",
                    actionHint = "Tap Next when you are ready to redeem or close this walkthrough."
                )
            )
        )
        "team" in lower || "multi-agent" in lower || "multi agent" in lower -> InteractiveGuidePayload(
            topic = "Multi-Agent Teams",
            steps = listOf(
                GuideStepItem(
                    id = "team_1",
                    targetLabel = "Studio Strip · Teams Pill",
                    title = "Enable Teams Mode",
                    description = "Tap the Teams pill in the compact strip above the message composer.",
                    actionHint = "Turn Teams mode on before sending your task."
                ),
                GuideStepItem(
                    id = "team_2",
                    targetLabel = "Team Panel · Topology",
                    title = "Choose a Team Topology",
                    description = "Pick Leader + Workers (parallel specialists), Pipeline (sequential hand-off), or Doer + Checker (build + audit).",
                    actionHint = "Tap Next after choosing how your agents collaborate."
                ),
                GuideStepItem(
                    id = "team_3",
                    targetLabel = "Composer · Send",
                    title = "Run Real Parallel Calls",
                    description = "Every team member executes real requests through active providers with automatic failover and live status badges.",
                    actionHint = "Open the Team Panel anytime to inspect each member's output."
                )
            )
        )
        "adb" in lower || "mcp" in lower || "workspace" in lower || "bridge" in lower -> InteractiveGuidePayload(
            topic = "Project Folders & MCP Bridge",
            steps = listOf(
                GuideStepItem(
                    id = "mcp_1",
                    targetLabel = "Studio Strip · Workspace",
                    title = "Open Workspace & Bridge",
                    description = "Tap Workspace above the composer or inside Settings to manage scoped Project Folders.",
                    actionHint = "Select or create a sandboxed project folder first."
                ),
                GuideStepItem(
                    id = "mcp_2",
                    targetLabel = "Bridge · Wireless ADB / Tailscale",
                    title = "Configure & Probe Real Connection",
                    description = "Enter your Companion Bridge URL or Wireless ADB IP:Port and tap Test Connection for a real HTTP probe.",
                    actionHint = "No device actions are simulated when offline."
                ),
                GuideStepItem(
                    id = "mcp_3",
                    targetLabel = "Bridge · Claude / Codex / OpenCode",
                    title = "Copy MCP Config Snippets",
                    description = "Use the copy buttons to paste ready-made MCP server config into Claude Code, Codex, or OpenCode.",
                    actionHint = "Sensitive shell or file actions always show an Approve / Deny / Change card."
                )
            )
        )
        "routine" in lower || "auto" in lower || "schedule" in lower -> InteractiveGuidePayload(
            topic = "Reusable Routines",
            steps = listOf(
                GuideStepItem(
                    id = "rt_1",
                    targetLabel = "Message Actions · Save as Routine",
                    title = "Save Any Prompt as a Routine",
                    description = "Tap Save as Routine under any chat message to store it in Settings → Routines & Scheduled Auto-Tasks.",
                    actionHint = "Add {{placeholders}} like {{topic}} or {{recipient}} to make it reusable."
                ),
                GuideStepItem(
                    id = "rt_2",
                    targetLabel = "Routines Sheet · Variables",
                    title = "Fill Blanks Before Running",
                    description = "When running a routine, fill in every {{variable}} inline so you stay in full control of what runs.",
                    actionHint = "Toggle Requires Approval for an extra Approve / Deny / Change gate."
                ),
                GuideStepItem(
                    id = "rt_3",
                    targetLabel = "Approval Card · Countdown",
                    title = "Approve, Deny, or Change",
                    description = "Before any sensitive routine action fires, review the dark editorial card — edit inline or cancel countdown anytime.",
                    actionHint = "Tap Done to finish this guide."
                )
            )
        )
        "browser" in lower || "web" in lower -> InteractiveGuidePayload(
            topic = "Embedded Background Browser",
            steps = listOf(
                GuideStepItem(
                    id = "br_1",
                    targetLabel = "Studio Strip · Browser",
                    title = "Launch the Embedded Browser",
                    description = "Tap Browser in the strip above the composer (or type /browser https://...) to open the live WebView alongside chat.",
                    actionHint = "Wide screens show a non-blocking split view; phones open a drawer sheet."
                ),
                GuideStepItem(
                    id = "br_2",
                    targetLabel = "Browser · URL Safety",
                    title = "Safe HTTPS Browsing",
                    description = "Only http/https pages are allowed; javascript:, file:, content:, and data: schemes are blocked automatically.",
                    actionHint = "Use Back, Forward, and Reload controls inside the bar."
                ),
                GuideStepItem(
                    id = "br_3",
                    targetLabel = "Browser · Manual Checkpoint",
                    title = "Sign-In & CAPTCHA Safety",
                    description = "If a page requests Sign-In, OAuth, 2FA, or CAPTCHA, a manual checkpoint banner appears. Firechat ai never stores passwords.",
                    actionHint = "Tap Done to start browsing safely."
                )
            )
        )
        else -> InteractiveGuidePayload(
            topic = rawTopic.ifBlank { "Firechat ai Quick Tour" },
            steps = listOf(
                GuideStepItem(
                    id = "tour_1",
                    targetLabel = "Floating Composer",
                    title = "Clean, Tool-Free Input Capsule",
                    description = "Type naturally or drag the pixel companions along the top edge. No clutter menus live inside the input box.",
                    actionHint = "Use /guide <topic> anytime for a focused walkthrough."
                ),
                GuideStepItem(
                    id = "tour_2",
                    targetLabel = "Studio Strip Above Composer",
                    title = "Tiers, Teams, Browser & Workspace",
                    description = "Switch Low / Chat / Pro / MakeCode, open 1Pro Advisor, Prompt Idea, Music Studio, Teams, Browser, or Workspace right above the box.",
                    actionHint = "Tap Next to review safety approvals."
                ),
                GuideStepItem(
                    id = "tour_3",
                    targetLabel = "Asks First · Approval Cards",
                    title = "Real Execution, Zero Fakes",
                    description = "Sensitive commands, file edits, webhooks, and routine actions always pause with an Approve / Deny / Change card.",
                    actionHint = "Tap Done to return to your conversation."
                )
            )
        )
    }
}
