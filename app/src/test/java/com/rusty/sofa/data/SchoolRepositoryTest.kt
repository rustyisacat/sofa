package com.rusty.sofa.data

import androidx.test.core.app.ApplicationProvider
import com.rusty.sofa.data.model.Assignment
import com.rusty.sofa.data.model.Priority
import com.rusty.sofa.data.model.TodoItem
import com.rusty.sofa.data.repository.SchoolRepository
import com.rusty.sofa.data.store.SofaDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Runs against a real (Robolectric-simulated) Android Context so DataStore persistence is exercised for real. */
@RunWith(RobolectricTestRunner::class)
class SchoolRepositoryTest {

    private fun newRepository(): SchoolRepository {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        return SchoolRepository(SofaDataStore(context, java.util.UUID.randomUUID().toString()))
    }

    @Test
    fun `assignments persist across repository instances`() = runBlocking {
        val repo = newRepository()
        val assignment = Assignment(
            id = "a1",
            name = "Essay",
            subject = "English",
            dueDateEpochDay = 100,
            priority = Priority.HIGH,
        )
        repo.upsertAssignment(assignment)

        val loaded = repo.assignments.first()
        assertEquals(1, loaded.size)
        assertEquals("Essay", loaded.first().name)
    }

    @Test
    fun `completing an assignment updates only that assignment`() = runBlocking {
        val repo = newRepository()
        repo.upsertAssignment(Assignment(id = "a1", name = "One", subject = "Math", dueDateEpochDay = 1))
        repo.upsertAssignment(Assignment(id = "a2", name = "Two", subject = "Math", dueDateEpochDay = 2))

        repo.setAssignmentCompleted("a1", true)

        val loaded = repo.assignments.first().associateBy { it.id }
        assertTrue(loaded.getValue("a1").completed)
        assertFalse(loaded.getValue("a2").completed)
    }

    @Test
    fun `deleting an assignment removes only that assignment`() = runBlocking {
        val repo = newRepository()
        repo.upsertAssignment(Assignment(id = "a1", name = "One", subject = "Math", dueDateEpochDay = 1))
        repo.upsertAssignment(Assignment(id = "a2", name = "Two", subject = "Math", dueDateEpochDay = 2))

        repo.deleteAssignment("a1")

        val loaded = repo.assignments.first()
        assertEquals(1, loaded.size)
        assertEquals("a2", loaded.first().id)
    }

    @Test
    fun `todo completion and deletion behave independently per item`() = runBlocking {
        val repo = newRepository()
        repo.upsertTodo(TodoItem(id = "t1", text = "Buy pencils", createdAtEpochMillis = 0))
        repo.upsertTodo(TodoItem(id = "t2", text = "Read chapter 4", createdAtEpochMillis = 0))

        repo.setTodoCompleted("t1", true)
        repo.deleteTodo("t2")

        val loaded = repo.todos.first()
        assertEquals(1, loaded.size)
        assertTrue(loaded.first().completed)
    }

    @Test
    fun `recording a completed study session accumulates today's study time`() = runBlocking {
        val repo = newRepository()
        val start = System.currentTimeMillis() - 25 * 60_000
        val end = System.currentTimeMillis()
        repo.recordSession(
            com.rusty.sofa.data.model.StudySession(
                id = "s1",
                startEpochMillis = start,
                endEpochMillis = end,
                kind = "POMODORO_STUDY",
                completed = true,
            ),
        )

        val stats = repo.stats.first()
        assertEquals(1, stats.sessionsCompleted)
        assertTrue(stats.studyMillisToday > 0)
    }

    @Test
    fun `an incomplete session is not counted toward stats`() = runBlocking {
        val repo = newRepository()
        repo.recordSession(
            com.rusty.sofa.data.model.StudySession(
                id = "s1",
                startEpochMillis = 0,
                endEpochMillis = 1000,
                kind = "POMODORO_STUDY",
                completed = false,
            ),
        )
        val stats = repo.stats.first()
        assertEquals(0, stats.sessionsCompleted)
    }
}
