package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.local.CanvasArtifact
import com.example.data.local.CanvasBackdrop
import com.example.data.local.CanvasDisplayMode
import com.example.data.local.ChatMessageRecord
import com.example.data.local.ChatSnapshot
import com.example.data.local.WebUiProfile
import com.example.data.repository.CanvasParser
import com.example.ui.components.ArtifactTypeBadge
import com.example.ui.components.SandboxedCanvasWebView
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.SyncStatusDot
import com.example.ui.theme.ArchiveAmber
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SyncEmerald
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class OfflineFilter(val label: String) {
    ALL("All"), WITH_CANVASES("With Canvases"), UI_CHANGED("UI Changed")
}

@Composable
fun OfflineScreen(
    snapshots: List<ChatSnapshot>,
    webUiHistory: List<WebUiProfile>,
    selectedSnapshot: ChatSnapshot?,
    snapshotMessages: List<ChatMessageRecord>,
    snapshotCanvases: List<CanvasArtifact>,
    displayMode: CanvasDisplayMode,
    jsEnabled: Boolean,
    defaultBackdrop: CanvasBackdrop,
    onOpenSnapshot: (ChatSnapshot) -> Unit,
    onCloseSnapshot: () -> Unit,
    onDeleteSnapshot: (ChatSnapshot) -> Unit,
    onOpenCanvas: (CanvasArtifact, List<CanvasArtifact>) -> Unit,
    onGoLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectedSnapshot != null) {
        SnapshotDetailView(
            snapshot = selectedSnapshot,
            messages = snapshotMessages,
            canvases = snapshotCanvases,
            displayMode = displayMode,
            jsEnabled = jsEnabled,
            defaultBackdrop = defaultBackdrop,
            onBack = onCloseSnapshot,
            onOpenCanvas = onOpenCanvas,
            onDelete = { onDeleteSnapshot(selectedSnapshot) },
            modifier = modifier
        )
        return
    }

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(OfflineFilter.ALL) }

    val totalBytes = remember(snapshots) { snapshots.sumOf { it.mhtSizeBytes } }
    val filtered by remember(snapshots, query, filter) {
        derivedStateOf {
            snapshots.filter { snap ->
                val matchesFilter = when (filter) {
                    OfflineFilter.ALL -> true
                    OfflineFilter.WITH_CANVASES -> snap.canvasCount > 0
                    OfflineFilter.UI_CHANGED -> snap.uiChangedFromPrevious
                }
                val matchesQuery = query.isBlank() || snap.title.contains(query, ignoreCase = true)
                matchesFilter && matchesQuery
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Text(
                text = "Offline Archive",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "${snapshots.size} snapshots · ${CanvasParser.formatBytes(totalBytes)} local MHTML + chats",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Web UI Sync summary card
        webUiHistory.firstOrNull()?.let { latest ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianHairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        SyncStatusDot(
                            synced = true,
                            label = "Gemini UI v${latest.versionHash.take(6)} · ${latest.detectedTheme}"
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = latest.summaryNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${webUiHistory.size} logs",
                        style = MaterialTheme.typography.labelSmall,
                        color = SyncEmerald
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search saved chats…") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = ObsidianHairline,
                focusedContainerColor = ObsidianSurface,
                unfocusedContainerColor = ObsidianSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("offline_search_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OfflineFilter.entries.forEach { f ->
                val selected = filter == f
                FilterChip(
                    selected = selected,
                    onClick = { filter = f },
                    label = { Text(f.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                        containerColor = ObsidianSurfaceElevated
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

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                StudioEmptyState(
                    imageRes = R.drawable.img_empty_offline_1798357423943,
                    imageContentDescription = stringResource(R.string.cd_empty_offline),
                    title = if (snapshots.isEmpty()) "No offline snapshots yet" else "No matching snapshots",
                    message = "Tap the download icon in the Live tab to capture a full MHTML page archive plus clean extracted chat & interactive canvases.",
                    actionLabel = "Open Live Chat",
                    onAction = onGoLive
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { snapshot ->
                    SnapshotCard(
                        snapshot = snapshot,
                        onOpen = { onOpenSnapshot(snapshot) },
                        onDelete = { onDeleteSnapshot(snapshot) }
                    )
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun SnapshotCard(
    snapshot: ChatSnapshot,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val dateLabel = remember(snapshot.createdAt) {
        SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()).format(Date(snapshot.createdAt))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .testTag("snapshot_card_${snapshot.id}"),
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurfaceElevated,
        border = BorderStroke(1.dp, ObsidianHairline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = snapshot.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniStatPill(label = "${snapshot.messageCount} turns", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (snapshot.canvasCount > 0) {
                    MiniStatPill(label = "${snapshot.canvasCount} canvases", color = MaterialTheme.colorScheme.primary)
                }
                if (snapshot.mhtSizeBytes > 0) {
                    MiniStatPill(label = CanvasParser.formatBytes(snapshot.mhtSizeBytes), color = SyncEmerald)
                }
                if (snapshot.uiChangedFromPrevious) {
                    MiniStatPill(label = "UI updated", color = ArchiveAmber)
                }
            }
        }
    }
}

@Composable
private fun MiniStatPill(label: String, color: androidx.compose.ui.graphics.Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SnapshotDetailView(
    snapshot: ChatSnapshot,
    messages: List<ChatMessageRecord>,
    canvases: List<CanvasArtifact>,
    displayMode: CanvasDisplayMode,
    jsEnabled: Boolean,
    defaultBackdrop: CanvasBackdrop,
    onBack: () -> Unit,
    onOpenCanvas: (CanvasArtifact, List<CanvasArtifact>) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Reader", "Archive", "Canvases")
    val mhtFile = remember(snapshot.mhtFilePath) {
        snapshot.mhtFilePath.takeIf { it.isNotEmpty() }?.let { File(it) }?.takeIf { it.exists() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSurface)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("snapshot_back_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back to archive",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = snapshot.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Offline Preview · ${if (displayMode == CanvasDisplayMode.PREVIEW_ONLY) "Preview Only" else "Code & Preview"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SyncEmerald
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_item),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }

        SecondaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = ObsidianSurface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = {
                        Text(
                            text = if (idx == 2 && canvases.isNotEmpty()) "$title (${canvases.size})" else title,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                )
            }
        }

        HorizontalDivider(color = ObsidianHairline, thickness = 1.dp)

        when (selectedTab) {
            0 -> {
                // Fast native Obsidian Reader Mode
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            Text(
                                text = "Structured messages weren't available for this page layout. Switch to the Archive tab to view the saved full-page MHTML snapshot.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(messages, key = { it.id }) { msg ->
                            val isUser = msg.role == "USER"
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isUser) MaterialTheme.colorScheme.primaryContainer else ObsidianSurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else ObsidianHairline
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = if (isUser) "You" else "Gemini",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    val displayBody = if (displayMode == CanvasDisplayMode.PREVIEW_ONLY && msg.hasCanvas) {
                                        msg.contentText.replace(
                                            Regex("```(html|svg|htm)?[\\s\\S]*?```", RegexOption.IGNORE_CASE),
                                            "[Interactive canvas rendered below]"
                                        )
                                    } else msg.contentText
                                    Text(
                                        text = displayBody,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    if (canvases.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Extracted Canvases (${canvases.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        items(canvases, key = { it.id }) { artifact ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = ObsidianSurfaceElevated,
                                border = BorderStroke(1.dp, ObsidianHairline)
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            ArtifactTypeBadge(type = artifact.artifactType)
                                            Text(
                                                text = artifact.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { onOpenCanvas(artifact, canvases) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.OpenInFull,
                                                contentDescription = stringResource(R.string.cd_open_canvas),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    SandboxedCanvasWebView(
                                        artifactType = artifact.artifactType,
                                        sourceCode = artifact.sourceCode,
                                        backdrop = defaultBackdrop,
                                        jsEnabled = jsEnabled,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(220.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // Full-page MHTML Web Archive viewer
                if (mhtFile != null) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.apply {
                                    javaScriptEnabled = false
                                    allowFileAccess = true
                                    allowContentAccess = false
                                    loadWithOverviewMode = true
                                    useWideViewPort = true
                                    builtInZoomControls = true
                                    displayZoomControls = false
                                }
                                setBackgroundColor(android.graphics.Color.parseColor("#0A0D14"))
                                loadUrl("file://${mhtFile.absolutePath}")
                            }
                        }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Outlined.Archive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "MHTML archive file not available for this snapshot.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            else -> {
                // Canvases-only view
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (canvases.isEmpty()) {
                        item {
                            Text(
                                text = "No HTML or SVG canvases were detected in this snapshot.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(canvases, key = { it.id }) { artifact ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = ObsidianSurfaceElevated,
                                border = BorderStroke(1.dp, ObsidianHairline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onOpenCanvas(artifact, canvases) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Layers,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Column {
                                            Text(
                                                text = artifact.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            ArtifactTypeBadge(type = artifact.artifactType)
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Outlined.OpenInFull,
                                        contentDescription = stringResource(R.string.cd_open_canvas),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
