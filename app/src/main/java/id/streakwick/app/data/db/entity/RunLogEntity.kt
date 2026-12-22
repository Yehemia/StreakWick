package id.streakwick.app.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "run_logs",
    indices = [
        Index(value = ["startedAtEpochMs"]),
        Index(value = ["status"]),
    ],
)
data class RunLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val triggerSource: String,
    val startedAtEpochMs: Long,
    val finishedAtEpochMs: Long? = null,
    val status: String,
    val totalEligible: Int = 0,
    val sentCount: Int = 0,
    val failedCount: Int = 0,
    val skippedAlreadySentCount: Int = 0,
    val summaryNote: String? = null,
    val diagnosticLogText: String? = null,
)
