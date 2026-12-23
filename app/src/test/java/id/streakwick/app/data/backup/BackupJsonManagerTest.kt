package id.streakwick.app.data.backup

import id.streakwick.app.data.db.entity.MessageTemplateEntity
import id.streakwick.app.data.db.entity.TargetEntity
import id.streakwick.app.data.domain.MessageMode
import id.streakwick.app.data.domain.TargetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime
import java.time.ZoneOffset

class BackupJsonManagerTest {

    @Test
    fun exportAndParseRoundTripsWithoutSessionFields() {
        val targets = listOf(
            TargetEntity(
                id = "t1",
                type = TargetType.DM.name,
                username = "budi.santoso",
                displayName = "Budi",
                messageMode = MessageMode.GLOBAL_RANDOM.name,
                customMessage = null,
                sortOrder = 0,
                isEnabled = true,
                createdAtEpochMs = 100L,
            ),
            TargetEntity(
                id = "t2",
                type = TargetType.GROUP.name,
                username = "",
                displayName = "Grup \"Tongkrongan\"",
                messageMode = MessageMode.CUSTOM.name,
                customMessage = "absen streak\ngrup",
                sortOrder = 1,
                isEnabled = false,
                createdAtEpochMs = 200L,
            ),
        )
        val messages = listOf(
            MessageTemplateEntity(id = 1, content = "bawaan", isEnabled = true, isBuiltIn = true),
            MessageTemplateEntity(id = 2, content = "pesan buatan sendiri", isEnabled = true, isBuiltIn = false),
        )

        val json = BackupJsonManager.exportToJson(
            targets = targets,
            customMessages = messages,
            exportedAt = OffsetDateTime.of(2026, 12, 22, 22, 0, 0, 0, ZoneOffset.ofHours(7)),
        )

        assertFalse(json.contains("sessionid"))
        assertFalse(json.contains("cookie"))

        val parsed = BackupJsonManager.parseFromJson(json)
        assertEquals(1, parsed.schemaVersion)
        assertEquals(BackupJsonManager.APP_ID, parsed.appId)
        assertEquals(2, parsed.targets.size)
        assertEquals("budi.santoso", parsed.targets[0].username)
        assertEquals("Grup \"Tongkrongan\"", parsed.targets[1].displayName)
        assertEquals("absen streak\ngrup", parsed.targets[1].customMessage)
        assertEquals(listOf("pesan buatan sendiri"), parsed.customMessagePool)
    }

    @Test
    fun mergeImportSkipsDuplicatesAndNormalizesUsernames() {
        val existing = listOf(
            TargetEntity(
                id = "old-1",
                type = TargetType.DM.name,
                username = "budi",
                displayName = "Budi",
                messageMode = MessageMode.GLOBAL_RANDOM.name,
                customMessage = null,
                sortOrder = 0,
                createdAtEpochMs = 100L,
            ),
            TargetEntity(
                id = "old-2",
                type = TargetType.GROUP.name,
                username = "",
                displayName = "Grup Kelas",
                messageMode = MessageMode.GLOBAL_RANDOM.name,
                customMessage = null,
                sortOrder = 1,
                createdAtEpochMs = 200L,
            ),
        )

        val rawJson = """
            {
              "schema_version": 1,
              "app_id": "id.streakwick.app",
              "targets": [
                {"type": "DM", "username": "@BUDI", "display_name": "Budi Duplikat", "message_mode": "GLOBAL_RANDOM", "sort_order": 0, "is_enabled": true},
                {"type": "DM", "username": "@Siti.A", "display_name": "Siti", "message_mode": "CUSTOM", "custom_message": "halo siti", "sort_order": 1, "is_enabled": true},
                {"type": "GROUP", "username": "", "display_name": "  grup   kelas ", "message_mode": "GLOBAL_RANDOM", "sort_order": 2, "is_enabled": true},
                {"type": "DM", "username": "bad user!", "display_name": "Invalid", "message_mode": "GLOBAL_RANDOM", "sort_order": 3, "is_enabled": true}
              ],
              "custom_message_pool": ["pagi baru", "halo"]
            }
        """.trimIndent()

        val parsed = BackupJsonManager.parseFromJson(rawJson)
        val plan = BackupJsonManager.planImport(
            backup = parsed,
            existingTargets = existing,
            existingCustomMessages = listOf(
                MessageTemplateEntity(id = 1, content = "Halo", isBuiltIn = false),
            ),
            mode = BackupImportMode.MERGE_SKIP_EXISTING,
            nowEpochMs = 999L,
            idGenerator = { "new-id" },
        )

        assertEquals(1, plan.importedTargetCount)
        assertEquals(2, plan.skippedDuplicateCount)
        assertEquals(1, plan.skippedInvalidCount)
        assertEquals(3, plan.resultingTargets.size)
        assertEquals("siti.a", plan.resultingTargets.last().username)
        assertEquals(listOf("pagi baru"), plan.newCustomMessages)
    }

    @Test
    fun replaceImportReplacesExistingListCleanly() {
        val existing = listOf(
            TargetEntity(
                id = "old-1",
                type = TargetType.DM.name,
                username = "lama",
                displayName = "Lama",
                messageMode = MessageMode.GLOBAL_RANDOM.name,
                customMessage = null,
                sortOrder = 0,
                createdAtEpochMs = 100L,
            ),
        )
        val rawJson = """
            {
              "schema_version": 1,
              "app_id": "id.streakwick.app",
              "targets": [
                {"type": "DM", "username": "@baru", "display_name": "Baru", "message_mode": "GLOBAL_RANDOM", "sort_order": 0, "is_enabled": true}
              ],
              "custom_message_pool": ["pesan baru"]
            }
        """.trimIndent()

        val parsed = BackupJsonManager.parseFromJson(rawJson)
        val plan = BackupJsonManager.planImport(
            backup = parsed,
            existingTargets = existing,
            existingCustomMessages = emptyList(),
            mode = BackupImportMode.REPLACE_ALL,
            nowEpochMs = 500L,
            idGenerator = { "id-baru" },
        )

        assertEquals(1, plan.importedTargetCount)
        assertEquals(listOf("baru"), plan.resultingTargets.map { it.username })
    }

    @Test(expected = BackupFormatException::class)
    fun rejectsWrongAppId() {
        BackupJsonManager.parseFromJson(
            """{"schema_version":1,"app_id":"com.other.app","targets":[]}""",
        )
    }

    @Test(expected = BackupFormatException::class)
    fun rejectsMalformedJson() {
        BackupJsonManager.parseFromJson("{not-valid-json")
    }

    @Test
    fun defaultSeedAssetContainsUniqueShortIndonesianMessages() {
        val seedFile = java.io.File("src/main/assets/seed/default_messages_id.json")
        assertTrue("Expected default seed file at ${seedFile.absolutePath}", seedFile.exists())
        val messages = SimpleJson.parseStringArray(seedFile.readText())
        assertTrue("Expected non-empty default seed list", messages.isNotEmpty())
        assertEquals(messages.size, messages.map { it.trim().lowercase() }.distinct().size)
        assertTrue(messages.all { it.isNotBlank() && it.length <= 280 })
    }
}
