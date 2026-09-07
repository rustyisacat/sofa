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
    /** Blocks (well beyond the normal 2.5s command timeout) until the laptop reports the model actually finished loading or failed. */
    suspend fun loadLmStudioModel(key: String): Pair<Boolean, String>
    suspend fun unloadAllLmStudioModels(): Pair<Boolean, String>
    /** Keys (from LmStudioModels.ALL) the laptop reports as currently loaded, straight from `lms ps` - not just "the last thing we tapped." */
    suspend fun fetchLoadedLmStudioKeys(): List<String>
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

    /**
     * Like httpPost, but reads the response body regardless of status code
     * (handle_command reports failure as HTTP 500 with a real JSON message -
     * the plain httpPost above discards that body entirely) and accepts a
     * longer read timeout for commands the daemon blocks on, like an LM
     * Studio model load.
     */
    private fun httpPostForResult(path: String, body: String, readTimeoutMs: Int): Pair<Boolean, String> {
        if (host.isBlank()) return false to "laptop not configured"
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("${baseUrl()}$path").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 3000
                readTimeout = readTimeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $token")
            }
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            val raw = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText()
            val parsed = raw?.let { runCatching { json.decodeFromString(LaptopCommandResponse.serializer(), it) }.getOrNull() }
            (parsed?.ok ?: false) to (parsed?.message ?: "no response from laptop")
        } catch (e: IOException) {
            false to "could not reach laptop"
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

    override suspend fun loadLmStudioModel(key: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val body = json.encodeToString(LaptopCommandRequest(LaptopCommand.LOAD_LM_MODEL, stringArg = key))
        httpPostForResult("/command", body, readTimeoutMs = 180_000)
    }

    override suspend fun unloadAllLmStudioModels(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val body = json.encodeToString(LaptopCommandRequest(LaptopCommand.UNLOAD_ALL_LM_MODELS))
        httpPostForResult("/command", body, readTimeoutMs = 35_000)
    }

    override suspend fun fetchLoadedLmStudioKeys(): List<String> = withContext(Dispatchers.IO) {
        val raw = httpGet("/lmstudio/status") ?: return@withContext emptyList()
        runCatching { json.decodeFromString(LmStudioStatus.serializer(), raw) }.getOrNull()?.loadedKeys ?: emptyList()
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

    var lmStudioLoadResult: Pair<Boolean, String> = true to "loaded"
    val lmStudioLoadRequests = mutableListOf<String>()
    override suspend fun loadLmStudioModel(key: String): Pair<Boolean, String> {
        lmStudioLoadRequests.add(key)
        return lmStudioLoadResult
    }

    var lmStudioUnloadAllResult: Pair<Boolean, String> = true to "unloaded"
    var lmStudioUnloadAllCalled = false
    override suspend fun unloadAllLmStudioModels(): Pair<Boolean, String> {
        lmStudioUnloadAllCalled = true
        return lmStudioUnloadAllResult
    }

    var loadedLmStudioKeys: List<String> = emptyList()
    override suspend fun fetchLoadedLmStudioKeys(): List<String> = loadedLmStudioKeys
}
