package id.streakwick.app.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "targets",
    indices = [
        Index(value = ["type", "username"]),
        Index(value = ["isEnabled", "sortOrder"]),
    ],
)
data class TargetEntity(
    @PrimaryKey
    val id: String,
    val type: String,
    val username: String,
    val displayName: String,
    val messageMode: String,
    val customMessage: String?,
    val sortOrder: Int,
    val isEnabled: Boolean = true,
    val consecutiveFailures: Int = 0,
    val totalSuccessCount: Int = 0,
    val totalFailureCount: Int = 0,
    val lastSentAtEpochMs: Long? = null,
    val lastSentLocalEpochDay: Long? = null,
    val lastErrorNote: String? = null,
    val createdAtEpochMs: Long,
)
