package com.example.data.model

import androidx.annotation.DrawableRes
import com.example.R
import kotlinx.serialization.Serializable

enum class GoogleWorkspacePluginId(
    val title: String,
    val subtitle: String,
    @param:DrawableRes val iconRes: Int,
    val primaryScope: String,
    val extraScopes: List<String> = emptyList()
) {
    GOOGLE_DRIVE(
        title = "Google Drive",
        subtitle = "Browse files, Docs, Sheets & recent folders",
        iconRes = R.drawable.ic_plugin_gdrive,
        primaryScope = "https://www.googleapis.com/auth/drive.readonly"
    ),
    GOOGLE_SHEETS(
        title = "Google Sheets",
        subtitle = "Read spreadsheets, tabs & live cell ranges",
        iconRes = R.drawable.ic_plugin_gsheets,
        primaryScope = "https://www.googleapis.com/auth/spreadsheets.readonly",
        extraScopes = listOf("https://www.googleapis.com/auth/drive.readonly")
    ),
    GMAIL(
        title = "Gmail",
        subtitle = "Search & summarize recent inbox messages",
        iconRes = R.drawable.ic_plugin_gmail,
        primaryScope = "https://www.googleapis.com/auth/gmail.readonly"
    ),
    GOOGLE_CALENDAR(
        title = "Google Calendar",
        subtitle = "View upcoming events, meetings & agenda",
        iconRes = R.drawable.ic_plugin_gcal,
        primaryScope = "https://www.googleapis.com/auth/calendar.readonly"
    ),
    GOOGLE_DOCS(
        title = "Google Docs",
        subtitle = "Read & summarize your Google Docs files",
        iconRes = R.drawable.ic_plugin_gdocs,
        primaryScope = "https://www.googleapis.com/auth/documents.readonly",
        extraScopes = listOf("https://www.googleapis.com/auth/drive.readonly")
    ),
    GOOGLE_SLIDES(
        title = "Google Slides",
        subtitle = "Inspect presentation decks & slide text",
        iconRes = R.drawable.ic_plugin_gslides,
        primaryScope = "https://www.googleapis.com/auth/presentations.readonly",
        extraScopes = listOf("https://www.googleapis.com/auth/drive.readonly")
    ),
    GOOGLE_TASKS(
        title = "Google Tasks",
        subtitle = "List task lists, open items & create tasks",
        iconRes = R.drawable.ic_plugin_gtasks,
        primaryScope = "https://www.googleapis.com/auth/tasks"
    ),
    GOOGLE_CHAT(
        title = "Google Chat",
        subtitle = "Read Workspace Chat spaces & recent messages",
        iconRes = R.drawable.ic_plugin_gchat,
        primaryScope = "https://www.googleapis.com/auth/chat.spaces.readonly"
    ),
    GOOGLE_FORMS(
        title = "Google Forms",
        subtitle = "Inspect Google Forms & submitted responses",
        iconRes = R.drawable.ic_plugin_gforms,
        primaryScope = "https://www.googleapis.com/auth/forms.responses.readonly",
        extraScopes = listOf(
            "https://www.googleapis.com/auth/forms.body.readonly",
            "https://www.googleapis.com/auth/drive.readonly"
        )
    ),
    GOOGLE_KEEP(
        title = "Google Keep",
        subtitle = "Read Google Keep notes & checklists",
        iconRes = R.drawable.ic_plugin_gkeep,
        primaryScope = "https://www.googleapis.com/auth/keep.readonly"
    ),
    GOOGLE_MEET(
        title = "Google Meet",
        subtitle = "View recent Meet conference records",
        iconRes = R.drawable.ic_plugin_gmeet,
        primaryScope = "https://www.googleapis.com/auth/meetings.space.readonly"
    ),
    GOOGLE_CONTACTS(
        title = "Contacts",
        subtitle = "Search saved contacts, phones & emails",
        iconRes = R.drawable.ic_plugin_gcontacts,
        primaryScope = "https://www.googleapis.com/auth/contacts.readonly"
    );

    fun allRequestedScopes(): List<String> =
        (listOf(primaryScope) + extraScopes + "https://www.googleapis.com/auth/userinfo.email").distinct()

    companion object {
        fun fromId(raw: String?): GoogleWorkspacePluginId? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

@Serializable
data class ConnectedGooglePluginState(
    val pluginId: String,
    val connected: Boolean = false,
    val accountEmail: String = "",
    val accessToken: String = "",
    val tokenAcquiredAtMs: Long = 0L,
    val expiresAtMs: Long = 0L,
    val grantedScopes: List<String> = emptyList(),
    val lastError: String? = null
)

@Serializable
data class ConnectedGooglePluginsStore(
    val plugins: Map<String, ConnectedGooglePluginState> = emptyMap()
)

data class WorkspacePluginFetchResult(
    val plugin: GoogleWorkspacePluginId,
    val summaryMarkdown: String,
    val links: List<WebLinkCardInfo> = emptyList(),
    val itemCount: Int = 0
)
