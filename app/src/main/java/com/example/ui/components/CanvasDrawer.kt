package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.CanvasArtifact
import com.example.data.local.CanvasBackdrop
import com.example.data.local.CanvasDisplayMode
import com.example.ui.state.CanvasDrawerState
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceBright
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid

@Composable
fun FullScreenCanvasDrawer(
    drawerState: CanvasDrawerState,
    displayMode: CanvasDisplayMode,
    defaultBackdrop: CanvasBackdrop,
    defaultJsEnabled: Boolean,
    onSelectIndex: (Int) -> Unit,
    onToggleDisplayMode: (CanvasDisplayMode) -> Unit,
    onSaveEdit: (CanvasArtifact, String, String) -> Unit,
    onTogglePin: (CanvasArtifact) -> Unit,
    onDelete: (CanvasArtifact) -> Unit,
    onMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    val artifact = drawerState.current ?: return
    val context = LocalContext.current

    BackHandler(onBack = onClose)

    var backdrop by remember(defaultBackdrop) { mutableStateOf(defaultBackdrop) }
    var jsEnabled by remember(defaultJsEnabled) { mutableStateOf(defaultJsEnabled) }
    var mobileViewport by remember { mutableStateOf(true) }
    var replayNonce by remember { mutableIntStateOf(0) }
    var showingCodePane by remember(displayMode) {
        mutableStateOf(displayMode == CanvasDisplayMode.CODE_AND_PREVIEW)
    }
    var draftTitle by remember(artifact.id) { mutableStateOf(artifact.title) }
    var draftCode by remember(artifact.id) { mutableStateOf(artifact.sourceCode) }

    LaunchedEffect(artifact.id, artifact.sourceCode) {
        draftTitle = artifact.title
        draftCode = artifact.sourceCode
    }

    val isSvg = artifact.artifactType.equals("SVG", ignoreCase = true)
    val mimeType = if (isSvg) "image/svg+xml" else "text/html"
    val fileExt = if (isSvg) "svg" else "html"

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(mimeType)
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(draftCode.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onMessage("Exported .$fileExt file")
            }.onFailure {
                onMessage("Export failed — please try again")
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("canvas_drawer"),
        color = ObsidianVoid
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSurface)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("canvas_drawer_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cd_close_drawer),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ArtifactTypeBadge(type = artifact.artifactType)
                        Text(
                            text = draftTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (drawerState.artifacts.size > 1) {
                        Text(
                            text = "Canvas ${drawerState.selectedIndex + 1} of ${drawerState.artifacts.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = { onTogglePin(artifact) },
                    modifier = Modifier.testTag("canvas_pin_button")
                ) {
                    Icon(
                        imageVector = if (artifact.isPinned) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (artifact.isPinned) "Unpin canvas" else "Pin canvas",
                        tint = if (artifact.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        val nextMode = if (displayMode == CanvasDisplayMode.PREVIEW_ONLY) {
                            CanvasDisplayMode.CODE_AND_PREVIEW
                        } else {
                            CanvasDisplayMode.PREVIEW_ONLY
                        }
                        onToggleDisplayMode(nextMode)
                        showingCodePane = (nextMode == CanvasDisplayMode.CODE_AND_PREVIEW)
                    },
                    modifier = Modifier.testTag("canvas_mode_toggle_button")
                ) {
                    Icon(
                        imageVector = if (showingCodePane) Icons.Outlined.Visibility else Icons.Outlined.Code,
                        contentDescription = if (showingCodePane) "Switch to Preview Only" else "Show Code & Preview",
                        tint = if (showingCodePane) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Multi-canvas switcher tabs when reply/chat contains >1 canvases
            if (drawerState.artifacts.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSurface)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    drawerState.artifacts.forEachIndexed { idx, item ->
                        val selected = idx == drawerState.selectedIndex
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectIndex(idx) },
                            label = {
                                Text(
                                    text = "${idx + 1}. ${item.title}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                                containerColor = ObsidianSurfaceElevated,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = ObsidianHairline,
                                selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            )
                        )
                    }
                }
            }

            // Preview-Only vs Code & Preview sub-tabs when Code mode is active
            if (showingCodePane) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSurfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Code & Preview",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSaveEdit(artifact, draftTitle, draftCode) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("save_canvas_code_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save & Run", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            HorizontalDivider(color = ObsidianHairline, thickness = 1.dp)

            // Main Canvas Workspace
            AnimatedContent(
                targetState = showingCodePane,
                label = "canvas_workspace_mode",
                modifier = Modifier.weight(1f)
            ) { showCode ->
                if (!showCode) {
                    // Clean full-bleed Preview Only mode (ChatGPT interactive style)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(ObsidianSurface)
                    ) {
                        SandboxedCanvasWebView(
                            artifactType = artifact.artifactType,
                            sourceCode = draftCode,
                            backdrop = backdrop,
                            jsEnabled = jsEnabled,
                            mobileViewport = mobileViewport,
                            replayNonce = replayNonce,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    // Stacked Live Preview + Editable Code Inspector
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.48f)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(ObsidianSurface)
                        ) {
                            SandboxedCanvasWebView(
                                artifactType = artifact.artifactType,
                                sourceCode = draftCode,
                                backdrop = backdrop,
                                jsEnabled = jsEnabled,
                                mobileViewport = mobileViewport,
                                replayNonce = replayNonce,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.52f)
                                .background(ObsidianSurface)
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = draftTitle,
                                onValueChange = { draftTitle = it },
                                label = { Text("Canvas title") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("canvas_title_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = ObsidianHairline,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            OutlinedTextField(
                                value = draftCode,
                                onValueChange = { draftCode = it },
                                label = { Text("${artifact.artifactType} source code") },
                                textStyle = TextStyle(
                                    fontFamily = JetBrainsMonoFont,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(240.dp)
                                    .testTag("canvas_code_editor"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = ObsidianHairline,
                                    focusedContainerColor = ObsidianVoid,
                                    unfocusedContainerColor = ObsidianVoid,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    }
                }
            }

            // Bottom Control Bar
            HorizontalDivider(color = ObsidianHairline, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSurface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = { replayNonce++ },
                    modifier = Modifier.testTag("canvas_replay_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.cd_replay_canvas),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(
                    onClick = {
                        backdrop = when (backdrop) {
                            CanvasBackdrop.OBSIDIAN -> CanvasBackdrop.LIGHT
                            CanvasBackdrop.LIGHT -> CanvasBackdrop.CHECKERBOARD
                            CanvasBackdrop.CHECKERBOARD -> CanvasBackdrop.OBSIDIAN
                        }
                        onMessage("Backdrop: ${backdrop.label}")
                    },
                    modifier = Modifier.testTag("canvas_backdrop_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = "Cycle backdrop (${backdrop.label})",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        mobileViewport = !mobileViewport
                        onMessage(if (mobileViewport) "Mobile viewport" else "Desktop viewport")
                    },
                    modifier = Modifier.testTag("canvas_viewport_button")
                ) {
                    Icon(
                        imageVector = if (mobileViewport) Icons.Outlined.PhoneAndroid else Icons.Outlined.DesktopWindows,
                        contentDescription = "Toggle viewport size",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        jsEnabled = !jsEnabled
                        onMessage(if (jsEnabled) "Interactive JS enabled" else "Static safe mode (JS off)")
                    },
                    modifier = Modifier.testTag("canvas_js_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Security,
                        contentDescription = if (jsEnabled) "Disable JS" else "Enable JS",
                        tint = if (jsEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        val slug = draftTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "prism_canvas" }
                        exportLauncher.launch("$slug.$fileExt")
                    },
                    modifier = Modifier.testTag("canvas_export_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = stringResource(R.string.cd_export_canvas),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, draftTitle)
                            putExtra(Intent.EXTRA_TEXT, draftCode)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share $draftTitle"))
                    },
                    modifier = Modifier.testTag("canvas_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.cd_share_canvas),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                IconButton(
                    onClick = { onDelete(artifact) },
                    modifier = Modifier.testTag("canvas_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
