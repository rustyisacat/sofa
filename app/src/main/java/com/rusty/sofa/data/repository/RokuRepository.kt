package com.rusty.sofa.data.repository

import com.rusty.sofa.data.model.RokuDevice
import com.rusty.sofa.data.store.SofaDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.serializer

class RokuRepository(private val store: SofaDataStore) {

    val knownDevices: Flow<List<RokuDevice>> =
        store.listFlowOf(SofaDataStore.KEY_ROKU_DEVICES, RokuDevice.serializer())

    val activeDeviceId: Flow<String> =
        store.flowOf(SofaDataStore.KEY_ACTIVE_ROKU_ID, String.serializer(), "")

    suspend fun mergeDiscovered(discovered: List<RokuDevice>) {
        val existing = knownDevices.first()
        val byId = existing.associateBy { it.id }.toMutableMap()
        for (device in discovered) {
            val prior = byId[device.id]
            byId[device.id] = if (prior != null) device.copy(nickname = prior.nickname) else device
        }
        store.saveList(SofaDataStore.KEY_ROKU_DEVICES, RokuDevice.serializer(), byId.values.toList())
    }

    suspend fun addManual(device: RokuDevice) {
        val existing = knownDevices.first().filterNot { it.id == device.id }
        store.saveList(SofaDataStore.KEY_ROKU_DEVICES, RokuDevice.serializer(), existing + device)
    }

    suspend fun rename(id: String, nickname: String) {
        val list = knownDevices.first().map { if (it.id == id) it.copy(nickname = nickname) else it }
        store.saveList(SofaDataStore.KEY_ROKU_DEVICES, RokuDevice.serializer(), list)
    }

    suspend fun forget(id: String) {
        val list = knownDevices.first().filterNot { it.id == id }
        store.saveList(SofaDataStore.KEY_ROKU_DEVICES, RokuDevice.serializer(), list)
        if (activeDeviceId.first() == id) setActive("")
    }

    suspend fun setActive(id: String) {
        store.save(SofaDataStore.KEY_ACTIVE_ROKU_ID, String.serializer(), id)
    }
}
