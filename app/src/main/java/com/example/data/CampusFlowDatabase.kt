package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

// --- entities ---

/**
 * Class schedule entity (aliased as ClassEntity for local schedule persistence)
 */
typealias ClassEntity = TimetableEntry

@Entity(tableName = "timetable")
data class TimetableEntry(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val subject: String,
    val dayOfWeek: Int, // 1 = Monday, 2 = Tuesday, ..., 7 = Sunday
    val startTime: String, // HH:mm (e.g. "09:00")
    val endTime: String, // HH:mm (e.g. "09:50")
    val classroom: String,
    val teacher: String,
    val type: String = "Lecture" // Lecture, Practical, Break, Seminar
)

@Entity(tableName = "exams")
data class Exam(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val subject: String,
    val dateString: String, // YYYY-MM-DD
    val timeString: String, // HH:mm
    val venue: String,
    val notes: String = "",
    val countdownDays: Int = 0,
    val reminderMode: String = "Alarm" // "Notification" or "Alarm"
)

@Entity(tableName = "assignments")
data class Assignment(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val subject: String,
    val title: String,
    val description: String,
    val dueDateString: String, // YYYY-MM-DD
    val isCompleted: Boolean = false,
    val priority: String = "Medium", // High, Medium, Low
    val reminderMode: String = "Notification" // "Notification" or "Alarm"
)

@Entity(tableName = "attendance")
data class SubjectAttendance(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val subject: String,
    val totalLectures: Int = 0,
    val attended: Int = 0,
    val missed: Int = 0
)

@Entity(tableName = "holidays")
data class Holiday(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val dateString: String, // YYYY-MM-DD
    val isCustom: Boolean = false
)

@Entity(tableName = "notes")
data class SubjectNote(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val subject: String,
    val title: String,
    val content: String,
    val type: String, // Text, Link, Voice, PDF, Image, Document, Photo, File
    val linkUrl: String? = null,
    val filePath: String? = null,
    val fileName: String? = null,
    val fileSize: String? = null,
    val mimeType: String? = null,
    val isShared: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val message: String,
    val type: String, // lecture, exam, assignment, general, academic_task
    val triggerTime: Long, // Epoch Milliseconds
    val isActive: Boolean = true,
    val associatedRefId: Int? = null,
    val reminderMode: String = "Notification" // "Notification" or "Alarm"
)

/**
 * Privacy-First Academic Task Entity
 * Stored with minimal required academic fields. No personal or sender info is stored.
 */
