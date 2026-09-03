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

    suspend fun prepopulateIfEmpty() {
        val localCurrencySymbol = "₹"

        // Prepopulate payment gateway config if empty
        val existingConfig = dao.getPaymentGatewayConfig()
        if (existingConfig == null) {
            dao.insertPaymentGatewayConfig(
                PaymentGatewayConfig(
                    id = "primary_config",
                    provider = "Generic Payment Gateway",
                    merchantId = "MID_CAMPUSFLOW_9801",
                    merchantName = "Campus Flow Education Pvt Ltd",
                    upiVpa = "campusflow@upi",
                    apiKeyId = "gw_live_CampusFlow2026Key",
                    apiSecretKey = "sec_live_cf9876543210",
                    webhookSecret = "whsec_cf_live_998811",
                    bankName = "HDFC Bank",
                    bankAccountNo = "50100492817263",
                    bankIfsc = "HDFC0002841",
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
