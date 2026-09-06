package com.rusty.sofa.network.roku

import android.content.Context
import android.net.wifi.WifiManager
import com.rusty.sofa.data.model.RokuDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket

/**
 * Roku's documented local discovery mechanism: SSDP M-SEARCH for
 * "roku:ecp" on the standard UPnP multicast group. Every genuine Roku
 * device answers with a LOCATION header pointing at its own ECP root
 * (http://<ip>:8060/), which we then confirm via /query/device-info.
 */
class RokuDiscoveryService(private val context: Context) {

    suspend fun discover(timeoutMs: Int = 3000): List<RokuDevice> = withContext(Dispatchers.IO) {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val lock = wifi?.createMulticastLock("sofa-roku-discovery")
        lock?.setReferenceCounted(true)
        lock?.acquire()
        try {
            val ips = ssdpSearch(timeoutMs)
            ips.mapNotNull { ip -> probe(ip) }
        } finally {
            lock?.release()
        }
    }

    suspend fun probeManual(ip: String): RokuDevice? = withContext(Dispatchers.IO) { probe(ip) }

    private fun probe(ip: String): RokuDevice? {
        val info = RokuEcpClient(ip).deviceInfo() ?: return null
        val id = info.serialNumber.ifBlank { ip }
        return RokuDevice(
            id = id,
            ip = ip,
            serialNumber = info.serialNumber,
            modelName = info.modelName,
            userDeviceName = info.userDeviceName,
        )
    }

    private fun ssdpSearch(timeoutMs: Int): Set<String> {
        val found = linkedSetOf<String>()
        val group = InetAddress.getByName("239.255.255.250")
        val message = buildString {
            append("M-SEARCH * HTTP/1.1\r\n")
            append("HOST: 239.255.255.250:1900\r\n")
            append("MAN: \"ssdp:discover\"\r\n")
            append("MX: 2\r\n")
            append("ST: roku:ecp\r\n")
            append("\r\n")
        }.toByteArray()

        var socket: MulticastSocket? = null
        try {
            socket = MulticastSocket()
            socket.soTimeout = timeoutMs
            socket.timeToLive = 4
            val packet = DatagramPacket(message, message.size, InetSocketAddress(group, 1900))
            socket.send(packet)

            val buf = ByteArray(2048)
            val deadline = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < deadline) {
                val remaining = (deadline - System.currentTimeMillis()).toInt().coerceAtLeast(1)
                socket.soTimeout = remaining
                val response = DatagramPacket(buf, buf.size)
                try {
                    socket.receive(response)
                } catch (e: java.net.SocketTimeoutException) {
                    break
                }
                val text = String(response.data, 0, response.length)
                val location = Regex("LOCATION:\\s*(\\S+)", RegexOption.IGNORE_CASE)
                    .find(text)?.groupValues?.get(1)
                val ip = location?.let { Regex("http://([^:/]+)").find(it)?.groupValues?.get(1) }
                if (ip != null) found.add(ip)
            }
        } catch (e: Exception) {
            // Network unavailable, multicast blocked, etc. - return whatever
            // was found before the failure rather than propagating.
        } finally {
            socket?.close()
        }
        return found
    }
}
