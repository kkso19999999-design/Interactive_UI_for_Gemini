package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.CanvasBackdrop
import com.example.data.local.CanvasDisplayMode
import com.example.data.local.PrismPreferences
import com.example.data.local.UserAgentProfile
import com.example.data.local.WebUiProfile
import com.example.ui.theme.ObsidianHairline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.SyncEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    preferences: PrismPreferences,
    latestProfile: WebUiProfile?,
    onSetDisplayMode: (CanvasDisplayMode) -> Unit,
    onSetAutoAttach: (Boolean) -> Unit,
    onSetAutoSnapshot: (Boolean) -> Unit,
    onSetMirrorWebAccent: (Boolean) -> Unit,
    onSetSafeModeJs: (Boolean) -> Unit,
    onSetUserAgent: (UserAgentProfile) -> Unit,
    onSetDefaultBackdrop: (CanvasBackdrop) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column {
                Text(
                    text = "Studio Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Configure how Gemini outputs, skills, and browser sessions behave.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Internal Canvas Display Mode Setting (Preview Only vs Code & Preview)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianHairline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Canvas Display Mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = preferences.canvasDisplayMode.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_display_mode_segmented")
                    ) {
                        CanvasDisplayMode.entries.forEachIndexed { index, mode ->
                            val selected = preferences.canvasDisplayMode == mode
                            SegmentedButton(
                                selected = selected,
                                onClick = { onSetDisplayMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = CanvasDisplayMode.entries.size
                                ),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    activeContentColor = MaterialTheme.colorScheme.primary,
                                    inactiveContainerColor = ObsidianSurface,
                                    inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    activeBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    inactiveBorderColor = ObsidianHairline
                                ),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Toggles group
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianHairline)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingToggleRow(
                        title = "Auto-attach armed skills",
                        subtitle = "Prepend active skill prompts on Send",
                        checked = preferences.autoAttachSkillsEnabled,
                        onCheckedChange = onSetAutoAttach,
                        testTag = "settings_auto_attach_switch"
                    )
                    HorizontalDivider(color = ObsidianHairline.copy(alpha = 0.6f))
                    SettingToggleRow(
                        title = "Auto-mirror Gemini web accent",
                        subtitle = "Adapt shell accent when Gemini updates UI",
                        checked = preferences.mirrorWebAccentEnabled,
                        onCheckedChange = onSetMirrorWebAccent,
                        testTag = "settings_mirror_accent_switch"
                    )
                    HorizontalDivider(color = ObsidianHairline.copy(alpha = 0.6f))
                    SettingToggleRow(
                        title = "Interactive JS in canvases",
                        subtitle = "Runs safely inside isolated sandbox WebView",
                        checked = preferences.safeModeJsEnabled,
                        onCheckedChange = onSetSafeModeJs,
                        testTag = "settings_js_sandbox_switch"
                    )
                    HorizontalDivider(color = ObsidianHairline.copy(alpha = 0.6f))
                    SettingToggleRow(
                        title = "Auto-snapshot on reply",
                        subtitle = "Keep offline archive updated automatically",
                        checked = preferences.autoSnapshotOnReply,
                        onCheckedChange = onSetAutoSnapshot,
                        testTag = "settings_auto_snapshot_switch"
                    )
                }
            }

            // Browser User-Agent compatibility switcher
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianHairline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Browser User-Agent",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Switch if Google prompts for a different browser mode during sign-in or layout testing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UserAgentProfile.entries.forEach { profile ->
                            val selected = preferences.userAgentProfile == profile
                            FilterChip(
                                selected = selected,
                                onClick = { onSetUserAgent(profile) },
                                label = { Text(profile.shortLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("ua_chip_${profile.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Default canvas backdrop
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianHairline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Default Canvas Backdrop",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CanvasBackdrop.entries.forEach { bg ->
                            FilterChip(
                                selected = preferences.defaultCanvasBackdrop == bg,
                                onClick = { onSetDefaultBackdrop(bg) },
                                label = { Text(bg.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }
                }
            }

            // Site & App Permissions (manage like Chrome/Firefox)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianHairline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Site & App Permissions",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Manage Camera, Microphone, Location, and File access just like Chrome or Firefox.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.testTag("settings_open_permissions_button")
                    ) {
                        Text("Manage")
                    }
                }
            }

            // Live Web UI Sync status summary
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianHairline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Gemini Web UI Sync",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        SyncStatusDot(
                            synced = latestProfile != null,
                            label = latestProfile?.versionHash?.take(6) ?: "Waiting"
                        )
                    }
                    Text(
                        text = latestProfile?.summaryNote ?: "Open the Live tab to fingerprint Gemini's current layout & theme tokens.",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (latestProfile != null) SyncEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (latestProfile != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Theme: ${latestProfile.detectedTheme}  •  Accent: ${latestProfile.detectedAccentHex}  •  Composer: ${latestProfile.composerSelectorMatched}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedTrackColor = ObsidianSurface
            )
        )
    }
}
