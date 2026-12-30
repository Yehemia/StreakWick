package id.streakwick.app.data.db.entity

import androidx.room.Embedded
import androidx.room.Relation

data class RunLogWithItems(
    @Embedded
    val runLog: RunLogEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "runLogId",
    )
    val items: List<RunLogItemEntity>,
)
