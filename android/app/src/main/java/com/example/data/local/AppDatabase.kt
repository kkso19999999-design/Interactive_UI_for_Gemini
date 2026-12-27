package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SkillPreset::class,
        ChatSnapshot::class,
        ChatMessageRecord::class,
        CanvasArtifact::class,
        WebUiProfile::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun skillPresetDao(): SkillPresetDao
    abstract fun chatSnapshotDao(): ChatSnapshotDao
    abstract fun canvasArtifactDao(): CanvasArtifactDao
    abstract fun webUiProfileDao(): WebUiProfileDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "prism_canvas.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
