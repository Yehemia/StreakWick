package id.streakwick.app.data.backup

import id.streakwick.app.data.db.entity.MessageTemplateEntity
import id.streakwick.app.data.db.entity.TargetEntity
import id.streakwick.app.data.domain.MessageMode
import id.streakwick.app.data.domain.TargetLimits
import id.streakwick.app.data.domain.TargetType
import id.streakwick.app.data.domain.UsernameNormalizer
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

enum class BackupImportMode {
    MERGE_SKIP_EXISTING,
    REPLACE_ALL,
}

data class BackupTargetItem(
    val type: TargetType,
    val username: String,
    val displayName: String,
    val messageMode: MessageMode,
    val customMessage: String?,
    val sortOrder: Int,
    val isEnabled: Boolean,
)

data class ParsedBackup(
    val schemaVersion: Int,
    val exportedAtIso: String?,
    val appId: String,
    val targets: List<BackupTargetItem>,
    val customMessagePool: List<String>,
)

data class BackupImportPlan(
    val resultingTargets: List<TargetEntity>,
    val importedTargetCount: Int,
    val skippedDuplicateCount: Int,
    val skippedInvalidCount: Int,
    val skippedOverLimitCount: Int,
    val newCustomMessages: List<String>,
)

class BackupFormatException(message: String) : IllegalArgumentException(message)

object BackupJsonManager {
    const val CURRENT_SCHEMA_VERSION = 1
    const val APP_ID = "id.streakwick.app"