@Entity(tableName = "academic_tasks")
data class AcademicTask(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val userId: String = "default_user",
    val subject: String,
    val task: String, // Title / Task name e.g. "Assignment 2", "Practical 3"
    val type: String = "Assignment", // Assignment, Practical, Project, Exam, Test, Viva, Lab, Homework, Internal, Presentation, Seminar
    val description: String = "",
    val dueDate: String, // YYYY-MM-DD
    val dueTime: String = "23:59", // HH:mm
    val status: String = "Pending", // Pending, Completed
    val reminderEnabled: Boolean = true,
    val reminderTiming: String = "1_day_before", // "3_days_before", "1_day_before", "on_due_date"
    val sourceGroup: String = "FY B.Sc. CS",
    val isConfirmed: Boolean = true,
    val confidence: Float = 1.0f,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Privacy-First Academic Detection Configuration
 * Completely opt-in. Controls permission, selected source, detection status, and notifications.
 */
@Entity(tableName = "academic_detection_configs")
data class AcademicDetectionConfig(
    @PrimaryKey val id: String = "detection_config",
    val userId: String = "default_user",
    val isPermissionGranted: Boolean = false, // Master user permission (strictly opt-in)
    val isDetectionEnabled: Boolean = false, // Detection ON / OFF
    val selectedSourceGroup: String = "FY B.Sc. CS", // Only this selected source can be processed
    val areNotificationsEnabled: Boolean = true, // Notification ON / OFF
    val reminderTiming: String = "1_day_before", // "3_days_before", "1_day_before", "on_due_date"
    val lastProcessedTimestamp: Long = 0L,
    val totalDetectedCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

// --- DAO ---

@Dao
interface CampusFlowDao {
    // Timetable
    @Query("SELECT * FROM timetable ORDER BY dayOfWeek ASC, startTime ASC")
    fun getTimetableFlow(): Flow<List<TimetableEntry>>

    @Query("SELECT * FROM timetable")
    suspend fun getTimetableList(): List<TimetableEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimetable(entry: TimetableEntry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimetableEntries(entries: List<TimetableEntry>)

    @Delete
    suspend fun deleteTimetable(entry: TimetableEntry)

    @Query("DELETE FROM timetable")
    suspend fun clearTimetable()

    // Exams
    @Query("SELECT * FROM exams ORDER BY dateString ASC, timeString ASC")
    fun getExamsFlow(): Flow<List<Exam>>

    @Query("SELECT * FROM exams")
    suspend fun getExamsList(): List<Exam>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExam(exam: Exam)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExams(exams: List<Exam>)

    @Delete
    suspend fun deleteExam(exam: Exam)

    @Query("DELETE FROM exams")
    suspend fun clearExams()

    // Assignments
    @Query("SELECT * FROM assignments ORDER BY dueDateString ASC")
    fun getAssignmentsFlow(): Flow<List<Assignment>>

    @Query("SELECT * FROM assignments")
    suspend fun getAssignmentsList(): List<Assignment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssignment(assignment: Assignment)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssignments(assignments: List<Assignment>)

    @Delete
    suspend fun deleteAssignment(assignment: Assignment)

    @Query("DELETE FROM assignments")
    suspend fun clearAssignments()

    // Attendance
    @Query("SELECT * FROM attendance ORDER BY subject ASC")
    fun getAttendanceFlow(): Flow<List<SubjectAttendance>>

    @Query("SELECT * FROM attendance")
    suspend fun getAttendanceList(): List<SubjectAttendance>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(attendance: SubjectAttendance)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendanceList(attendanceList: List<SubjectAttendance>)

    @Delete
    suspend fun deleteAttendance(attendance: SubjectAttendance)

    @Query("DELETE FROM attendance")
    suspend fun clearAttendance()

    // Holidays
    @Query("SELECT * FROM holidays ORDER BY dateString ASC")
    fun getHolidaysFlow(): Flow<List<Holiday>>

    @Query("SELECT * FROM holidays")
    suspend fun getHolidaysList(): List<Holiday>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHoliday(holiday: Holiday)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHolidays(holidays: List<Holiday>)

    @Delete
    suspend fun deleteHoliday(holiday: Holiday)

    @Query("DELETE FROM holidays")
    suspend fun clearHolidays()

    // Notes
    @Query("SELECT * FROM notes ORDER BY timestamp DESC")
    fun getNotesFlow(): Flow<List<SubjectNote>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: SubjectNote)

    @Delete
    suspend fun deleteNote(note: SubjectNote)

    @Query("DELETE FROM notes")
    suspend fun clearNotes()

    // Reminders CRUD
    @Query("SELECT * FROM reminders ORDER BY triggerTime ASC")
    fun getRemindersFlow(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders")
    suspend fun getRemindersList(): List<Reminder>

    @Query("SELECT * FROM reminders WHERE isActive = 1")
    suspend fun getActiveReminders(): List<Reminder>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: Reminder)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminders(reminders: List<Reminder>)

    @Delete
    suspend fun deleteReminder(reminder: Reminder)

    @Query("DELETE FROM reminders")
    suspend fun clearReminders()

    // --- Subscriptions & Plans ---
    @Query("SELECT * FROM subscription_plans WHERE isActive = 1 ORDER BY monthlyPrice ASC")
    fun getSubscriptionPlansFlow(): Flow<List<SubscriptionPlan>>

    @Query("SELECT * FROM subscription_plans")
    suspend fun getAllSubscriptionPlans(): List<SubscriptionPlan>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: SubscriptionPlan)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlans(plans: List<SubscriptionPlan>)

    @Query("DELETE FROM subscription_plans WHERE id = :planId")
    suspend fun deletePlanById(planId: String)

    @Query("SELECT * FROM user_subscriptions WHERE userId = :userId")
    fun getUserSubscriptionFlow(userId: String = "default_user"): Flow<UserSubscription?>

    @Query("SELECT * FROM user_subscriptions WHERE userId = :userId")
    suspend fun getUserSubscription(userId: String = "default_user"): UserSubscription?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserSubscription(subscription: UserSubscription)

    @Query("SELECT * FROM subscription_usages WHERE userId = :userId")
    fun getUserUsageFlow(userId: String = "default_user"): Flow<SubscriptionUsage?>

    @Query("SELECT * FROM subscription_usages WHERE userId = :userId")
    suspend fun getUserUsage(userId: String = "default_user"): SubscriptionUsage?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserUsage(usage: SubscriptionUsage)

    @Query("SELECT * FROM subscription_invoices WHERE userId = :userId ORDER BY timestamp DESC")
    fun getUserInvoicesFlow(userId: String = "default_user"): Flow<List<SubscriptionInvoice>>

    @Query("SELECT * FROM subscription_invoices ORDER BY timestamp DESC")
    fun getAllInvoicesFlow(): Flow<List<SubscriptionInvoice>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoice(invoice: SubscriptionInvoice)

    @Query("SELECT * FROM subscription_coupons")
    fun getCouponsFlow(): Flow<List<Coupon>>

    @Query("SELECT * FROM subscription_coupons WHERE code = :code AND isActive = 1 LIMIT 1")
    suspend fun getCouponByCode(code: String): Coupon?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoupon(coupon: Coupon)

    @Query("SELECT * FROM student_verifications WHERE userId = :userId")
    fun getStudentVerificationFlow(userId: String = "default_user"): Flow<StudentVerification?>

    @Query("SELECT * FROM student_verifications")
    fun getAllStudentVerificationsFlow(): Flow<List<StudentVerification>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudentVerification(verification: StudentVerification)

    // --- Payment Gateway Configuration ---
    @Query("SELECT * FROM payment_gateway_configs WHERE id = 'primary_config' LIMIT 1")
    fun getPaymentGatewayConfigFlow(): Flow<PaymentGatewayConfig?>

    @Query("SELECT * FROM payment_gateway_configs WHERE id = 'primary_config' LIMIT 1")
    suspend fun getPaymentGatewayConfig(): PaymentGatewayConfig?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaymentGatewayConfig(config: PaymentGatewayConfig)

    // --- User Store Private Files ---
    @Query("SELECT * FROM user_store_files WHERE ownerEmail = :ownerEmail ORDER BY uploadTimestamp DESC")
    fun getUserStoreFilesFlow(ownerEmail: String): Flow<List<UserStoreFile>>

    @Query("SELECT * FROM user_store_files WHERE ownerEmail = :ownerEmail")
    suspend fun getUserStoreFilesList(ownerEmail: String): List<UserStoreFile>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserStoreFile(file: UserStoreFile)

    @Query("UPDATE user_store_files SET fileName = :newName WHERE id = :fileId AND ownerEmail = :ownerEmail")
    suspend fun renameUserStoreFile(fileId: String, ownerEmail: String, newName: String)

    @Query("DELETE FROM user_store_files WHERE id = :fileId AND ownerEmail = :ownerEmail")
    suspend fun deleteUserStoreFile(fileId: String, ownerEmail: String)

    // --- Privacy-First Academic Tasks ---
    @Query("SELECT * FROM academic_tasks WHERE userId = :userId ORDER BY dueDate ASC, dueTime ASC")
    fun getAcademicTasksFlow(userId: String = "default_user"): Flow<List<AcademicTask>>

    @Query("SELECT * FROM academic_tasks WHERE userId = :userId ORDER BY dueDate ASC")
    suspend fun getAllAcademicTasks(userId: String = "default_user"): List<AcademicTask>

    @Query("SELECT * FROM academic_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getAcademicTaskById(taskId: String): AcademicTask?

    @Query("SELECT * FROM academic_tasks WHERE userId = :userId AND LOWER(TRIM(subject)) = LOWER(TRIM(:subject)) AND LOWER(TRIM(task)) = LOWER(TRIM(:task)) AND LOWER(type) = LOWER(:type) AND dueDate = :dueDate LIMIT 1")
    suspend fun findDuplicateAcademicTask(userId: String, subject: String, task: String, type: String, dueDate: String): AcademicTask?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAcademicTask(task: AcademicTask)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAcademicTasks(tasks: List<AcademicTask>)

    @Update
    suspend fun updateAcademicTask(task: AcademicTask)

    @Delete
    suspend fun deleteAcademicTask(task: AcademicTask)

    @Query("DELETE FROM academic_tasks WHERE id = :taskId AND userId = :userId")
    suspend fun deleteAcademicTaskById(taskId: String, userId: String = "default_user")

    @Query("DELETE FROM academic_tasks WHERE userId = :userId")
    suspend fun deleteAllAcademicTasks(userId: String = "default_user")

    // --- Academic Detection Config ---
    @Query("SELECT * FROM academic_detection_configs WHERE userId = :userId LIMIT 1")
    fun getDetectionConfigFlow(userId: String = "default_user"): Flow<AcademicDetectionConfig?>

    @Query("SELECT * FROM academic_detection_configs WHERE userId = :userId LIMIT 1")
    suspend fun getDetectionConfig(userId: String = "default_user"): AcademicDetectionConfig?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDetectionConfig(config: AcademicDetectionConfig)

    @Query("DELETE FROM academic_detection_configs WHERE userId = :userId")
    suspend fun deleteDetectionConfig(userId: String = "default_user")
}

// --- Database ---

@Database(
    entities = [
        TimetableEntry::class,
        Exam::class,
        Assignment::class,
        SubjectAttendance::class,
        Holiday::class,
        SubjectNote::class,
        Reminder::class,
        SubscriptionPlan::class,
        PaymentGatewayConfig::class,
        UserSubscription::class,
        SubscriptionUsage::class,
        SubscriptionInvoice::class,
        Coupon::class,
        StudentVerification::class,
        UserStoreFile::class,
        AcademicTask::class,
        AcademicDetectionConfig::class
    ],
    version = 7,
    exportSchema = false
)
abstract class CampusFlowDatabase : RoomDatabase() {
    abstract fun dao(): CampusFlowDao
}
