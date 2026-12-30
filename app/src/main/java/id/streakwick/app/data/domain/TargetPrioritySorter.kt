package id.streakwick.app.data.domain

import id.streakwick.app.data.db.entity.TargetEntity

data class TargetQueuePlan(
    val eligible: List<TargetEntity>,
    val skippedAlreadySent: List<TargetEntity>,
)

object TargetPrioritySorter {

    fun buildQueue(
        targets: List<TargetEntity>,
        priorityOrder: ChatPriorityOrder,
        todayLocalEpochDay: Long,
        includeAlreadySent: Boolean = false,
        enabledOnly: Boolean = true,
    ): TargetQueuePlan {
        val candidates = if (enabledOnly) {
            targets.filter { it.isEnabled }
        } else {
            targets
        }

        val sorted = sort(candidates, priorityOrder)
        if (includeAlreadySent) {
            return TargetQueuePlan(eligible = sorted, skippedAlreadySent = emptyList())
        }

        val (skipped, eligible) = sorted.partition { it.lastSentLocalEpochDay == todayLocalEpochDay }
        return TargetQueuePlan(eligible = eligible, skippedAlreadySent = skipped)
    }

    fun sort(
        targets: List<TargetEntity>,
        priorityOrder: ChatPriorityOrder,
    ): List<TargetEntity> {
        val baseComparator = compareBy<TargetEntity>(
            { it.sortOrder },
            { it.createdAtEpochMs },
            { it.id },
        )

        val comparator = when (priorityOrder) {
            ChatPriorityOrder.MIXED -> baseComparator
            ChatPriorityOrder.FRIENDS_FIRST -> compareBy<TargetEntity> {
                if (TargetType.fromWire(it.type) == TargetType.DM) 0 else 1
            }.then(baseComparator)
            ChatPriorityOrder.GROUPS_FIRST -> compareBy<TargetEntity> {
                if (TargetType.fromWire(it.type) == TargetType.GROUP) 0 else 1
            }.then(baseComparator)
        }

        return targets.sortedWith(comparator)
    }
}
