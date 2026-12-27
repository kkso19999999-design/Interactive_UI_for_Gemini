package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "skill_presets")
data class SkillPreset(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val shortChipLabel: String,
    val category: String, // "Multi-Canvas", "HTML", "SVG", "Data Viz", "Motion", "Custom"
    val instructionPrompt: String,
    val isArmedForAutoAttach: Boolean = false,
    val isBuiltIn: Boolean = false,
    val sortOrder: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_snapshots")
data class ChatSnapshot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val sourceUrl: String,
    val mhtFilePath: String,
    val mhtSizeBytes: Long = 0L,
    val messageCount: Int = 0,
    val canvasCount: Int = 0,
    val webUiVersionHash: String = "",
    val capturedThemePolarity: String = "dark",
    val capturedAccentHex: String = "#4FD1FF",
    val uiChangedFromPrevious: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatSnapshot::class,
            parentColumns = ["id"],
            childColumns = ["snapshotId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("snapshotId")]
)
data class ChatMessageRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val snapshotId: Long,
    val orderIndex: Int,
    val role: String, // "USER" or "MODEL"
    val contentText: String,
    val hasCanvas: Boolean = false
)

@Entity(
    tableName = "canvas_artifacts",
    foreignKeys = [
        ForeignKey(
            entity = ChatSnapshot::class,
            parentColumns = ["id"],
            childColumns = ["snapshotId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("snapshotId"), Index("fingerprint", unique = false)]
)
data class CanvasArtifact(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val snapshotId: Long? = null,
    val conversationKey: String,
    val fingerprint: String,
    val title: String,
    val artifactType: String, // "HTML" or "SVG"
    val sourceCode: String,
    val isPinned: Boolean = false,
    val isEdited: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "web_ui_profiles")
data class WebUiProfile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val versionHash: String,
    val detectedTheme: String,
    val detectedBgHex: String,
    val detectedAccentHex: String,
    val composerSelectorMatched: String,
    val codeBlockSelectorMatched: String,
    val summaryNote: String,
    val detectedAt: Long = System.currentTimeMillis()
)
