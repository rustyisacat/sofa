package com.rusty.sofa.notifications

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/** A notification forwarded from the laptop's desktop. */
data class Notice(
    val id: Long,
    val app: String,
    val title: String,
    val body: String,
    val atMillis: Long,
)

/**
 * App-wide place for forwarded laptop notifications, so every screen that
 * can show one (Home's banner, Ambient Mode) reads the same source: [incoming]
 * fires once per arrival for transient banners, [recent] keeps the last few
 * for screens that show a count/latest.
 */
class NoticeBoard(private val clock: () -> Long = System::currentTimeMillis) {
    private var nextId = 0L
    private val _recent = MutableStateFlow<List<Notice>>(emptyList())
    val recent: StateFlow<List<Notice>> = _recent

    private val _incoming = MutableSharedFlow<Notice>(extraBufferCapacity = 8)
    val incoming: SharedFlow<Notice> = _incoming

    fun post(app: String, title: String, body: String) {
        val notice = Notice(++nextId, app, title, body, clock())
        _recent.value = (_recent.value + notice).takeLast(MAX_KEPT)
        _incoming.tryEmit(notice)
    }

    fun clear() {
        _recent.value = emptyList()
    }

    private companion object {
        const val MAX_KEPT = 8
    }
}
