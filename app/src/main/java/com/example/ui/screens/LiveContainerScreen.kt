package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.MimeTypeMap
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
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
import java.io.ByteArrayInputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

private enum class CaptureKind { PHOTO, VIDEO }

private data class PendingFileRequest(
    val acceptTypes: Array<String>,
    val allowMultiple: Boolean,
    val allowsImage: Boolean,
    val allowsVideo: Boolean
)

private data class PendingGeoRequest(
    val origin: String,
    val callback: GeolocationPermissions.Callback
)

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
    onMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val armedCount = remember(skills) { skills.count { it.isArmedForAutoAttach } }
    val isPreviewOnly = preferences.canvasDisplayMode == CanvasDisplayMode.PREVIEW_ONLY

    // File chooser & browser-style permission request state
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingChooserSheet by remember { mutableStateOf<PendingFileRequest?>(null) }
    var pendingWebPermission by remember { mutableStateOf<PermissionRequest?>(null) }
    var pendingGeoPermission by remember { mutableStateOf<PendingGeoRequest?>(null) }
    var awaitingPermissionAction by remember { mutableStateOf<((Map<String, Boolean>) -> Unit)?>(null) }

    fun finishFileCallback(uris: Array<Uri>?) {
        val cb = pendingFileCallback
        pendingFileCallback = null
        pendingCameraUri = null
        pendingChooserSheet = null
        cb?.onReceiveValue(uris)
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val parsed = parseFileChooserResult(result.resultCode, result.data, pendingCameraUri)
        finishFileCallback(parsed)
    }

    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val action = awaitingPermissionAction
        awaitingPermissionAction = null
        action?.invoke(grants)
    }

    fun requestPermissionsIfNeeded(
        needed: List<String>,
        onResult: (Map<String, Boolean>) -> Unit
    ) {
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            onResult(needed.associateWith { true })
        } else {
            awaitingPermissionAction = { grants ->
                val merged = needed.associateWith { perm ->
                    grants[perm] == true ||
                        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
                }
                onResult(merged)
            }
            runtimePermissionLauncher.launch(missing.toTypedArray())
        }
    }

    fun launchDocumentPicker(mimeTypes: Array<String>, allowMultiple: Boolean) {
        try {
            val primaryType = if (mimeTypes.size == 1) mimeTypes[0] else "*/*"
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = primaryType
                if (mimeTypes.size > 1) {
                    putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes)
                }
                if (allowMultiple) {
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
            }
            filePickerLauncher.launch(Intent.createChooser(intent, "Select file"))
        } catch (e: Exception) {
            onMessage("Could not open file picker: ${e.localizedMessage ?: "unknown error"}")
            finishFileCallback(null)
        }
    }

    fun launchMediaPicker(allowMultiple: Boolean, imageOnly: Boolean, videoOnly: Boolean) {
        try {
            val mime = when {
                imageOnly && !videoOnly -> "image/*"
                videoOnly && !imageOnly -> "video/*"
                else -> "*/*"
            }
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = mime
                if (mime == "*/*") {
                    putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
                }
                if (allowMultiple) {
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
            }
            filePickerLauncher.launch(Intent.createChooser(intent, "Select media"))
        } catch (e: Exception) {
            onMessage("Could not open media picker: ${e.localizedMessage ?: "unknown error"}")
            finishFileCallback(null)
        }
    }

    fun launchCameraCapture(kind: CaptureKind) {
        val perms = if (kind == CaptureKind.VIDEO) {
            listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        } else {
            listOf(Manifest.permission.CAMERA)
        }
        requestPermissionsIfNeeded(perms) { grants ->
            if (grants[Manifest.permission.CAMERA] != true) {
                onMessage("Camera permission denied. You can enable it in Settings > Site & App Permissions.")
                finishFileCallback(null)
                return@requestPermissionsIfNeeded
            }
            try {
                val uri = createTempCaptureUri(context, kind)
                pendingCameraUri = uri
                val action = if (kind == CaptureKind.VIDEO) {
                    MediaStore.ACTION_VIDEO_CAPTURE
                } else {
                    MediaStore.ACTION_IMAGE_CAPTURE
                }
                val intent = Intent(action).apply {
                    putExtra(MediaStore.EXTRA_OUTPUT, uri)
                    addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                filePickerLauncher.launch(intent)
            } catch (e: Exception) {
                onMessage("Camera unavailable: ${e.localizedMessage ?: "unknown error"}")
                finishFileCallback(null)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            pendingWebPermission?.deny()
            pendingWebPermission = null
            pendingGeoPermission?.let { it.callback.invoke(it.origin, false, false) }
            pendingGeoPermission = null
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
                            setSupportMultipleWindows(false)
                            domStorageEnabled = true
                            databaseEnabled = true
                            allowContentAccess = true
                            allowFileAccess = false
                            setGeolocationEnabled(true)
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

                        setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                            handleWebDownload(
                                context = ctx,
                                url = url,
                                userAgent = userAgent,
                                contentDisposition = contentDisposition,
                                mimetype = mimetype,
                                onMessage = onMessage
                            )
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

                            override fun onShowFileChooser(
                                webView: WebView?,
                                filePathCallback: ValueCallback<Array<Uri>>?,
                                fileChooserParams: FileChooserParams?
                            ): Boolean {
                                if (filePathCallback == null) return false
                                // Cancel any previous unresolved callback so WebView never locks up
                                pendingFileCallback?.onReceiveValue(null)
                                pendingFileCallback = filePathCallback

                                val normalizedTypes = normalizeAcceptTypes(fileChooserParams?.acceptTypes)
                                val allowMultiple =
                                    fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                                val allowsAll = normalizedTypes.contains("*/*")
                                val allowsImage = allowsAll || normalizedTypes.any { it.startsWith("image/") }
                                val allowsVideo = allowsAll || normalizedTypes.any { it.startsWith("video/") }

                                if (fileChooserParams?.isCaptureEnabled == true) {
                                    mainHandler.post {
                                        if (allowsVideo && !allowsImage) {
                                            launchCameraCapture(CaptureKind.VIDEO)
                                        } else {
                                            launchCameraCapture(CaptureKind.PHOTO)
                                        }
                                    }
                                    return true
                                }

                                mainHandler.post {
                                    if (allowsImage || allowsVideo) {
                                        pendingChooserSheet = PendingFileRequest(
                                            acceptTypes = normalizedTypes,
                                            allowMultiple = allowMultiple,
                                            allowsImage = allowsImage,
                                            allowsVideo = allowsVideo
                                        )
                                    } else {
                                        launchDocumentPicker(normalizedTypes, allowMultiple)
                                    }
                                }
                                return true
                            }

                            override fun onPermissionRequest(request: PermissionRequest?) {
                                if (request == null) return
                                val originScheme = request.origin?.scheme?.lowercase()
                                if (originScheme != "https") {
                                    request.deny()
                                    return
                                }
                                mainHandler.post {
                                    pendingWebPermission?.deny()
                                    pendingWebPermission = request
                                }
                            }

                            override fun onPermissionRequestCanceled(request: PermissionRequest?) {
                                mainHandler.post {
                                    if (pendingWebPermission == request) {
                                        pendingWebPermission = null
                                    }
                                }
                            }

                            override fun onGeolocationPermissionsShowPrompt(
                                origin: String?,
                                callback: GeolocationPermissions.Callback?
                            ) {
                                if (origin.isNullOrBlank() || callback == null) return
                                if (!origin.startsWith("https://", ignoreCase = true)) {
                                    callback.invoke(origin, false, false)
                                    return
                                }
                                mainHandler.post {
                                    pendingGeoPermission?.let { it.callback.invoke(it.origin, false, false) }
                                    pendingGeoPermission = PendingGeoRequest(origin, callback)
                                }
                            }

                            override fun onGeolocationPermissionsHidePrompt() {
                                mainHandler.post {
                                    pendingGeoPermission = null
                                }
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

    // Chrome/Firefox-style File Upload Source Chooser Dialog
    pendingChooserSheet?.let { req ->
        AlertDialog(
            onDismissRequest = { finishFileCallback(null) },
            containerColor = ObsidianSurfaceElevated,
            title = {
                Text(
                    text = "Upload to Gemini",
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChooserOptionRow(
                        icon = Icons.Outlined.FolderOpen,
                        title = "Files & Documents",
                        subtitle = if (req.allowMultiple) "Pick one or more files from device or Drive" else "Pick a file from device or Drive",
                        onClick = {
                            pendingChooserSheet = null
                            launchDocumentPicker(req.acceptTypes, req.allowMultiple)
                        }
                    )
                    ChooserOptionRow(
                        icon = Icons.Outlined.PhotoLibrary,
                        title = "Photos & Media",
                        subtitle = "Choose from gallery or screenshots",
                        onClick = {
                            pendingChooserSheet = null
                            launchMediaPicker(req.allowMultiple, req.allowsImage, req.allowsVideo)
                        }
                    )
                    if (req.allowsImage) {
                        ChooserOptionRow(
                            icon = Icons.Outlined.CameraAlt,
                            title = "Take Photo",
                            subtitle = "Use camera (asks for permission if needed)",
                            onClick = {
                                pendingChooserSheet = null
                                launchCameraCapture(CaptureKind.PHOTO)
                            }
                        )
                    }
                    if (req.allowsVideo) {
                        ChooserOptionRow(
                            icon = Icons.Outlined.Videocam,
                            title = "Record Video",
                            subtitle = "Use camera & mic (asks for permission if needed)",
                            onClick = {
                                pendingChooserSheet = null
                                launchCameraCapture(CaptureKind.VIDEO)
                            }
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { finishFileCallback(null) }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    // Chrome/Firefox-style Site Permission Dialog (Camera, Microphone, Protected Media)
    pendingWebPermission?.let { req ->
        val host = req.origin?.host ?: "This site"
        val labels = req.resources.map {
            when (it) {
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> "Microphone"
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> "Camera"
                PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID -> "Protected media playback"
                PermissionRequest.RESOURCE_MIDI_SYSEX -> "MIDI devices"
                else -> it.substringAfterLast('.')
            }
        }
        AlertDialog(
            onDismissRequest = {
                req.deny()
                pendingWebPermission = null
            },
            containerColor = ObsidianSurfaceElevated,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "$host wants permission",
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "Allow access to: ${labels.joinToString(", ")}?",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingWebPermission = null
                        val runtimeNeeded = mutableListOf<String>()
                        if (req.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) {
                            runtimeNeeded.add(Manifest.permission.RECORD_AUDIO)
                        }
                        if (req.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) {
                            runtimeNeeded.add(Manifest.permission.CAMERA)
                        }
                        if (runtimeNeeded.isEmpty()) {
                            req.grant(req.resources)
                        } else {
                            requestPermissionsIfNeeded(runtimeNeeded) { grants ->
                                val allowedResources = req.resources.filter { res ->
                                    when (res) {
                                        PermissionRequest.RESOURCE_AUDIO_CAPTURE ->
                                            grants[Manifest.permission.RECORD_AUDIO] == true
                                        PermissionRequest.RESOURCE_VIDEO_CAPTURE ->
                                            grants[Manifest.permission.CAMERA] == true
                                        else -> true
                                    }
                                }.toTypedArray()
                                if (allowedResources.isNotEmpty()) {
                                    req.grant(allowedResources)
                                } else {
                                    req.deny()
                                    onMessage("Permission denied. Enable it anytime in Settings > Site & App Permissions.")
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Allow")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        req.deny()
                        pendingWebPermission = null
                    }
                ) {
                    Text("Block", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    // Chrome/Firefox-style Geolocation Permission Dialog
    pendingGeoPermission?.let { geo ->
        val host = Uri.parse(geo.origin).host ?: geo.origin
        AlertDialog(
            onDismissRequest = {
                geo.callback.invoke(geo.origin, false, false)
                pendingGeoPermission = null
            },
            containerColor = ObsidianSurfaceElevated,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "Allow location access?",
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "$host wants to know your device's location.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingGeoPermission = null
                        val perms = listOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                        requestPermissionsIfNeeded(perms) { grants ->
                            val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                                grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                            geo.callback.invoke(geo.origin, granted, false)
                            if (!granted) {
                                onMessage("Location permission denied.")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Allow")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        geo.callback.invoke(geo.origin, false, false)
                        pendingGeoPermission = null
                    }
                ) {
                    Text("Block", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun ChooserOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianHairline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun normalizeAcceptTypes(rawTypes: Array<String>?): Array<String> {
    if (rawTypes.isNullOrEmpty()) return arrayOf("*/*")
    val mimeMap = MimeTypeMap.getSingleton()
    val resolved = linkedSetOf<String>()
    rawTypes.forEach { entry ->
        entry.split(",").forEach { part ->
            val token = part.trim()
            if (token.isEmpty()) return@forEach
            when {
                token.startsWith(".") -> {
                    val ext = token.removePrefix(".").lowercase(Locale.US)
                    val mime = mimeMap.getMimeTypeFromExtension(ext)
                    resolved.add(mime ?: "*/*")
                }
                token.contains("/") -> resolved.add(token)
                else -> {
                    val mime = mimeMap.getMimeTypeFromExtension(token.lowercase(Locale.US))
                    resolved.add(mime ?: "*/*")
                }
            }
        }
    }
    return if (resolved.isEmpty()) arrayOf("*/*") else resolved.toTypedArray()
}

private fun createTempCaptureUri(context: Context, kind: CaptureKind): Uri {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val ext = if (kind == CaptureKind.VIDEO) "mp4" else "jpg"
    val prefix = if (kind == CaptureKind.VIDEO) "VID_" else "IMG_"
    val file = File(dir, "$prefix$stamp.$ext")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun parseFileChooserResult(
    resultCode: Int,
    data: Intent?,
    cameraFallbackUri: Uri?
): Array<Uri>? {
    if (resultCode != Activity.RESULT_OK) return null
    val clipData = data?.clipData
    if (clipData != null && clipData.itemCount > 0) {
        val uris = ArrayList<Uri>(clipData.itemCount)
        for (i in 0 until clipData.itemCount) {
            clipData.getItemAt(i).uri?.let { uris.add(it) }
        }
        return if (uris.isNotEmpty()) uris.toTypedArray() else null
    }
    data?.data?.let { return arrayOf(it) }
    cameraFallbackUri?.let { return arrayOf(it) }
    return null
}

private fun handleWebDownload(
    context: Context,
    url: String?,
    userAgent: String?,
    contentDisposition: String?,
    mimetype: String?,
    onMessage: (String) -> Unit
) {
    if (url.isNullOrBlank()) return
    if (url.startsWith("http://") || url.startsWith("https://")) {
        runCatching {
            val fileName = URLUtil.guessFileName(url, contentDisposition, mimetype)
            val req = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(fileName)
                setDescription("Downloading from Gemini")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                if (!userAgent.isNullOrBlank()) addRequestHeader("User-Agent", userAgent)
                CookieManager.getInstance().getCookie(url)?.let { addRequestHeader("Cookie", it) }
                if (!mimetype.isNullOrBlank()) setMimeType(mimetype)
            }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(req)
            onMessage("Downloading $fileName…")
        }.onFailure { err ->
            onMessage("Download failed: ${err.localizedMessage ?: "unknown error"}")
        }
    } else {
        onMessage("Inline blob/data downloads aren't supported directly here — copy or export via the Canvas drawer.")
    }
}
