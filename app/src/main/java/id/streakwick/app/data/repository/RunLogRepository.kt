package id.streakwick.app.data.repository

import id.streakwick.app.data.db.dao.RunLogDao
import id.streakwick.app.data.db.entity.RunLogEntity
import id.streakwick.app.data.db.entity.RunLogItemEntity
import id.streakwick.app.data.db.entity.RunLogWithItems
import id.streakwick.app.data.domain.RunStatus
import id.streakwick.app.data.domain.TriggerSource
import kotlinx.coroutines.flow.Flow

class RunLogRepository(
    private val runLogDao: RunLogDao,
) {
    fun observeAll(): Flow<List<RunLogEntity>> = runLogDao.observeAll()

    fun observeLatestWithItems(): Flow<RunLogWithItems?> = runLogDao.observeLatestWithItems()

    fun observeByIdWithItems(runLogId: Long): Flow<RunLogWithItems?> =
        runLogDao.observeByIdWithItems(runLogId)

    suspend fun getByIdWithItems(runLogId: Long): RunLogWithItems? =
        runLogDao.getByIdWithItems(runLogId)

    suspend fun startRunLog(
        triggerSource: TriggerSource,
        startedAtEpochMs: Long,
        totalEligible: Int,
        skippedAlreadySentCount: Int,
    ): Long {
        val insertedId = runLogDao.insertRunLog(
            RunLogEntity(
                triggerSource = triggerSource.name,
                startedAtEpochMs = startedAtEpochMs,
                status = RunStatus.RUNNING.name,
                totalEligible = totalEligible,
                skippedAlreadySentCount = skippedAlreadySentCount,
            ),
        )
        val cutoffEpochMs = (startedAtEpochMs - RETENTION_WINDOW_MS).coerceAtLeast(0L)
        runLogDao.pruneRetention(
            cutoffEpochMs = cutoffEpochMs,
            maxEntries = MAX_RETAINED_RUN_LOGS,
        )
        return insertedId
    }

    suspend fun appendItem(item: RunLogItemEntity): Long = runLogDao.insertRunLogItem(item)

    suspend fun finishRunLog(runLog: RunLogEntity) {
        runLogDao.updateRunLog(runLog)
    }

    companion object {
        const val MAX_RETAINED_RUN_LOGS = 200
        const val RETENTION_DAYS = 60L
        const val RETENTION_WINDOW_MS = RETENTION_DAYS * 24L * 60L * 60L * 1000L
    }
}