    fun exportToJson(
        targets: List<TargetEntity>,
        customMessages: List<MessageTemplateEntity>,
        exportedAt: OffsetDateTime = OffsetDateTime.now(),
    ): String {
        val targetObjects = targets
            .sortedWith(compareBy<TargetEntity>({ it.sortOrder }, { it.createdAtEpochMs }))
            .map { target ->
                val map = LinkedHashMap<String, Any?>()
                map["type"] = target.type
                map["username"] = target.username
                map["display_name"] = target.displayName
                map["message_mode"] = target.messageMode
                map["custom_message"] = target.customMessage
                map["sort_order"] = target.sortOrder
                map["is_enabled"] = target.isEnabled
                map
            }

        val customPool = customMessages
            .filter { !it.isBuiltIn }
            .map { it.content.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        val root = LinkedHashMap<String, Any?>()
        root["schema_version"] = CURRENT_SCHEMA_VERSION
        root["exported_at_iso"] = exportedAt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        root["app_id"] = APP_ID
        root["targets"] = targetObjects
        root["custom_message_pool"] = customPool

        return SimpleJson.stringify(root, prettyIndent = 2)
    }

    fun parseFromJson(rawJson: String): ParsedBackup {
        val root = try {
            SimpleJson.parseObject(rawJson)
        } catch (e: JsonParseException) {
            throw BackupFormatException("JSON tidak valid: ${e.message}")
        }

        val schemaVersion = (root["schema_version"] as? Number)?.toInt()
            ?: throw BackupFormatException("schema_version tidak ditemukan")
        if (schemaVersion != CURRENT_SCHEMA_VERSION) {
            throw BackupFormatException("Versi cadangan $schemaVersion tidak didukung")
        }

        val appId = root["app_id"] as? String
            ?: throw BackupFormatException("app_id tidak ditemukan")
        if (appId != APP_ID) {
            throw BackupFormatException("Berkas ini bukan cadangan StreakWick ($appId)")
        }

        val rawTargets = root["targets"] as? List<*>
            ?: throw BackupFormatException("Daftar targets tidak ditemukan")

        val parsedTargets = rawTargets.mapIndexed { index, rawItem ->
            val obj = rawItem as? Map<*, *>
                ?: throw BackupFormatException("Item target ke-${index + 1} tidak valid")
            val rawType = (obj["type"] as? String)?.uppercase()
                ?: throw BackupFormatException("Jenis target ke-${index + 1} tidak ditemukan")
            val type = when (rawType) {
                "DM" -> TargetType.DM
                "GROUP" -> TargetType.GROUP
                else -> throw BackupFormatException("Jenis target tidak dikenal: $rawType")
            }

            val rawUsername = (obj["username"] as? String).orEmpty()
            val rawDisplayName = (obj["display_name"] as? String).orEmpty()
            val normalizedUsername = if (type == TargetType.DM) {
                UsernameNormalizer.normalizeUsername(rawUsername)
            } else {
                ""
            }
            val normalizedDisplayName = UsernameNormalizer.normalizeGroupName(rawDisplayName)

            val rawMode = (obj["message_mode"] as? String)?.uppercase() ?: MessageMode.GLOBAL_RANDOM.name
            val messageMode = MessageMode.fromWire(rawMode)
            val customMessage = (obj["custom_message"] as? String)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.take(TargetLimits.MAX_MESSAGE_LENGTH)
            val effectiveMode = if (messageMode == MessageMode.CUSTOM && customMessage == null) {
                MessageMode.GLOBAL_RANDOM
            } else {
                messageMode
            }
            val sortOrder = (obj["sort_order"] as? Number)?.toInt() ?: index
            val isEnabled = obj["is_enabled"] as? Boolean ?: true

            BackupTargetItem(
                type = type,
                username = normalizedUsername,
                displayName = normalizedDisplayName,
                messageMode = effectiveMode,
                customMessage = customMessage,
                sortOrder = sortOrder,
                isEnabled = isEnabled,
            )
        }

        val rawMessages = root["custom_message_pool"]
        val parsedMessages = when (rawMessages) {
            null -> emptyList()
            is List<*> -> rawMessages
                .mapNotNull { it as? String }
                .map { it.trim() }
                .filter { it.isNotEmpty() && it.length <= TargetLimits.MAX_MESSAGE_LENGTH }
                .distinct()
            else -> throw BackupFormatException("custom_message_pool harus berupa array")
        }

        return ParsedBackup(
            schemaVersion = schemaVersion,
            exportedAtIso = root["exported_at_iso"] as? String,
            appId = appId,
            targets = parsedTargets,
            customMessagePool = parsedMessages,
        )
    }

    fun planImport(
        backup: ParsedBackup,
        existingTargets: List<TargetEntity>,
        existingCustomMessages: List<MessageTemplateEntity>,
        mode: BackupImportMode,
        nowEpochMs: Long,
        idGenerator: () -> String = { UUID.randomUUID().toString() },
    ): BackupImportPlan {
        val baseTargets = when (mode) {
            BackupImportMode.MERGE_SKIP_EXISTING -> existingTargets.toMutableList()
            BackupImportMode.REPLACE_ALL -> mutableListOf()
        }

        val seenKeys = baseTargets.map { targetDedupeKey(TargetType.fromWire(it.type), it.username, it.displayName) }
            .toMutableSet()

        var nextSortOrder = (baseTargets.maxOfOrNull { it.sortOrder } ?: -1) + 1
        var importedCount = 0
        var skippedDuplicateCount = 0
        var skippedInvalidCount = 0
        var skippedOverLimitCount = 0

        for (item in backup.targets.sortedBy { it.sortOrder }) {
            val isValid = when (item.type) {
                TargetType.DM -> UsernameNormalizer.isValidUsername(item.username)
                TargetType.GROUP -> item.displayName.isNotEmpty()
            }
            if (!isValid) {
                skippedInvalidCount++
                continue
            }

            val dedupeKey = targetDedupeKey(item.type, item.username, item.displayName)
            if (!seenKeys.add(dedupeKey)) {
                skippedDuplicateCount++
                continue
            }

            if (baseTargets.size >= TargetLimits.HARD_MAX_TARGETS) {
                skippedOverLimitCount++
                continue
            }

            baseTargets.add(
                TargetEntity(
                    id = idGenerator(),
                    type = item.type.name,
                    username = item.username,
                    displayName = item.displayName,
                    messageMode = item.messageMode.name,
                    customMessage = item.customMessage,
                    sortOrder = nextSortOrder++,
                    isEnabled = item.isEnabled,
                    createdAtEpochMs = nowEpochMs,
                ),
            )
            importedCount++
        }

        val existingMessageKeys = when (mode) {
            BackupImportMode.MERGE_SKIP_EXISTING -> existingCustomMessages.map { it.content.trim().lowercase() }.toSet()
            BackupImportMode.REPLACE_ALL -> emptySet()
        }
        val newCustomMessages = backup.customMessagePool.filter {
            it.trim().lowercase() !in existingMessageKeys
        }

        return BackupImportPlan(
            resultingTargets = baseTargets,
            importedTargetCount = importedCount,
            skippedDuplicateCount = skippedDuplicateCount,
            skippedInvalidCount = skippedInvalidCount,
            skippedOverLimitCount = skippedOverLimitCount,
            newCustomMessages = newCustomMessages,
        )
    }

    private fun targetDedupeKey(type: TargetType, username: String, displayName: String): String =
        when (type) {
            TargetType.DM -> "DM:${UsernameNormalizer.normalizeUsername(username)}"
            TargetType.GROUP -> "GROUP:${UsernameNormalizer.groupComparisonKey(displayName)}"
        }
}
