package id.streakwick.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import id.streakwick.app.StreakWickApp
import id.streakwick.app.data.domain.TriggerSource
import id.streakwick.app.scheduler.StreakIntentContract

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != StreakIntentContract.ACTION_ALARM_TRIGGER) return
        val app = context.applicationContext as? StreakWickApp ?: return
        val sourceWire = intent.getStringExtra(StreakIntentContract.EXTRA_TRIGGER_SOURCE)
            ?: TriggerSource.SCHEDULED.name
        val triggerSource = TriggerSource.fromWire(sourceWire)

        app.container.scheduledRunLauncher.launchFromAlarm(
            context = context.applicationContext,
            triggerSource = triggerSource,
        )
    }
}
