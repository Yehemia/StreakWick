package id.streakwick.app.di

import android.content.Context
import id.streakwick.app.data.db.StreakWickDatabase
import id.streakwick.app.data.preferences.AppPreferencesDataSource
import id.streakwick.app.data.repository.MessagePoolRepository
import id.streakwick.app.data.repository.RunLogRepository
import id.streakwick.app.data.repository.SessionRepository
import id.streakwick.app.data.repository.TargetRepository
import id.streakwick.app.engine.NotificationChannels
import id.streakwick.app.scheduler.AlarmScheduler
import id.streakwick.app.scheduler.ScheduledRunLauncher

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: StreakWickDatabase by lazy {
        StreakWickDatabase.build(appContext)
    }

    val preferencesDataSource: AppPreferencesDataSource by lazy {
        AppPreferencesDataSource(appContext)
    }

    val messagePoolRepository: MessagePoolRepository by lazy {
        MessagePoolRepository(
            context = appContext,
            dao = database.messageTemplateDao(),
        )
    }

    val targetRepository: TargetRepository by lazy {
        TargetRepository(
            targetDao = database.targetDao(),
            messagePoolRepository = messagePoolRepository,
        )
    }

    val runLogRepository: RunLogRepository by lazy {
        RunLogRepository(database.runLogDao())
    }

    val sessionRepository: SessionRepository by lazy {
        SessionRepository(preferencesDataSource)
    }

    val alarmScheduler: AlarmScheduler by lazy {
        AlarmScheduler(
            context = appContext,
            preferencesDataSource = preferencesDataSource,
        )
    }

    // M3 replaces this default launcher with StreakForegroundService startup.
    val scheduledRunLauncher: ScheduledRunLauncher by lazy {
        ScheduledRunLauncher { context, _ ->
            NotificationChannels.postFallbackRunPrompt(context)
        }
    }
}
