package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.prismDataStore: DataStore<Preferences> by preferencesDataStore(name = "prism_prefs")

enum class CanvasDisplayMode(val label: String, val subtitle: String) {
    PREVIEW_ONLY("Preview Only", "Hide raw HTML/SVG code like ChatGPT Canvas"),
    CODE_AND_PREVIEW("Code & Preview", "Show source code alongside live preview")
}

enum class UserAgentProfile(val label: String, val shortLabel: String) {
    MOBILE_CHROME("Mobile Chrome", "Mobile"),
    DESKTOP_CHROME("Desktop Chrome", "Desktop"),
    DEFAULT_WEBVIEW("System WebView", "System")
}

enum class CanvasBackdrop(val label: String) {
    OBSIDIAN("Obsidian"),
    LIGHT("Light"),
    CHECKERBOARD("Grid")
}

data class PrismPreferences(
    val canvasDisplayMode: CanvasDisplayMode = CanvasDisplayMode.PREVIEW_ONLY,
    val autoAttachSkillsEnabled: Boolean = false,
    val autoSnapshotOnReply: Boolean = false,
    val mirrorWebAccentEnabled: Boolean = false,
    val safeModeJsEnabled: Boolean = true,
    val userAgentProfile: UserAgentProfile = UserAgentProfile.MOBILE_CHROME,
    val defaultCanvasBackdrop: CanvasBackdrop = CanvasBackdrop.OBSIDIAN,
    val lastKnownWebUrl: String = "https://gemini.google.com/app",
    val dismissedSignInBanner: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val CANVAS_DISPLAY_MODE = stringPreferencesKey("canvas_display_mode")
        val AUTO_ATTACH = booleanPreferencesKey("auto_attach_skills")
        val AUTO_SNAPSHOT = booleanPreferencesKey("auto_snapshot_on_reply")
        val MIRROR_WEB_ACCENT = booleanPreferencesKey("mirror_web_accent")
        val SAFE_MODE_JS = booleanPreferencesKey("safe_mode_js")
        val USER_AGENT_PROFILE = stringPreferencesKey("user_agent_profile")
        val DEFAULT_BACKDROP = stringPreferencesKey("default_canvas_backdrop")
        val LAST_URL = stringPreferencesKey("last_known_web_url")
        val DISMISSED_SIGNIN_BANNER = booleanPreferencesKey("dismissed_signin_banner")
    }

    val preferences: Flow<PrismPreferences> = context.prismDataStore.data.map { prefs ->
        PrismPreferences(
            canvasDisplayMode = prefs[Keys.CANVAS_DISPLAY_MODE]
                ?.let { runCatching { CanvasDisplayMode.valueOf(it) }.getOrNull() }
                ?: CanvasDisplayMode.PREVIEW_ONLY,
            autoAttachSkillsEnabled = prefs[Keys.AUTO_ATTACH] ?: false,
            autoSnapshotOnReply = prefs[Keys.AUTO_SNAPSHOT] ?: false,
            mirrorWebAccentEnabled = prefs[Keys.MIRROR_WEB_ACCENT] ?: false,
            safeModeJsEnabled = prefs[Keys.SAFE_MODE_JS] ?: true,
            userAgentProfile = prefs[Keys.USER_AGENT_PROFILE]
                ?.let { runCatching { UserAgentProfile.valueOf(it) }.getOrNull() }
                ?: UserAgentProfile.MOBILE_CHROME,
            defaultCanvasBackdrop = prefs[Keys.DEFAULT_BACKDROP]
                ?.let { runCatching { CanvasBackdrop.valueOf(it) }.getOrNull() }
                ?: CanvasBackdrop.OBSIDIAN,
            lastKnownWebUrl = prefs[Keys.LAST_URL] ?: "https://gemini.google.com/app",
            dismissedSignInBanner = prefs[Keys.DISMISSED_SIGNIN_BANNER] ?: false
        )
    }

    suspend fun setCanvasDisplayMode(mode: CanvasDisplayMode) {
        context.prismDataStore.edit { it[Keys.CANVAS_DISPLAY_MODE] = mode.name }
    }

    suspend fun setAutoAttachSkills(enabled: Boolean) {
        context.prismDataStore.edit { it[Keys.AUTO_ATTACH] = enabled }
    }

    suspend fun setAutoSnapshot(enabled: Boolean) {
        context.prismDataStore.edit { it[Keys.AUTO_SNAPSHOT] = enabled }
    }

    suspend fun setMirrorWebAccent(enabled: Boolean) {
        context.prismDataStore.edit { it[Keys.MIRROR_WEB_ACCENT] = enabled }
    }

    suspend fun setSafeModeJs(enabled: Boolean) {
        context.prismDataStore.edit { it[Keys.SAFE_MODE_JS] = enabled }
    }

    suspend fun setUserAgentProfile(profile: UserAgentProfile) {
        context.prismDataStore.edit { it[Keys.USER_AGENT_PROFILE] = profile.name }
    }

    suspend fun setDefaultBackdrop(backdrop: CanvasBackdrop) {
        context.prismDataStore.edit { it[Keys.DEFAULT_BACKDROP] = backdrop.name }
    }

    suspend fun setLastUrl(url: String) {
        if (url.startsWith("https://gemini.google.com")) {
            context.prismDataStore.edit { it[Keys.LAST_URL] = url }
        }
    }

    suspend fun setDismissedSignInBanner(dismissed: Boolean) {
        context.prismDataStore.edit { it[Keys.DISMISSED_SIGNIN_BANNER] = dismissed }
    }
}
