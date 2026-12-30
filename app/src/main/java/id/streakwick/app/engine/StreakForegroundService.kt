package id.streakwick.app.engine

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import id.streakwick.app.StreakWickApp
import id.streakwick.app.data.db.entity.RunLogEntity
import id.streakwick.app.data.db.entity.RunLogItemEntity
import id.streakwick.app.data.db.entity.TargetEntity
import id.streakwick.app.data.domain.MessageMode
import id.streakwick.app.data.domain.RunStatus
import id.streakwick.app.data.domain.SessionIssueState
import id.streakwick.app.data.domain.TargetPrioritySorter
import id.streakwick.app.data.domain.TriggerSource
import id.streakwick.app.data.domain.logLabel
import id.streakwick.app.scheduler.RetryBudgetManager
import id.streakwick.app.scheduler.ScheduleCalculator
import id.streakwick.app.scheduler.StreakIntentContract
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import kotlin.random.Random

/**
 * Foreground service (type=dataSync) that executes daily TikTok streak sending via an off-screen
 * WebView, then tears down WebView, WakeLock, and itself cleanly (TDD 3.3, PRD F-05).
 */
class StreakForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var activeRunJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var activeWebViewRunner: OffScreenWebViewRunner? = null
    private var activeRunLogId: Long? = null
    private var activeLogBuffer: DiagnosticLogBuffer? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = applicationContext as? StreakWickApp
        if (app == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val container = app.container
        if (intent?.action == StreakIntentContract.ACTION_STOP_SERVICE_RUN) {
            container.runStateHolder.requestStop()
            activeRunJob?.cancel(CancellationException("Dihentikan oleh pengguna"))
            if (!container.runStateHolder.isRunning()) {
                stopForegroundAndSelf()
            }
            return START_NOT_STICKY
        }

        val initialNotif = container.notificationHelper.buildRunningNotification(
            currentIndex = 0,
            totalTargets = 0,
            currentTargetLabel = "",
        )
        startForegroundDataSync(initialNotif)

        // AC-07: atomic mutex rejects concurrent triggers without interrupting active run.
        if (!container.runStateHolder.tryAcquire()) {
            return START_NOT_STICKY
        }

        val triggerSource = TriggerSource.fromWire(
            intent?.getStringExtra(StreakIntentContract.EXTRA_TRIGGER_SOURCE)
                ?: TriggerSource.MANUAL.name,
        )
        val explicitTargetIds = intent?.getStringArrayListExtra(StreakIntentContract.EXTRA_TARGET_IDS)
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val forceSingle = intent?.getBooleanExtra(StreakIntentContract.EXTRA_FORCE_SEND_SINGLE, false) == true

        acquireWakeLock(RunTimeoutPolicy.calculateWakeLockTimeoutMs(RunTimeoutPolicy.MIN_SESSION_TIMEOUT_MS))

        activeRunJob = serviceScope.launch {
            try {
                val prefs = container.preferencesDataSource.getSnapshot()
                val queueCount = if (explicitTargetIds.isNotEmpty()) {
                    explicitTargetIds.size
                } else {
                    container.targetRepository.getEnabled().size
                }
                val sessionTimeoutMs = RunTimeoutPolicy.calculateSessionTimeoutMs(
                    targetCount = queueCount,
                    maxDelaySeconds = prefs.maxDelaySeconds,
                )
                releaseWakeLock()
                acquireWakeLock(RunTimeoutPolicy.calculateWakeLockTimeoutMs(sessionTimeoutMs))

                val finishedInTime = withTimeoutOrNull(sessionTimeoutMs) {
                    executeRun(
                        triggerSource = triggerSource,
                        explicitTargetIds = explicitTargetIds,
                        forceSingle = forceSingle,
                    )
                    true
                }
                if (finishedInTime == null) {
                    val timeoutMinutes = (sessionTimeoutMs / 60_000L).toInt()
                    val reason = "Koneksi lambat atau halaman macet. Batas waktu sesi $timeoutMinutes menit tercapai."
                    val aborted = abortAndCleanup(
                        status = RunStatus.TIMEOUT,
                        reason = reason,
                    )
                    if (aborted != null) {
                        val nextRetryMs = scheduleBadConnectionRetryOrRegular(
                            triggerSource = triggerSource,
                            nowEpochMs = System.currentTimeMillis(),
                            todayEpochDay = LocalDate.now().toEpochDay(),
                        )
                        container.notificationHelper.postBadConnectionNotification(
                            runLogId = aborted.id,
                            sentCount = aborted.sentCount,
                            totalEligible = aborted.totalEligible,
                            nextRetryEpochMs = nextRetryMs.nextRetryEpochMs,
                            retryAttempt = nextRetryMs.retryAttempt,
                            maxRetries = RetryBudgetManager.MAX_OFFLINE_RETRIES_PER_DAY,
                        )
                    }
                }
            } catch (_: CancellationException) {
                abortAndCleanup(
                    status = RunStatus.CANCELLED,
                    reason = "Pengiriman dihentikan oleh pengguna",
                )
            } catch (err: Exception) {
                abortAndCleanup(
                    status = RunStatus.FAILED,
                    reason = "Kesalahan layanan: ${err.message.orEmpty()}",
                )
            } finally {
                cleanupResources(container.runStateHolder)
                stopForegroundAndSelf()
            }
        }

        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Android 15+ FGS dataSync timeout compliance (TDD 3.3.4).
        val app = applicationContext as? StreakWickApp
        activeRunJob?.cancel(CancellationException("System FGS timeout"))
        serviceScope.launch {
            try {
                abortAndCleanup(
                    status = RunStatus.TIMEOUT,
                    reason = "Batas waktu layanan latar sistem tercapai",
                )
            } finally {
                if (app != null) {
                    cleanupResources(app.container.runStateHolder)
                }
                stopForegroundAndSelf()
            }
        }
    }

    override fun onDestroy() {
        // Safety net (TDD 3.3.5): never leave mutex, WakeLock, or WebView leaked on process kill.
        activeRunJob?.cancel()
        serviceScope.cancel()
        val runner = activeWebViewRunner
        activeWebViewRunner = null
        if (runner != null) {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                runner.destroyOnMainThread()
            } else {
                Handler(Looper.getMainLooper()).post { runner.destroyOnMainThread() }
            }
        }
        releaseWakeLock()
        (applicationContext as? StreakWickApp)?.container?.runStateHolder?.forceRelease()
        super.onDestroy()
    }

    private suspend fun executeRun(
        triggerSource: TriggerSource,
        explicitTargetIds: List<String>,
        forceSingle: Boolean,
    ) {
        val container = (applicationContext as StreakWickApp).container
        val prefs = container.preferencesDataSource.getSnapshot()
        val startedAtMs = System.currentTimeMillis()
        val todayEpochDay = LocalDate.now().toEpochDay()
        val logBuffer = DiagnosticLogBuffer()
        activeLogBuffer = logBuffer
        logBuffer.append("INFO", "Memulai run (${triggerSource.name})")

        val queuePlan = if (explicitTargetIds.isNotEmpty()) {
            val selected = container.targetRepository.getByIds(explicitTargetIds)
            TargetPrioritySorter.buildQueue(
                targets = selected,
                priorityOrder = prefs.chatPriorityOrder,
                todayLocalEpochDay = todayEpochDay,
                includeAlreadySent = forceSingle,
                enabledOnly = !forceSingle,
            )
        } else {
            val allTargets = container.targetRepository.getAll()
            TargetPrioritySorter.buildQueue(
                targets = allTargets,
                priorityOrder = prefs.chatPriorityOrder,
                todayLocalEpochDay = todayEpochDay,
                includeAlreadySent = false,
                enabledOnly = true,
            )
        }

        if (queuePlan.eligible.isEmpty()) {
            logBuffer.append(
                "INFO",
                "Tidak ada target yang perlu dikirim (dilewati hari ini: ${queuePlan.skippedAlreadySent.size})",
            )
            if (shouldRescheduleRegular(triggerSource, prefs.isScheduleActive)) {
                container.alarmScheduler.scheduleNextRegular()
            }
            return
        }

        // AC-02: check connectivity before initializing WebView.
        if (!container.networkChecker.isOnline()) {
            handleOfflineRun(
                triggerSource = triggerSource,
                startedAtMs = startedAtMs,
                todayEpochDay = todayEpochDay,
                totalEligible = queuePlan.eligible.size,
                skippedAlreadySent = queuePlan.skippedAlreadySent.size,
                logBuffer = logBuffer,
            )
            return
        }

        val runLogId = container.runLogRepository.startRunLog(
            triggerSource = triggerSource,
            startedAtEpochMs = startedAtMs,
            totalEligible = queuePlan.eligible.size,
            skippedAlreadySentCount = queuePlan.skippedAlreadySent.size,
        )
        activeRunLogId = runLogId

        val messagePool = container.messagePoolRepository.getEnabledPoolShuffled()
        val runner = OffScreenWebViewRunner(
            context = applicationContext,
            lockedUserAgent = prefs.lockedUserAgent,
            logBuffer = logBuffer,
        )
        activeWebViewRunner = runner

        when (val prepare = runner.prepareMessagesPage()) {
            PagePrepareResult.LoginRequired -> {
                container.sessionRepository.markSessionIssue(SessionIssueState.LOGGED_OUT)
                finalizeRunLog(
                    runLogId = runLogId,
                    triggerSource = triggerSource,
                    startedAtMs = startedAtMs,
                    status = RunStatus.AUTH_REQUIRED,
                    totalEligible = queuePlan.eligible.size,
                    sentCount = 0,
                    failedCount = queuePlan.eligible.size,
                    skippedAlreadySent = queuePlan.skippedAlreadySent.size,
                    summaryNote = "Sesi TikTok keluar saat membuka halaman pesan",
                    logBuffer = logBuffer,
                )
                container.notificationHelper.postAuthRequiredNotification()
                if (shouldRescheduleRegular(triggerSource, prefs.isScheduleActive)) {
                    container.alarmScheduler.scheduleNextRegular()
                }
                return
            }

            is PagePrepareResult.BadConnection -> {
                val finishedAtMs = System.currentTimeMillis()
                val retryInfo = scheduleBadConnectionRetryOrRegular(
                    triggerSource = triggerSource,
                    nowEpochMs = finishedAtMs,
                    todayEpochDay = todayEpochDay,
                )
                val note = if (retryInfo.nextRetryEpochMs != null) {
                    "${prepare.reason} Dicoba lagi +1 jam (${retryInfo.retryAttempt}/${RetryBudgetManager.MAX_OFFLINE_RETRIES_PER_DAY})."
                } else {
                    prepare.reason
                }
                finalizeRunLog(
                    runLogId = runLogId,
                    triggerSource = triggerSource,
                    startedAtMs = startedAtMs,
                    status = RunStatus.OFFLINE,
                    totalEligible = queuePlan.eligible.size,
                    sentCount = 0,
                    failedCount = 0,
                    skippedAlreadySent = queuePlan.skippedAlreadySent.size,
                    summaryNote = note,
                    logBuffer = logBuffer,
                    finishedAtMs = finishedAtMs,
                )
                container.notificationHelper.postBadConnectionNotification(
                    runLogId = runLogId,
                    sentCount = 0,
                    totalEligible = queuePlan.eligible.size,
                    nextRetryEpochMs = retryInfo.nextRetryEpochMs,
                    retryAttempt = retryInfo.retryAttempt,
                    maxRetries = RetryBudgetManager.MAX_OFFLINE_RETRIES_PER_DAY,
                )
                return
            }

            is PagePrepareResult.Failed -> {
                finalizeRunLog(
                    runLogId = runLogId,
                    triggerSource = triggerSource,
                    startedAtMs = startedAtMs,
                    status = RunStatus.FAILED,
                    totalEligible = queuePlan.eligible.size,
                    sentCount = 0,
                    failedCount = queuePlan.eligible.size,
                    skippedAlreadySent = queuePlan.skippedAlreadySent.size,
                    summaryNote = prepare.reason,
                    logBuffer = logBuffer,
                )
                container.notificationHelper.postResultNotification(
                    runLogId = runLogId,
                    summaryText = NotificationSummaryFormatter.formatRunResultSummary(
                        sentCount = 0,
                        totalEligible = queuePlan.eligible.size,
                        failedTargetLabels = queuePlan.eligible.map { it.logLabel() },
                    ),
                )
                if (shouldRescheduleRegular(triggerSource, prefs.isScheduleActive)) {
                    container.alarmScheduler.scheduleNextRegular()
                }
                return
            }

            PagePrepareResult.Ready -> {
                val identity = runner.detectLoggedInAccount()
                if (identity != null) {
                    container.sessionRepository.updateLoggedInAccount(
                        username = identity.username,
                        displayName = identity.displayName,
                    )
                    logBuffer.append("INFO", "Akun aktif: @${identity.username}")
                }
            }
        }

        var sentCount = 0
        var failedCount = 0
        var consecutiveNetworkFailures = 0
        var abortedDueToBadConnection = false
        val failedLabels = mutableListOf<String>()
        val autoDisabledLabels = mutableListOf<String>()
        var terminalOverrideStatus: RunStatus? = null
        var terminalOverrideNote: String? = null

        val targets = queuePlan.eligible
        for (index in targets.indices) {
            if (container.runStateHolder.isStopRequested()) {
                terminalOverrideStatus = RunStatus.CANCELLED
                terminalOverrideNote = "Pengiriman dihentikan oleh pengguna"
                break
            }

            // Detect mid-run network loss quickly instead of waiting for per-target retries.
            if (!container.networkChecker.isOnline()) {
                logBuffer.append("WARN", "Koneksi terputus di tengah pengiriman, menghentikan sisa antrean")
                abortedDueToBadConnection = true
                terminalOverrideStatus = if (sentCount > 0) RunStatus.PARTIAL else RunStatus.OFFLINE
                terminalOverrideNote = "Koneksi terputus di tengah pengiriman."
                break
            }

            val target = targets[index]
            val targetLabel = target.logLabel()
            container.runStateHolder.updateProgress(
                currentIndex = index + 1,
                totalTargets = targets.size,
                currentTargetLabel = targetLabel,
                sentCount = sentCount,
                failedCount = failedCount,
            )
            container.notificationHelper.updateRunningNotification(
                currentIndex = index + 1,
                totalTargets = targets.size,
                currentTargetLabel = targetLabel,
            )

            val messageText = pickMessageForTarget(target, messagePool, index)
            val attemptOutcome = sendWithInSessionRetries(
                runner = runner,
                target = target,
                messageText = messageText,
                logBuffer = logBuffer,
            )

            val result = attemptOutcome.result
            val itemTimestamp = System.currentTimeMillis()
            logBuffer.append(
                if (result.success) "INFO" else "WARN",
                "Hasil $targetLabel: ${if (result.success) "SUCCESS" else result.errorCode} (${result.detail})",
            )

            if (result.errorCode == ERROR_LOGIN_REQUIRED) {
                container.sessionRepository.markSessionIssue(SessionIssueState.LOGGED_OUT)
                container.notificationHelper.postAuthRequiredNotification()
                terminalOverrideStatus = RunStatus.AUTH_REQUIRED
                terminalOverrideNote = "Sesi TikTok keluar di tengah pengiriman"
                break
            }

            if (result.errorCode == ERROR_CAPTCHA_DETECTED) {
                container.sessionRepository.markSessionIssue(SessionIssueState.CAPTCHA_REQUIRED)
                container.notificationHelper.postCaptchaRequiredNotification()
                terminalOverrideStatus = RunStatus.CAPTCHA_DETECTED
                terminalOverrideNote = "Verifikasi CAPTCHA TikTok terdeteksi"
                break
            }

            container.runLogRepository.appendItem(
                RunLogItemEntity(
                    runLogId = runLogId,
                    targetId = target.id,
                    targetLabel = targetLabel,
                    targetType = target.type,
                    messageSent = messageText,
                    success = result.success,
                    attemptsUsed = attemptOutcome.attemptsUsed,
                    errorCode = result.errorCode,
                    errorMessage = if (result.success) null else result.detail.ifBlank { result.errorCode },
                    timestampEpochMs = itemTimestamp,
                ),
            )

            if (result.success) {
                sentCount++
                consecutiveNetworkFailures = 0
                container.targetRepository.recordSendSuccess(
                    targetId = target.id,
                    sentAtEpochMs = itemTimestamp,
                    localEpochDay = todayEpochDay,
                )
            } else {
                failedCount++
                failedLabels.add(targetLabel)
                val isNetworkError = RunTimeoutPolicy.isNetworkErrorCode(result.errorCode)
                if (isNetworkError) {
                    consecutiveNetworkFailures++
                } else {
                    consecutiveNetworkFailures = 0
                }
                val autoDisabled = container.targetRepository.recordSendFailure(
                    targetId = target.id,
                    countTowardConsecutiveFailures = !isNetworkError,
                    isUserNotFound = result.errorCode == ERROR_USER_NOT_FOUND,
                    autoDisableAfterThreeMisses = prefs.autoDisableAfterThreeMisses,
                    errorNote = result.detail.ifBlank { result.errorCode },
                )
                if (autoDisabled) {
                    autoDisabledLabels.add(targetLabel)
                }

                if (RunTimeoutPolicy.shouldBailOutForBadConnection(consecutiveNetworkFailures)) {
                    logBuffer.append(
                        "WARN",
                        "Dua target beruntun timeout/gagal jaringan, menghentikan sisa antrean (koneksi lambat)",
                    )
                    abortedDueToBadConnection = true
                    terminalOverrideStatus = if (sentCount > 0) RunStatus.PARTIAL else RunStatus.OFFLINE
                    terminalOverrideNote = "Koneksi lambat atau tidak stabil. Pengiriman dihentikan sementara."
                    break
                }
            }

            if (index < targets.lastIndex && !container.runStateHolder.isStopRequested()) {
                val minSec = prefs.minDelaySeconds
                val maxSec = prefs.maxDelaySeconds.coerceAtLeast(minSec)
                val delayMs = Random.nextInt(minSec, maxSec + 1) * 1_000L
                delay(delayMs)
            }
        }

        // Brief settle grace period before tearing down WebView so the last message network request flushes.
        if (sentCount > 0 && !container.runStateHolder.isStopRequested()) {
            delay(POST_RUN_SETTLE_MS)
        }

        val finalStatus = terminalOverrideStatus ?: when {
            failedCount == 0 && sentCount > 0 -> RunStatus.SUCCESS
            sentCount > 0 && failedCount > 0 -> RunStatus.PARTIAL
            else -> RunStatus.FAILED
        }
        val summaryNote = terminalOverrideNote ?: if (autoDisabledLabels.isNotEmpty()) {
            "Dinonaktifkan otomatis (3x tidak ditemukan): ${autoDisabledLabels.joinToString(", ")}"
        } else {
            null
        }

        val finishedAtMs = System.currentTimeMillis()
        if (abortedDueToBadConnection) {
            val retryInfo = scheduleBadConnectionRetryOrRegular(
                triggerSource = triggerSource,
                nowEpochMs = finishedAtMs,
                todayEpochDay = todayEpochDay,
            )
            val badConnNote = if (retryInfo.nextRetryEpochMs != null) {
                "${terminalOverrideNote.orEmpty()} Dicoba lagi +1 jam (${retryInfo.retryAttempt}/${RetryBudgetManager.MAX_OFFLINE_RETRIES_PER_DAY}).".trim()
            } else {
                terminalOverrideNote
            }
            finalizeRunLog(
                runLogId = runLogId,
                triggerSource = triggerSource,
                startedAtMs = startedAtMs,
                status = finalStatus,
                totalEligible = targets.size,
                sentCount = sentCount,
                failedCount = failedCount,
                skippedAlreadySent = queuePlan.skippedAlreadySent.size,
                summaryNote = badConnNote,
                logBuffer = logBuffer,
                finishedAtMs = finishedAtMs,
            )
            container.notificationHelper.postBadConnectionNotification(
                runLogId = runLogId,
                sentCount = sentCount,
                totalEligible = targets.size,
                nextRetryEpochMs = retryInfo.nextRetryEpochMs,
                retryAttempt = retryInfo.retryAttempt,
                maxRetries = RetryBudgetManager.MAX_OFFLINE_RETRIES_PER_DAY,
            )
            return
        }

        finalizeRunLog(
            runLogId = runLogId,
            triggerSource = triggerSource,
            startedAtMs = startedAtMs,
            status = finalStatus,
            totalEligible = targets.size,
            sentCount = sentCount,
            failedCount = failedCount,
            skippedAlreadySent = queuePlan.skippedAlreadySent.size,
            summaryNote = summaryNote,
            logBuffer = logBuffer,
            finishedAtMs = finishedAtMs,
        )

        if (triggerSource != TriggerSource.RETRY_FAILED_ONLY &&
            finalStatus != RunStatus.AUTH_REQUIRED &&
            finalStatus != RunStatus.CAPTCHA_DETECTED
        ) {
            container.preferencesDataSource.setLastCompletedRunEpochMs(finishedAtMs)
        }

        // Approved Option A: always schedule the next regular slot after completion (never
        // altering regular schedule on manual RETRY_FAILED_ONLY per PRD F-05).
        if (shouldRescheduleRegular(triggerSource, prefs.isScheduleActive)) {
            container.alarmScheduler.scheduleNextRegular(nowEpochMs = finishedAtMs)
        }

        if (finalStatus != RunStatus.AUTH_REQUIRED && finalStatus != RunStatus.CAPTCHA_DETECTED) {
            val summaryText = NotificationSummaryFormatter.formatRunResultSummary(
                sentCount = sentCount,
                totalEligible = targets.size,
                failedTargetLabels = failedLabels,
                autoDisabledLabels = autoDisabledLabels,
            )
            container.notificationHelper.postResultNotification(
                runLogId = runLogId,
                summaryText = summaryText,
            )
        }
    }

    private suspend fun handleOfflineRun(
        triggerSource: TriggerSource,
        startedAtMs: Long,
        todayEpochDay: Long,
        totalEligible: Int,
        skippedAlreadySent: Int,
        logBuffer: DiagnosticLogBuffer,
    ) {
        val container = (applicationContext as StreakWickApp).container
        val prefs = container.preferencesDataSource.getSnapshot()
        logBuffer.append("WARN", "Perangkat offline, melewati inisialisasi WebView")

        val runLogId = container.runLogRepository.startRunLog(
            triggerSource = triggerSource,
            startedAtEpochMs = startedAtMs,
            totalEligible = totalEligible,
            skippedAlreadySentCount = skippedAlreadySent,
        )
        activeRunLogId = runLogId

        val retryDecision = RetryBudgetManager.evaluateOfflineRetry(
            savedRetryEpochDay = prefs.retryEpochDay,
            savedRetryCountToday = prefs.retryCountToday,
            todayLocalEpochDay = todayEpochDay,
        )

        val nextRetryEpochMs = if (prefs.isScheduleActive && retryDecision.shouldScheduleRetry) {
            val retryAt = ScheduleCalculator.calculateOfflineRetryRun(startedAtMs)
            container.preferencesDataSource.updateRetryState(
                retryEpochDay = retryDecision.retryEpochDay,
                retryCountToday = retryDecision.nextRetryCountToday,
            )
            container.alarmScheduler.scheduleOfflineRetry(triggerEpochMs = retryAt, nowEpochMs = startedAtMs)
            retryAt
        } else {
            if (shouldRescheduleRegular(triggerSource, prefs.isScheduleActive)) {
                container.alarmScheduler.scheduleNextRegular(nowEpochMs = startedAtMs)
            }
            null
        }

        val note = if (nextRetryEpochMs != null) {
            "Tidak ada internet. Dijadwalkan ulang +1 jam (${retryDecision.nextRetryCountToday}/${RetryBudgetManager.MAX_OFFLINE_RETRIES_PER_DAY})"
        } else {
            "Tidak ada internet. Kuota coba ulang harian habis, kembali ke jadwal reguler"
        }

        finalizeRunLog(
            runLogId = runLogId,
            triggerSource = triggerSource,
            startedAtMs = startedAtMs,
            status = RunStatus.OFFLINE,
            totalEligible = totalEligible,
            sentCount = 0,
            failedCount = 0,
            skippedAlreadySent = skippedAlreadySent,
            summaryNote = note,
            logBuffer = logBuffer,
        )

        container.notificationHelper.postOfflineNotification(
            nextRetryEpochMs = nextRetryEpochMs,
            retryAttempt = retryDecision.nextRetryCountToday,
            maxRetries = RetryBudgetManager.MAX_OFFLINE_RETRIES_PER_DAY,
        )
    }

    private data class AttemptOutcome(
        val result: JsTargetResult,
        val attemptsUsed: Int,
    )

    private suspend fun sendWithInSessionRetries(
        runner: OffScreenWebViewRunner,
        target: TargetEntity,
        messageText: String,
        logBuffer: DiagnosticLogBuffer,
    ): AttemptOutcome {
        var lastResult = JsTargetResult(
            runToken = "",
            targetId = target.id,
            success = false,
            errorCode = "SCRIPT_ERROR",
            detail = "Belum dicoba",
            attempt = 1,
        )
        for (attempt in 1..MAX_IN_SESSION_ATTEMPTS) {
            lastResult = runner.sendToTarget(target = target, messageText = messageText)
            if (lastResult.success) {
                return AttemptOutcome(result = lastResult, attemptsUsed = attempt)
            }
            if (lastResult.errorCode in NON_RETRYABLE_ERROR_CODES) {
                return AttemptOutcome(result = lastResult, attemptsUsed = attempt)
            }
            if (attempt < MAX_IN_SESSION_ATTEMPTS) {
                logBuffer.append(
                    "WARN",
                    "Percobaan $attempt gagal untuk ${target.logLabel()} (${lastResult.errorCode}), coba ulang dalam 3 detik",
                )
                delay(IN_SESSION_RETRY_DELAY_MS)
            }
        }
        return AttemptOutcome(result = lastResult, attemptsUsed = MAX_IN_SESSION_ATTEMPTS)
    }

    private fun pickMessageForTarget(
        target: TargetEntity,
        shuffledPool: List<String>,
        index: Int,
    ): String {
        val custom = target.customMessage?.trim()
        if (MessageMode.fromWire(target.messageMode) == MessageMode.CUSTOM && !custom.isNullOrEmpty()) {
            return custom
        }
        if (shuffledPool.isEmpty()) return "streak"
        return shuffledPool[index % shuffledPool.size]
    }

    private suspend fun finalizeRunLog(
        runLogId: Long,
        triggerSource: TriggerSource,
        startedAtMs: Long,
        status: RunStatus,
        totalEligible: Int,
        sentCount: Int,
        failedCount: Int,
        skippedAlreadySent: Int,
        summaryNote: String?,
        logBuffer: DiagnosticLogBuffer,
        finishedAtMs: Long = System.currentTimeMillis(),
    ) {
        val container = (applicationContext as StreakWickApp).container
        container.runLogRepository.finishRunLog(
            RunLogEntity(
                id = runLogId,
                triggerSource = triggerSource.name,
                startedAtEpochMs = startedAtMs,
                finishedAtEpochMs = finishedAtMs,
                status = status.name,
                totalEligible = totalEligible,
                sentCount = sentCount,
                failedCount = failedCount,
                skippedAlreadySentCount = skippedAlreadySent,
                summaryNote = summaryNote,
                diagnosticLogText = logBuffer.snapshot(),
            ),
        )
        activeRunLogId = null
    }

    private data class RetryScheduleOutcome(
        val nextRetryEpochMs: Long?,
        val retryAttempt: Int,
    )

    private suspend fun scheduleBadConnectionRetryOrRegular(
        triggerSource: TriggerSource,
        nowEpochMs: Long,
        todayEpochDay: Long,
    ): RetryScheduleOutcome {
        val container = (applicationContext as StreakWickApp).container
        val prefs = container.preferencesDataSource.getSnapshot()
        val retryDecision = RetryBudgetManager.evaluateOfflineRetry(
            savedRetryEpochDay = prefs.retryEpochDay,
            savedRetryCountToday = prefs.retryCountToday,
            todayLocalEpochDay = todayEpochDay,
        )
        return if (prefs.isScheduleActive && retryDecision.shouldScheduleRetry) {
            val retryAt = ScheduleCalculator.calculateOfflineRetryRun(nowEpochMs)
            container.preferencesDataSource.updateRetryState(
                retryEpochDay = retryDecision.retryEpochDay,
                retryCountToday = retryDecision.nextRetryCountToday,
            )
            container.alarmScheduler.scheduleOfflineRetry(triggerEpochMs = retryAt, nowEpochMs = nowEpochMs)
            RetryScheduleOutcome(
                nextRetryEpochMs = retryAt,
                retryAttempt = retryDecision.nextRetryCountToday,
            )
        } else {
            if (shouldRescheduleRegular(triggerSource, prefs.isScheduleActive)) {
                container.alarmScheduler.scheduleNextRegular(nowEpochMs = nowEpochMs)
            }
            RetryScheduleOutcome(
                nextRetryEpochMs = null,
                retryAttempt = retryDecision.nextRetryCountToday,
            )
        }
    }

    private suspend fun abortAndCleanup(status: RunStatus, reason: String): RunLogEntity? {
        val runLogId = activeRunLogId ?: return null
        val app = applicationContext as? StreakWickApp ?: return null
        val existing = app.container.runLogRepository.getByIdWithItems(runLogId)?.runLog ?: return null
        if (existing.status != RunStatus.RUNNING.name) return null

        val logBuffer = activeLogBuffer
        logBuffer?.append("WARN", "Run dihentikan: $status ($reason)")
        val updated = existing.copy(
            finishedAtEpochMs = System.currentTimeMillis(),
            status = status.name,
            summaryNote = reason,
            diagnosticLogText = logBuffer?.snapshot() ?: existing.diagnosticLogText,
        )
        app.container.runLogRepository.finishRunLog(updated)
        activeRunLogId = null
        return updated
    }

    private suspend fun cleanupResources(runStateHolder: RunStateHolder) {
        val runner = activeWebViewRunner
        activeWebViewRunner = null
        runner?.destroy()
        releaseWakeLock()
        activeLogBuffer = null
        runStateHolder.release()
    }

    private fun startForegroundDataSync(notification: android.app.Notification) {
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NotificationChannels.NOTIF_ID_RUNNING,
            notification,
            serviceType,
        )
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireWakeLock(timeoutMs: Long) {
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        val lock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            WAKE_LOCK_TAG,
        ).apply {
            setReferenceCounted(false)
            acquire(timeoutMs)
        }
        wakeLock = lock
    }

    private fun releaseWakeLock() {
        val lock = wakeLock ?: return
        wakeLock = null
        if (lock.isHeld) {
            try {
                lock.release()
            } catch (_: RuntimeException) {
                // Already released by timeout.
            }
        }
    }

    private fun shouldRescheduleRegular(
        triggerSource: TriggerSource,
        isScheduleActive: Boolean,
    ): Boolean = isScheduleActive && triggerSource != TriggerSource.RETRY_FAILED_ONLY

    companion object {
        private const val WAKE_LOCK_TAG = "StreakWick:DailySendWakeLock"
        private const val MAX_IN_SESSION_ATTEMPTS = 3
        private const val IN_SESSION_RETRY_DELAY_MS = 3_000L
        private const val POST_RUN_SETTLE_MS = 2_000L

        private const val ERROR_LOGIN_REQUIRED = "LOGIN_REQUIRED"
        private const val ERROR_CAPTCHA_DETECTED = "CAPTCHA_DETECTED"
        private const val ERROR_USER_NOT_FOUND = "USER_NOT_FOUND"
        private const val ERROR_CHAT_LIST_EMPTY = "CHAT_LIST_EMPTY"

        private val NON_RETRYABLE_ERROR_CODES = setOf(
            ERROR_LOGIN_REQUIRED,
            ERROR_CAPTCHA_DETECTED,
            ERROR_USER_NOT_FOUND,
        )

        fun startRun(
            context: Context,
            triggerSource: TriggerSource,
            targetIds: List<String> = emptyList(),
            forceSingle: Boolean = false,
        ) {
            val intent = Intent(context, StreakForegroundService::class.java).apply {
                action = StreakIntentContract.ACTION_START_SERVICE_RUN
                putExtra(StreakIntentContract.EXTRA_TRIGGER_SOURCE, triggerSource.name)
                if (targetIds.isNotEmpty()) {
                    putStringArrayListExtra(StreakIntentContract.EXTRA_TARGET_IDS, ArrayList(targetIds))
                }
                putExtra(StreakIntentContract.EXTRA_FORCE_SEND_SINGLE, forceSingle)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun requestStop(context: Context) {
            val intent = Intent(context, StreakForegroundService::class.java).apply {
                action = StreakIntentContract.ACTION_STOP_SERVICE_RUN
            }
            context.startService(intent)
        }
    }
}
