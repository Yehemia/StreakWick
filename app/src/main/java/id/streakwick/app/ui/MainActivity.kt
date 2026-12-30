package id.streakwick.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import id.streakwick.app.StreakWickApp
import id.streakwick.app.data.domain.TriggerSource
import id.streakwick.app.scheduler.StreakIntentContract
import id.streakwick.app.ui.navigation.PendingDeepLink
import id.streakwick.app.ui.navigation.StreakNavHost
import id.streakwick.app.ui.theme.StreakWickTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val pendingDeepLinkState = mutableStateOf<PendingDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLinkState.value = parseDeepLink(intent)

        val container = (application as StreakWickApp).container
        // Re-register active schedule on app launch in case an OEM cleaner dropped the alarm.
        lifecycleScope.launch(Dispatchers.IO) {
            container.alarmScheduler.resyncActiveSchedule()
        }
        setContent {
            StreakWickTheme {
                StreakNavHost(
                    container = container,
                    pendingDeepLink = pendingDeepLinkState.value,
                    onDeepLinkConsumed = { pendingDeepLinkState.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLinkState.value = parseDeepLink(intent)
    }

    private fun parseDeepLink(intent: Intent?): PendingDeepLink? {
        if (intent == null) return null
        return when (intent.action) {
            StreakIntentContract.ACTION_OPEN_LOGIN -> PendingDeepLink.OpenLogin
            StreakIntentContract.ACTION_OPEN_HISTORY -> {
                val runId = intent.getLongExtra(StreakIntentContract.EXTRA_RUN_LOG_ID, -1L)
                if (runId > 0L) PendingDeepLink.OpenHistory(runId) else null
            }
            StreakIntentContract.ACTION_OPEN_RUN_NOW -> {
                val sourceWire = intent.getStringExtra(StreakIntentContract.EXTRA_TRIGGER_SOURCE)
                    ?: TriggerSource.FALLBACK_WORKER.name
                PendingDeepLink.TriggerRunNow(TriggerSource.fromWire(sourceWire))
            }
            else -> null
        }
    }
}
