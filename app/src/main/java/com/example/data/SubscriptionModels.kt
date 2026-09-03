package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "subscription_plans")
data class SubscriptionPlan(
    @PrimaryKey val id: String, // "premium_student" or custom admin plan IDs
    val name: String,
    val description: String,
    val monthlyPrice: Double,
    val yearlyPrice: Double,
    val currency: String = "₹",
    val isFeatured: Boolean = true,
    val badgeTag: String = "", // e.g. "Official Premium Student Package"
    val isStudentOnly: Boolean = true,
    val isInviteOnly: Boolean = false,
    val isHidden: Boolean = false,
    val trialDays: Int = 7,
    val aiDailyLimit: Int = 100, // -1 for unlimited
    val storageMbLimit: Int = 10240, // 10 GB (10,240 MB)
    val downloadDailyLimit: Int = -1,
    val fileUploadMbLimit: Int = 100, // 100 MB max per file
    val deviceLimit: Int = 3,
    val aiChatQuota: Int = 200,
    val aiScanQuota: Int = 50,
    val aiPdfQuota: Int = 50,
    val flashcardQuota: Int = 100,
    val examPlanQuota: Int = 30,
    val featuresJson: String = "[]", // List of feature keys
    val isActive: Boolean = true
)

@Entity(tableName = "payment_gateway_configs")
data class PaymentGatewayConfig(
    @PrimaryKey val id: String = "primary_config",
    val provider: String = "Generic Payment Gateway", // Custom Gateway, UPI Direct VPA, Provider Agnostic Interface
    val merchantId: String = "MID_CAMPUSFLOW_9801",
    val merchantName: String = "Campus Flow Education",
    val upiVpa: String = "campusflow@upi",
    val apiKeyId: String = "gw_live_CampusFlow2026Key",
    val apiSecretKey: String = "sec_live_cf9876543210",
    val webhookSecret: String = "whsec_cf_live_998811",
    val bankName: String = "HDFC Bank",
    val bankAccountNo: String = "50100492817263",
    val bankIfsc: String = "HDFC0002841",
    val currency: String = "₹",
    val isUpiEnabled: Boolean = true,
    val isGooglePayEnabled: Boolean = true,
    val isPhonePeEnabled: Boolean = true,
    val isPaytmEnabled: Boolean = true,
    val isCardsEnabled: Boolean = true,
    val isNetBankingEnabled: Boolean = true,
    val isTestEnvironment: Boolean = false,
    val autoVerifyWebhook: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_subscriptions")
data class UserSubscription(
    @PrimaryKey val userId: String = "default_user",
    val planId: String = "free",
    val planName: String = "Free Student",
    val status: String = "ACTIVE", // ACTIVE, TRIAL, EXPIRED, CANCELLED, PAUSED, GRACE_PERIOD
    val billingCycle: String = "Monthly", // Monthly, Quarterly, Yearly, Lifetime
    val startDate: Long = System.currentTimeMillis(),
    val expiryDate: Long = System.currentTimeMillis() + 30L * 24 * 3600 * 1000,
    val autoRenew: Boolean = true,
    val trialEndDate: Long = 0L,
    val paymentMethod: String = "Free Plan",
    val couponApplied: String = "",
    val studentVerified: Boolean = false
)

@Entity(tableName = "subscription_usages")
data class SubscriptionUsage(
    @PrimaryKey val userId: String = "default_user",
    val aiCallsUsedToday: Int = 0,
    val storageUsedMb: Double = 12.5,
    val downloadsToday: Int = 1,
    val filesUploadedCount: Int = 3,
    val lastResetDate: String = "" // YYYY-MM-DD
)

@Entity(tableName = "subscription_invoices")
data class SubscriptionInvoice(
    @PrimaryKey val invoiceId: String,
    val userId: String = "default_user",
    val userEmail: String = "student@campus.edu",
    val planName: String,
    val amount: Double,
    val currency: String = "₹",
    val taxAmount: Double = 0.0,
    val discountAmount: Double = 0.0,
    val paymentMethod: String,
    val status: String = "SUCCESS", // SUCCESS, PENDING_VERIFICATION, FAILED, REFUNDED
    val transactionRef: String = "",
    val gatewayProvider: String = "Payment Gateway",
    val refundReason: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val billingAddress: String = "Campus Residence Hall #4, University Main Campus"
)

@Entity(tableName = "subscription_coupons")
data class Coupon(
    @PrimaryKey val code: String,
    val discountPercent: Int = 0,
    val flatDiscountAmount: Double = 0.0,
    val isStudentOnly: Boolean = false,
    val validUntil: Long = System.currentTimeMillis() + 30L * 24 * 3600 * 1000,
    val maxUsageLimit: Int = 100,
    val usedCount: Int = 0,
    val isActive: Boolean = true
)

@Entity(tableName = "student_verifications")
data class StudentVerification(
    @PrimaryKey val userId: String = "default_user",
    val studentEmail: String,
    val collegeName: String,
    val documentUri: String = "",
    val status: String = "VERIFIED", // PENDING, VERIFIED, REJECTED
    val submittedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_store_files")
data class UserStoreFile(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val ownerEmail: String = "student@campus.edu",
    val fileName: String,
    val fileType: String = "PDF", // "PDF", "IMAGE", "DOC", "PPT", "TXT"
    val mimeType: String = "application/pdf",
    val sizeBytes: Long = 0L,
    val localPath: String = "",
    val subjectCategory: String = "General",
    val isSafe: Boolean = true,
    val uploadTimestamp: Long = System.currentTimeMillis()
)

data class SubscriptionAnalytics(
    val totalRevenue: Double = 0.0,
    val monthlyRecurringRevenue: Double = 0.0,
    val activeSubscribersCount: Int = 0,
    val trialUsersCount: Int = 0,
    val expiredUsersCount: Int = 0,
    val churnRatePercent: Double = 0.0,
    val conversionRatePercent: Double = 0.0,
    val topPlanName: String = "N/A"
)

object FeatureKeys {
    const val AI_PLANNER = "ai_planner"
    const val AI_CHAT = "ai_chat"
    const val CLOUD_BACKUP = "cloud_backup"
    const val RESUME_BUILDER = "resume_builder"
    const val INTERNSHIP_PORTAL = "internship_portal"
    const val EXAM_ALARM = "exam_alarm"
    const val OFFLINE_EXPORT = "offline_export"
    const val PRIORITY_SUPPORT = "priority_support"

    val ALL_FEATURES = listOf(
        AI_PLANNER to "AI Revision & Study Planner",
        AI_CHAT to "AI Campus Assistant & PDF Summarizer",
        CLOUD_BACKUP to "Auto Cloud Sync & Backup",
        RESUME_BUILDER to "Career Resume Builder & ATS Scan",
        INTERNSHIP_PORTAL to "Internship & Job Application Portal",
        EXAM_ALARM to "Loud Alarm Reminders for Exams",
        OFFLINE_EXPORT to "PDF & iCal Schedule Export",
        PRIORITY_SUPPORT to "24/7 Priority Support & Zero Ads"
    )
}
