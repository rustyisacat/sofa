package com.rusty.sofa.system

import android.content.Context
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Wraps the handful of raw Android system APIs the dashboard needs (brightness, volume, battery, connectivity). */
class DeviceController(private val context: Context) {

    private val audioManager get() = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val connectivityManager get() = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val batteryManager get() = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

    fun canWriteSettings(): Boolean = Settings.System.canWrite(context)

    /** 0f..1f. Falls back silently if WRITE_SETTINGS hasn't been granted (Echo Show may not surface the grant dialog). */
    fun setScreenBrightness(fraction: Float) {
        if (!canWriteSettings()) return
        val value = (fraction.coerceIn(0f, 1f) * 255).toInt()
        runCatching {
            Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
        }
    }

    fun getScreenBrightness(): Float = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
    }.getOrDefault(0.5f)

    fun setMediaVolume(fraction: Float) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val value = (fraction.coerceIn(0f, 1f) * max).toInt()
        runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0) }
    }

    fun getMediaVolumeFraction(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return cur.toFloat() / max
    }

    fun isMuted(): Boolean = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0

    fun setMuted(muted: Boolean) {
        runCatching {
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                if (muted) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE,
                0,
            )
        }
    }

    fun batteryPercent(): Int = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

    fun isCharging(): Boolean =
        batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS) == BatteryManager.BATTERY_STATUS_CHARGING

    fun isOnWifi(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun hasAnyInternet(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}

data class NetworkStatus(val online: Boolean, val onWifi: Boolean)

/** Cheap poll-based network status flow - avoids the extra complexity of NetworkCallback for a dashboard-scale need. */
class NetworkStatusMonitor(private val deviceController: DeviceController) {
    private val _status = MutableStateFlow(NetworkStatus(online = false, onWifi = false))
    val status: StateFlow<NetworkStatus> = _status

    fun refresh() {
        _status.value = NetworkStatus(
            online = deviceController.hasAnyInternet(),
            onWifi = deviceController.isOnWifi(),
        )
    }
}
