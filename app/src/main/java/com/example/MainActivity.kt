package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.FullScreenCanvasDrawer
import com.example.ui.components.PasteCanvasDialog
import com.example.ui.components.SettingsSheet
import com.example.ui.screens.CanvasesScreen
import com.example.ui.screens.LiveContainerScreen
import com.example.ui.screens.OfflineScreen
import com.example.ui.screens.SkillsScreen
import com.example.ui.state.PrismTab
import com.example.ui.state.PrismViewModel
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PrismCanvasTheme

class MainActivity : ComponentActivity() {

    private val viewModel: PrismViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        handleIncomingShareIntent(intent)

        setContent {
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()
            val webUiHistory by viewModel.webUiHistory.collectAsStateWithLifecycle()
            val mirroredHex = if (preferences.mirrorWebAccentEnabled) {
                webUiHistory.firstOrNull()?.detectedAccentHex
            } else null

            PrismCanvasTheme(mirroredAccentHex = mirroredHex) {
                PrismAppHost(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND) {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                ?: intent.getStringExtra(Intent.EXTRA_HTML_TEXT)
            if (!sharedText.isNullOrBlank()) {
                viewModel.importPastedCanvas(sharedText)
            }
        }
    }
}

private data class NavMeta(
    val tab: PrismTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val navItems = listOf(
    NavMeta(PrismTab.LIVE, Icons.Rounded.Language, Icons.Outlined.Language),
    NavMeta(PrismTab.CANVASES, Icons.Rounded.Layers, Icons.Outlined.Layers),
    NavMeta(PrismTab.SKILLS, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavMeta(PrismTab.OFFLINE, Icons.Rounded.Archive, Icons.Outlined.Archive)
)

@Composable
private fun PrismAppHost(viewModel: PrismViewModel) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val skills by viewModel.skills.collectAsStateWithLifecycle()
    val allCanvases by viewModel.allCanvases.collectAsStateWithLifecycle()
    val liveCanvases by viewModel.liveCanvases.collectAsStateWithLifecycle()
    val snapshots by viewModel.snapshots.collectAsStateWithLifecycle()
    val webUiHistory by viewModel.webUiHistory.collectAsStateWithLifecycle()
    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val canvasDrawer by viewModel.canvasDrawer.collectAsStateWithLifecycle()
    val selectedSnapshot by viewModel.selectedSnapshot.collectAsStateWithLifecycle()
    val snapshotMessages by viewModel.selectedSnapshotMessages.collectAsStateWithLifecycle()
    val snapshotCanvases by viewModel.selectedSnapshotCanvases.collectAsStateWithLifecycle()
    val showSettings by viewModel.showSettingsSheet.collectAsStateWithLifecycle()
    val pasteInitialText by viewModel.pasteDialogInitialText.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back returns to Live tab when on a secondary tab without open detail/drawer
    if (selectedTab != PrismTab.LIVE && !canvasDrawer.isOpen && selectedSnapshot == null) {
        BackHandler { viewModel.selectTab(PrismTab.LIVE) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ObsidianVoid)) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.statusBars,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = ObsidianSurfaceElevated,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        actionColor = MaterialTheme.colorScheme.primary
                    )
                }
            },
            bottomBar = {
                if (!useRail && !canvasDrawer.isOpen) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navItems.forEach { item ->
                            val selected = selectedTab == item.tab
                            val badgeCount = when (item.tab) {
                                PrismTab.CANVASES -> liveCanvases.size
                                PrismTab.OFFLINE -> snapshots.size
                                else -> 0
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0 && item.tab == PrismTab.CANVASES) {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                ) {
                                                    Text(badgeCount.toString())
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.tab.label
                                        )
                                    }
                                },
                                label = { Text(item.tab.label, style = MaterialTheme.typography.labelMedium) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${item.tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !canvasDrawer.isOpen) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        navItems.forEach { item ->
                            val selected = selectedTab == item.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.tab.label
                                    )
                                },
                                label = { Text(item.tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("rail_${item.tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Keep Live WebView always mounted so tab switches never lose Gemini session
                    LiveContainerScreen(
                        isVisible = selectedTab == PrismTab.LIVE && !canvasDrawer.isOpen,
                        liveState = liveState,
                        preferences = preferences,
                        skills = skills,
                        liveCanvases = liveCanvases,
                        latestProfile = webUiHistory.firstOrNull(),
                        onAttachWebView = viewModel::attachWebView,
                        onDetachWebView = viewModel::detachWebView,
                        onUrlChanged = viewModel::onWebUrlChanged,
                        onProgressChanged = viewModel::onWebProgress,
                        onCanvasesDetected = viewModel::handleDetectedCanvases,
                        onOpenCanvasFromWeb = viewModel::handleOpenCanvasFromWeb,
                        onWebUiProfile = viewModel::handleWebUiProfile,
                        onOpenLiveCanvases = viewModel::openLiveCanvasesDrawer,
                        onToggleDisplayMode = viewModel::setCanvasDisplayMode,
                        onToggleAutoAttach = viewModel::setAutoAttachEnabled,
                        onInjectSkill = viewModel::injectSkillIntoComposer,
                        onReload = viewModel::reloadWebView,
                        onSnapshot = viewModel::captureOfflineSnapshot,
                        onOpenSettings = viewModel::openSettingsSheet,
                        onOpenPasteDialog = { viewModel.openPasteDialog("") },
                        onDismissAuthNotice = viewModel::dismissAuthNotice,
                        onMessage = viewModel::emitMessage,
                        modifier = Modifier.zIndex(if (selectedTab == PrismTab.LIVE) 1f else 0f)
                    )

                    if (selectedTab == PrismTab.CANVASES) {
                        CanvasesScreen(
                            canvases = allCanvases,
                            displayMode = preferences.canvasDisplayMode,
                            onOpenCanvas = viewModel::openCanvasDrawer,
                            onTogglePin = viewModel::toggleCanvasPinned,
                            onDelete = viewModel::deleteCanvas,
                            onOpenPasteDialog = { viewModel.openPasteDialog("") },
                            modifier = Modifier.zIndex(2f)
                        )
                    }

                    if (selectedTab == PrismTab.SKILLS) {
                        SkillsScreen(
                            skills = skills,
                            autoAttachGlobal = preferences.autoAttachSkillsEnabled,
                            onToggleGlobalAutoAttach = viewModel::setAutoAttachEnabled,
                            onToggleArmed = viewModel::toggleSkillArmed,
                            onInjectNow = viewModel::injectSkillIntoComposer,
                            onSaveSkill = viewModel::saveSkill,
                            onDeleteSkill = viewModel::deleteSkill,
                            modifier = Modifier.zIndex(2f)
                        )
                    }

                    if (selectedTab == PrismTab.OFFLINE) {
                        OfflineScreen(
                            snapshots = snapshots,
                            webUiHistory = webUiHistory,
                            selectedSnapshot = selectedSnapshot,
                            snapshotMessages = snapshotMessages,
                            snapshotCanvases = snapshotCanvases,
                            displayMode = preferences.canvasDisplayMode,
                            jsEnabled = preferences.safeModeJsEnabled,
                            defaultBackdrop = preferences.defaultCanvasBackdrop,
                            onOpenSnapshot = viewModel::openSnapshot,
                            onCloseSnapshot = viewModel::closeSnapshotDetail,
                            onDeleteSnapshot = viewModel::deleteSnapshot,
                            onOpenCanvas = viewModel::openCanvasDrawer,
                            onGoLive = { viewModel.selectTab(PrismTab.LIVE) },
                            modifier = Modifier.zIndex(2f)
                        )
                    }
                }
            }
        }

        // Full-Screen Canvas Drawer Overlay
        AnimatedVisibility(
            visible = canvasDrawer.isOpen,
            enter = fadeIn() + slideInVertically { it / 8 },
            exit = fadeOut() + slideOutVertically { it / 8 },
            modifier = Modifier.zIndex(10f)
        ) {
            FullScreenCanvasDrawer(
                drawerState = canvasDrawer,
                displayMode = preferences.canvasDisplayMode,
                defaultBackdrop = preferences.defaultCanvasBackdrop,
                defaultJsEnabled = preferences.safeModeJsEnabled,
                onSelectIndex = viewModel::selectDrawerIndex,
                onToggleDisplayMode = viewModel::setCanvasDisplayMode,
                onSaveEdit = viewModel::saveCanvasEdit,
                onTogglePin = viewModel::toggleCanvasPinned,
                onDelete = viewModel::deleteCanvas,
                onMessage = viewModel::emitMessage,
                onClose = viewModel::closeCanvasDrawer
            )
        }
    }

    if (showSettings) {
        SettingsSheet(
            preferences = preferences,
            latestProfile = webUiHistory.firstOrNull(),
            onSetDisplayMode = viewModel::setCanvasDisplayMode,
            onSetAutoAttach = viewModel::setAutoAttachEnabled,
            onSetAutoSnapshot = viewModel::setAutoSnapshotEnabled,
            onSetMirrorWebAccent = viewModel::setMirrorWebAccent,
            onSetSafeModeJs = viewModel::setSafeModeJs,
            onSetUserAgent = viewModel::setUserAgentProfile,
            onSetDefaultBackdrop = viewModel::setDefaultBackdrop,
            onDismiss = viewModel::closeSettingsSheet
        )
    }

    pasteInitialText?.let { initial ->
        PasteCanvasDialog(
            initialText = initial,
            onDismiss = viewModel::closePasteDialog,
            onImport = viewModel::importPastedCanvas
        )
    }
}
