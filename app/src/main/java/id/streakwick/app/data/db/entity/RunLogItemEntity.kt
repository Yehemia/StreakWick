package id.streakwick.app.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "run_log_items",
    foreignKeys = [
        ForeignKey(
            entity = RunLogEntity::class,
            parentColumns = ["id"],
            childColumns = ["runLogId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["runLogId"]),
        Index(value = ["targetId"]),
    ],
)
data class RunLogItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val runLogId: Long,
    val targetId: String,
    val targetLabel: String,
    val targetType: String,
    val messageSent: String?,
    val success: Boolean,
    val attemptsUsed: Int,
    val errorCode: String?,
    val errorMessage: String?,
    val timestampEpochMs: Long,
)
