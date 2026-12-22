package id.streakwick.app.scheduler

import android.content.Context
import android.content.Intent
import id.streakwick.app.data.domain.TriggerSource
import id.streakwick.app.ui.MainActivity

/**
 * Shared intent actions and extras used by alarms, fallback notifications,
 * foreground service, and MainActivity deep links.
 */
object StreakIntentContract {
    const val ACTION_ALARM_TRIGGER = "id.streakwick.app.action.ALARM_TRIGGER"
    const val ACTION_OPEN_RUN_NOW = "id.streakwick.app.action.OPEN_RUN_NOW"
    const val ACTION_OPEN_LOGIN = "id.streakwick.app.action.OPEN_LOGIN"
    const val ACTION_OPEN_HISTORY = "id.streakwick.app.action.OPEN_HISTORY"
    const val ACTION_START_SERVICE_RUN = "id.streakwick.app.action.START_SERVICE_RUN"
    const val ACTION_STOP_SERVICE_RUN = "id.streakwick.app.action.STOP_SERVICE_RUN"

    const val EXTRA_TRIGGER_SOURCE = "extra_trigger_source"
    const val EXTRA_TARGET_IDS = "extra_target_ids"
    const val EXTRA_FORCE_SEND_SINGLE = "extra_force_send_single"
    const val EXTRA_RUN_LOG_ID = "extra_run_log_id"

    fun createMainActivityIntent(
        context: Context,
        action: String? = null,
        triggerSource: TriggerSource? = null,
        runLogId: Long? = null,
    ): Intent = Intent(context, MainActivity::class.java).apply {
        if (action != null) {
            this.action = action
        }
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        if (triggerSource != null) {
            putExtra(EXTRA_TRIGGER_SOURCE, triggerSource.name)
        }
        if (runLogId != null) {
            putExtra(EXTRA_RUN_LOG_ID, runLogId)
        }
    }
}

/**
 * Decouples AlarmReceiver from StreakForegroundService until M3 wires the service implementation.
 */
fun interface ScheduledRunLauncher {
    fun launchFromAlarm(context: Context, triggerSource: TriggerSource)
}
