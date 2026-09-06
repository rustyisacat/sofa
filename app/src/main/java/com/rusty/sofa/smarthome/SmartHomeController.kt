package com.rusty.sofa.smarthome

/**
 * Generic smart-home abstraction. No ecosystem (Hue, Home Assistant,
 * SmartThings, ...) is wired up yet - Movie Mode and School Mode call
 * through this interface so a real backend can be dropped in later
 * without touching automation or UI code.
 */
interface SmartHomeController {
    suspend fun setLightsOn(sceneOrRoomId: String, on: Boolean): Boolean
    suspend fun setBrightness(sceneOrRoomId: String, percent: Int): Boolean
    suspend fun activateScene(sceneId: String): Boolean
    fun isConfigured(): Boolean
}

class NoOpSmartHomeController : SmartHomeController {
    override suspend fun setLightsOn(sceneOrRoomId: String, on: Boolean) = false
    override suspend fun setBrightness(sceneOrRoomId: String, percent: Int) = false
    override suspend fun activateScene(sceneId: String) = false
    override fun isConfigured() = false
}
