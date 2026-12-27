package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SkillPresetDao {
    @Query("SELECT * FROM skill_presets ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<SkillPreset>>

    @Query("SELECT COUNT(*) FROM skill_presets")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<SkillPreset>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SkillPreset): Long

    @Update
    suspend fun update(item: SkillPreset)

    @Query("UPDATE skill_presets SET isArmedForAutoAttach = :armed, updatedAt = :now WHERE id = :id")
    suspend fun setArmed(id: Long, armed: Boolean, now: Long = System.currentTimeMillis())

    @Delete
    suspend fun delete(item: SkillPreset)
}

@Dao
interface ChatSnapshotDao {
    @Query("SELECT * FROM chat_snapshots ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ChatSnapshot>>

    @Query("SELECT * FROM chat_snapshots WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ChatSnapshot?

    @Query("SELECT * FROM chat_snapshots ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLatest(): ChatSnapshot?

    @Query("SELECT * FROM chat_messages WHERE snapshotId = :snapshotId ORDER BY orderIndex ASC")
    fun observeMessages(snapshotId: Long): Flow<List<ChatMessageRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: ChatSnapshot): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<ChatMessageRecord>)

    @Query("DELETE FROM chat_snapshots WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CanvasArtifactDao {
    @Query("SELECT * FROM canvas_artifacts ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<CanvasArtifact>>

    @Query("SELECT * FROM canvas_artifacts WHERE conversationKey = :conversationKey ORDER BY createdAt ASC")
    fun observeByConversation(conversationKey: String): Flow<List<CanvasArtifact>>

    @Query("SELECT * FROM canvas_artifacts WHERE snapshotId = :snapshotId ORDER BY createdAt ASC")
    fun observeBySnapshot(snapshotId: Long): Flow<List<CanvasArtifact>>

    @Query("SELECT * FROM canvas_artifacts WHERE fingerprint = :fingerprint AND conversationKey = :conversationKey LIMIT 1")
    suspend fun findByFingerprint(fingerprint: String, conversationKey: String): CanvasArtifact?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(artifact: CanvasArtifact): Long

    @Update
    suspend fun update(artifact: CanvasArtifact)

    @Query("UPDATE canvas_artifacts SET snapshotId = :snapshotId WHERE conversationKey = :conversationKey AND snapshotId IS NULL")
    suspend fun attachToSnapshot(conversationKey: String, snapshotId: Long)

    @Query("UPDATE canvas_artifacts SET isPinned = :pinned, updatedAt = :now WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, now: Long = System.currentTimeMillis())

    @Query("UPDATE canvas_artifacts SET sourceCode = :code, title = :title, isEdited = 1, updatedAt = :now WHERE id = :id")
    suspend fun updateCode(id: Long, title: String, code: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM canvas_artifacts WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface WebUiProfileDao {
    @Query("SELECT * FROM web_ui_profiles ORDER BY detectedAt DESC LIMIT 25")
    fun observeHistory(): Flow<List<WebUiProfile>>

    @Query("SELECT * FROM web_ui_profiles ORDER BY detectedAt DESC LIMIT 1")
    suspend fun getLatest(): WebUiProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: WebUiProfile): Long
}
