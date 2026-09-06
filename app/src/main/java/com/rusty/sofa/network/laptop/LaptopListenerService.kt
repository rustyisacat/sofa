package com.rusty.sofa.network.laptop

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.rusty.sofa.R
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/**
 * Local-only HTTP listener so the laptop companion daemon can push "now
 * playing" / temporary messages / status to the dashboard without Sofa
 * having to poll it. Bound to the pairing token configured in Settings;
 * requests without a matching token are rejected. Never exposed beyond
 * the LAN interface the Echo Show is already on.
 */
class LaptopListenerService : Service() {

    private var server: PushServer? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIF_ID, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val port = intent?.getIntExtra(EXTRA_PORT, DEFAULT_PORT) ?: DEFAULT_PORT
        val token = intent?.getStringExtra(EXTRA_TOKEN).orEmpty()
        if (server?.listeningPort != port) {
            server?.stop()
            server = PushServer(port, token, scope).also { it.start(NanoHTTPD.SOCKET_READ_TIMEOUT, true) }
        } else {
            server?.token = token
        }
        return START_STICKY
    }

    override fun onDestroy() {
        server?.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Sofa laptop link", NotificationManager.IMPORTANCE_MIN)
            manager?.createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Sofa")
            .setContentText("Listening for laptop updates")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .build()
    }

    private class PushServer(
        port: Int,
        var token: String,
        private val scope: CoroutineScope,
    ) : NanoHTTPD(port) {
        private val json = Json { ignoreUnknownKeys = true }

        override fun serve(session: IHTTPSession): Response {
            if (session.method != Method.POST || session.uri != "/push") {
                return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "not found")
            }
            val auth = session.headers["authorization"].orEmpty()
            if (token.isNotBlank() && auth != "Bearer $token") {
                return newFixedLengthResponse(Response.Status.UNAUTHORIZED, MIME_PLAINTEXT, "unauthorized")
            }
            val body = HashMap<String, String>()
            runCatching { session.parseBody(body) }
            val payload = body["postData"].orEmpty()
            val push = runCatching { json.decodeFromString(LaptopPush.serializer(), payload) }.getOrNull()
            if (push == null) {
                return newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "bad request")
            }
            scope.launch { LaptopPushBus.emit(push) }
            return newFixedLengthResponse(Response.Status.OK, MIME_PLAINTEXT, "ok")
        }
    }

    companion object {
        const val EXTRA_PORT = "port"
        const val EXTRA_TOKEN = "token"
        const val DEFAULT_PORT = 8766
        private const val CHANNEL_ID = "sofa_laptop_link"
        private const val NOTIF_ID = 42
    }
}
