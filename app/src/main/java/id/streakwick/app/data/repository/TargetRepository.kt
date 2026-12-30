package id.streakwick.app.data.repository

import id.streakwick.app.data.backup.BackupImportMode
import id.streakwick.app.data.backup.BackupImportPlan
import id.streakwick.app.data.backup.BackupJsonManager
import id.streakwick.app.data.db.dao.TargetDao
import id.streakwick.app.data.db.entity.TargetEntity
import id.streakwick.app.data.domain.MessageMode
import id.streakwick.app.data.domain.TargetLimits
import id.streakwick.app.data.domain.TargetType
import id.streakwick.app.data.domain.UsernameNormalizer
import kotlinx.coroutines.flow.Flow
import java.time.OffsetDateTime
import java.util.UUID

sealed interface TargetMutationResult {
    data class Success(val target: TargetEntity) : TargetMutationResult
    data object InvalidUsername : TargetMutationResult
    data object InvalidGroupName : TargetMutationResult
    data object InvalidCustomMessage : TargetMutationResult
    data object DuplicateTarget : TargetMutationResult
    data object LimitReached : TargetMutationResult
}

class TargetRepository(
    private val targetDao: TargetDao,
    private val messagePoolRepository: MessagePoolRepository,
) {
    fun observeAll(): Flow<List<TargetEntity>> = targetDao.observeAll()

    suspend fun getAll(): List<TargetEntity> = targetDao.getAll()

    suspend fun getEnabled(): List<TargetEntity> = targetDao.getEnabled()

    suspend fun getById(id: String): TargetEntity? = targetDao.getById(id)

    suspend fun getByIds(ids: List<String>): List<TargetEntity> =
        if (ids.isEmpty()) emptyList() else targetDao.getByIds(ids)

    suspend fun addTarget(
        type: TargetType,
        rawUsername: String,
        rawDisplayName: String,
        messageMode: MessageMode,
        rawCustomMessage: String?,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): TargetMutationResult {
        if (targetDao.countAll() >= TargetLimits.HARD_MAX_TARGETS) {
            return TargetMutationResult.LimitReached
        }

        val validated = validateAndBuildFields(
            type = type,
            rawUsername = rawUsername,
            rawDisplayName = rawDisplayName,
            messageMode = messageMode,
            rawCustomMessage = rawCustomMessage,
        ) ?: return invalidReason(type, rawUsername, rawDisplayName, messageMode, rawCustomMessage)

        val existing = targetDao.getAll()
        if (hasDuplicate(existing, type, validated.username, validated.displayName, excludeId = null)) {
            return TargetMutationResult.DuplicateTarget
        }

        val nextOrder = targetDao.getMaxSortOrder() + 1
        val entity = TargetEntity(
            id = UUID.randomUUID().toString(),
            type = type.name,
            username = validated.username,
            displayName = validated.displayName,
            messageMode = messageMode.name,
            customMessage = validated.customMessage,
            sortOrder = nextOrder,
            isEnabled = true,
            createdAtEpochMs = nowEpochMs,
        )
        targetDao.insert(entity)
        return TargetMutationResult.Success(entity)
    }

    suspend fun updateTarget(
        existingTarget: TargetEntity,
        type: TargetType,
        rawUsername: String,
        rawDisplayName: String,
        messageMode: MessageMode,
        rawCustomMessage: String?,
    ): TargetMutationResult {
        val validated = validateAndBuildFields(
            type = type,
            rawUsername = rawUsername,
            rawDisplayName = rawDisplayName,
            messageMode = messageMode,
            rawCustomMessage = rawCustomMessage,
        ) ?: return invalidReason(type, rawUsername, rawDisplayName, messageMode, rawCustomMessage)

        val existing = targetDao.getAll()
        if (hasDuplicate(existing, type, validated.username, validated.displayName, excludeId = existingTarget.id)) {
            return TargetMutationResult.DuplicateTarget
        }

        val updated = existingTarget.copy(
            type = type.name,
            username = validated.username,
            displayName = validated.displayName,
            messageMode = messageMode.name,
            customMessage = validated.customMessage,
        )
        targetDao.update(updated)
        return TargetMutationResult.Success(updated)
    }

    suspend fun setEnabled(id: String, enabled: Boolean) {
        targetDao.setEnabled(id, enabled)
    }

    suspend fun deleteTarget(id: String) {
        targetDao.deleteById(id)
    }

    suspend fun recordSendSuccess(
        targetId: String,
        sentAtEpochMs: Long,
        localEpochDay: Long,
    ) {
        targetDao.recordSendSuccess(
            id = targetId,
            sentAtEpochMs = sentAtEpochMs,
            localEpochDay = localEpochDay,
        )
    }

    /**
     * Records a target failure and returns true if the target was automatically disabled
     * because it reached 3 consecutive USER_NOT_FOUND failures while auto-disable is enabled.
     */
    suspend fun recordSendFailure(
        targetId: String,
        countTowardConsecutiveFailures: Boolean,
        isUserNotFound: Boolean,
        autoDisableAfterThreeMisses: Boolean,
        errorNote: String?,
    ): Boolean {
        val current = targetDao.getById(targetId) ?: return false
        val nextFailures = if (countTowardConsecutiveFailures) {
            current.consecutiveFailures + 1
        } else {
            current.consecutiveFailures
        }
        val shouldDisable = autoDisableAfterThreeMisses && isUserNotFound && nextFailures >= 3
        targetDao.recordSendFailure(
            id = targetId,
            newConsecutiveFailures = nextFailures,
            errorNote = errorNote,
            shouldDisable = shouldDisable,
        )
        return shouldDisable
    }

    suspend fun exportBackupJson(exportedAt: OffsetDateTime = OffsetDateTime.now()): String {
        val targets = targetDao.getAll()
        val messages = messagePoolRepository.getAll()
        return BackupJsonManager.exportToJson(
            targets = targets,
            customMessages = messages,
            exportedAt = exportedAt,
        )
    }

    suspend fun importBackupJson(
        rawJson: String,
        mode: BackupImportMode,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): BackupImportPlan {
        val parsed = BackupJsonManager.parseFromJson(rawJson)
        val existingTargets = targetDao.getAll()
        val existingMessages = messagePoolRepository.getAll().filter { !it.isBuiltIn }
        val plan = BackupJsonManager.planImport(
            backup = parsed,
            existingTargets = existingTargets,
            existingCustomMessages = existingMessages,
            mode = mode,
            nowEpochMs = nowEpochMs,
        )

        when (mode) {
            BackupImportMode.MERGE_SKIP_EXISTING -> {
                targetDao.insertAll(plan.resultingTargets)
                messagePoolRepository.addCustomMessagesBulk(plan.newCustomMessages)
            }
            BackupImportMode.REPLACE_ALL -> {
                targetDao.replaceAll(plan.resultingTargets)
                messagePoolRepository.replaceCustomMessages(plan.newCustomMessages)
            }
        }
        return plan
    }

    private data class ValidatedFields(
        val username: String,
        val displayName: String,
        val customMessage: String?,
    )

    private fun validateAndBuildFields(
        type: TargetType,
        rawUsername: String,
        rawDisplayName: String,
        messageMode: MessageMode,
        rawCustomMessage: String?,
    ): ValidatedFields? {
        val username: String
        val displayName: String
        when (type) {
            TargetType.DM -> {
                username = UsernameNormalizer.normalizeUsername(rawUsername)
                if (!UsernameNormalizer.isValidUsername(username)) return null
                displayName = UsernameNormalizer.normalizeGroupName(rawDisplayName)
            }
            TargetType.GROUP -> {
                username = ""
                displayName = UsernameNormalizer.normalizeGroupName(rawDisplayName)
                if (displayName.isEmpty()) return null
            }
        }

        val cleanedCustom = rawCustomMessage?.trim()?.takeIf { it.isNotEmpty() }
        if (messageMode == MessageMode.CUSTOM) {
            if (cleanedCustom == null || cleanedCustom.length > TargetLimits.MAX_MESSAGE_LENGTH) {
                return null
            }
        }
        return ValidatedFields(
            username = username,
            displayName = displayName,
            customMessage = if (messageMode == MessageMode.CUSTOM) cleanedCustom else null,
        )
    }

    private fun invalidReason(
        type: TargetType,
        rawUsername: String,
        rawDisplayName: String,
        messageMode: MessageMode,
        rawCustomMessage: String?,
    ): TargetMutationResult {
        when (type) {
            TargetType.DM -> {
                val normalized = UsernameNormalizer.normalizeUsername(rawUsername)
                if (!UsernameNormalizer.isValidUsername(normalized)) {
                    return TargetMutationResult.InvalidUsername
                }
            }
            TargetType.GROUP -> {
                if (UsernameNormalizer.normalizeGroupName(rawDisplayName).isEmpty()) {
                    return TargetMutationResult.InvalidGroupName
                }
            }
        }
        if (messageMode == MessageMode.CUSTOM) {
            val cleaned = rawCustomMessage?.trim().orEmpty()
            if (cleaned.isEmpty() || cleaned.length > TargetLimits.MAX_MESSAGE_LENGTH) {
                return TargetMutationResult.InvalidCustomMessage
            }
        }
        return TargetMutationResult.InvalidUsername
    }

    private fun hasDuplicate(
        existing: List<TargetEntity>,
        type: TargetType,
        normalizedUsername: String,
        normalizedDisplayName: String,
        excludeId: String?,
    ): Boolean = existing.any { candidate ->
        if (candidate.id == excludeId) return@any false
        if (TargetType.fromWire(candidate.type) != type) return@any false
        when (type) {
            TargetType.DM -> UsernameNormalizer.normalizeUsername(candidate.username) == normalizedUsername
            TargetType.GROUP -> UsernameNormalizer.groupComparisonKey(candidate.displayName) ==
                UsernameNormalizer.groupComparisonKey(normalizedDisplayName)
        }
    }
}
