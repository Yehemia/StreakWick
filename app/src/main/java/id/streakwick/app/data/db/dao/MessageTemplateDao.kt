package id.streakwick.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import id.streakwick.app.data.db.entity.MessageTemplateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageTemplateDao {

    @Query("SELECT * FROM message_templates ORDER BY isBuiltIn ASC, id ASC")
    fun observeAll(): Flow<List<MessageTemplateEntity>>

    @Query("SELECT * FROM message_templates ORDER BY isBuiltIn ASC, id ASC")
    suspend fun getAll(): List<MessageTemplateEntity>

    @Query("SELECT * FROM message_templates WHERE isEnabled = 1 ORDER BY id ASC")
    suspend fun getEnabled(): List<MessageTemplateEntity>

    @Query("SELECT COUNT(*) FROM message_templates")
    suspend fun countAll(): Int

    @Query("SELECT COUNT(*) FROM message_templates WHERE isEnabled = 1")
    suspend fun countEnabled(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(template: MessageTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(templates: List<MessageTemplateEntity>)

    @Update
    suspend fun update(template: MessageTemplateEntity)

    @Query("UPDATE message_templates SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM message_templates WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM message_templates WHERE isBuiltIn = 1")
    suspend fun deleteBuiltIn()

    @Query("DELETE FROM message_templates WHERE isBuiltIn = 0")
    suspend fun deleteCustom()

    @Transaction
    suspend fun restoreBuiltIn(defaultMessages: List<MessageTemplateEntity>) {
        deleteBuiltIn()
        insertAll(defaultMessages)
    }
}
