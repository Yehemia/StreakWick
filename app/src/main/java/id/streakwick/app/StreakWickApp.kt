package id.streakwick.app

import android.app.Application
import id.streakwick.app.di.AppContainer
import id.streakwick.app.engine.NotificationChannels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StreakWickApp : Application() {

    lateinit var container: AppContainer
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensureCreated(this)
        container = AppContainer(this)
        applicationScope.launch {
            container.messagePoolRepository.ensureSeeded()
        }
    }
}
