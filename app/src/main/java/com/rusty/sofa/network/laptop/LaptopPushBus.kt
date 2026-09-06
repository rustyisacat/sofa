package com.rusty.sofa.network.laptop

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/** Process-wide channel the NanoHTTPD listener drops laptop pushes onto for the UI to observe. */
object LaptopPushBus {
    private val _pushes = MutableSharedFlow<LaptopPush>(extraBufferCapacity = 8)
    val pushes: SharedFlow<LaptopPush> = _pushes

    suspend fun emit(push: LaptopPush) {
        _pushes.emit(push)
    }

    fun tryEmit(push: LaptopPush) {
        _pushes.tryEmit(push)
    }
}
