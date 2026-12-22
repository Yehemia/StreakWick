package id.streakwick.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import id.streakwick.app.StreakWickApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Re-registers the exact alarm (or fallback worker) after reboot, app update, or clock changes.
 * Hard rule (TDD 3.2): never calls startForegroundService() from BootReceiver.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in HANDLED_ACTIONS) return

        val app = context.applicationContext as? StreakWickApp ?: return
        val pendingResult = goAsync()
        val recalculateFromRules = action in TIME_CHANGE_ACTIONS

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.container.alarmScheduler.rescheduleAfterSystemEvent(
                    recalculateFromRules = recalculateFromRules,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"

        private val TIME_CHANGE_ACTIONS = setOf(
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )

        private val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            ACTION_QUICKBOOT_POWERON,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
