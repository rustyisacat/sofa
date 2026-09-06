package com.rusty.sofa.timer

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.rusty.sofa.MainActivity
import com.rusty.sofa.R
import com.rusty.sofa.SofaApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Keeps a Pomodoro/countdown/watch timer alive and visible (via a
 * persistent low-priority notification) while Sofa is backgrounded or the
 * Echo Show's screen is asleep. [TimerManager] itself is wall-clock based
 * and would still recover correctly without this service running, but a
 * real foreground service is what stops Android from freezing the process
 * mid-countdown on a long-idle device.
 */
class TimerForegroundService : Service() {

    private val scope = CoroutineScope(Dispatchers.Default + Job())

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as SofaApp
        startForeground(NOTIF_ID, buildNotification(app, "Sofa timer running"))
        scope.launch {
            while (isActive) {
                val state = app.timerManager.state.value
                if (state.runState != TimerRunState.RUNNING) {
                    stopSelf()
                    break
                }
                val remaining = app.timerManager.remainingMillisNow()
                val text = if (state.kind == TimerKind.STOPWATCH) {
                    "Stopwatch running"
                } else {
                    "${state.label}: ${formatMillis(remaining)} left"
                }
                (getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager)
                    .notify(NOTIF_ID, buildNotification(app, text))
                delay(1000)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?) = null

    private fun buildNotification(app: SofaApp, text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, "sofa_timers")
            .setContentTitle("Sofa")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .build()
    }

    private fun formatMillis(ms: Long): String {
        val totalSeconds = (ms / 1000).coerceAtLeast(0)
        val m = totalSeconds / 60
        val s = totalSeconds % 60
        return "%d:%02d".format(m, s)
    }

    companion object {
        private const val NOTIF_ID = 43
    }
}

private fun CoroutineScope.cancel() {
    (coroutineContext[Job])?.cancel()
}
