package id.streakwick.app.data.domain

import id.streakwick.app.data.db.entity.TargetEntity

enum class TargetType {
    DM,
    GROUP,
    ;

    companion object {
        fun fromWire(value: String): TargetType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DM
    }
}

enum class MessageMode {
    GLOBAL_RANDOM,
    CUSTOM,
    ;

    companion object {
        fun fromWire(value: String): MessageMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: GLOBAL_RANDOM
    }
}

enum class ChatPriorityOrder {
    MIXED,
    FRIENDS_FIRST,
    GROUPS_FIRST,
    ;

    companion object {
        fun fromWire(value: String): ChatPriorityOrder =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: MIXED
    }
}

enum class ScheduleMode {
    INTERVAL,
    FIXED_TIME,
    ;

    companion object {
        fun fromWire(value: String): ScheduleMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: INTERVAL
    }
}

enum class RunStatus {
    RUNNING,
    SUCCESS,
    PARTIAL,
    FAILED,
    OFFLINE,
    AUTH_REQUIRED,
    CAPTCHA_DETECTED,
    CANCELLED,
    TIMEOUT,
    ;

    companion object {
        fun fromWire(value: String): RunStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: FAILED
    }
}

enum class TriggerSource {
    SCHEDULED,
    MANUAL,
    RETRY_AUTO,
    RETRY_FAILED_ONLY,
    FALLBACK_WORKER,
    ;

    companion object {
        fun fromWire(value: String): TriggerSource =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: MANUAL
    }
}

enum class SessionIssueState {
    NONE,
    LOGGED_OUT,
    CAPTCHA_REQUIRED,
    ;

    companion object {
        fun fromWire(value: String): SessionIssueState =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NONE
    }
}

enum class TargetHealthLevel {
    OK,
    WARN,
    BAD,
}

fun TargetEntity.healthLevel(): TargetHealthLevel = when {
    consecutiveFailures <= 0 -> TargetHealthLevel.OK
    consecutiveFailures <= 2 -> TargetHealthLevel.WARN
    else -> TargetHealthLevel.BAD
}

fun TargetEntity.primaryLabel(): String = when (TargetType.fromWire(type)) {
    TargetType.DM -> displayName.ifBlank { "@$username" }
    TargetType.GROUP -> displayName
}

fun TargetEntity.logLabel(): String = when (TargetType.fromWire(type)) {
    TargetType.DM -> "@$username"
    TargetType.GROUP -> displayName
}

object TargetLimits {
    const val RECOMMENDED_ACTIVE_MAX = 25
    const val HARD_MAX_TARGETS = 50
    const val MAX_MESSAGE_LENGTH = 280
}
