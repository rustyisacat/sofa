package com.rusty.sofa.ui.school

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rusty.sofa.automation.AutomationEngine
import com.rusty.sofa.data.model.Assignment
import com.rusty.sofa.data.model.Note
import com.rusty.sofa.data.model.PomodoroConfig
import com.rusty.sofa.data.model.Priority
import com.rusty.sofa.data.model.StudySession
import com.rusty.sofa.data.model.StudyStats
import com.rusty.sofa.data.model.TodoItem
import com.rusty.sofa.data.repository.SchoolRepository
import com.rusty.sofa.network.laptop.LaptopCommand
import com.rusty.sofa.network.laptop.LaptopCommandRequest
import com.rusty.sofa.network.laptop.LaptopController
import com.rusty.sofa.system.DeviceController
import com.rusty.sofa.timer.TimerKind
import com.rusty.sofa.timer.TimerManager
import com.rusty.sofa.timer.TimerRunState
import com.rusty.sofa.timer.TimerState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class SchoolUiState(
    val assignments: List<Assignment> = emptyList(),
    val todos: List<TodoItem> = emptyList(),
    val notes: List<Note> = emptyList(),
    val stats: StudyStats = StudyStats(),
    val pomodoroConfig: PomodoroConfig = PomodoroConfig(),
    val timer: TimerState = TimerState(),
)

class SchoolViewModel(
    private val schoolRepository: SchoolRepository,
    val timerManager: TimerManager,
    private val laptopController: LaptopController,
    private val automationEngine: AutomationEngine,
    private val deviceController: DeviceController,
) : ViewModel() {

    private data class Part1(val assignments: List<Assignment>, val todos: List<TodoItem>, val notes: List<Note>)
    private data class Part2(val stats: StudyStats, val pomodoroConfig: PomodoroConfig, val timer: TimerState)

    private val part1 = combine(schoolRepository.assignments, schoolRepository.todos, schoolRepository.notes, ::Part1)
    private val part2 = combine(schoolRepository.stats, schoolRepository.pomodoroConfig, timerManager.state, ::Part2)

    val uiState: StateFlow<SchoolUiState> = combine(part1, part2) { p1, p2 ->
        SchoolUiState(p1.assignments, p1.todos, p1.notes, p2.stats, p2.pomodoroConfig, p2.timer)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SchoolUiState())

    private var sessionStartMillis: Long? = null

    // --- Study session controls ---

    fun startStudySession() {
        sessionStartMillis = System.currentTimeMillis()
        automationEngine.onStudyStarted()
    }

    fun startPomodoro() {
        startStudySession()
        timerManager.startPomodoro(uiState.value.pomodoroConfig)
    }

    fun advancePomodoro() {
        timerManager.advancePomodoro(uiState.value.pomodoroConfig)
    }

    fun startCustomCountdown(minutes: Int, label: String = "Timer") {
        timerManager.startCountdown(minutes * 60_000L, label, TimerKind.COUNTDOWN)
    }

    fun startStopwatch() = timerManager.startStopwatch("Study stopwatch")
    fun pauseTimer() = timerManager.pause()
    fun resumeTimer() = timerManager.resume()
    fun resetTimer() = timerManager.reset()

    fun finishStudying() {
        viewModelScope.launch {
            val start = sessionStartMillis
            val wasRunningPomodoro = uiState.value.timer.kind == TimerKind.POMODORO_STUDY &&
                uiState.value.timer.runState == TimerRunState.RUNNING
            if (start != null) {
                schoolRepository.recordSession(
                    StudySession(
                        id = schoolRepository.newId(),
                        startEpochMillis = start,
                        endEpochMillis = System.currentTimeMillis(),
                        kind = uiState.value.timer.kind.name,
                        completed = wasRunningPomodoro || (System.currentTimeMillis() - start) > 60_000,
                    ),
                )
            }
            sessionStartMillis = null
            timerManager.reset()
            automationEngine.onStudyFinished()
        }
    }

    fun savePomodoroConfig(config: PomodoroConfig) {
        viewModelScope.launch { schoolRepository.savePomodoroConfig(config) }
    }

    // --- Assignments ---

    fun addOrUpdateAssignment(assignment: Assignment) {
        viewModelScope.launch { schoolRepository.upsertAssignment(assignment) }
    }

    fun deleteAssignment(id: String) {
        viewModelScope.launch { schoolRepository.deleteAssignment(id) }
    }

    fun setAssignmentCompleted(id: String, completed: Boolean) {
        viewModelScope.launch { schoolRepository.setAssignmentCompleted(id, completed) }
    }

    fun newAssignment(name: String, subject: String, description: String, dueDate: LocalDate, dueTimeMinutes: Int, priority: Priority) {
        addOrUpdateAssignment(
            Assignment(
                id = schoolRepository.newId(),
                name = name,
                subject = subject,
                description = description,
                dueDateEpochDay = dueDate.toEpochDay(),
                dueTimeMinutes = dueTimeMinutes,
                priority = priority,
            ),
        )
    }

    // --- Todos ---

    fun addTodo(text: String, priority: Priority = Priority.MEDIUM, dueDateEpochDay: Long? = null) {
        viewModelScope.launch {
            schoolRepository.upsertTodo(
                TodoItem(
                    id = schoolRepository.newId(),
                    text = text,
                    priority = priority,
                    dueDateEpochDay = dueDateEpochDay,
                    createdAtEpochMillis = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun setTodoCompleted(id: String, completed: Boolean) {
        viewModelScope.launch { schoolRepository.setTodoCompleted(id, completed) }
    }

    fun deleteTodo(id: String) {
        viewModelScope.launch { schoolRepository.deleteTodo(id) }
    }

    // --- Notes ---

    fun saveNote(id: String?, text: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            schoolRepository.upsertNote(
                Note(
                    id = id ?: schoolRepository.newId(),
                    text = text,
                    createdAtEpochMillis = now,
                    updatedAtEpochMillis = now,
                ),
            )
        }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch { schoolRepository.deleteNote(id) }
    }

    // --- Study controls delegating to laptop ---

    fun lockLaptop() = viewModelScope.launch { laptopController.send(LaptopCommandRequest(LaptopCommand.LOCK)) }
    fun sleepLaptop() = viewModelScope.launch { laptopController.send(LaptopCommandRequest(LaptopCommand.SLEEP)) }
    fun openCalculatorOnLaptop() = viewModelScope.launch { laptopController.send(LaptopCommandRequest(LaptopCommand.OPEN_CALCULATOR)) }
}
