package id.streakwick.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import id.streakwick.app.data.db.entity.TargetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TargetDao {

    @Query("SELECT * FROM targets ORDER BY sortOrder ASC, createdAtEpochMs ASC")
    fun observeAll(): Flow<List<TargetEntity>>

    @Query("SELECT * FROM targets ORDER BY sortOrder ASC, createdAtEpochMs ASC")
    suspend fun getAll(): List<TargetEntity>

    @Query("SELECT * FROM targets WHERE isEnabled = 1 ORDER BY sortOrder ASC, createdAtEpochMs ASC")
    suspend fun getEnabled(): List<TargetEntity>

    @Query("SELECT * FROM targets WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TargetEntity?

    @Query("SELECT * FROM targets WHERE id IN (:ids) ORDER BY sortOrder ASC, createdAtEpochMs ASC")
    suspend fun getByIds(ids: List<String>): List<TargetEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM targets")
    suspend fun getMaxSortOrder(): Int

    @Query("SELECT COUNT(*) FROM targets")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(target: TargetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(targets: List<TargetEntity>)

    @Update
    suspend fun update(target: TargetEntity)

    @Query("UPDATE targets SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query(
        """
        UPDATE targets
        SET consecutiveFailures = 0,
            totalSuccessCount = totalSuccessCount + 1,
            lastSentAtEpochMs = :sentAtEpochMs,
            lastSentLocalEpochDay = :localEpochDay,
            lastErrorNote = NULL
        WHERE id = :id
        """,
    )
    suspend fun recordSendSuccess(
        id: String,
        sentAtEpochMs: Long,
        localEpochDay: Long,
    )

    @Query(
        """
        UPDATE targets
        SET consecutiveFailures = :newConsecutiveFailures,
            totalFailureCount = totalFailureCount + 1,
            lastErrorNote = :errorNote,
            isEnabled = CASE WHEN :shouldDisable THEN 0 ELSE isEnabled END
        WHERE id = :id
        """,
    )
    suspend fun recordSendFailure(
        id: String,
        newConsecutiveFailures: Int,
        errorNote: String?,
        shouldDisable: Boolean,
    )

    @Query("DELETE FROM targets WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM targets")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(targets: List<TargetEntity>) {
        deleteAll()
        insertAll(targets)
    }
}
