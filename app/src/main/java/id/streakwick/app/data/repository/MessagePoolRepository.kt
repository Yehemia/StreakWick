package id.streakwick.app.data.repository

import android.content.Context
import id.streakwick.app.data.backup.SimpleJson
import id.streakwick.app.data.db.dao.MessageTemplateDao
import id.streakwick.app.data.db.entity.MessageTemplateEntity
import id.streakwick.app.data.domain.TargetLimits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.random.Random

class MessagePoolRepository(
    private val context: Context,
    private val dao: MessageTemplateDao,
) {
    private val seedMutex = Mutex()

    fun observeAll(): Flow<List<MessageTemplateEntity>> = dao.observeAll()

    suspend fun getAll(): List<MessageTemplateEntity> {
        ensureSeeded()
        return dao.getAll()
    }

    suspend fun ensureSeeded() {
        seedMutex.withLock {
            if (dao.countAll() > 0) return
            val defaults = loadDefaultSeedEntities()
            if (defaults.isNotEmpty()) {
                dao.insertAll(defaults)
            }
        }
    }

    suspend fun addCustomMessage(rawContent: String): Boolean {
        val cleaned = rawContent.trim()
        if (cleaned.isEmpty() || cleaned.length > TargetLimits.MAX_MESSAGE_LENGTH) return false
        dao.insert(
            MessageTemplateEntity(
                content = cleaned,
                isEnabled = true,
                isBuiltIn = false,
            ),
        )
        return true
    }

    suspend fun updateMessageContent(item: MessageTemplateEntity, rawContent: String): Boolean {
        val cleaned = rawContent.trim()
        if (cleaned.isEmpty() || cleaned.length > TargetLimits.MAX_MESSAGE_LENGTH) return false
        dao.update(item.copy(content = cleaned))
        return true
    }

    /**
     * Returns false when trying to disable the last active variation (PRD F-03).
     */
    suspend fun setEnabled(item: MessageTemplateEntity, enabled: Boolean): Boolean {
        if (!enabled && item.isEnabled && dao.countEnabled() <= 1) {
            return false
        }
        dao.setEnabled(item.id, enabled)
        return true
    }

    /**
     * Returns false when trying to delete the last active variation (PRD F-03).
     */
    suspend fun deleteMessage(item: MessageTemplateEntity): Boolean {
        if (item.isEnabled && dao.countEnabled() <= 1) {
            return false
        }
        dao.deleteById(item.id)
        return true
    }

    suspend fun restoreBuiltInDefaults() {
        val defaults = loadDefaultSeedEntities()
        if (defaults.isNotEmpty()) {
            dao.restoreBuiltIn(defaults)
        }
    }

    suspend fun getEnabledPoolShuffled(random: Random = Random.Default): List<String> {
        ensureSeeded()
        val enabled = dao.getEnabled().map { it.content }.toMutableList()
        if (enabled.isEmpty()) {
            val fallback = loadDefaultSeedMessages().toMutableList()
            fallback.shuffle(random)
            return fallback
        }
        enabled.shuffle(random)
        return enabled
    }

    suspend fun replaceCustomMessages(messages: List<String>) {
        dao.deleteCustom()
        addCustomMessagesBulk(messages)
    }

    suspend fun addCustomMessagesBulk(messages: List<String>) {
        val entities = messages
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.length <= TargetLimits.MAX_MESSAGE_LENGTH }
            .distinct()
            .map { MessageTemplateEntity(content = it, isEnabled = true, isBuiltIn = false) }
        if (entities.isNotEmpty()) {
            dao.insertAll(entities)
        }
    }

    private suspend fun loadDefaultSeedEntities(): List<MessageTemplateEntity> =
        loadDefaultSeedMessages().map { text ->
            MessageTemplateEntity(
                content = text,
                isEnabled = true,
                isBuiltIn = true,
            )
        }

    private suspend fun loadDefaultSeedMessages(): List<String> = withContext(Dispatchers.IO) {
        val json = context.assets.open(DEFAULT_SEED_ASSET_PATH).bufferedReader().use { it.readText() }
        SimpleJson.parseStringArray(json)
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.length <= TargetLimits.MAX_MESSAGE_LENGTH }
            .distinct()
    }

    companion object {
        const val DEFAULT_SEED_ASSET_PATH = "seed/default_messages_id.json"
    }
}
