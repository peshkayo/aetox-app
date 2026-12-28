package com.detox.app.platform

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.detox.app.MainActivity
import com.detox.app.R
import com.detox.app.data.local.SettingsDataStore
import com.detox.app.domain.session.remainingSeconds
import com.detox.app.domain.session.formatCountdown
import com.detox.app.domain.session.AppState
import com.detox.app.domain.session.SessionCoordinator
import com.detox.app.widget.DetoxWidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground service that keeps the active-session countdown honest while
 * Δetox is in the background:
 *  - refreshes the notification every second;
 *  - calls [SessionCoordinator.expireIfNeeded] so an expired session flips
 *    to cooldown even if no UI is alive;
 *  - when the session ends while a controlled app is in front, brings Δetox
 *    back to the foreground (allowed because this is a foreground service).
 */
@AndroidEntryPoint
class SessionForegroundService : Service() {

    @Inject lateinit var coordinator: SessionCoordinator
    @Inject lateinit var settings: SettingsDataStore

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var ticker: Job? = null
    private var wasActive = false
    private var observer: Job? = null
    private var alertedSessionId: Long? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        startForeground(
            NOTIFICATION_ID,
            buildNotification(getString(R.string.session_title), CHANNEL_ID, ongoing = true),
        )
        if (observer?.isActive != true) observer = scope.launch {
            coordinator.snapshot.collectLatest { snap ->
                val active = snap.state == AppState.ActiveSession && snap.activeSession != null
                when {
                    active -> {
                        wasActive = true
                        if (ticker?.isActive != true) ticker = launch { tickLoop() }
                    }
                    else -> {
                        ticker?.cancel()
                        ticker = null
                        cancelEndingAlert()
                        if (wasActive) {
                            wasActive = false
                            // Session just ended (expiry or manual stop): pull the
                            // user back to Δetox so the controlled app loses focus.
                            bringToFront()
                        }
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }
            }
        }
        return START_STICKY
    }

    private suspend fun tickLoop() {
        while (true) {
            coordinator.expireIfNeeded()
            val snap = coordinator.snapshot.value
            val remaining = snap.activeSession
                ?.remainingMs(android.os.SystemClock.elapsedRealtime())
            if (remaining == null || snap.state != AppState.ActiveSession) break
            updateTimerNotification(formatRemaining(remaining))
            DetoxWidgetUpdater.update(this, snap)
            snap.activeSession?.let { maybeShowEndingAlert(it.sessionId, remaining) }
            delay(1000)
        }
    }

    /** Silent ongoing countdown — lives in the shade for the whole session. */
    private fun updateTimerNotification(remaining: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(remaining, CHANNEL_ID, ongoing = true))
    }

    /** Heads-up warning is optional and posted once per active service session. */
    private suspend fun maybeShowEndingAlert(sessionId: Long, remainingMs: Long) {
        val timers = settings.timerSettings.first()
        if (timers.endingWarningSeconds == 0) {
            cancelEndingAlert()
            return
        }
        if (alertedSessionId == sessionId || !timers.shouldWarn(remainingMs)) return
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(
            ALERT_NOTIFICATION_ID,
            NotificationCompat.Builder(this, CHANNEL_ENDING)
                .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                .setContentTitle(getString(R.string.session_ending_title))
                .setContentText(getString(R.string.session_remaining, formatRemaining(remainingMs)))
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .setContentIntent(contentIntent())
                .build(),
        )
        alertedSessionId = sessionId
    }

    override fun onDestroy() {
        scope.cancel()
        cancelEndingAlert()
        super.onDestroy()
    }

    private fun cancelEndingAlert() {
        getSystemService(NotificationManager::class.java).cancel(ALERT_NOTIFICATION_ID)
    }

    /** Bring Δetox to the front — the controlled app goes to background. */
    private fun bringToFront() {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
        )
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Сессия Δetox", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ENDING, "Сессия Δetox — заканчивается",
                NotificationManager.IMPORTANCE_HIGH)
        )
    }

    private fun contentIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun buildNotification(text: String, channel: String, ongoing: Boolean): Notification =
        NotificationCompat.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle(getString(R.string.session_title))
            .setContentText(text)
            .setOngoing(ongoing)
            .setContentIntent(contentIntent())
            .build()

    private fun formatRemaining(ms: Long): String {
        val totalSec = remainingSeconds(ms)
        return formatCountdown(totalSec)
    }

    companion object {
        private const val CHANNEL_ID = "session"
        private const val CHANNEL_ENDING = "session_ending"
        private const val NOTIFICATION_ID = 42
        private const val ALERT_NOTIFICATION_ID = 43

        fun start(context: Context) {
            val intent = Intent(context, SessionForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SessionForegroundService::class.java))
        }
    }
}
