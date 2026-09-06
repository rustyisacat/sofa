package com.rusty.sofa.network.roku

import com.rusty.sofa.data.model.RokuChannel
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder

/**
 * Thin wrapper around Roku's External Control Protocol (ECP) - the local
 * HTTP API every Roku device exposes on port 8060 with no pairing step.
 * Reference: https://developer.roku.com/docs/developer-program/dev-tools/external-control-api.md
 *
 * Only endpoints actually documented by Roku are used here:
 *  - GET  /query/device-info
 *  - GET  /query/apps
 *  - GET  /query/active-app
 *  - POST /keypress/{key}
 *  - POST /launch/{appId}
 */
class RokuEcpClient(private val ip: String, private val port: Int = 8060, private val timeoutMs: Int = 2500) {

    private fun url(path: String) = URL("http://$ip:$port$path")

    private fun request(path: String, method: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (url(path).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                // Roku's embedded ECP server expects a declared (even if
                // zero-length) body on POST - leaving doOutput unset means
                // HttpURLConnection sends no Content-Length at all, which
                // Roku's server can sit waiting on until the client times
                // out, so every /keypress and /launch call looked like a
                // dead connection even though the Roku never actually
                // received/acted on the command.
                if (method == "POST") {
                    doOutput = true
                    setFixedLengthStreamingMode(0)
                }
            }
            val code = conn.responseCode
            if (code in 200..299) conn.inputStream.bufferedReader().readText() else null
        } catch (e: IOException) {
            null
        } catch (e: SocketTimeoutException) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun deviceInfo(): RokuDeviceInfo? {
        val xml = request("/query/device-info", "GET") ?: return null
        val fields = parseFlatXml(xml)
        return RokuDeviceInfo(
            serialNumber = fields["serial-number"] ?: fields["device-id"] ?: "",
            modelName = fields["model-name"] ?: fields["friendly-model-name"] ?: "",
            userDeviceName = fields["user-device-name"] ?: fields["friendly-device-name"] ?: "",
            powerMode = fields["power-mode"] ?: "",
        )
    }

    fun apps(): List<RokuChannel> {
        val xml = request("/query/apps", "GET") ?: return emptyList()
        return parseApps(xml)
    }

    fun activeApp(): ActiveApp? {
        val xml = request("/query/active-app", "GET") ?: return null
        val name = Regex("<app[^>]*>([^<]*)</app>").find(xml)?.groupValues?.get(1)
        val id = Regex("id=\"([^\"]*)\"").find(xml)?.groupValues?.get(1)
        if (name.isNullOrBlank() && id.isNullOrBlank()) return null
        return ActiveApp(id = id.orEmpty(), name = name.orEmpty())
    }

    fun keypress(key: String): Boolean =
        request("/keypress/${URLEncoder.encode(key, "UTF-8")}", "POST") != null

    fun launch(appId: String): Boolean =
        request("/launch/$appId", "POST") != null

    /**
     * ECP's documented mechanism for typing into whatever text field
     * currently has focus on the Roku (e.g. an in-app search box) - each
     * character is its own `/keypress/Lit_<char>` call, distinct from the
     * named keys in [RokuKeys]. `URLEncoder.encode` produces "+" for a
     * space, which is the `application/x-www-form-urlencoded` convention
     * for a query string, not what a path segment needs - Roku's ECP
     * server expects the real "%20", so that one substitution is applied
     * after encoding rather than trusting URLEncoder's default.
     */
    fun literalKeypress(char: Char): Boolean {
        val encoded = URLEncoder.encode(char.toString(), "UTF-8").replace("+", "%20")
        return request("/keypress/Lit_$encoded", "POST") != null
    }

    // Regex rather than a full XML parser: Roku's ECP responses are small,
    // flat, and Roku-controlled (not user-supplied markup), and a pull
    // parser implementation isn't reliably present on every JVM this code
    // runs on (Android provides one; a plain JVM unit test does not).
    private val appTagRegex = Regex("<app\\s+id=\"([^\"]*)\"[^>]*>([^<]*)</app>")
    private val flatTagRegex = Regex("<([a-zA-Z0-9_-]+)>([^<]+)</\\1>")

    private fun parseApps(xml: String): List<RokuChannel> =
        appTagRegex.findAll(xml).map { RokuChannel(it.groupValues[1], it.groupValues[2].trim()) }
            .filter { it.name.isNotBlank() }
            .toList()

    private fun parseFlatXml(xml: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        for (match in flatTagRegex.findAll(xml)) {
            val (tag, value) = match.destructured
            if (value.isNotBlank()) map[tag] = value.trim()
        }
        return map
    }
}

data class RokuDeviceInfo(
    val serialNumber: String,
    val modelName: String,
    val userDeviceName: String,
    val powerMode: String,
)

data class ActiveApp(val id: String, val name: String)

/** Keys documented by Roku's ECP for /keypress - only ones Sofa exposes UI for. */
object RokuKeys {
    const val HOME = "Home"
    const val BACK = "Back"
    const val UP = "Up"
    const val DOWN = "Down"
    const val LEFT = "Left"
    const val RIGHT = "Right"
    const val SELECT = "Select"
    const val BACKSPACE = "Backspace"
    const val ENTER = "Enter"
    const val PLAY = "Play"
    const val REWIND = "Rev"
    const val FAST_FORWARD = "Fwd"
    const val VOLUME_UP = "VolumeUp"
    const val VOLUME_DOWN = "VolumeDown"
    const val VOLUME_MUTE = "VolumeMute"
    const val POWER = "Power"
    const val INFO = "Info"
}
