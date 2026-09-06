package com.rusty.sofa.network.roku

import com.rusty.sofa.data.model.ConnState
import com.rusty.sofa.data.model.RokuChannel
import com.rusty.sofa.data.model.RokuDevice
import com.rusty.sofa.data.model.RokuState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Device-controller interface so TV Mode's ViewModel never touches raw HTTP/ECP. */
interface RokuController {
    val state: StateFlow<RokuState>
    fun setActiveDevice(device: RokuDevice?)
    suspend fun refreshOnce()
    fun startPolling(intervalMs: Long = 5000)
    fun stopPolling()
    suspend fun sendKey(key: String): Boolean
    suspend fun listChannels(): List<RokuChannel>
    suspend fun launchChannel(channelId: String): Boolean
    /** Types [text] into whatever field currently has focus on the Roku - see [RokuEcpClient.literalKeypress]. */
    suspend fun sendText(text: String): Boolean
}

class RealRokuController(
    private val scope: CoroutineScope,
) : RokuController {

    private val _state = MutableStateFlow(RokuState())
    override val state: StateFlow<RokuState> = _state

    private var pollJob: Job? = null
    private var client: RokuEcpClient? = null

    override fun setActiveDevice(device: RokuDevice?) {
        client = device?.let { RokuEcpClient(it.ip) }
        _state.value = RokuState(device = device, connState = ConnState.CONNECTING)
        scope.launch { refreshOnce() }
    }

    override suspend fun refreshOnce() {
        val c = client ?: return
        val device = _state.value.device ?: return
        withContext(Dispatchers.IO) {
            val active = c.activeApp()
            if (active == null) {
                _state.update { it.copy(connState = ConnState.OFFLINE) }
            } else {
                _state.update {
                    it.copy(
                        connState = ConnState.CONNECTED,
                        activeAppName = active.name.ifBlank { null },
                    )
                }
            }
        }
        Unit.also { device }
    }

    override fun startPolling(intervalMs: Long) {
        stopPolling()
        pollJob = scope.launch {
            while (true) {
                refreshOnce()
                delay(intervalMs)
            }
        }
    }

    override fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
    }

    override suspend fun sendKey(key: String): Boolean = withContext(Dispatchers.IO) {
        // Connection status is driven solely by the periodic poll
        // (refreshOnce), not by individual keypress results - flipping to
        // OFFLINE on every single failed/slow keypress made the remote look
        // like it was disconnecting and reconnecting on every button press,
        // even when the Roku was reachable and the command still landed.
        client?.keypress(key) ?: false
    }

    override suspend fun listChannels() = withContext(Dispatchers.IO) {
        client?.apps() ?: emptyList()
    }

    override suspend fun launchChannel(channelId: String): Boolean = withContext(Dispatchers.IO) {
        client?.launch(channelId) ?: false
    }

    override suspend fun sendText(text: String): Boolean = withContext(Dispatchers.IO) {
        val c = client ?: return@withContext false
        // A small gap between characters - sending them back-to-back with
        // zero delay risks the Roku's input buffer dropping some, per
        // common ECP client implementations' experience with Lit_ bursts.
        var allOk = true
        for (char in text) {
            if (!c.literalKeypress(char)) allOk = false
            delay(30)
        }
        allOk
    }
}

/** In-memory fake used by tests and Compose previews - no real network I/O. */
class FakeRokuController : RokuController {
    private val _state = MutableStateFlow(RokuState())
    override val state: StateFlow<RokuState> = _state
    val sentKeys = mutableListOf<String>()
    val launchedChannels = mutableListOf<String>()
    var online = true

    override fun setActiveDevice(device: RokuDevice?) {
        _state.value = RokuState(
            device = device,
            connState = if (online) ConnState.CONNECTED else ConnState.OFFLINE,
        )
    }

    override suspend fun refreshOnce() {
        _state.update { it.copy(connState = if (online) ConnState.CONNECTED else ConnState.OFFLINE) }
    }

    override fun startPolling(intervalMs: Long) {}
    override fun stopPolling() {}

    override suspend fun sendKey(key: String): Boolean {
        if (!online) return false
        sentKeys.add(key)
        return true
    }

    override suspend fun listChannels() = emptyList<RokuChannel>()

    override suspend fun launchChannel(channelId: String): Boolean {
        if (!online) return false
        launchedChannels.add(channelId)
        return true
    }

    val sentText = mutableListOf<String>()

    override suspend fun sendText(text: String): Boolean {
        if (!online) return false
        sentText.add(text)
        return true
    }
}
