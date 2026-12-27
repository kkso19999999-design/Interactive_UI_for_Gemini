package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicReference
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.local.CanvasArtifact
import com.example.data.local.CanvasDisplayMode
import com.example.data.local.PrismPreferences
import com.example.data.local.SkillPreset
import com.example.data.local.UserAgentProfile
import com.example.data.local.WebUiProfile
import com.example.ui.components.SyncStatusDot
import com.example.ui.state.LiveWebUiState
import com.example.ui.theme.ArchiveAmber
import com.example.ui.theme.ArchiveAmberDim
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.webview.DetectedCanvasPayload
import com.example.webview.GeminiBridgeScripts
import com.example.webview.GeminiWebBridge
import com.example.webview.InlineCanvasStore
import com.example.webview.WebUiProfilePayload

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LiveContainerScreen(
    isVisible: Boolean,
    liveState: LiveWebUiState,
    preferences: PrismPreferences,
    skills: List<SkillPreset>,
    liveCanvases: List<CanvasArtifact>,
    latestProfile: WebUiProfile?,
    onAttachWebView: (WebView) -> Unit,
    onDetachWebView: () -> Unit,
    onUrlChanged: (String, String?) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onCanvasesDetected: (List<DetectedCanvasPayload>) -> Unit,
    onOpenCanvasFromWeb: (DetectedCanvasPayload) -> Unit,
    onWebUiProfile: (WebUiProfilePayload) -> Unit,
    onOpenLiveCanvases: () -> Unit,
    onToggleDisplayMode: (CanvasDisplayMode) -> Unit,
    onToggleAutoAttach: (Boolean) -> Unit,
    onInjectSkill: (SkillPreset) -> Unit,
    onReload: () -> Unit,
    onSnapshot: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPasteDialog: () -> Unit,
    onDismissAuthNotice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val armedCount = remember(skills) { skills.count { it.isArmedForAutoAttach } }
    val isPreviewOnly = preferences.canvasDisplayMode == CanvasDisplayMode.PREVIEW_ONLY

    DisposableEffect(Unit) {
        onDispose {
            onDetachWebView()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .imePadding()
    ) {
        // Obsidian Studio Top Bar
        Surface(
            color = ObsidianSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Interactive_UI_for_Gemini",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        SyncStatusDot(
                            synced = latestProfile != null,
                            label = latestProfile?.let { "UI ${it.versionHash.take(5)} · ${it.detectedTheme}" }
                                ?: "Connecting web UI"
                        )
                    }

                    // One-tap Preview Only / Code toggle right in top bar
                    IconButton(
                        onClick = {
                            onToggleDisplayMode(
                                if (isPreviewOnly) CanvasDisplayMode.CODE_AND_PREVIEW
                                else CanvasDisplayMode.PREVIEW_ONLY
                            )
                        },
                        modifier = Modifier.testTag("live_mode_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isPreviewOnly) Icons.Outlined.Visibility else Icons.Outlined.Code,
                            contentDescription = if (isPreviewOnly) "Preview Only active — tap to show code" else "Code & Preview active — tap for Preview Only",
                            tint = if (isPreviewOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = onSnapshot,
                        enabled = !liveState.isArchiving,
                        modifier = Modifier.testTag("live_snapshot_button")
                    ) {
                        if (liveState.isArchiving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.DownloadForOffline,
                                contentDescription = stringResource(R.string.cd_save_snapshot),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onReload,
                        modifier = Modifier.testTag("live_reload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.cd_reload),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("live_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (liveState.isLoading) {
                    LinearProgressIndicator(
                        progress = { liveState.loadProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = ObsidianVoid
                    )
                } else {
                    HorizontalDivider(color = ObsidianHairline, thickness = 1.dp)
                }
            }
        }

        // Honest Google Sign-In compatibility banner if redirected to accounts.google.com
        AnimatedVisibility(visible = liveState.showAuthNotice) {
            Surface(
                color = ArchiveAmberDim,
                border = BorderStroke(1.dp, ArchiveAmber.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = ArchiveAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Google Sign-In compatibility note",
                            style = MaterialTheme.typography.titleMedium,
                            color = ArchiveAmber
                        )
                    }
                    Text(
                        text = "Google may block OAuth login inside embedded WebViews for phishing protection. Try switching Browser User-Agent in Settings, or share any HTML/SVG reply from Chrome/Firefox straight here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onOpenSettings) {
                            Text("User-Agent", color = ArchiveAmber)
                        }
                        TextButton(onClick = onOpenPasteDialog) {
                            Text("Paste Canvas", color = ElectricCyan)
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        TextButton(onClick = onDismissAuthNotice) {
                            Text("Got it", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Main Gemini WebView + Floating Canvas Count Pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("gemini_webview"),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        isFocusable = true
                        isFocusableInTouchMode = true
                        isVerticalScrollBarEnabled = true
                        isHorizontalScrollBarEnabled = false
                        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS

                        runCatching {
                            val cookieManager = CookieManager.getInstance()
                            cookieManager.setAcceptCookie(true)
                            cookieManager.setAcceptThirdPartyCookies(this, true)
                        }

                        val defaultUa = settings.userAgentString
                        val isDesktopUa = preferences.userAgentProfile == UserAgentProfile.DESKTOP_CHROME
                        settings.apply {
                            javaScriptEnabled = true
                            javaScriptCanOpenWindowsAutomatically = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            cacheMode = WebSettings.LOAD_DEFAULT
                            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            mediaPlaybackRequiresUserGesture = false
                            textZoom = 100
                            loadWithOverviewMode = isDesktopUa
                            useWideViewPort = isDesktopUa
                            setSupportZoom(isDesktopUa)
                            builtInZoomControls = isDesktopUa
                            displayZoomControls = false
                            userAgentString = GeminiBridgeScripts.userAgentFor(
                                preferences.userAgentProfile,
                                defaultUa
                            )
                        }
                        setBackgroundColor(android.graphics.Color.parseColor("#0A0D14"))

                        addOnLayoutChangeListener { v, _, top, _, bottom, _, oldTop, _, oldBottom ->
                            if ((bottom - top) != (oldBottom - oldTop) && (bottom - top) > 0) {
                                (v as? WebView)?.evaluateJavascript(
                                    "if(window.__prismFitViewport){window.__prismFitViewport();}",
                                    null
                                )
                            }
                        }

                        val latestMainUrl = AtomicReference(preferences.lastKnownWebUrl)

                        val bridge = GeminiWebBridge(
                            trustedOriginProvider = { latestMainUrl.get().startsWith("https://gemini.google.com") },
                            onCanvasesDetected = onCanvasesDetected,
                            onOpenCanvas = onOpenCanvasFromWeb,
                            onWebUiProfile = onWebUiProfile
                        )
                        addJavascriptInterface(bridge, "PrismBridge")

                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val reqUrl = request?.url?.toString() ?: return null
                                if (reqUrl.startsWith(InlineCanvasStore.VIRTUAL_PREFIX)) {
                                    val key = reqUrl
                                        .removePrefix(InlineCanvasStore.VIRTUAL_PREFIX)
                                        .substringBefore(".html")
                                        .substringBefore("?")
                                    val html = InlineCanvasStore.getWrappedHtml(key) ?: return null
                                    val headers = mapOf(
                                        "Cache-Control" to "no-store",
                                        "Content-Security-Policy" to "frame-ancestors 'self' https://gemini.google.com"
                                    )
                                    return WebResourceResponse(
                                        "text/html",
                                        "UTF-8",
                                        200,
                                        "OK",
                                        headers,
                                        ByteArrayInputStream(html.toByteArray(Charsets.UTF_8))
                                    )
                                }
                                return super.shouldInterceptRequest(view, request)
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                if (!url.isNullOrBlank()) {
                                    latestMainUrl.set(url)
                                    onUrlChanged(url, view?.title)
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) {
                                    latestMainUrl.set(url)
                                    onUrlChanged(url, view?.title)
                                    if (url.startsWith("https://gemini.google.com")) {
                                        val isPreviewOnlyNow = preferences.canvasDisplayMode == CanvasDisplayMode.PREVIEW_ONLY
                                        view?.evaluateJavascript(
                                            GeminiBridgeScripts.buildBootstrapScript(isPreviewOnlyNow),
                                            null
                                        )
                                        val armedPrompt = skills.filter { it.isArmedForAutoAttach }
                                            .joinToString("\n\n") { it.instructionPrompt }
                                        view?.evaluateJavascript(
                                            GeminiBridgeScripts.setAutoAttachJs(
                                                preferences.autoAttachSkillsEnabled,
                                                armedPrompt
                                            ),
                                            null
                                        )
                                    }
                                }
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val target = request?.url ?: return false
                                val scheme = target.scheme?.lowercase()
                                return scheme != "https" && scheme != "http"
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?
                            ): Boolean {
                                onDetachWebView()
                                return true
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                onProgressChanged(newProgress)
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                onUrlChanged(view?.url ?: liveState.currentUrl, title)
                            }
                        }

                        visibility = if (isVisible) View.VISIBLE else View.INVISIBLE
                        onAttachWebView(this)
                        loadUrl(preferences.lastKnownWebUrl.ifBlank { GeminiBridgeScripts.GEMINI_HOME_URL })
                    }
                },
                update = { webView ->
                    onAttachWebView(webView)
                    val isDesktopUa = preferences.userAgentProfile == UserAgentProfile.DESKTOP_CHROME
                    if (webView.settings.useWideViewPort != isDesktopUa) {
                        webView.settings.useWideViewPort = isDesktopUa
                        webView.settings.loadWithOverviewMode = isDesktopUa
                        webView.settings.setSupportZoom(isDesktopUa)
                        webView.settings.builtInZoomControls = isDesktopUa
                    }
                    val targetVis = if (isVisible) View.VISIBLE else View.INVISIBLE
                    if (webView.visibility != targetVis) {
                        webView.visibility = targetVis
                        if (isVisible) {
                            webView.onResume()
                            webView.requestLayout()
                            webView.evaluateJavascript(
                                "if(window.__prismFitViewport){window.__prismFitViewport();}",
                                null
                            )
                        } else {
                            webView.onPause()
                        }
                    }
                }
            )

            // Floating Canvas Count Pill placed TopEnd so it never overlaps Gemini's composer bar
            androidx.compose.animation.AnimatedVisibility(
                visible = liveCanvases.isNotEmpty(),
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 62.dp, end = 12.dp)
            ) {
                ExtendedFloatingActionButton(
                    onClick = onOpenLiveCanvases,
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.94f),
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.testTag("live_canvas_count_pill"),
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.Layers,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    text = {
                        Text(
                            text = if (liveCanvases.size == 1) "1 Canvas" else "${liveCanvases.size} Canvases",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                )
            }
        }

        // Bottom Quick Skill Chip Strip + Auto-Attach toggle
        Surface(
            color = ObsidianSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                HorizontalDivider(color = ObsidianHairline, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = preferences.autoAttachSkillsEnabled,
                        onClick = { onToggleAutoAttach(!preferences.autoAttachSkillsEnabled) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (armedCount > 0 && preferences.autoAttachSkillsEnabled) {
                                    "Auto ($armedCount)"
                                } else {
                                    "Auto"
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = ObsidianSurfaceElevated,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = preferences.autoAttachSkillsEnabled,
                            borderColor = ObsidianHairline,
                            selectedBorderColor = MaterialTheme.colorScheme.primary
                        ),
                        shape = CircleShape,
                        modifier = Modifier.testTag("auto_attach_chip")
                    )

                    skills.forEach { skill ->
                        FilterChip(
                            selected = skill.isArmedForAutoAttach && preferences.autoAttachSkillsEnabled,
                            onClick = { onInjectSkill(skill) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = skill.shortChipLabel,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                                containerColor = ObsidianSurfaceElevated,
                                labelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = skill.isArmedForAutoAttach && preferences.autoAttachSkillsEnabled,
                                borderColor = ObsidianHairline,
                                selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            ),
                            shape = CircleShape,
                            modifier = Modifier.testTag("skill_chip_${skill.id}")
                        )
                    }
                }
            }
        }
    }
}
