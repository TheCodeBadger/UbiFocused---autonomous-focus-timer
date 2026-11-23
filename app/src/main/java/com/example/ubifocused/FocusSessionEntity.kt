package com.example.ubifocused

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room database entity representing a single recorded focus session in SQLite.
 */
@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = false)
    val id: Long,
    val timestamp: String,
    val durationSeconds: Int,
    val durationFormatted: String,
    val interruptions: Int,
    val triggerSummary: String
)