package id.streakwick.app.data.domain

import id.streakwick.app.data.db.entity.TargetEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class TargetPrioritySorterTest {

    private fun sampleTarget(
        id: String,
        type: TargetType,
        sortOrder: Int,
        enabled: Boolean = true,
        lastSentEpochDay: Long? = null,
    ) = TargetEntity(
        id = id,
        type = type.name,
        username = if (type == TargetType.DM) id else "",
        displayName = id,
        messageMode = MessageMode.GLOBAL_RANDOM.name,
        customMessage = null,
        sortOrder = sortOrder,
        isEnabled = enabled,
        lastSentLocalEpochDay = lastSentEpochDay,
        createdAtEpochMs = 1_000L + sortOrder,
    )

    @Test
    fun sortsStablyAcrossAllPriorityModes() {
        val list = listOf(
            sampleTarget("g1", TargetType.GROUP, sortOrder = 0),
            sampleTarget("d1", TargetType.DM, sortOrder = 1),
            sampleTarget("g2", TargetType.GROUP, sortOrder = 2),
            sampleTarget("d2", TargetType.DM, sortOrder = 3),
        )

        assertEquals(
            listOf("g1", "d1", "g2", "d2"),
            TargetPrioritySorter.sort(list, ChatPriorityOrder.MIXED).map { it.id },
        )
        assertEquals(
            listOf("d1", "d2", "g1", "g2"),
            TargetPrioritySorter.sort(list, ChatPriorityOrder.FRIENDS_FIRST).map { it.id },
        )
        assertEquals(
            listOf("g1", "g2", "d1", "d2"),
            TargetPrioritySorter.sort(list, ChatPriorityOrder.GROUPS_FIRST).map { it.id },
        )
    }

    @Test
    fun filtersDisabledAndSkipsTargetsAlreadySentToday() {
        val today = 20_500L
        val yesterday = today - 1L
        val list = listOf(
            sampleTarget("sentToday", TargetType.DM, sortOrder = 0, lastSentEpochDay = today),
            sampleTarget("sentYesterday", TargetType.DM, sortOrder = 1, lastSentEpochDay = yesterday),
            sampleTarget("neverSent", TargetType.GROUP, sortOrder = 2, lastSentEpochDay = null),
            sampleTarget("disabled", TargetType.DM, sortOrder = 3, enabled = false, lastSentEpochDay = null),
        )

        val plan = TargetPrioritySorter.buildQueue(
            targets = list,
            priorityOrder = ChatPriorityOrder.MIXED,
            todayLocalEpochDay = today,
        )

        assertEquals(listOf("sentYesterday", "neverSent"), plan.eligible.map { it.id })
        assertEquals(listOf("sentToday"), plan.skippedAlreadySent.map { it.id })
    }

    @Test
    fun includeAlreadySentBypassesDailySkipForForceSend() {
        val today = 20_500L
        val list = listOf(
            sampleTarget("sentToday", TargetType.DM, sortOrder = 0, lastSentEpochDay = today),
        )

        val plan = TargetPrioritySorter.buildQueue(
            targets = list,
            priorityOrder = ChatPriorityOrder.MIXED,
            todayLocalEpochDay = today,
            includeAlreadySent = true,
        )

        assertEquals(listOf("sentToday"), plan.eligible.map { it.id })
        assertEquals(emptyList<String>(), plan.skippedAlreadySent.map { it.id })
    }
}
