package com.example.ui.state

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.CanvasArtifact
import com.example.data.local.CanvasBackdrop
import com.example.data.local.CanvasDisplayMode
import com.example.data.local.ChatMessageRecord
import com.example.data.local.ChatSnapshot
import com.example.data.local.PrismPreferences
import com.example.data.local.SkillPreset
import com.example.data.local.UserAgentProfile
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.WebUiProfile
import com.example.data.repository.CanvasParser
import com.example.data.repository.ParsedCanvas
import com.example.data.repository.PrismRepository
import com.example.webview.DetectedCanvasPayload
import com.example.webview.GeminiBridgeScripts
import com.example.webview.WebUiProfilePayload
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.lang.ref.WeakReference

enum class PrismTab(val label: String) {
    LIVE("Live"),
    CANVASES("Canvases"),
    SKILLS("Skills"),
    OFFLINE("Offline")
}

data class CanvasDrawerState(
    val artifacts: List<CanvasArtifact> = emptyList(),
    val selectedIndex: Int = 0
) {
    val isOpen: Boolean get() = artifacts.isNotEmpty()
    val current: CanvasArtifact? get() = artifacts.getOrNull(selectedIndex.coerceIn(0, (artifacts.size - 1).coerceAtLeast(0)))
}

data class LiveWebUiState(
    val currentUrl: String = GeminiBridgeScripts.GEMINI_HOME_URL,
    val pageTitle: String = "Gemini",
    val loadProgress: Int = 0,
    val isLoading: Boolean = true,
    val showAuthNotice: Boolean = false,
    val isArchiving: Boolean = false,
    val lastUiChangeNote: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class PrismViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val repository = PrismRepository(application, db)
    private val prefsRepo = UserPreferencesRepository(application)

    private var webViewRef: WeakReference<WebView>? = null

    val preferences: StateFlow<PrismPreferences> = prefsRepo.preferences.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        PrismPreferences()
    )

    val skills: StateFlow<List<SkillPreset>> = repository.skills.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val allCanvases: StateFlow<List<CanvasArtifact>> = repository.canvases.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val snapshots: StateFlow<List<ChatSnapshot>> = repository.snapshots.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val webUiHistory: StateFlow<List<WebUiProfile>> = repository.webUiHistory.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _selectedTab = MutableStateFlow(PrismTab.LIVE)
    val selectedTab: StateFlow<PrismTab> = _selectedTab.asStateFlow()

    private val _liveState = MutableStateFlow(LiveWebUiState())
    val liveState: StateFlow<LiveWebUiState> = _liveState.asStateFlow()

    private val _activeConversationKey = MutableStateFlow(
        CanvasParser.conversationKeyFromUrl(GeminiBridgeScripts.GEMINI_HOME_URL)
    )

    val liveCanvases: StateFlow<List<CanvasArtifact>> = _activeConversationKey
        .flatMapLatest { key -> repository.observeCanvasesForConversation(key) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _canvasDrawer = MutableStateFlow(CanvasDrawerState())
    val canvasDrawer: StateFlow<CanvasDrawerState> = _canvasDrawer.asStateFlow()

    private val _selectedSnapshot = MutableStateFlow<ChatSnapshot?>(null)
    val selectedSnapshot: StateFlow<ChatSnapshot?> = _selectedSnapshot.asStateFlow()

    val selectedSnapshotMessages: StateFlow<List<ChatMessageRecord>> = _selectedSnapshot
        .flatMapLatest { snap -> if (snap == null) flowOf(emptyList()) else repository.observeMessagesForSnapshot(snap.id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedSnapshotCanvases: StateFlow<List<CanvasArtifact>> = _selectedSnapshot
        .flatMapLatest { snap -> if (snap == null) flowOf(emptyList()) else repository.observeCanvasesForSnapshot(snap.id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val _pasteDialogInitialText = MutableStateFlow<String?>(null)
    val pasteDialogInitialText: StateFlow<String?> = _pasteDialogInitialText.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureBuiltInSkillsSeeded()
        }
        // Keep WebView Auto-Attach prompt synchronized with armed skills + toggle
        viewModelScope.launch {
            combine(preferences, skills) { prefs, skillList ->
                val armed = skillList.filter { it.isArmedForAutoAttach }
                val combinedPrompt = armed.joinToString("\n\n") { it.instructionPrompt }
                prefs.autoAttachSkillsEnabled to combinedPrompt
            }.collect { (enabled, prompt) ->
                webViewRef?.get()?.evaluateJavascript(
                    GeminiBridgeScripts.setAutoAttachJs(enabled, prompt),
                    null
                )
            }
        }
        // Keep WebView Preview-Only CSS mode synchronized immediately
        viewModelScope.launch {
            preferences.collect { prefs ->
                val isPreviewOnly = prefs.canvasDisplayMode == CanvasDisplayMode.PREVIEW_ONLY
                webViewRef?.get()?.evaluateJavascript(
                    "${GeminiBridgeScripts.setPreviewOnlyJs(isPreviewOnly)} ${GeminiBridgeScripts.SCAN_NOW_JS}",
                    null
                )
            }
        }
    }

    fun attachWebView(webView: WebView) {
        webViewRef = WeakReference(webView)
    }

    fun detachWebView() {
        webViewRef?.clear()
        webViewRef = null
    }

    fun selectTab(tab: PrismTab) {
        _selectedTab.value = tab
    }

    fun openSettingsSheet() {
        _showSettingsSheet.value = true
    }

    fun closeSettingsSheet() {
        _showSettingsSheet.value = false
    }

    fun openPasteDialog(initialText: String = "") {
        _pasteDialogInitialText.value = initialText
    }

    fun closePasteDialog() {
        _pasteDialogInitialText.value = null
    }

    fun onWebUrlChanged(url: String, title: String?) {
        val convKey = CanvasParser.conversationKeyFromUrl(url)
        val isAuthHost = url.contains("accounts.google.com") || url.contains("accounts.youtube.com")
        _liveState.value = _liveState.value.copy(
            currentUrl = url,
            pageTitle = title?.takeIf { it.isNotBlank() } ?: _liveState.value.pageTitle,
            showAuthNotice = isAuthHost && !preferences.value.dismissedSignInBanner
        )
        if (url.startsWith("https://gemini.google.com")) {
            _activeConversationKey.value = convKey
            viewModelScope.launch { prefsRepo.setLastUrl(url) }
        }
    }

    fun onWebProgress(progress: Int) {
        _liveState.value = _liveState.value.copy(
            loadProgress = progress,
            isLoading = progress in 1..99
        )
    }

    fun dismissAuthNotice() {
        _liveState.value = _liveState.value.copy(showAuthNotice = false)
        viewModelScope.launch { prefsRepo.setDismissedSignInBanner(true) }
    }

    fun reloadWebView() {
        webViewRef?.get()?.reload()
    }

    fun navigateWebHome() {
        webViewRef?.get()?.loadUrl(GeminiBridgeScripts.GEMINI_HOME_URL)
        _selectedTab.value = PrismTab.LIVE
    }

    fun handleDetectedCanvases(items: List<DetectedCanvasPayload>) {
        viewModelScope.launch {
            items.forEach { item ->
                repository.upsertDetectedCanvas(
                    conversationUrl = item.url,
                    title = item.title,
                    type = item.type,
                    sourceCode = item.code
                )
            }
            if (items.size == 1) {
                emitMessage("Captured ${items.first().type} canvas: ${items.first().title}")
            } else if (items.size > 1) {
                emitMessage("Captured ${items.size} interactive canvases")
            }
            if (preferences.value.autoSnapshotOnReply && !_liveState.value.isArchiving) {
                captureOfflineSnapshot()
            }
        }
    }

    fun handleOpenCanvasFromWeb(item: DetectedCanvasPayload) {
        viewModelScope.launch {
            val saved = repository.upsertDetectedCanvas(
                conversationUrl = item.url,
                title = item.title,
                type = item.type,
                sourceCode = item.code
            )
            val siblings = liveCanvases.value.ifEmpty { listOf(saved) }
            val merged = if (siblings.any { it.id == saved.id }) siblings else listOf(saved) + siblings
            val idx = merged.indexOfFirst { it.id == saved.id }.coerceAtLeast(0)
            _canvasDrawer.value = CanvasDrawerState(artifacts = merged, selectedIndex = idx)
        }
    }

    fun openCanvasDrawer(artifact: CanvasArtifact, contextList: List<CanvasArtifact> = listOf(artifact)) {
        val list = if (contextList.any { it.id == artifact.id }) contextList else listOf(artifact)
        val idx = list.indexOfFirst { it.id == artifact.id }.coerceAtLeast(0)
        _canvasDrawer.value = CanvasDrawerState(artifacts = list, selectedIndex = idx)
    }

    fun openLiveCanvasesDrawer() {
        val items = liveCanvases.value
        if (items.isNotEmpty()) {
            _canvasDrawer.value = CanvasDrawerState(artifacts = items, selectedIndex = items.lastIndex)
        } else {
            emitMessage("No canvases captured yet in this chat")
        }
    }

    fun selectDrawerIndex(index: Int) {
        val cur = _canvasDrawer.value
        if (index in cur.artifacts.indices) {
            _canvasDrawer.value = cur.copy(selectedIndex = index)
        }
    }

    fun closeCanvasDrawer() {
        _canvasDrawer.value = CanvasDrawerState()
    }

    fun saveCanvasEdit(artifact: CanvasArtifact, newTitle: String, newCode: String) {
        viewModelScope.launch {
            repository.updateCanvasCode(artifact.id, newTitle, newCode)
            val updatedList = _canvasDrawer.value.artifacts.map {
                if (it.id == artifact.id) it.copy(title = newTitle, sourceCode = newCode, isEdited = true) else it
            }
            _canvasDrawer.value = _canvasDrawer.value.copy(artifacts = updatedList)
            emitMessage("Canvas changes saved")
        }
    }

    fun toggleCanvasPinned(artifact: CanvasArtifact) {
        viewModelScope.launch {
            val next = !artifact.isPinned
            repository.setCanvasPinned(artifact.id, next)
            val updatedList = _canvasDrawer.value.artifacts.map {
                if (it.id == artifact.id) it.copy(isPinned = next) else it
            }
            _canvasDrawer.value = _canvasDrawer.value.copy(artifacts = updatedList)
        }
    }

    fun deleteCanvas(artifact: CanvasArtifact) {
        viewModelScope.launch {
            repository.deleteCanvas(artifact.id)
            val remaining = _canvasDrawer.value.artifacts.filterNot { it.id == artifact.id }
            _canvasDrawer.value = if (remaining.isEmpty()) {
                CanvasDrawerState()
            } else {
                CanvasDrawerState(remaining, _canvasDrawer.value.selectedIndex.coerceIn(0, remaining.lastIndex))
            }
            emitMessage("Canvas deleted")
        }
    }

    fun importPastedCanvas(rawText: String, titleOverride: String? = null) {
        val parsedList = CanvasParser.extractFromText(rawText)
        if (parsedList.isEmpty()) {
            emitMessage("Couldn't find HTML or SVG code in that text")
            return
        }
        viewModelScope.launch {
            val saved = mutableListOf<CanvasArtifact>()
            parsedList.forEach { parsed ->
                val finalTitle = if (parsedList.size == 1 && !titleOverride.isNullOrBlank()) {
                    titleOverride.trim()
                } else parsed.title
                saved.add(
                    repository.saveCustomCanvas(
                        title = finalTitle,
                        type = parsed.type,
                        sourceCode = parsed.code,
                        sourceTag = "manual://import"
                    )
                )
            }
            _pasteDialogInitialText.value = null
            _canvasDrawer.value = CanvasDrawerState(saved, 0)
            emitMessage(if (saved.size == 1) "Opened canvas in preview" else "Imported ${saved.size} canvases")
        }
    }

    fun injectSkillIntoComposer(skill: SkillPreset) {
        val webView = webViewRef?.get()
        if (webView == null || !_liveState.value.currentUrl.startsWith("https://gemini.google.com")) {
            copyToClipboard(skill.name, skill.instructionPrompt)
            emitMessage("${skill.shortChipLabel} skill copied — paste in Gemini chat")
            return
        }
        _selectedTab.value = PrismTab.LIVE
        webView.evaluateJavascript(GeminiBridgeScripts.injectSkillJs(skill.instructionPrompt)) { result ->
            if (result == "true") {
                emitMessage("Attached ${skill.shortChipLabel} skill to prompt")
            } else {
                copyToClipboard(skill.name, skill.instructionPrompt)
                emitMessage("Copied ${skill.shortChipLabel} skill (composer selector shifted)")
            }
        }
    }

    fun toggleSkillArmed(skill: SkillPreset) {
        viewModelScope.launch {
            repository.setSkillArmed(skill.id, !skill.isArmedForAutoAttach)
        }
    }

    fun saveSkill(skill: SkillPreset) {
        viewModelScope.launch {
            repository.upsertSkill(skill)
            emitMessage(if (skill.id == 0L) "Skill created" else "Skill updated")
        }
    }

    fun deleteSkill(skill: SkillPreset) {
        viewModelScope.launch {
            repository.deleteSkill(skill)
            emitMessage("Skill deleted")
        }
    }

    fun handleWebUiProfile(payload: WebUiProfilePayload) {
        viewModelScope.launch {
            val (profile, changed) = repository.recordWebUiProfile(
                versionHash = payload.versionHash,
                detectedTheme = payload.detectedTheme,
                detectedBgHex = payload.detectedBgHex,
                detectedAccentHex = payload.detectedAccentHex,
                composerSelector = payload.composerSelector,
                codeBlockSelector = payload.codeBlockSelector
            )
            if (changed) {
                _liveState.value = _liveState.value.copy(lastUiChangeNote = profile.summaryNote)
                emitMessage(profile.summaryNote)
            }
        }
    }

    fun captureOfflineSnapshot() {
        val webView = webViewRef?.get()
        if (webView == null) {
            emitMessage("Open the Live tab to capture a snapshot")
            return
        }
        if (_liveState.value.isArchiving) return
        _liveState.value = _liveState.value.copy(isArchiving = true)

        webView.evaluateJavascript(GeminiBridgeScripts.EXTRACT_SNAPSHOT_JS) { raw ->
            val unquoted = decodeJsString(raw)
            val json = runCatching { JSONObject(unquoted) }.getOrNull()
            val title = json?.optString("title").takeUnless { it.isNullOrBlank() }
                ?: _liveState.value.pageTitle.ifBlank { "Gemini Chat Snapshot" }
            val url = json?.optString("url").takeUnless { it.isNullOrBlank() }
                ?: _liveState.value.currentUrl

            val messages = mutableListOf<Pair<String, String>>()
            json?.optJSONArray("messages")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val role = obj.optString("role", "MODEL")
                    val text = obj.optString("text", "").trim()
                    if (text.isNotEmpty()) messages.add(role to text)
                }
            }

            val parsedCanvases = mutableListOf<ParsedCanvas>()
            json?.optJSONArray("canvases")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val code = obj.optString("code", "").trim()
                    if (code.isNotEmpty()) {
                        parsedCanvases.add(
                            ParsedCanvas(
                                title = obj.optString("title", "Canvas #${i + 1}"),
                                type = obj.optString("type", "HTML"),
                                code = code
                            )
                        )
                    }
                }
            }

            val mhtFile: File = repository.allocateSnapshotArchiveFile(title)
            val latestProfile = webUiHistory.value.firstOrNull()

            webView.saveWebArchive(mhtFile.absolutePath, false) { savedPath ->
                viewModelScope.launch {
                    val snapshot = repository.saveChatSnapshot(
                        title = title,
                        sourceUrl = url,
                        mhtPath = savedPath ?: mhtFile.absolutePath,
                        messages = messages,
                        extractedCanvases = parsedCanvases,
                        webUiVersionHash = latestProfile?.versionHash.orEmpty(),
                        themePolarity = latestProfile?.detectedTheme ?: "dark",
                        accentHex = latestProfile?.detectedAccentHex ?: "#4FD1FF"
                    )
                    _liveState.value = _liveState.value.copy(isArchiving = false)
                    val sizeLabel = if (snapshot.mhtSizeBytes > 0) " (${CanvasParser.formatBytes(snapshot.mhtSizeBytes)})" else ""
                    emitMessage("Saved offline snapshot$sizeLabel")
                }
            }
        }
    }

    fun openSnapshot(snapshot: ChatSnapshot) {
        _selectedSnapshot.value = snapshot
    }

    fun closeSnapshotDetail() {
        _selectedSnapshot.value = null
    }

    fun deleteSnapshot(snapshot: ChatSnapshot) {
        viewModelScope.launch {
            if (_selectedSnapshot.value?.id == snapshot.id) {
                _selectedSnapshot.value = null
            }
            repository.deleteSnapshot(snapshot)
            emitMessage("Snapshot deleted")
        }
    }

    fun setCanvasDisplayMode(mode: CanvasDisplayMode) {
        viewModelScope.launch {
            prefsRepo.setCanvasDisplayMode(mode)
            val note = if (mode == CanvasDisplayMode.PREVIEW_ONLY) {
                "Preview Only mode — raw HTML/SVG code hidden"
            } else {
                "Code & Preview mode — source code visible"
            }
            emitMessage(note)
        }
    }

    fun setAutoAttachEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoAttachSkills(enabled) }
    }

    fun setAutoSnapshotEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoSnapshot(enabled) }
    }

    fun setMirrorWebAccent(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setMirrorWebAccent(enabled) }
    }

    fun setSafeModeJs(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setSafeModeJs(enabled) }
    }

    fun setUserAgentProfile(profile: UserAgentProfile) {
        viewModelScope.launch {
            prefsRepo.setUserAgentProfile(profile)
            val webView = webViewRef?.get()
            if (webView != null) {
                val isDesktop = profile == UserAgentProfile.DESKTOP_CHROME
                webView.settings.useWideViewPort = isDesktop
                webView.settings.loadWithOverviewMode = isDesktop
                webView.settings.setSupportZoom(isDesktop)
                webView.settings.builtInZoomControls = isDesktop
                val realDefaultUa = runCatching { WebSettings.getDefaultUserAgent(getApplication()) }
                    .getOrDefault(webView.settings.userAgentString)
                webView.settings.userAgentString = GeminiBridgeScripts.userAgentFor(profile, realDefaultUa)
                webView.reload()
            }
            emitMessage("Switched browser agent to ${profile.label}")
        }
    }

    fun setDefaultBackdrop(backdrop: CanvasBackdrop) {
        viewModelScope.launch { prefsRepo.setDefaultBackdrop(backdrop) }
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    private fun decodeJsString(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return runCatching { JSONObject("{\"v\":$raw}").getString("v") }.getOrDefault(raw)
    }
}
