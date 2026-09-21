package com.rusty.sofa.notifications

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoticeBoardTest {

    @Test
    fun `posting keeps the newest notices in order with increasing ids`() {
        val board = NoticeBoard(clock = { 1000L })
        board.post("Discord", "Alex", "hi")
        board.post("Mail", "Receipt", "thanks")
        val recent = board.recent.value
        assertEquals(listOf("Discord", "Mail"), recent.map { it.app })
        assertTrue(recent[1].id > recent[0].id)
        assertEquals(1000L, recent[0].atMillis)
    }

    @Test
    fun `only the last few are kept`() {
        val board = NoticeBoard()
        repeat(20) { board.post("app", "n$it", "") }
        assertEquals(8, board.recent.value.size)
        assertEquals("n19", board.recent.value.last().title)
    }

    @Test
    fun `incoming emits each notice once to a live collector`() = runBlocking {
        val board = NoticeBoard()
        val received = mutableListOf<Notice>()
        val job = launch { board.incoming.collect { received += it } }
        yield()
        board.post("Discord", "Alex", "hi")
        yield()
        job.cancel()
        assertEquals(listOf("Alex"), received.map { it.title })
    }

    @Test
    fun `clear empties recent`() {
        val board = NoticeBoard()
        board.post("a", "b", "c")
        board.clear()
        assertTrue(board.recent.value.isEmpty())
    }
}
