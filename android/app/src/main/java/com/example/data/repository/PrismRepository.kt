package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.CanvasArtifact
import com.example.data.local.ChatMessageRecord
import com.example.data.local.ChatSnapshot
import com.example.data.local.DefaultSkills
import com.example.data.local.SkillPreset
import com.example.data.local.WebUiProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class PrismRepository(
    private val context: Context,
    private val db: AppDatabase
) {
    private val skillDao = db.skillPresetDao()
    private val snapshotDao = db.chatSnapshotDao()
    private val canvasDao = db.canvasArtifactDao()
    private val webUiDao = db.webUiProfileDao()

    val skills: Flow<List<SkillPreset>> = skillDao.observeAll()
    val snapshots: Flow<List<ChatSnapshot>> = snapshotDao.observeAll()
    val canvases: Flow<List<CanvasArtifact>> = canvasDao.observeAll()
    val webUiHistory: Flow<List<WebUiProfile>> = webUiDao.observeHistory()

    fun observeCanvasesForConversation(conversationKey: String): Flow<List<CanvasArtifact>> =
        canvasDao.observeByConversation(conversationKey)

    fun observeCanvasesForSnapshot(snapshotId: Long): Flow<List<CanvasArtifact>> =
        canvasDao.observeBySnapshot(snapshotId)

    fun observeMessagesForSnapshot(snapshotId: Long): Flow<List<ChatMessageRecord>> =
        snapshotDao.observeMessages(snapshotId)

    suspend fun ensureBuiltInSkillsSeeded() = withContext(Dispatchers.IO) {
        if (skillDao.count() == 0) {
            skillDao.insertAll(DefaultSkills.builtInPresets)
        }
    }

    suspend fun upsertSkill(skill: SkillPreset): Long = withContext(Dispatchers.IO) {
        if (skill.id == 0L) {
            skillDao.insert(skill.copy(updatedAt = System.currentTimeMillis()))
        } else {
            skillDao.update(skill.copy(updatedAt = System.currentTimeMillis()))
            skill.id
        }
    }

    suspend fun setSkillArmed(id: Long, armed: Boolean) = withContext(Dispatchers.IO) {
        skillDao.setArmed(id, armed)
    }

    suspend fun deleteSkill(skill: SkillPreset) = withContext(Dispatchers.IO) {
        skillDao.delete(skill)
    }

    suspend fun upsertDetectedCanvas(
        conversationUrl: String,
        title: String,
        type: String,
        sourceCode: String
    ): CanvasArtifact = withContext(Dispatchers.IO) {
        val key = CanvasParser.conversationKeyFromUrl(conversationUrl)
        val normalizedType = if (type.equals("SVG", ignoreCase = true)) "SVG" else "HTML"
        val fp = CanvasParser.fingerprint(normalizedType, sourceCode)
        val existing = canvasDao.findByFingerprint(fp, key)
        if (existing != null) {
            existing
        } else {
            val entity = CanvasArtifact(
                conversationKey = key,
                fingerprint = fp,
                title = title.ifBlank { if (normalizedType == "SVG") "SVG Canvas" else "Interactive Canvas" }.take(60),
                artifactType = normalizedType,
                sourceCode = sourceCode
            )
            val id = canvasDao.insert(entity)
            entity.copy(id = id)
        }
    }

    suspend fun saveCustomCanvas(title: String, type: String, sourceCode: String, sourceTag: String = "manual://import"): CanvasArtifact {
        return upsertDetectedCanvas(
            conversationUrl = sourceTag,
            title = title,
            type = type,
            sourceCode = sourceCode
        )
    }

    suspend fun setCanvasPinned(id: Long, pinned: Boolean) = withContext(Dispatchers.IO) {
        canvasDao.setPinned(id, pinned)
    }

    suspend fun updateCanvasCode(id: Long, title: String, code: String) = withContext(Dispatchers.IO) {
        canvasDao.updateCode(id, title.ifBlank { "Untitled Canvas" }.take(60), code)
    }

    suspend fun deleteCanvas(id: Long) = withContext(Dispatchers.IO) {
        canvasDao.deleteById(id)
    }

    fun allocateSnapshotArchiveFile(title: String): File {
        val dir = File(context.filesDir, "snapshots").apply { mkdirs() }
        val slug = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(28).ifEmpty { "gemini_chat" }
        return File(dir, "${slug}_${System.currentTimeMillis()}.mht")
    }

    suspend fun saveChatSnapshot(
        title: String,
        sourceUrl: String,
        mhtPath: String,
        messages: List<Pair<String, String>>,
        extractedCanvases: List<ParsedCanvas>,
        webUiVersionHash: String,
        themePolarity: String,
        accentHex: String
    ): ChatSnapshot = withContext(Dispatchers.IO) {
        val mhtFile = File(mhtPath)
        val sizeBytes = if (mhtFile.exists()) mhtFile.length() else 0L
        val previous = snapshotDao.getLatest()
        val uiChanged = previous != null &&
            webUiVersionHash.isNotEmpty() &&
            previous.webUiVersionHash.isNotEmpty() &&
            previous.webUiVersionHash != webUiVersionHash

        val convKey = CanvasParser.conversationKeyFromUrl(sourceUrl)
        val snapshot = ChatSnapshot(
            title = title.ifBlank { "Gemini Chat Snapshot" }.take(72),
            sourceUrl = sourceUrl,
            mhtFilePath = if (mhtFile.exists()) mhtFile.absolutePath else "",
            mhtSizeBytes = sizeBytes,
            messageCount = messages.size,
            canvasCount = extractedCanvases.size,
            webUiVersionHash = webUiVersionHash,
            capturedThemePolarity = themePolarity,
            capturedAccentHex = accentHex,
            uiChangedFromPrevious = uiChanged
        )
        val snapshotId = snapshotDao.insertSnapshot(snapshot)

        if (messages.isNotEmpty()) {
            val records = messages.mapIndexed { idx, (role, text) ->
                ChatMessageRecord(
                    snapshotId = snapshotId,
                    orderIndex = idx,
                    role = role,
                    contentText = text,
                    hasCanvas = text.contains("```html", ignoreCase = true) ||
                        text.contains("```svg", ignoreCase = true) ||
                        text.contains("<svg", ignoreCase = true)
                )
            }
            snapshotDao.insertMessages(records)
        }

        canvasDao.attachToSnapshot(convKey, snapshotId)

        // Ensure extracted canvases from snapshot are persisted & linked
        extractedCanvases.forEach { parsed ->
            val fp = CanvasParser.fingerprint(parsed.type, parsed.code)
            val existing = canvasDao.findByFingerprint(fp, convKey)
            if (existing == null) {
                canvasDao.insert(
                    CanvasArtifact(
                        snapshotId = snapshotId,
                        conversationKey = convKey,
                        fingerprint = fp,
                        title = parsed.title,
                        artifactType = parsed.type,
                        sourceCode = parsed.code
                    )
                )
            } else if (existing.snapshotId == null) {
                canvasDao.update(existing.copy(snapshotId = snapshotId))
            }
        }

        snapshot.copy(id = snapshotId)
    }

    suspend fun deleteSnapshot(snapshot: ChatSnapshot) = withContext(Dispatchers.IO) {
        if (snapshot.mhtFilePath.isNotEmpty()) {
            runCatching { File(snapshot.mhtFilePath).delete() }
        }
        snapshotDao.deleteById(snapshot.id)
    }

    suspend fun recordWebUiProfile(
        versionHash: String,
        detectedTheme: String,
        detectedBgHex: String,
        detectedAccentHex: String,
        composerSelector: String,
        codeBlockSelector: String
    ): Pair<WebUiProfile, Boolean> = withContext(Dispatchers.IO) {
        val latest = webUiDao.getLatest()
        if (latest != null && latest.versionHash == versionHash) {
            return@withContext latest to false
        }
        val summary = if (latest == null) {
            "Initial Gemini web UI profile captured"
        } else {
            val diffs = buildList {
                if (latest.detectedTheme != detectedTheme) add("theme → $detectedTheme")
                if (latest.detectedAccentHex != detectedAccentHex) add("accent → $detectedAccentHex")
                if (latest.composerSelectorMatched != composerSelector) add("composer selector updated")
                if (latest.codeBlockSelectorMatched != codeBlockSelector) add("code selector updated")
                if (isEmpty()) add("layout stylesheet updated")
            }
            "Web UI changed: ${diffs.joinToString(", ")}"
        }
        val profile = WebUiProfile(
            versionHash = versionHash,
            detectedTheme = detectedTheme,
            detectedBgHex = detectedBgHex,
            detectedAccentHex = detectedAccentHex,
            composerSelectorMatched = composerSelector,
            codeBlockSelectorMatched = codeBlockSelector,
            summaryNote = summary
        )
        val id = webUiDao.insert(profile)
        profile.copy(id = id) to (latest != null)
    }
}
