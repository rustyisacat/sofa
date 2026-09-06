package com.rusty.sofa.network.laptop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Talks to the small companion daemon that runs on the Linux laptop
 * (see companion/sofa_laptop_companion.py). LAN-only, paired via a shared
 * token issued when the user runs the daemon's --pair step, sent as a
 * Bearer token on every request. Never used for anything off the LAN.
 */
interface LaptopController {
    val connState: StateFlow<LaptopConnState>
    val lastKnownStatus: StateFlow<LaptopStatus?>
    fun configure(host: String, port: Int, token: String)
    suspend fun send(request: LaptopCommandRequest): Boolean
    suspend fun runShortcut(key: String): Boolean
    suspend fun refreshStatus(): LaptopStatus?
    suspend fun testConnection(): Boolean
    suspend fun listShortcuts(): List<LaptopShortcut>
}

class RealLaptopController : LaptopController {

    private val json = Json { ignoreUnknownKeys = true }
    private val _connState = MutableStateFlow(LaptopConnState.OFFLINE)
    override val connState: StateFlow<LaptopConnState> = _connState
    private val _lastKnownStatus = MutableStateFlow<LaptopStatus?>(null)
    override val lastKnownStatus: StateFlow<LaptopStatus?> = _lastKnownStatus

    private var host: String = ""
    private var port: Int = 8765
    private var token: String = ""

    override fun configure(host: String, port: Int, token: String) {
        this.host = host
        this.port = port
        this.token = token
    }

    private fun baseUrl() = "http://$host:$port"

    private fun httpPost(path: String, body: String): String? {
        if (host.isBlank()) return null
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("${baseUrl()}$path").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 2500
                readTimeout = 2500
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
            }
            conn.outputStream.use { it.write(body.toByteArray()) }
            if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().readText() else null
        } catch (e: IOException) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun httpGet(path: String): String? {
        if (host.isBlank()) return null
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("${baseUrl()}$path").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 2500
                readTimeout = 2500
                setRequestProperty("Authorization", "Bearer $token")
            }
            if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().readText() else null
        } catch (e: IOException) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    override suspend fun send(request: LaptopCommandRequest): Boolean = withContext(Dispatchers.IO) {
        // Connection status is driven solely by the periodic status poll
        // (refreshStatus), not by individual command results - flipping to
        // CONNECTING/OFFLINE around every single command made Coding Mode's
        // hotkeys look like they were disconnecting and reconnecting on
        // every tap, exactly like the same anti-pattern in RokuController.
        val body = json.encodeToString(request)
        httpPost("/command", body) != null
    }

    override suspend fun refreshStatus(): LaptopStatus? = withContext(Dispatchers.IO) {
        val raw = httpGet("/status")
        val status = raw?.let { runCatching { json.decodeFromString(LaptopStatus.serializer(), it) }.getOrNull() }
        _connState.value = if (status != null) LaptopConnState.CONNECTED else LaptopConnState.OFFLINE
        if (status != null) _lastKnownStatus.value = status
        status
    }

    override suspend fun testConnection(): Boolean = refreshStatus() != null

    override suspend fun runShortcut(key: String): Boolean = send(LaptopCommandRequest(LaptopCommand.RUN_SHORTCUT, stringArg = key))

    override suspend fun listShortcuts(): List<LaptopShortcut> = withContext(Dispatchers.IO) {
        val raw = httpGet("/shortcuts") ?: return@withContext emptyList()
        runCatching { json.decodeFromString(ListSerializer(LaptopShortcut.serializer()), raw) }.getOrDefault(emptyList())
    }
}

class FakeLaptopController : LaptopController {
    private val _connState = MutableStateFlow(LaptopConnState.OFFLINE)
    override val connState: StateFlow<LaptopConnState> = _connState
    private val _lastKnownStatus = MutableStateFlow<LaptopStatus?>(null)
    override val lastKnownStatus: StateFlow<LaptopStatus?> = _lastKnownStatus
    val sentCommands = mutableListOf<LaptopCommandRequest>()
    var online = true

    override fun configure(host: String, port: Int, token: String) {}

    override suspend fun send(request: LaptopCommandRequest): Boolean {
        sentCommands.add(request)
        _connState.value = if (online) LaptopConnState.CONNECTED else LaptopConnState.OFFLINE
        return online
    }

    override suspend fun refreshStatus(): LaptopStatus? {
        _connState.value = if (online) LaptopConnState.CONNECTED else LaptopConnState.OFFLINE
        return if (online) LaptopStatus(online = true).also { _lastKnownStatus.value = it } else null
    }

    override suspend fun testConnection() = online

    val ranShortcuts = mutableListOf<String>()
    override suspend fun runShortcut(key: String): Boolean {
        ranShortcuts.add(key)
        return send(LaptopCommandRequest(LaptopCommand.RUN_SHORTCUT, stringArg = key))
    }

    var shortcuts: List<LaptopShortcut> = emptyList()
    override suspend fun listShortcuts(): List<LaptopShortcut> = shortcuts
}
