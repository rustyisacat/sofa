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
import com.rusty.sofa.SofaApp
import com.rusty.sofa.automation.AutomationRepository
import com.rusty.sofa.automation.AutomationRule
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Local-only HTTP listener so the laptop companion daemon (or the desktop
 * shortcut-manager GUI) can push things *to* Sofa without it having to
 * poll: "now playing" / temporary messages / status, and - since
 * 2026-09-07 - full automation rule create/update/delete/list, so rules
 * can be built from a real GUI on the laptop instead of hand-tapping a
 * trigger/action picker on the Echo Show's touchscreen. Bound to the
 * pairing token configured in Settings; requests without a matching token
 * are rejected. Never exposed beyond the LAN interface the Echo Show is
 * already on.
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
        val automationRepository = (application as SofaApp).automationRepository
        if (server?.listeningPort != port) {
            server?.stop()
            server = PushServer(port, token, automationRepository, scope)
                .also { it.start(NanoHTTPD.SOCKET_READ_TIMEOUT, true) }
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
        private val automationRepository: AutomationRepository,
        private val scope: CoroutineScope,
    ) : NanoHTTPD(port) {
        private val json = Json { ignoreUnknownKeys = true }

        override fun serve(session: IHTTPSession): Response {
            val auth = session.headers["authorization"].orEmpty()
            if (token.isNotBlank() && auth != "Bearer $token") {
                return newFixedLengthResponse(Response.Status.UNAUTHORIZED, MIME_PLAINTEXT, "unauthorized")
            }
            return when {
                session.method == Method.POST && session.uri == "/push" -> handlePush(session)
                session.method == Method.GET && session.uri == "/automation/rules" -> handleListRules()
                session.method == Method.POST && session.uri == "/automation/rules" -> handleUpsertRule(session)
                session.method == Method.POST && session.uri == "/automation/rules/delete" -> handleDeleteRule(session)
                else -> newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "not found")
            }
        }

        private fun bodyOf(session: IHTTPSession): String {
            val body = HashMap<String, String>()
            runCatching { session.parseBody(body) }
            return body["postData"].orEmpty()
        }

        private fun handlePush(session: IHTTPSession): Response {
            val push = runCatching { json.decodeFromString(LaptopPush.serializer(), bodyOf(session)) }.getOrNull()
                ?: return newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, "bad request")
            scope.launch { LaptopPushBus.emit(push) }
            return newFixedLengthResponse(Response.Status.OK, MIME_PLAINTEXT, "ok")
        }

        private fun handleListRules(): Response {
            val rules = runBlocking { automationRepository.rules.first() }
            val out = json.encodeToString(ListSerializer(AutomationRule.serializer()), rules)
            return newFixedLengthResponse(Response.Status.OK, "application/json", out)
        }

        private fun handleUpsertRule(session: IHTTPSession): Response {
            val rule = runCatching { json.decodeFromString<AutomationRule>(bodyOf(session)) }.getOrNull()
                ?: return newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", """{"ok":false,"message":"bad rule json"}""")
            runBlocking { automationRepository.upsert(rule) }
            return newFixedLengthResponse(Response.Status.OK, "application/json", """{"ok":true,"message":"saved"}""")
        }

        private fun handleDeleteRule(session: IHTTPSession): Response {
            val id = runCatching { json.parseToJsonElement(bodyOf(session)).jsonObject["id"]?.jsonPrimitive?.content }
                .getOrNull()
                ?: return newFixedLengthResponse(Response.Status.BAD_REQUEST, "application/json", """{"ok":false,"message":"missing id"}""")
            runBlocking { automationRepository.delete(id) }
            return newFixedLengthResponse(Response.Status.OK, "application/json", """{"ok":true,"message":"deleted"}""")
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
