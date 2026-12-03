package com.example.data

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class CampusFlowRepository(private val context: Context) {

    private val db: CampusFlowDatabase by lazy {
        Room.databaseBuilder(
            context.applicationContext,
            CampusFlowDatabase::class.java,
            "campusflow_db"
        ).fallbackToDestructiveMigration()
         .build()
    }

    val dao: CampusFlowDao get() = db.dao()

    // Exposed Flows for UI
    val timetableFlow: Flow<List<TimetableEntry>> = dao.getTimetableFlow()
    val examsFlow: Flow<List<Exam>> = dao.getExamsFlow()
    val assignmentsFlow: Flow<List<Assignment>> = dao.getAssignmentsFlow()
    val attendanceFlow: Flow<List<SubjectAttendance>> = dao.getAttendanceFlow()
    val holidaysFlow: Flow<List<Holiday>> = dao.getHolidaysFlow()
    val notesFlow: Flow<List<SubjectNote>> = dao.getNotesFlow()
    val remindersFlow: Flow<List<Reminder>> = dao.getRemindersFlow()

    val subscriptionPlansFlow: Flow<List<SubscriptionPlan>> = dao.getSubscriptionPlansFlow()
    val paymentGatewayConfigFlow: Flow<PaymentGatewayConfig?> = dao.getPaymentGatewayConfigFlow()
    val userSubscriptionFlow: Flow<UserSubscription?> = dao.getUserSubscriptionFlow()
    val userUsageFlow: Flow<SubscriptionUsage?> = dao.getUserUsageFlow()
    val userInvoicesFlow: Flow<List<SubscriptionInvoice>> = dao.getUserInvoicesFlow()
    val couponsFlow: Flow<List<Coupon>> = dao.getCouponsFlow()
    val studentVerificationFlow: Flow<StudentVerification?> = dao.getStudentVerificationFlow()
    val allStudentVerificationsFlow: Flow<List<StudentVerification>> = dao.getAllStudentVerificationsFlow()

    fun getUserStoreFilesFlow(ownerEmail: String): Flow<List<UserStoreFile>> = dao.getUserStoreFilesFlow(ownerEmail)
    suspend fun insertUserStoreFile(file: UserStoreFile) = dao.insertUserStoreFile(file)
    suspend fun renameUserStoreFile(fileId: String, ownerEmail: String, newName: String) = dao.renameUserStoreFile(fileId, ownerEmail, newName)
    suspend fun deleteUserStoreFile(fileId: String, ownerEmail: String) = dao.deleteUserStoreFile(fileId, ownerEmail)

    // Academic Tasks & Privacy-First Detection
    fun getAcademicTasksFlow(userId: String = "default_user"): Flow<List<AcademicTask>> = dao.getAcademicTasksFlow(userId)
    suspend fun getAllAcademicTasks(userId: String = "default_user"): List<AcademicTask> = dao.getAllAcademicTasks(userId)
    suspend fun getAcademicTaskById(taskId: String): AcademicTask? = dao.getAcademicTaskById(taskId)
    suspend fun insertAcademicTask(task: AcademicTask) = dao.insertAcademicTask(task)
    suspend fun insertAcademicTasks(tasks: List<AcademicTask>) = dao.insertAcademicTasks(tasks)
    suspend fun updateAcademicTask(task: AcademicTask) = dao.updateAcademicTask(task)
    suspend fun deleteAcademicTask(task: AcademicTask) = dao.deleteAcademicTask(task)
    suspend fun deleteAcademicTaskById(taskId: String, userId: String = "default_user") = dao.deleteAcademicTaskById(taskId, userId)
    suspend fun deleteAllAcademicTasks(userId: String = "default_user") = dao.deleteAllAcademicTasks(userId)

    fun getDetectionConfigFlow(userId: String = "default_user"): Flow<AcademicDetectionConfig?> = dao.getDetectionConfigFlow(userId)
    suspend fun getDetectionConfig(userId: String = "default_user"): AcademicDetectionConfig? = dao.getDetectionConfig(userId)
    suspend fun saveDetectionConfig(config: AcademicDetectionConfig) = dao.insertDetectionConfig(config)
    suspend fun deleteDetectionConfig(userId: String = "default_user") = dao.deleteDetectionConfig(userId)
    suspend fun findDuplicateAcademicTask(userId: String, subject: String, task: String, type: String, dueDate: String): AcademicTask? =
        dao.findDuplicateAcademicTask(userId, subject, task, type, dueDate)

    /**
     * Seeds Shiva's supplied timetable only in the personal APK, and only when
     * the local timetable is completely empty. Public builds never call this.
     */
    suspend fun seedPersonalTimetableIfEmpty() {
        if (!com.example.BuildConfig.IS_PERSONAL_EDITION) return
        if (dao.getTimetableList().isNotEmpty()) return

        val entries = listOf(
            TimetableEntry(subject = "DLLE", dayOfWeek = 1, startTime = "09:40", endTime = "10:30", classroom = "405", teacher = "Alisha F"),
            TimetableEntry(subject = "Design & Analysis of Algorithms", dayOfWeek = 1, startTime = "10:30", endTime = "11:20", classroom = "G2", teacher = "Rinki D"),
            TimetableEntry(subject = "Introduction to Insurance", dayOfWeek = 1, startTime = "11:20", endTime = "12:10", classroom = "G2", teacher = "Prachi S"),
            TimetableEntry(subject = "Computer Science Practical-2 (OOP)", dayOfWeek = 1, startTime = "12:10", endTime = "13:50", classroom = "101", teacher = "AbuBakar P", type = "Practical"),

            TimetableEntry(subject = "DLLE", dayOfWeek = 2, startTime = "09:40", endTime = "10:30", classroom = "405", teacher = "Alisha F"),
            TimetableEntry(subject = "Object Oriented Programming", dayOfWeek = 2, startTime = "10:30", endTime = "11:20", classroom = "G2", teacher = "Abubakar P"),
            TimetableEntry(subject = "Marketing Mix - II", dayOfWeek = 2, startTime = "11:20", endTime = "12:10", classroom = "G2", teacher = "Simran K"),
            TimetableEntry(subject = "Web Technologies", dayOfWeek = 2, startTime = "12:10", endTime = "13:50", classroom = "101", teacher = "Misba T"),

            TimetableEntry(subject = "Environmental Management & Sustainable Development II", dayOfWeek = 3, startTime = "09:40", endTime = "10:30", classroom = "G2", teacher = "Shristi S"),
            TimetableEntry(subject = "Object Oriented Programming", dayOfWeek = 3, startTime = "10:30", endTime = "11:20", classroom = "G2", teacher = "Abubakar P"),
            TimetableEntry(subject = "Marketing Mix - II", dayOfWeek = 3, startTime = "11:20", endTime = "12:10", classroom = "G2", teacher = "Simran K"),
            TimetableEntry(subject = "Web Technologies", dayOfWeek = 3, startTime = "12:10", endTime = "13:50", classroom = "101", teacher = "Misba T"),

            TimetableEntry(subject = "Environmental Management & Sustainable Development II", dayOfWeek = 4, startTime = "09:40", endTime = "10:30", classroom = "G2", teacher = "Shristi S"),
            TimetableEntry(subject = "हिन्दी भाषा - कौशल के आधार", dayOfWeek = 4, startTime = "10:30", endTime = "11:20", classroom = "G2", teacher = "Shilpashri J"),
            TimetableEntry(subject = "Elementary Statistics II", dayOfWeek = 4, startTime = "11:20", endTime = "12:10", classroom = "G2", teacher = "Prapti V"),
            TimetableEntry(subject = "Computer Science Practical-2 (DAA)", dayOfWeek = 4, startTime = "12:10", endTime = "13:50", classroom = "101", teacher = "Rinki D", type = "Practical"),

            TimetableEntry(subject = "Elementary Statistics II", dayOfWeek = 5, startTime = "09:40", endTime = "10:30", classroom = "G2", teacher = "Prapti V"),
            TimetableEntry(subject = "हिन्दी भाषा - कौशल के आधार", dayOfWeek = 5, startTime = "10:30", endTime = "11:20", classroom = "G2", teacher = "Shilpashri J"),
            TimetableEntry(subject = "Introduction to Insurance", dayOfWeek = 5, startTime = "11:20", endTime = "12:10", classroom = "G2", teacher = "Prachi S"),
            TimetableEntry(subject = "Advanced Python Programming", dayOfWeek = 5, startTime = "12:10", endTime = "13:50", classroom = "101", teacher = "Jayashree B"),

            TimetableEntry(subject = "Elementary Statistics II", dayOfWeek = 6, startTime = "10:30", endTime = "11:20", classroom = "G2", teacher = "Prapti V"),
            TimetableEntry(subject = "Design & Analysis of Algorithms", dayOfWeek = 6, startTime = "11:20", endTime = "12:10", classroom = "G2", teacher = "Rinki D"),
            TimetableEntry(subject = "Advanced Python Programming", dayOfWeek = 6, startTime = "12:10", endTime = "13:50", classroom = "101", teacher = "Jayashree B")
        )
        dao.insertTimetableEntries(entries)
    }

    suspend fun prepopulateIfEmpty() {
        val localCurrencySymbol = "₹"

        // Prepopulate payment gateway config if empty
        val existingConfig = dao.getPaymentGatewayConfig()
        if (existingConfig == null) {
            dao.insertPaymentGatewayConfig(
                PaymentGatewayConfig(
                    id = "primary_config",
                    provider = "Generic Payment Gateway",
                    merchantId = "",
                    merchantName = "Campus Flow Education Pvt Ltd",
                    upiVpa = "campusflow@upi",
                    apiKeyId = "",
                    apiSecretKey = "",
                    webhookSecret = "",
                    bankName = "HDFC Bank",
                    bankAccountNo = "",
                    bankIfsc = "",
                    currency = "₹",
                    isUpiEnabled = true,
                    isGooglePayEnabled = true,
                    isPhonePeEnabled = true,
                    isPaytmEnabled = true,
                    isCardsEnabled = true,
                    isNetBankingEnabled = true
                )
            )
        }

        // Prepopulate default subscription plans if empty, using local currency
        val existingPlans = dao.getAllSubscriptionPlans()
        if (existingPlans.isEmpty()) {
            val defaultPlans = listOf(
                SubscriptionPlan(
                    id = "free_student",
                    name = "Free Student",
                    description = "Standard Access for campus students with essential academic tools.",
                    monthlyPrice = 0.0,
                    yearlyPrice = 0.0,
                    currency = localCurrencySymbol,
                    isFeatured = false,
                    badgeTag = "Standard Plan",
                    isStudentOnly = false,
                    trialDays = 0,
                    aiDailyLimit = 10,
                    storageMbLimit = 500, // 500 MB
                    downloadDailyLimit = 5,
                    fileUploadMbLimit = 10,
                    deviceLimit = 1,
                    aiChatQuota = 15,
                    aiScanQuota = 5,
                    aiPdfQuota = 5,
                    flashcardQuota = 10,
                    examPlanQuota = 2,
                    featuresJson = "[\"timetable\", \"attendance\", \"notes\", \"basic_ai\"]",
                    isActive = true
                ),
                SubscriptionPlan(
                    id = "premium_student",
                    name = "Premium Student",
                    description = "All-in-one Premium Student Package with 10 GB Store Vault, AI Study Assistant, PDF Processor, and Exam Planner.",
                    monthlyPrice = 239.0,
                    yearlyPrice = 2390.0,
                    currency = localCurrencySymbol,
                    isFeatured = true,
                    badgeTag = "Official Premium Student Package",
                    isStudentOnly = true,
                    trialDays = 0,
                    aiDailyLimit = 100,
                    storageMbLimit = 10240, // 10 GB (10,240 MB)
                    downloadDailyLimit = -1,
                    fileUploadMbLimit = 100, // 100 MB per file
                    deviceLimit = 3,
                    aiChatQuota = 200,
                    aiScanQuota = 50,
                    aiPdfQuota = 50,
                    flashcardQuota = 100,
                    examPlanQuota = 30,
                    featuresJson = "[\"ai_planner\", \"ai_chat\", \"cloud_backup\", \"resume_builder\", \"internship_portal\", \"exam_alarm\", \"offline_export\", \"priority_support\"]",
                    isActive = true
                )
            )
            dao.insertPlans(defaultPlans)
        }

        // Prepopulate default User Subscription if empty -> Free Student Plan
        val existingSub = dao.getUserSubscription()
        if (existingSub == null) {
            dao.insertUserSubscription(
                UserSubscription(
                    userId = "default_user",
                    planId = "free_student",
                    planName = "Free Student",
                    status = "FREE",
                    billingCycle = "Lifetime",
                    startDate = System.currentTimeMillis(),
                    expiryDate = Long.MAX_VALUE,
                    autoRenew = false,
                    paymentMethod = "Standard Free Account",
                    studentVerified = true
                )
            )
        }
    }

    suspend fun clearAllUserData() {
        dao.clearTimetable()
        dao.clearExams()
        dao.clearAssignments()
        dao.clearAttendance()
        dao.clearHolidays()
        dao.clearNotes()
        dao.clearReminders()
    }
}
