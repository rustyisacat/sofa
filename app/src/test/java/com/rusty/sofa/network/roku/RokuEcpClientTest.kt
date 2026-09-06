package com.rusty.sofa.network.roku

import com.sun.net.httpserver.HttpServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress

/**
 * Exercises RokuEcpClient against a real embedded HTTP server standing in
 * for a Roku device's ECP endpoint, using the exact response shapes Roku's
 * documented API returns - so this validates real XML parsing and HTTP
 * handling, not just mocked method calls.
 */
class RokuEcpClientTest {

    private lateinit var server: HttpServer
    private var lastRequestMethod: String? = null
    private var lastRequestPath: String? = null
    private var lastRequestRawPath: String? = null

    private val deviceInfoXml = """
        <device-info>
            <serial-number>X0000000AB</serial-number>
            <model-name>Roku Ultra</model-name>
            <user-device-name>Living Room Roku</user-device-name>
            <power-mode>PowerOn</power-mode>
        </device-info>
    """.trimIndent()

    private val appsXml = """
        <apps>
            <app id="12" type="appl" version="7.0">Netflix</app>
            <app id="837" type="appl" version="1.0">YouTube</app>
        </apps>
    """.trimIndent()

    private val activeAppXml = """<active-app><app id="12">Netflix</app></active-app>"""

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/query/device-info") { exchange ->
            lastRequestMethod = exchange.requestMethod
            lastRequestPath = exchange.requestURI.path
            respond(exchange, deviceInfoXml)
        }
        server.createContext("/query/apps") { exchange -> respond(exchange, appsXml) }
        server.createContext("/query/active-app") { exchange -> respond(exchange, activeAppXml) }
        server.createContext("/keypress/") { exchange ->
            lastRequestMethod = exchange.requestMethod
            lastRequestPath = exchange.requestURI.path
            lastRequestRawPath = exchange.requestURI.rawPath
            respond(exchange, "")
        }
        server.createContext("/launch/") { exchange ->
            lastRequestPath = exchange.requestURI.path
            respond(exchange, "")
        }
        server.start()
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    private fun respond(exchange: com.sun.net.httpserver.HttpExchange, body: String) {
        val bytes = body.toByteArray()
        exchange.sendResponseHeaders(200, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private fun client() = RokuEcpClient("127.0.0.1", server.address.port)

    @Test
    fun `deviceInfo parses the documented device-info fields`() {
        val info = client().deviceInfo()
        assertEquals("X0000000AB", info?.serialNumber)
        assertEquals("Roku Ultra", info?.modelName)
        assertEquals("Living Room Roku", info?.userDeviceName)
        assertEquals("GET", lastRequestMethod)
    }

    @Test
    fun `apps parses each installed channel id and name`() {
        val apps = client().apps()
        assertEquals(2, apps.size)
        assertTrue(apps.any { it.id == "12" && it.name == "Netflix" })
        assertTrue(apps.any { it.id == "837" && it.name == "YouTube" })
    }

    @Test
    fun `activeApp reports the currently running channel`() {
        val active = client().activeApp()
        assertEquals("12", active?.id)
        assertEquals("Netflix", active?.name)
    }

    @Test
    fun `keypress issues a POST to the documented endpoint`() {
        val ok = client().keypress(RokuKeys.HOME)
        assertTrue(ok)
        assertEquals("POST", lastRequestMethod)
        assertEquals("/keypress/Home", lastRequestPath)
    }

    @Test
    fun `literalKeypress sends a plain character as a Lit_ keypress`() {
        val ok = client().literalKeypress('a')
        assertTrue(ok)
        assertEquals("POST", lastRequestMethod)
        assertEquals("/keypress/Lit_a", lastRequestPath)
    }

    @Test
    fun `literalKeypress encodes a space as percent-20, not a plus sign`() {
        // URLEncoder's default (application/x-www-form-urlencoded) turns
        // a space into "+", which is a query-string convention Roku's ECP
        // path segment does not honor - literalKeypress must correct this,
        // or every space typed via Sofa's keyboard would arrive as a
        // literal "+" character instead of a space on the actual TV.
        val ok = client().literalKeypress(' ')
        assertTrue(ok)
        assertEquals("/keypress/Lit_%20", lastRequestRawPath)
    }

    @Test
    fun `launch issues a POST to launch the given app id`() {
        val ok = client().launch("12")
        assertTrue(ok)
        assertEquals("/launch/12", lastRequestPath)
    }

    @Test
    fun `an unreachable device returns null instead of throwing`() {
        val unreachable = RokuEcpClient("127.0.0.1", 1) // port 1 - nothing listens there
        assertNull(unreachable.deviceInfo())
    }
}
