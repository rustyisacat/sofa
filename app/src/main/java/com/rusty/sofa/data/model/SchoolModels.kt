package com.rusty.sofa.data.model

import kotlinx.serialization.Serializable

enum class Priority { LOW, MEDIUM, HIGH }

@Serializable
data class Assignment(
    val id: String,
    val name: String,
    val subject: String,
    val description: String = "",
    val dueDateEpochDay: Long,
    val dueTimeMinutes: Int = 23 * 60 + 59,
    val priority: Priority = Priority.MEDIUM,
    val completed: Boolean = false,
)

@Serializable
data class TodoItem(
    val id: String,
    val text: String,
    val priority: Priority = Priority.MEDIUM,
    val dueDateEpochDay: Long? = null,
    val completed: Boolean = false,
    val createdAtEpochMillis: Long,
)

@Serializable
data class Note(
    val id: String,
    val text: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

@Serializable
data class StudySession(
    val id: String,
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val kind: String,
    val completed: Boolean,
)

@Serializable
data class PomodoroConfig(
    val studyMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val sessionsBeforeLongBreak: Int = 4,
)

@Serializable
data class StudyStats(
    val sessionsCompleted: Int = 0,
    val studyMillisToday: Long = 0,
    val studyMillisThisWeek: Long = 0,
    val currentStreakDays: Int = 0,
    val lastStudyEpochDay: Long? = null,
    val statsEpochDay: Long = 0,
    val weekStartEpochDay: Long = 0,
)
