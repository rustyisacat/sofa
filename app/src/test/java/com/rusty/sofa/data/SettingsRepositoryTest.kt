package com.rusty.sofa.data

import androidx.test.core.app.ApplicationProvider
import com.rusty.sofa.data.model.SofaMode
import com.rusty.sofa.data.repository.RokuRepository
import com.rusty.sofa.data.repository.SettingsRepository
import com.rusty.sofa.data.model.RokuDevice
import com.rusty.sofa.data.store.SofaDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsRepositoryTest {

    private fun context() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun `default settings load before anything is saved`() = runBlocking {
        val repo = SettingsRepository(SofaDataStore(context(), java.util.UUID.randomUUID().toString()))
        val settings = repo.settings.first()
        assertEquals("H12", settings.clockFormat)
        assertEquals(120, settings.inactivityTimeoutSeconds)
    }

    @Test
    fun `current mode persists after being set`() = runBlocking {
        val repo = SettingsRepository(SofaDataStore(context(), java.util.UUID.randomUUID().toString()))
        repo.setCurrentMode(SofaMode.SCHOOL)
        assertEquals(SofaMode.SCHOOL, repo.currentMode.first())
    }

    @Test
    fun `laptop pairing token round-trips through the store`() = runBlocking {
        val repo = SettingsRepository(SofaDataStore(context(), java.util.UUID.randomUUID().toString()))
        repo.updateLaptopConfig { it.copy(host = "192.168.1.50", port = 9000, pairingToken = "secret-token") }

        val loaded = repo.laptopConfig.first()
        assertEquals("192.168.1.50", loaded.host)
        assertEquals(9000, loaded.port)
        assertEquals("secret-token", loaded.pairingToken)
    }
}

@RunWith(RobolectricTestRunner::class)
class RokuRepositoryTest {

    private fun context() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun `merging discovered devices preserves a user-set nickname`() = runBlocking {
        val repo = RokuRepository(SofaDataStore(context(), java.util.UUID.randomUUID().toString()))
        repo.addManual(RokuDevice(id = "roku1", ip = "192.168.1.20", modelName = "Roku Ultra"))
        repo.rename("roku1", "Living Room Roku")

        repo.mergeDiscovered(listOf(RokuDevice(id = "roku1", ip = "192.168.1.20", modelName = "Roku Ultra")))

        val loaded = repo.knownDevices.first().first { it.id == "roku1" }
        assertEquals("Living Room Roku", loaded.nickname)
        assertEquals("Living Room Roku", loaded.displayName)
    }

    @Test
    fun `forgetting the active device clears the active id`() = runBlocking {
        val repo = RokuRepository(SofaDataStore(context(), java.util.UUID.randomUUID().toString()))
        repo.addManual(RokuDevice(id = "roku1", ip = "192.168.1.20"))
        repo.setActive("roku1")
        assertEquals("roku1", repo.activeDeviceId.first())

        repo.forget("roku1")

        assertEquals("", repo.activeDeviceId.first())
        assertTrue(repo.knownDevices.first().none { it.id == "roku1" })
    }

    @Test
    fun `display name falls back through nickname then device name then ip`() {
        val named = RokuDevice(id = "1", ip = "1.2.3.4", nickname = "Bedroom")
        val userNamed = RokuDevice(id = "2", ip = "1.2.3.5", userDeviceName = "Roku Express")
        val bare = RokuDevice(id = "3", ip = "1.2.3.6")

        assertEquals("Bedroom", named.displayName)
        assertEquals("Roku Express", userNamed.displayName)
        assertEquals("1.2.3.6", bare.displayName)
    }
}
