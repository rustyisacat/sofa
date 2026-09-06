package com.rusty.sofa.data.repository

import com.rusty.sofa.data.model.Assignment
import com.rusty.sofa.data.model.Note
import com.rusty.sofa.data.model.PomodoroConfig
import com.rusty.sofa.data.model.StudySession
import com.rusty.sofa.data.model.StudyStats
import com.rusty.sofa.data.model.TodoItem
import com.rusty.sofa.data.store.SofaDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale
import java.util.UUID

class SchoolRepository(private val store: SofaDataStore) {

    val assignments: Flow<List<Assignment>> =
        store.listFlowOf(SofaDataStore.KEY_ASSIGNMENTS, Assignment.serializer())

    val todos: Flow<List<TodoItem>> =
        store.listFlowOf(SofaDataStore.KEY_TODOS, TodoItem.serializer())

    val notes: Flow<List<Note>> =
        store.listFlowOf(SofaDataStore.KEY_NOTES, Note.serializer())

    val sessions: Flow<List<StudySession>> =
        store.listFlowOf(SofaDataStore.KEY_STUDY_SESSIONS, StudySession.serializer())

    val pomodoroConfig: Flow<PomodoroConfig> =
        store.flowOf(SofaDataStore.KEY_POMODORO_CONFIG, PomodoroConfig.serializer(), PomodoroConfig())

    val stats: Flow<StudyStats> =
        store.flowOf(SofaDataStore.KEY_STUDY_STATS, StudyStats.serializer(), StudyStats())

    suspend fun savePomodoroConfig(config: PomodoroConfig) {
        store.save(SofaDataStore.KEY_POMODORO_CONFIG, PomodoroConfig.serializer(), config)
    }

    suspend fun upsertAssignment(assignment: Assignment) {
        val list = assignments.first().filterNot { it.id == assignment.id } + assignment
        store.saveList(SofaDataStore.KEY_ASSIGNMENTS, Assignment.serializer(), list)
    }

    suspend fun deleteAssignment(id: String) {
        val list = assignments.first().filterNot { it.id == id }
        store.saveList(SofaDataStore.KEY_ASSIGNMENTS, Assignment.serializer(), list)
    }

    suspend fun setAssignmentCompleted(id: String, completed: Boolean) {
        val list = assignments.first().map { if (it.id == id) it.copy(completed = completed) else it }
        store.saveList(SofaDataStore.KEY_ASSIGNMENTS, Assignment.serializer(), list)
    }

    suspend fun upsertTodo(todo: TodoItem) {
        val list = todos.first().filterNot { it.id == todo.id } + todo
        store.saveList(SofaDataStore.KEY_TODOS, TodoItem.serializer(), list)
    }

    suspend fun deleteTodo(id: String) {
        val list = todos.first().filterNot { it.id == id }
        store.saveList(SofaDataStore.KEY_TODOS, TodoItem.serializer(), list)
    }

    suspend fun setTodoCompleted(id: String, completed: Boolean) {
        val list = todos.first().map { if (it.id == id) it.copy(completed = completed) else it }
        store.saveList(SofaDataStore.KEY_TODOS, TodoItem.serializer(), list)
    }

    suspend fun upsertNote(note: Note) {
        val list = notes.first().filterNot { it.id == note.id } + note
        store.saveList(SofaDataStore.KEY_NOTES, Note.serializer(), list)
    }

    suspend fun deleteNote(id: String) {
        val list = notes.first().filterNot { it.id == id }
        store.saveList(SofaDataStore.KEY_NOTES, Note.serializer(), list)
    }

    fun newId(): String = UUID.randomUUID().toString()

    /** Records a finished/aborted study interval and rolls it into the running stats. */
    suspend fun recordSession(session: StudySession) {
        val list = (sessions.first() + session).takeLast(500)
        store.saveList(SofaDataStore.KEY_STUDY_SESSIONS, StudySession.serializer(), list)

        if (!session.completed) return
        val today = LocalDate.now().toEpochDay()
        val weekStart = LocalDate.now()
            .with(WeekFields.of(Locale.getDefault()).dayOfWeek(), 1)
            .toEpochDay()
        val durationMillis = session.endEpochMillis - session.startEpochMillis
        val prev = stats.first()

        val sameDay = prev.statsEpochDay == today
        val sameWeek = prev.weekStartEpochDay == weekStart
        val streak = when {
            prev.lastStudyEpochDay == null -> 1
            prev.lastStudyEpochDay == today -> prev.currentStreakDays
            prev.lastStudyEpochDay == today - 1 -> prev.currentStreakDays + 1
            else -> 1
        }

        val updated = prev.copy(
            sessionsCompleted = prev.sessionsCompleted + 1,
            studyMillisToday = if (sameDay) prev.studyMillisToday + durationMillis else durationMillis,
            studyMillisThisWeek = if (sameWeek) prev.studyMillisThisWeek + durationMillis else durationMillis,
            currentStreakDays = streak,
            lastStudyEpochDay = today,
            statsEpochDay = today,
            weekStartEpochDay = weekStart,
        )
        store.save(SofaDataStore.KEY_STUDY_STATS, StudyStats.serializer(), updated)
    }
}
