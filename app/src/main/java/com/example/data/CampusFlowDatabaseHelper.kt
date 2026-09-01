package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow

/**
 * CampusFlowDatabaseHelper
 * High-performance, coroutine-safe Helper class wrapping Room SQLite database operations.
 * Handles the complete lifecycle and CRUD logic for classes, reminders, attendance, and assignments.
 */
class CampusFlowDatabaseHelper(context: Context) {

    private val repository = CampusFlowRepository(context)
    private val dao = repository.dao

    // ==========================================
    // 1. CLASSES (TimetableEntry Table) CRUD
    // ==========================================

    fun getAllClassesFlow(): Flow<List<TimetableEntry>> = repository.timetableFlow

    suspend fun getAllClassesList(): List<TimetableEntry> = withContext(Dispatchers.IO) {
        dao.getTimetableList()
    }

    suspend fun insertClass(entry: TimetableEntry) = withContext(Dispatchers.IO) {
        dao.insertTimetable(entry)
    }

    suspend fun insertClasses(entries: List<TimetableEntry>) = withContext(Dispatchers.IO) {
        dao.insertTimetableEntries(entries)
    }

    suspend fun deleteClass(entry: TimetableEntry) = withContext(Dispatchers.IO) {
        dao.deleteTimetable(entry)
    }

    suspend fun clearAllClasses() = withContext(Dispatchers.IO) {
        dao.clearTimetable()
    }

    // ==========================================
    // 2. REMINDERS Table CRUD
    // ==========================================

    fun getAllRemindersFlow(): Flow<List<Reminder>> = repository.remindersFlow

    suspend fun getAllRemindersList(): List<Reminder> = withContext(Dispatchers.IO) {
        dao.getRemindersList()
    }

    suspend fun getActiveRemindersList(): List<Reminder> = withContext(Dispatchers.IO) {
        dao.getActiveReminders()
    }

    suspend fun insertReminder(reminder: Reminder) = withContext(Dispatchers.IO) {
        dao.insertReminder(reminder)
    }

    suspend fun insertReminders(reminders: List<Reminder>) = withContext(Dispatchers.IO) {
        dao.insertReminders(reminders)
    }

    suspend fun deleteReminder(reminder: Reminder) = withContext(Dispatchers.IO) {
        dao.deleteReminder(reminder)
    }

    suspend fun clearAllReminders() = withContext(Dispatchers.IO) {
        dao.clearReminders()
    }

    // ==========================================
    // 3. ATTENDANCE Table CRUD
    // ==========================================

    fun getAllAttendanceFlow(): Flow<List<SubjectAttendance>> = repository.attendanceFlow

    suspend fun getAllAttendanceList(): List<SubjectAttendance> = withContext(Dispatchers.IO) {
        dao.getAttendanceList()
    }

    suspend fun insertAttendance(attendance: SubjectAttendance) = withContext(Dispatchers.IO) {
        dao.insertAttendance(attendance)
    }

    suspend fun insertAttendanceList(list: List<SubjectAttendance>) = withContext(Dispatchers.IO) {
        dao.insertAttendanceList(list)
    }

    suspend fun deleteAttendance(attendance: SubjectAttendance) = withContext(Dispatchers.IO) {
        dao.deleteAttendance(attendance)
    }

    // ==========================================
    // 4. ASSIGNMENTS Table CRUD
    // ==========================================

    fun getAllAssignmentsFlow(): Flow<List<Assignment>> = repository.assignmentsFlow

    suspend fun getAllAssignmentsList(): List<Assignment> = withContext(Dispatchers.IO) {
        dao.getAssignmentsList()
    }

    suspend fun insertAssignment(assignment: Assignment) = withContext(Dispatchers.IO) {
        dao.insertAssignment(assignment)
    }

    suspend fun insertAssignments(assignments: List<Assignment>) = withContext(Dispatchers.IO) {
        dao.insertAssignments(assignments)
    }

    suspend fun deleteAssignment(assignment: Assignment) = withContext(Dispatchers.IO) {
        dao.deleteAssignment(assignment)
    }

    suspend fun clearAllAssignments() = withContext(Dispatchers.IO) {
        dao.clearAssignments()
    }
}
