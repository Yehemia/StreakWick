package id.streakwick.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import id.streakwick.app.data.db.entity.RunLogEntity
import id.streakwick.app.data.db.entity.RunLogItemEntity
import id.streakwick.app.data.db.entity.RunLogWithItems
import kotlinx.coroutines.flow.Flow

@Dao
interface RunLogDao {

    @Query("SELECT * FROM run_logs ORDER BY startedAtEpochMs DESC")
    fun observeAll(): Flow<List<RunLogEntity>>

    @Transaction
    @Query("SELECT * FROM run_logs ORDER BY startedAtEpochMs DESC LIMIT 1")
    fun observeLatestWithItems(): Flow<RunLogWithItems?>

    @Transaction
    @Query("SELECT * FROM run_logs WHERE id = :runLogId LIMIT 1")
    fun observeByIdWithItems(runLogId: Long): Flow<RunLogWithItems?>

    @Transaction
    @Query("SELECT * FROM run_logs WHERE id = :runLogId LIMIT 1")
    suspend fun getByIdWithItems(runLogId: Long): RunLogWithItems?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRunLog(runLog: RunLogEntity): Long

    @Update
    suspend fun updateRunLog(runLog: RunLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRunLogItem(item: RunLogItemEntity): Long

    @Query("DELETE FROM run_logs WHERE startedAtEpochMs < :cutoffEpochMs")
    suspend fun deleteOlderThan(cutoffEpochMs: Long)

    @Query(
        """
        DELETE FROM run_logs
        WHERE id NOT IN (
            SELECT id FROM run_logs ORDER BY startedAtEpochMs DESC LIMIT :maxEntries
        )
        """,
    )
    suspend fun deleteOutsideLatest(maxEntries: Int)

    @Transaction
    suspend fun pruneRetention(cutoffEpochMs: Long, maxEntries: Int) {
        deleteOlderThan(cutoffEpochMs)
        deleteOutsideLatest(maxEntries)
    }
}
