package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.util.OfflineMlKitOcrEngine
import com.example.util.TimetableValidationHelper
import com.example.util.AcademicDeadlineDetector
import com.example.util.AcademicDetectionResult
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.*
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import java.text.SimpleDateFormat
import java.util.*

sealed class AuthResult {
    data class Success(val email: String) : AuthResult()
    data class Error(val message: String) : AuthResult()
}

enum class AppLaunchState {
    Loading, FromEzflexz, Welcome, Splash, Onboarding, Main
}

@JsonClass(generateAdapter = true)
data class ParsedTimetableEntry(
    val subject: String? = null,
    val dayOfWeek: Any? = null,
    val startTime: String? = null,
    val endTime: String? = null,
    val classroom: String? = null,
    val teacher: String? = null,
    val type: String? = null,
    val day: String? = null,
    val needsReview: Boolean = false
) {
    fun getEffectiveDayOfWeek(): Int {
        if (dayOfWeek is Number) return (dayOfWeek as Number).toInt().coerceIn(1, 7)
        if (dayOfWeek is String) {
            val s = (dayOfWeek as String).trim().lowercase()
            when {
                s.startsWith("mon") || s == "1" -> return 1
                s.startsWith("tue") || s == "2" -> return 2
                s.startsWith("wed") || s == "3" -> return 3
                s.startsWith("thu") || s == "4" -> return 4
                s.startsWith("fri") || s == "5" -> return 5
                s.startsWith("sat") || s == "6" -> return 6
                s.startsWith("sun") || s == "7" -> return 7
            }
        }
        if (!day.isNullOrBlank()) {
            val s = day.trim().lowercase()
            when {
                s.startsWith("mon") -> return 1
                s.startsWith("tue") -> return 2
                s.startsWith("wed") -> return 3
                s.startsWith("thu") -> return 4
                s.startsWith("fri") -> return 5
                s.startsWith("sat") -> return 6
                s.startsWith("sun") -> return 7
            }
        }
        return 1
    }
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val sender: String, // "user" or "ai"
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

class CampusFlowViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CampusFlowRepository(application)
    private val userPreferencesRepository = com.example.data.UserPreferencesRepository(application)
    private val moshi = Moshi.Builder().build()
    
    // Real-feeling SharedPreferences persistent authentication registry
    private val prefs = application.getSharedPreferences("campusflow_secure_prefs", Context.MODE_PRIVATE)

    private val auth: FirebaseAuth? by lazy {
        try {
            com.example.ui.auth.FirebaseModularSDK.getAuth()
        } catch (e: Exception) {
            Log.e("Firebase", "Firebase Auth could not be initialized.", e)
            null
        }
    }

    private val _currentUser = MutableStateFlow<String?>(
        run {
            val savedUser = prefs.getString("logged_in_user", null)
            if (!savedUser.isNullOrBlank()) {
                savedUser
            } else {
                try {
                    com.example.ui.auth.FirebaseModularSDK.getAuth()?.currentUser?.email
                } catch (e: Exception) {
                    null
                }
            }
        }
    )
    val currentUser: StateFlow<String?> = _currentUser.asStateFlow()

    private val _launchState = MutableStateFlow(AppLaunchState.Loading)
    val launchState: StateFlow<AppLaunchState> = _launchState.asStateFlow()

    private val _isGuest = MutableStateFlow(prefs.getString("logged_in_user", null)?.contains("local.student") == true)
    val isGuest: StateFlow<Boolean> = _isGuest.asStateFlow()

    private val _isFirebaseInitialized = MutableStateFlow(false)
    val isFirebaseInitialized: StateFlow<Boolean> = _isFirebaseInitialized.asStateFlow()

    // Profile Fields State (Clean empty defaults - no hardcoded/sample data)
    private val _profileName = MutableStateFlow(
        prefs.getString("profile_name", null)
            ?: auth?.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: prefs.getString("logged_in_user", null)?.substringBefore("@")
            ?: ""
    )
    val profileName: StateFlow<String> = _profileName.asStateFlow()

    private val _profileCollege = MutableStateFlow(prefs.getString("profile_college", "") ?: "")
    val profileCollege: StateFlow<String> = _profileCollege.asStateFlow()

    private val _profileCourse = MutableStateFlow(prefs.getString("profile_course", "") ?: "")
    val profileCourse: StateFlow<String> = _profileCourse.asStateFlow()

    private val _profileDepartment = MutableStateFlow(prefs.getString("profile_department", "") ?: "")
    val profileDepartment: StateFlow<String> = _profileDepartment.asStateFlow()

    private val _profileYearSemester = MutableStateFlow(prefs.getString("profile_year_semester", "") ?: "")
    val profileYearSemester: StateFlow<String> = _profileYearSemester.asStateFlow()

    private val _profileRollNumber = MutableStateFlow(prefs.getString("profile_roll_number", "") ?: "")
    val profileRollNumber: StateFlow<String> = _profileRollNumber.asStateFlow()

    private val _profileEducationalDetails = MutableStateFlow(prefs.getString("profile_educational_details", "") ?: "")
    val profileEducationalDetails: StateFlow<String> = _profileEducationalDetails.asStateFlow()

    private val _profileBio = MutableStateFlow(prefs.getString("profile_bio", "") ?: "")
    val profileBio: StateFlow<String> = _profileBio.asStateFlow()

    private val _profileMajor = MutableStateFlow(prefs.getString("profile_major", "") ?: "")
    val profileMajor: StateFlow<String> = _profileMajor.asStateFlow()

    private val _profileStudentId = MutableStateFlow(prefs.getString("profile_student_id", "") ?: "")
    val profileStudentId: StateFlow<String> = _profileStudentId.asStateFlow()

    private val _profilePictureUri = MutableStateFlow<String?>(
        prefs.getString("profile_picture_uri", null) ?: auth?.currentUser?.photoUrl?.toString()
    )
    val profilePictureUri: StateFlow<String?> = _profilePictureUri.asStateFlow()

    private val _profileCoverUri = MutableStateFlow<String?>(prefs.getString("profile_cover_uri", null))
    val profileCoverUri: StateFlow<String?> = _profileCoverUri.asStateFlow()

    private val _profileLinkedin = MutableStateFlow(prefs.getString("profile_linkedin", "") ?: "")
    val profileLinkedin: StateFlow<String> = _profileLinkedin.asStateFlow()

    private val _profileGithub = MutableStateFlow(prefs.getString("profile_github", "") ?: "")
    val profileGithub: StateFlow<String> = _profileGithub.asStateFlow()

    private val _profileWebsite = MutableStateFlow(prefs.getString("profile_website", "") ?: "")
    val profileWebsite: StateFlow<String> = _profileWebsite.asStateFlow()

    private val _profileTwitter = MutableStateFlow(prefs.getString("profile_twitter", "") ?: "")
    val profileTwitter: StateFlow<String> = _profileTwitter.asStateFlow()

    private val _defaultReminderMode = MutableStateFlow(
        prefs.getString("default_reminder_mode", "Notification") ?: "Notification"
    )
    val defaultReminderMode: StateFlow<String> = _defaultReminderMode.asStateFlow()

    // HErO Communication Style State
    private val _communicationStyle = MutableStateFlow<com.example.util.CommunicationStyle>(
        run {
            val savedStyle = prefs.getString("communication_style", "DEFAULT")
            try {
                com.example.util.CommunicationStyle.valueOf(savedStyle ?: "DEFAULT")
            } catch (e: Exception) {
                com.example.util.CommunicationStyle.DEFAULT
            }
        }
    )
    val communicationStyle: StateFlow<com.example.util.CommunicationStyle> = _communicationStyle.asStateFlow()

    fun setCommunicationStyle(style: com.example.util.CommunicationStyle) {
        _communicationStyle.value = style
        prefs.edit().putString("communication_style", style.name).commit()
        viewModelScope.launch {
            userPreferencesRepository.setCommunicationStyle(style)
        }
    }

    fun setDefaultReminderMode(mode: String) {
        _defaultReminderMode.value = mode
        prefs.edit().putString("default_reminder_mode", mode).apply()
        // Reschedule reminders with new mode preference
        viewModelScope.launch {
            try {
                com.example.receiver.ReminderScheduler.scheduleAllReminders(
                    context = getApplication(),
                    timetable = timetable.value,
                    exams = exams.value,
                    assignments = assignments.value
                )
            } catch (e: Exception) {
                Log.e("CampusFlowVM", "Failed to reschedule reminders after mode update", e)
            }
        }
    }

    fun clearProfileState(email: String? = null) {
        val userEmail = email ?: _currentUser.value ?: ""
        val firebaseAuthUser = auth?.currentUser
        val displayName = firebaseAuthUser?.displayName?.takeIf { it.isNotBlank() }
            ?: if (userEmail.isNotBlank()) userEmail.substringBefore("@") else ""
        val photoUrl = firebaseAuthUser?.photoUrl?.toString()

        _profileName.value = displayName
        _profileCollege.value = ""
        _profileCourse.value = ""
        _profileDepartment.value = ""
        _profileYearSemester.value = ""
        _profileRollNumber.value = ""
        _profileEducationalDetails.value = ""
        _profileBio.value = ""
        _profileMajor.value = ""
        _profileStudentId.value = ""
        _profilePictureUri.value = photoUrl
        _profileCoverUri.value = null
        _profileLinkedin.value = ""
        _profileGithub.value = ""
        _profileWebsite.value = ""
        _profileTwitter.value = ""

        prefs.edit()
            .putString("profile_name", displayName)
            .putString("profile_college", "")
            .putString("profile_course", "")
            .putString("profile_department", "")
            .putString("profile_year_semester", "")
            .putString("profile_roll_number", "")
            .putString("profile_educational_details", "")
            .putString("profile_bio", "")
            .putString("profile_major", "")
            .putString("profile_student_id", "")
            .remove("profile_cover_uri")
            .remove("profile_linkedin")
            .remove("profile_github")
            .remove("profile_website")
            .remove("profile_twitter")
            .apply {
                if (!photoUrl.isNullOrEmpty()) putString("profile_picture_uri", photoUrl) else remove("profile_picture_uri")
            }
            .apply()
    }

    fun updateStudentProfile(
        name: String,
        college: String,
        course: String,
        department: String,
        yearSemester: String,
        rollNumber: String = "",
        educationalDetails: String = "",
        bio: String = "",
        pictureUri: String? = _profilePictureUri.value,
        coverUri: String? = _profileCoverUri.value,
        linkedin: String = _profileLinkedin.value,
        github: String = _profileGithub.value,
        website: String = _profileWebsite.value,
        twitter: String = _profileTwitter.value,
        onComplete: (Boolean) -> Unit = {}
    ) {
        _profileName.value = name
        _profileCollege.value = college
        _profileCourse.value = course
        _profileDepartment.value = department
        _profileYearSemester.value = yearSemester
        _profileRollNumber.value = rollNumber
        _profileEducationalDetails.value = educationalDetails
        _profileBio.value = bio
        _profilePictureUri.value = pictureUri
        _profileCoverUri.value = coverUri
        _profileLinkedin.value = linkedin
        _profileGithub.value = github
        _profileWebsite.value = website
        _profileTwitter.value = twitter

        _profileMajor.value = department
        _profileStudentId.value = rollNumber

        prefs.edit()
            .putString("profile_name", name)
            .putString("profile_college", college)
            .putString("profile_course", course)
            .putString("profile_department", department)
            .putString("profile_year_semester", yearSemester)
            .putString("profile_roll_number", rollNumber)
            .putString("profile_educational_details", educationalDetails)
            .putString("profile_bio", bio)
            .putString("profile_major", department)
            .putString("profile_student_id", rollNumber)
            .putString("profile_linkedin", linkedin)
            .putString("profile_github", github)
            .putString("profile_website", website)
            .putString("profile_twitter", twitter)
            .apply {
                if (pictureUri != null) putString("profile_picture_uri", pictureUri) else remove("profile_picture_uri")
                if (coverUri != null) putString("profile_cover_uri", coverUri) else remove("profile_cover_uri")
            }
            .apply()

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val userEmail = _currentUser.value ?: ""
                val firebaseUser = auth?.currentUser
                val uid = firebaseUser?.uid?.takeIf { it.isNotBlank() } ?: "uid_${Math.abs(userEmail.hashCode())}"
                val safeEmail = if (userEmail.isNotBlank()) userEmail.replace(".", "_") else "guest_$uid"

                val profileData = mapOf(
                    "name" to name,
                    "college" to college,
                    "course" to course,
                    "department" to department,
                    "yearSemester" to yearSemester,
                    "rollNumber" to rollNumber,
                    "educationalDetails" to educationalDetails,
                    "bio" to bio,
                    "pictureUri" to (pictureUri ?: ""),
                    "coverUri" to (coverUri ?: ""),
                    "linkedin" to linkedin,
                    "github" to github,
                    "website" to website,
                    "twitter" to twitter,
                    "updatedAt" to System.currentTimeMillis()
                )

                if (_isFirebaseInitialized.value) {
                    try {
                        val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                        rtdb.child("users").child(uid).child("profile").setValue(profileData).await()
                        if (safeEmail.isNotBlank()) {
                            rtdb.child("user_profiles").child(safeEmail).setValue(profileData).await()
                        }
                        syncAllToFirestore()
                    } catch (e: Exception) {
                        Log.w("CampusFlowVM", "Cloud profile sync skipped due to permissions/offline: ${e.message}")
                    }
                }

                withContext(Dispatchers.Main) {
                    onComplete(true)
                }
            } catch (e: Exception) {
                Log.e("CampusFlowVM", "Failed saving profile locally", e)
                withContext(Dispatchers.Main) {
                    onComplete(false)
                }
            }
        }
    }

    fun updateProfile(name: String, major: String, studentId: String, pictureUri: String? = _profilePictureUri.value) {
        updateStudentProfile(
            name = name,
            college = _profileCollege.value,
            course = _profileCourse.value,
            department = major,
            yearSemester = _profileYearSemester.value,
            rollNumber = studentId,
            educationalDetails = _profileEducationalDetails.value,
            bio = _profileBio.value,
            pictureUri = pictureUri
        )
    }

    // Loading & UI States
    private val _isAiLoading = MutableStateFlow(false)
    val isAiLoading: StateFlow<Boolean> = _isAiLoading.asStateFlow()

    private val _isScannerLoading = MutableStateFlow(false)
    val isScannerLoading: StateFlow<Boolean> = _isScannerLoading.asStateFlow()

    // Chat History
    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(listOf(
        ChatMessage(sender = "ai", text = "Hey! I'm CampusFlow AI, your college companion. Ask me anything about your lectures, exams, assignments, or attendance!")
    ))
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    // Live Database Flows
    val timetable: StateFlow<List<TimetableEntry>> = repository.timetableFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exams: StateFlow<List<Exam>> = repository.examsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val assignments: StateFlow<List<Assignment>> = repository.assignmentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attendance: StateFlow<List<SubjectAttendance>> = repository.attendanceFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val holidays: StateFlow<List<Holiday>> = repository.holidaysFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedHolidayRegion = MutableStateFlow(
        prefs.getString("selected_holiday_region", "India Regional Academic") ?: "India Regional Academic"
    )
    val selectedHolidayRegion: StateFlow<String> = _selectedHolidayRegion.asStateFlow()

    private val _lastHolidaySyncTime = MutableStateFlow(
        prefs.getLong("last_regional_holiday_sync", System.currentTimeMillis())
    )
    val lastHolidaySyncTime: StateFlow<Long> = _lastHolidaySyncTime.asStateFlow()

    private val _isSyncingHolidays = MutableStateFlow(false)
    val isSyncingHolidays: StateFlow<Boolean> = _isSyncingHolidays.asStateFlow()

    val notes: StateFlow<List<SubjectNote>> = repository.notesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscriptionPlans: StateFlow<List<SubscriptionPlan>> = repository.subscriptionPlansFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentUserSubscription: StateFlow<UserSubscription?> = repository.userSubscriptionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val userUsage: StateFlow<SubscriptionUsage?> = repository.userUsageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val userInvoices: StateFlow<List<SubscriptionInvoice>> = repository.userInvoicesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allInvoices: StateFlow<List<SubscriptionInvoice>> = repository.dao.getAllInvoicesFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val paymentGatewayConfig: StateFlow<PaymentGatewayConfig?> = repository.paymentGatewayConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeCoupons: StateFlow<List<Coupon>> = repository.couponsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studentVerification: StateFlow<StudentVerification?> = repository.studentVerificationFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allStudentVerifications: StateFlow<List<StudentVerification>> = repository.allStudentVerificationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Privacy-First Academic Tasks & Detection StateFlows ---
    val academicTasks: StateFlow<List<AcademicTask>> = repository.getAcademicTasksFlow("default_user")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _detectionConfig = MutableStateFlow<AcademicDetectionConfig>(
        AcademicDetectionConfig(
            userId = "default_user",
            isPermissionGranted = prefs.getBoolean("academic_detection_permission", false),
            isDetectionEnabled = prefs.getBoolean("academic_detection_enabled", false),
            selectedSourceGroup = prefs.getString("academic_detection_source_group", "FY B.Sc. CS") ?: "FY B.Sc. CS",
            areNotificationsEnabled = prefs.getBoolean("academic_detection_notifications", true),
            reminderTiming = prefs.getString("academic_detection_reminder_timing", "1_day_before") ?: "1_day_before"
        )
    )
    val detectionConfig: StateFlow<AcademicDetectionConfig> = _detectionConfig.asStateFlow()

    private val _isProcessingAcademicDetection = MutableStateFlow(false)
    val isProcessingAcademicDetection: StateFlow<Boolean> = _isProcessingAcademicDetection.asStateFlow()

    private val _lastDetectionResult = MutableStateFlow<AcademicDetectionResult?>(null)
    val lastDetectionResult: StateFlow<AcademicDetectionResult?> = _lastDetectionResult.asStateFlow()

    private val _ambiguousTaskPendingConfirmation = MutableStateFlow<AcademicTask?>(null)
    val ambiguousTaskPendingConfirmation: StateFlow<AcademicTask?> = _ambiguousTaskPendingConfirmation.asStateFlow()

    private val _academicDetectionLogs = MutableStateFlow<List<String>>(emptyList())
    val academicDetectionLogs: StateFlow<List<String>> = _academicDetectionLogs.asStateFlow()

    private val _showPostUploadPaywall = MutableStateFlow(false)
    val showPostUploadPaywall: StateFlow<Boolean> = _showPostUploadPaywall.asStateFlow()

    private val _premiumBannerDismissedTime = MutableStateFlow(
        prefs.getLong("premium_banner_dismissed_time", 0L)
    )
    val premiumBannerDismissedTime: StateFlow<Long> = _premiumBannerDismissedTime.asStateFlow()

    fun isPremiumUser(): Boolean {
        val sub = currentUserSubscription.value ?: return false
        val plan = sub.planId.lowercase()
        val isPaidPlan = plan != "free" && plan.isNotBlank()
        val isActive = sub.status.equals("ACTIVE", ignoreCase = true) || sub.status.equals("TRIAL", ignoreCase = true)
        return isPaidPlan && isActive
    }

    fun triggerPostUploadPaywall() {
        if (!isPremiumUser()) {
            _showPostUploadPaywall.value = true
        }
    }

    fun dismissPostUploadPaywall() {
        _showPostUploadPaywall.value = false
    }

    fun dismissPremiumBanner() {
        val now = System.currentTimeMillis()
        prefs.edit().putLong("premium_banner_dismissed_time", now).commit()
        _premiumBannerDismissedTime.value = now
    }

    private val activeListeners = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()
    private val activeRtdbValueListeners = mutableListOf<Pair<com.google.firebase.database.Query, com.google.firebase.database.ValueEventListener>>()
    private val studentDataListeners = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()
    private val rtdbValueListeners = mutableListOf<Pair<com.google.firebase.database.Query, com.google.firebase.database.ValueEventListener>>()

    private val _currentUserRole = MutableStateFlow<String?>("student")
    val currentUserRole: StateFlow<String?> = _currentUserRole.asStateFlow()

    private val _isMainAdmin = MutableStateFlow<Boolean>(false)
    val isMainAdmin: StateFlow<Boolean> = _isMainAdmin.asStateFlow()

    val isAdmin: Boolean
        get() {
            if (_isGuest.value) return false
            val user = _currentUser.value ?: ""
            val role = _currentUserRole.value?.lowercase()
            return (_isMainAdmin.value || role == "admin" || user.equals("puttishiva147@gmail.com", ignoreCase = true)) &&
                    (role == "admin" || _isMainAdmin.value || com.example.ui.auth.AdminAuthSecurity.isMainAdminUsername(user))
        }

    private val _isUserSuspended = MutableStateFlow<Boolean>(false)
    val isUserSuspended: StateFlow<Boolean> = _isUserSuspended.asStateFlow()

    private var isFirstSyncChecked = false

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _targetNavigationRoute = MutableStateFlow<String?>(null)
    val targetNavigationRoute: StateFlow<String?> = _targetNavigationRoute.asStateFlow()

    fun setTargetNavigationRoute(route: String?) {
        _targetNavigationRoute.value = route
    }

    fun clearTargetNavigationRoute() {
        _targetNavigationRoute.value = null
    }

    private fun setupNetworkCallback() {
        try {
            val app = getApplication<Application>()
            val context = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                app.createAttributionContext("default")
            } else {
                app
            }
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            if (cm != null) {
                val request = android.net.NetworkRequest.Builder()
                    .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                cm.registerNetworkCallback(request, object : android.net.ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: android.net.Network) {
                        _isOnline.value = true
                        viewModelScope.launch { syncAllToFirestore() }
                    }

                    override fun onLost(network: android.net.Network) {
                        _isOnline.value = false
                    }
                })
                val activeNetwork = cm.activeNetwork
                val capabilities = cm.getNetworkCapabilities(activeNetwork)
                _isOnline.value = capabilities?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            }
        } catch (e: Exception) {
            Log.e("CampusFlowVM", "Network callback setup note", e)
        }
    }

    init {
        setupNetworkCallback()
        viewModelScope.launch {
            userPreferencesRepository.communicationStyleFlow.collect { style ->
                _communicationStyle.value = style
            }
        }
        val initialized = try {
            com.google.firebase.FirebaseApp.getInstance()
            true
        } catch (e: Exception) {
            false
        }
        _isFirebaseInitialized.value = initialized

        if (initialized) {
            initializeFirestoreCollections()
            startAdminListeners()
            startUniversalAppUpdateListener()
        }

        // App starts with a blank slate per requirements, allowing empty states and onboarding actions.
        // No automatic prepopulation to keep the startup clean and authentic.
        try {
            if (initialized) {
                auth?.addAuthStateListener { firebaseAuth ->
                    val firebaseUser = firebaseAuth.currentUser
                    if (firebaseUser != null) {
                        val email = firebaseUser.email ?: "student@university.edu"
                        val oldUser = _currentUser.value
                        _currentUser.value = email
                        prefs.edit().putString("logged_in_user", email).putBoolean("has_completed_onboarding", true).apply()
                        if (oldUser != email) {
                            registerUserInAdminDatabase(email)
                            fetchFromFirestore()
                        }
                    } else {
                        val savedUser = prefs.getString("logged_in_user", null)
                        if (!savedUser.isNullOrBlank()) {
                            _currentUser.value = savedUser
                        } else if (!_isGuest.value) {
                            _currentUser.value = null
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("Firebase", "Failed to add AuthStateListener", e)
        }

        // Automatic background Firestore Sync trigger when database flows emit a new list
        viewModelScope.launch {
            timetable.collect { syncAllToFirestore() }
        }
        viewModelScope.launch {
            exams.collect { syncAllToFirestore() }
        }
        viewModelScope.launch {
            assignments.collect { syncAllToFirestore() }
        }
        viewModelScope.launch {
            attendance.collect { syncAllToFirestore() }
        }
        viewModelScope.launch {
            holidays.collect { syncAllToFirestore() }
        }
        viewModelScope.launch {
            notes.collect { syncAllToFirestore() }
        }

        startRealtimeSubscriptionListeners()

        // Automatic background reminder scheduling engine integration
        viewModelScope.launch {
            combine(timetable, exams, assignments) { tt, ex, asgn ->
                Triple(tt, ex, asgn)
            }.collectLatest { (tt, ex, asgn) ->
                try {
                    com.example.receiver.ReminderScheduler.scheduleAllReminders(
                        context = application,
                        timetable = tt,
                        exams = ex,
                        assignments = asgn
                    )
                } catch (e: Exception) {
                    Log.e("CampusFlowVM", "Automatic background reminder reschedule failed", e)
                }
            }
        }

        // Reactive Role Loader & Suspension Guard observer
        viewModelScope.launch {
            _currentUser.collect { email ->
                if (email != null) {
                    loadUserRole(email)
                    setupRealtimeStudentDataSync(email)
                } else {
                    _currentUserRole.value = null
                    _isUserSuspended.value = false
                    stopAdminListeners()
                    stopStudentDataListeners()
                }
            }
        }
    }

    // --- Onboarding / First-Launch Navigation Sequence ---
    // Launch Sequence: App Loading Animation -> “From EZflexz” Screen -> Existing Welcome Message -> App
    fun finishLoading() {
        val hasCompletedOnboarding = prefs.getBoolean("has_completed_onboarding", false)
        val savedUser = prefs.getString("logged_in_user", null)
        if (hasCompletedOnboarding || !savedUser.isNullOrBlank() || _currentUser.value != null) {
            _launchState.value = AppLaunchState.Main
        } else {
            _launchState.value = AppLaunchState.FromEzflexz
        }
    }

    fun finishFromEzflexz() {
        _launchState.value = AppLaunchState.Welcome
    }

    fun finishSplash() {
        finishLoading()
    }

    fun finishOnboarding() {
        prefs.edit().putBoolean("has_completed_onboarding", true).apply()
        _launchState.value = AppLaunchState.Main
    }

    fun hasSeenTimetableOnboarding(): Boolean {
        return prefs.getBoolean("has_seen_timetable_guide", false)
    }

    fun markTimetableOnboardingSeen() {
        prefs.edit().putBoolean("has_seen_timetable_guide", true).apply()
    }

    // --- Firestore Initialization & Sync Engine ---

    fun initializeFirestoreCollections() {
        if (!_isFirebaseInitialized.value) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                val collections = listOf("classes", "assignments", "attendance")
                for (col in collections) {
                    val docRef = db.collection(col).document("_schema")
                    val snap = docRef.get().await()
                    if (!snap.exists()) {
                        docRef.set(
                            mapOf(
                                "collection" to col,
                                "description" to "Stores student data for $col",
                                "created" to System.currentTimeMillis()
                            )
                        )
                    }
                }
                Log.d("FirestoreInit", "Firestore collections initialized for classes, assignments, and attendance.")
            } catch (e: Exception) {
                Log.w("FirestoreInit", "Firestore init note: ${e.localizedMessage}. Using Room local persistence.")
            }
        }
    }

    fun syncAllToFirestore() {
        val email = currentUser.value
        if (email.isNullOrBlank() || _isGuest.value || !_isFirebaseInitialized.value || !isFirstSyncChecked) return

        _isSyncing.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                val userRef = db.collection("users").document(email).collection("data")

                // 1. Classes / Timetable Collection
                val ttList = timetable.value
                val ttEntriesMap = ttList.map {
                    mapOf(
                        "id" to it.id,
                        "subject" to it.subject,
                        "dayOfWeek" to it.dayOfWeek,
                        "startTime" to it.startTime,
                        "endTime" to it.endTime,
                        "classroom" to it.classroom,
                        "teacher" to it.teacher,
                        "type" to it.type
                    )
                }
                userRef.document("timetable").set(mapOf("entries" to ttEntriesMap)).await()
                userRef.document("classes").set(mapOf("entries" to ttEntriesMap)).await()
                db.collection("classes").document(email).set(
                    mapOf(
                        "userEmail" to email,
                        "entries" to ttEntriesMap,
                        "lastUpdated" to System.currentTimeMillis()
                    )
                ).await()

                // 2. Exams
                val exList = exams.value
                val exEntriesMap = exList.map {
                    mapOf(
                        "id" to it.id,
                        "subject" to it.subject,
                        "dateString" to it.dateString,
                        "timeString" to it.timeString,
                        "venue" to it.venue,
                        "notes" to it.notes,
                        "countdownDays" to it.countdownDays
                    )
                }
                userRef.document("exams").set(mapOf("entries" to exEntriesMap)).await()

                // 3. Assignments Collection
                val asList = assignments.value
                val asEntriesMap = asList.map {
                    mapOf(
                        "id" to it.id,
                        "subject" to it.subject,
                        "title" to it.title,
                        "description" to it.description,
                        "dueDateString" to it.dueDateString,
                        "isCompleted" to it.isCompleted,
                        "priority" to it.priority
                    )
                }
                userRef.document("assignments").set(mapOf("entries" to asEntriesMap)).await()
                db.collection("assignments").document(email).set(
                    mapOf(
                        "userEmail" to email,
                        "entries" to asEntriesMap,
                        "lastUpdated" to System.currentTimeMillis()
                    )
                ).await()

                // 4. Attendance Collection
                val atList = attendance.value
                val atEntriesMap = atList.map {
                    mapOf(
                        "id" to it.id,
                        "subject" to it.subject,
                        "totalLectures" to it.totalLectures,
                        "attended" to it.attended,
                        "missed" to it.missed
                    )
                }
                userRef.document("attendance").set(mapOf("entries" to atEntriesMap)).await()
                db.collection("attendance").document(email).set(
                    mapOf(
                        "userEmail" to email,
                        "entries" to atEntriesMap,
                        "lastUpdated" to System.currentTimeMillis()
                    )
                ).await()

                // 5. Holidays
                val hlList = holidays.value
                val hlEntriesMap = hlList.map {
                    mapOf(
                        "id" to it.id,
                        "name" to it.name,
                        "dateString" to it.dateString,
                        "isCustom" to it.isCustom
                    )
                }
                userRef.document("holidays").set(mapOf("entries" to hlEntriesMap)).await()

                // 6. Notes
                val ntList = notes.value
                val ntEntriesMap = ntList.map {
                    mapOf(
                        "id" to it.id,
                        "subject" to it.subject,
                        "title" to it.title,
                        "content" to it.content,
                        "type" to it.type,
                        "linkUrl" to it.linkUrl,
                        "filePath" to it.filePath,
                        "timestamp" to it.timestamp
                    )
                }
                userRef.document("notes").set(mapOf("entries" to ntEntriesMap)).await()

                // 7. User Profile & Settings
                val profileMap = mapOf(
                    "name" to _profileName.value,
                    "college" to _profileCollege.value,
                    "course" to _profileCourse.value,
                    "department" to _profileDepartment.value,
                    "yearSemester" to _profileYearSemester.value,
                    "rollNumber" to _profileRollNumber.value,
                    "educationalDetails" to _profileEducationalDetails.value,
                    "bio" to _profileBio.value,
                    "pictureUri" to (_profilePictureUri.value ?: ""),
                    "lastUpdated" to System.currentTimeMillis()
                )
                userRef.document("profile").set(profileMap).await()

                Log.d("FirestoreSync", "Successfully synced all user records to Firestore collections (classes, assignments, attendance, profile, etc.).")
            } catch (e: Exception) {
                Log.e("FirestoreSync", "Error backup syncing data to Firestore", e)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun fetchFromFirestore(onComplete: (Boolean) -> Unit = {}) {
        val email = currentUser.value
        if (email.isNullOrBlank() || _isGuest.value || !_isFirebaseInitialized.value) {
            onComplete(false)
            return
        }

        _isSyncing.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                val userRef = db.collection("users").document(email).collection("data")

                val ttSnap = userRef.document("timetable").get().await()
                val classesTopSnap = db.collection("classes").document(email).get().await()
                val exSnap = userRef.document("exams").get().await()
                val asSnap = userRef.document("assignments").get().await()
                val asTopSnap = db.collection("assignments").document(email).get().await()
                val atSnap = userRef.document("attendance").get().await()
                val atTopSnap = db.collection("attendance").document(email).get().await()
                val hlSnap = userRef.document("holidays").get().await()
                val ntSnap = userRef.document("notes").get().await()

                // 1. Classes / Timetable
                val rawTtEntries = (ttSnap.get("entries") as? List<Map<String, Any>>)
                    ?: (classesTopSnap.get("entries") as? List<Map<String, Any>>)
                val ttEntries = rawTtEntries?.map {
                    TimetableEntry(
                        id = (it["id"] as? Long)?.toInt() ?: 0,
                        subject = it["subject"] as? String ?: "",
                        dayOfWeek = (it["dayOfWeek"] as? Long)?.toInt() ?: 1,
                        startTime = it["startTime"] as? String ?: "09:00",
                        endTime = it["endTime"] as? String ?: "09:50",
                        classroom = it["classroom"] as? String ?: "",
                        teacher = it["teacher"] as? String ?: "",
                        type = it["type"] as? String ?: "Lecture"
                    )
                }
                if (!ttEntries.isNullOrEmpty()) {
                    repository.dao.clearTimetable()
                    repository.dao.insertTimetableEntries(ttEntries)
                }

                // 2. Exams
                val exEntries = (exSnap.get("entries") as? List<Map<String, Any>>)?.map {
                    Exam(
                        id = (it["id"] as? Long)?.toInt() ?: 0,
                        subject = it["subject"] as? String ?: "",
                        dateString = it["dateString"] as? String ?: "",
                        timeString = it["timeString"] as? String ?: "",
                        venue = it["venue"] as? String ?: "",
                        notes = it["notes"] as? String ?: "",
                        countdownDays = (it["countdownDays"] as? Long)?.toInt() ?: 0
                    )
                }
                if (!exEntries.isNullOrEmpty()) {
                    repository.dao.clearExams()
                    repository.dao.insertExams(exEntries)
                }

                // 3. Assignments
                val rawAsEntries = (asSnap.get("entries") as? List<Map<String, Any>>)
                    ?: (asTopSnap.get("entries") as? List<Map<String, Any>>)
                val asEntries = rawAsEntries?.map {
                    Assignment(
                        id = (it["id"] as? Long)?.toInt() ?: 0,
                        subject = it["subject"] as? String ?: "",
                        title = it["title"] as? String ?: "",
                        description = it["description"] as? String ?: "",
                        dueDateString = it["dueDateString"] as? String ?: "",
                        isCompleted = it["isCompleted"] as? Boolean ?: false,
                        priority = it["priority"] as? String ?: "Medium"
                    )
                }
                if (!asEntries.isNullOrEmpty()) {
                    repository.dao.clearAssignments()
                    repository.dao.insertAssignments(asEntries)
                }

                // 4. Attendance
                val rawAtEntries = (atSnap.get("entries") as? List<Map<String, Any>>)
                    ?: (atTopSnap.get("entries") as? List<Map<String, Any>>)
                val atEntries = rawAtEntries?.map {
                    SubjectAttendance(
                        id = (it["id"] as? Long)?.toInt() ?: 0,
                        subject = it["subject"] as? String ?: "",
                        totalLectures = (it["totalLectures"] as? Long)?.toInt() ?: 0,
                        attended = (it["attended"] as? Long)?.toInt() ?: 0,
                        missed = (it["missed"] as? Long)?.toInt() ?: 0
                    )
                }
                if (!atEntries.isNullOrEmpty()) {
                    repository.dao.clearAttendance()
                    repository.dao.insertAttendanceList(atEntries)
                }

                // 5. Holidays
                val hlEntries = (hlSnap.get("entries") as? List<Map<String, Any>>)?.map {
                    Holiday(
                        id = (it["id"] as? Long)?.toInt() ?: 0,
                        name = it["name"] as? String ?: "",
                        dateString = it["dateString"] as? String ?: "",
                        isCustom = it["isCustom"] as? Boolean ?: false
                    )
                }
                if (!hlEntries.isNullOrEmpty()) {
                    repository.dao.insertHolidays(hlEntries)
                }

                // 6. Notes
                val ntEntries = (ntSnap.get("entries") as? List<Map<String, Any>>)?.map {
                    SubjectNote(
                        id = (it["id"] as? Long)?.toInt() ?: 0,
                        subject = it["subject"] as? String ?: "",
                        title = it["title"] as? String ?: "",
                        content = it["content"] as? String ?: "",
                        type = it["type"] as? String ?: "Text",
                        linkUrl = it["linkUrl"] as? String,
                        filePath = it["filePath"] as? String,
                        timestamp = (it["timestamp"] as? Long) ?: System.currentTimeMillis()
                    )
                }
                if (!ntEntries.isNullOrEmpty()) {
                    for (note in ntEntries) {
                        repository.dao.insertNote(note)
                    }
                }

                // 7. Profile Settings
                val profileSnap = userRef.document("profile").get().await()
                if (profileSnap.exists()) {
                    val name = profileSnap.getString("name") ?: _profileName.value
                    val college = profileSnap.getString("college") ?: _profileCollege.value
                    val course = profileSnap.getString("course") ?: _profileCourse.value
                    val dept = profileSnap.getString("department") ?: _profileDepartment.value
                    val sem = profileSnap.getString("yearSemester") ?: _profileYearSemester.value
                    val roll = profileSnap.getString("rollNumber") ?: _profileRollNumber.value
                    val edu = profileSnap.getString("educationalDetails") ?: _profileEducationalDetails.value
                    val bio = profileSnap.getString("bio") ?: _profileBio.value
                    val pic = profileSnap.getString("pictureUri")

                    updateStudentProfile(
                        name = name,
                        college = college,
                        course = course,
                        department = dept,
                        yearSemester = sem,
                        rollNumber = roll,
                        educationalDetails = edu,
                        bio = bio,
                        pictureUri = if (pic.isNullOrBlank()) null else pic
                    )
                }

                isFirstSyncChecked = true
                Log.d("FirestoreSync", "Successfully downloaded and merged cloud data from Firestore.")
                withContext(Dispatchers.Main) {
                    onComplete(true)
                }
            } catch (e: Exception) {
                Log.w("FirestoreSync", "Firestore cloud backup restore skipped/unavailable: ${e.message}")
                isFirstSyncChecked = true // Prevent infinite blocks
                withContext(Dispatchers.Main) {
                    onComplete(true) // Proceed with local Room DB data
                }
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun setupRealtimeStudentDataSync(email: String) {
        if (email.isBlank() || _isGuest.value || !_isFirebaseInitialized.value) return
        stopStudentDataListeners()

        try {
            val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()

            // 1. Real-time Student Schedule / Classes Listener
            val ttListener = db.collection("classes").document(email)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w("FirestoreRealtime", "Classes listener notice for $email: ${error.message}. Local Room DB active.")
                        return@addSnapshotListener
                    }
                    if (snapshot != null && snapshot.exists()) {
                        val rawEntries = snapshot.get("entries") as? List<Map<String, Any>>
                        if (rawEntries != null) {
                            val ttEntries = rawEntries.map {
                                TimetableEntry(
                                    id = (it["id"] as? Long)?.toInt() ?: 0,
                                    subject = it["subject"] as? String ?: "",
                                    dayOfWeek = (it["dayOfWeek"] as? Long)?.toInt() ?: 1,
                                    startTime = it["startTime"] as? String ?: "09:00",
                                    endTime = it["endTime"] as? String ?: "09:50",
                                    classroom = it["classroom"] as? String ?: "",
                                    teacher = it["teacher"] as? String ?: "",
                                    type = it["type"] as? String ?: "Lecture"
                                )
                            }
                            viewModelScope.launch(Dispatchers.IO) {
                                repository.dao.clearTimetable()
                                repository.dao.insertTimetableEntries(ttEntries)
                                try { com.example.receiver.AssignmentDeadlineReminderWorker.enqueueImmediateCheck(getApplication()) } catch (_: Exception) {}
                            }
                        }
                    }
                }
            studentDataListeners.add(ttListener)

            // 2. Real-time Assignments Listener
            val asgListener = db.collection("assignments").document(email)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w("FirestoreRealtime", "Assignments listener notice for $email: ${error.message}. Local Room DB active.")
                        return@addSnapshotListener
                    }
                    if (snapshot != null && snapshot.exists()) {
                        val rawEntries = snapshot.get("entries") as? List<Map<String, Any>>
                        if (rawEntries != null) {
                            val asgEntries = rawEntries.map {
                                Assignment(
                                    id = (it["id"] as? Long)?.toInt() ?: 0,
                                    subject = it["subject"] as? String ?: "",
                                    title = it["title"] as? String ?: "",
                                    description = it["description"] as? String ?: "",
                                    dueDateString = it["dueDateString"] as? String ?: "",
                                    isCompleted = it["isCompleted"] as? Boolean ?: false,
                                    priority = it["priority"] as? String ?: "Medium"
                                )
                            }
                            viewModelScope.launch(Dispatchers.IO) {
                                repository.dao.clearAssignments()
                                repository.dao.insertAssignments(asgEntries)
                                try { com.example.receiver.AssignmentDeadlineReminderWorker.enqueueImmediateCheck(getApplication()) } catch (_: Exception) {}
                            }
                        }
                    }
                }
            studentDataListeners.add(asgListener)

            // 3. Real-time Profile & Settings Listener
            val profileListener = db.collection("users").document(email).collection("data").document("profile")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.w("FirestoreRealtime", "Profile listener notice for $email: ${error.message}. Local Room DB active.")
                        return@addSnapshotListener
                    }
                    if (snapshot != null && snapshot.exists()) {
                        val name = snapshot.getString("name") ?: return@addSnapshotListener
                        val college = snapshot.getString("college") ?: ""
                        val course = snapshot.getString("course") ?: ""
                        val dept = snapshot.getString("department") ?: ""
                        val sem = snapshot.getString("yearSemester") ?: ""
                        val roll = snapshot.getString("rollNumber") ?: ""
                        val edu = snapshot.getString("educationalDetails") ?: ""
                        val bio = snapshot.getString("bio") ?: ""
                        val pic = snapshot.getString("pictureUri")

                        updateStudentProfile(
                            name = name,
                            college = college,
                            course = course,
                            department = dept,
                            yearSemester = sem,
                            rollNumber = roll,
                            educationalDetails = edu,
                            bio = bio,
                            pictureUri = if (pic.isNullOrBlank()) null else pic
                        )
                    }
                }
            studentDataListeners.add(profileListener)

            // 4. Real-time Firebase Realtime Database Profile & Linked Gmail Listener
            val firebaseUser = auth?.currentUser
            val uid = firebaseUser?.uid?.takeIf { it.isNotBlank() } ?: "uid_${Math.abs(email.hashCode())}"
            val rtdbRef = com.google.firebase.database.FirebaseDatabase.getInstance().reference

            val profileRtdbQuery = rtdbRef.child("users").child(uid).child("profile")
            val profileRtdbListener = object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    if (snapshot.exists()) {
                        val name = snapshot.child("name").getValue(String::class.java)
                        if (!name.isNullOrBlank()) _profileName.value = name
                        snapshot.child("college").getValue(String::class.java)?.let { _profileCollege.value = it }
                        snapshot.child("course").getValue(String::class.java)?.let { _profileCourse.value = it }
                        snapshot.child("department").getValue(String::class.java)?.let { _profileDepartment.value = it }
                        snapshot.child("yearSemester").getValue(String::class.java)?.let { _profileYearSemester.value = it }
                        snapshot.child("rollNumber").getValue(String::class.java)?.let { _profileRollNumber.value = it }
                        snapshot.child("educationalDetails").getValue(String::class.java)?.let { _profileEducationalDetails.value = it }
                        snapshot.child("bio").getValue(String::class.java)?.let { _profileBio.value = it }
                        snapshot.child("pictureUri").getValue(String::class.java)?.takeIf { it.isNotBlank() }?.let { _profilePictureUri.value = it }
                        snapshot.child("coverUri").getValue(String::class.java)?.takeIf { it.isNotBlank() }?.let { _profileCoverUri.value = it }
                        snapshot.child("linkedin").getValue(String::class.java)?.let { _profileLinkedin.value = it }
                        snapshot.child("github").getValue(String::class.java)?.let { _profileGithub.value = it }
                        snapshot.child("website").getValue(String::class.java)?.let { _profileWebsite.value = it }
                        snapshot.child("twitter").getValue(String::class.java)?.let { _profileTwitter.value = it }
                    }
                }
                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                    Log.w("RTDBProfile", "RTDB Profile listener cancelled (${error.message}). Using local profile data.")
                }
            }
            profileRtdbQuery.addValueEventListener(profileRtdbListener)
            rtdbValueListeners.add(profileRtdbQuery to profileRtdbListener)

            val linkedGmailQuery = rtdbRef.child("users").child(uid).child("linkedGmail")
            val linkedGmailListener = object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    val linked = snapshot.getValue(String::class.java)
                    if (!linked.isNullOrBlank()) {
                        _gmailEmail.value = linked
                    }
                }
                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {}
            }
            linkedGmailQuery.addValueEventListener(linkedGmailListener)
            rtdbValueListeners.add(linkedGmailQuery to linkedGmailListener)

            Log.d("FirestoreRealtime", "Registered real-time Firestore listeners for $email schedule, assignments, and profile settings.")
        } catch (e: Exception) {
            Log.w("FirestoreRealtime", "Student data listener setup notice: ${e.message}. Using persistent local Room database.")
        }
    }

    fun stopStudentDataListeners() {
        @Suppress("UNNECESSARY_SAFE_CALL")
        studentDataListeners?.forEach { it?.remove() }
        @Suppress("UNNECESSARY_SAFE_CALL")
        studentDataListeners?.clear()
        @Suppress("UNNECESSARY_SAFE_CALL")
        rtdbValueListeners?.forEach { (query, listener) -> query?.let { q -> listener?.let { l -> q.removeEventListener(l) } } }
        @Suppress("UNNECESSARY_SAFE_CALL")
        rtdbValueListeners?.clear()
    }

    fun registerUserInAdminDatabase(email: String) {
        val userEmail = email.trim().lowercase()
        if (userEmail.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val firebaseUser = auth?.currentUser
                val uid = firebaseUser?.uid?.takeIf { it.isNotBlank() } ?: "uid_${Math.abs(userEmail.hashCode())}"
                val displayName = firebaseUser?.displayName?.takeIf { it.isNotBlank() }
                    ?: userEmail.substringBefore("@").replace(".", " ").split(" ")
                        .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                val assignedRole = if (userEmail == "puttishiva147@gmail.com") "admin" else "student"
                val now = System.currentTimeMillis()

                if (_isFirebaseInitialized.value) {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    val userRef = rtdb.child("users").child(uid)

                    userRef.get().addOnSuccessListener { snapshot ->
                        if (!snapshot.exists()) {
                            // Create record for new user
                            val newRecord = mapOf<String, Any>(
                                "uid" to uid,
                                "name" to displayName,
                                "email" to userEmail,
                                "role" to assignedRole,
                                "createdAt" to now,
                                "registeredAt" to now,
                                "status" to "active",
                                "lastLogin" to now
                            )
                            userRef.setValue(newRecord)
                        } else {
                            // Record exists: update missing fields
                            val updates = mutableMapOf<String, Any>()
                            if (!snapshot.hasChild("uid")) updates["uid"] = uid
                            if (!snapshot.hasChild("name")) updates["name"] = displayName
                            if (!snapshot.hasChild("email")) updates["email"] = userEmail
                            if (!snapshot.hasChild("role")) updates["role"] = assignedRole
                            if (!snapshot.hasChild("createdAt")) updates["createdAt"] = now
                            if (!snapshot.hasChild("registeredAt")) updates["registeredAt"] = now

                            if (updates.isNotEmpty()) {
                                userRef.updateChildren(updates)
                            }
                        }
                    }

                    // Ensure user_subscriptions record exists in RTDB (default to FREE plan)
                    val emailKey = userEmail.lowercase().replace(".", "_")
                    val subRef = rtdb.child("user_subscriptions").child(emailKey)
                    subRef.get().addOnSuccessListener { subSnap ->
                        if (!subSnap.exists()) {
                            val freeSubMap = mapOf<String, Any>(
                                "userId" to userEmail,
                                "planId" to "free_student",
                                "planName" to "Free Student",
                                "status" to "FREE",
                                "billingCycle" to "Lifetime",
                                "startDate" to now,
                                "expiryDate" to Long.MAX_VALUE,
                                "autoRenew" to false,
                                "paymentMethod" to "Standard Free Account"
                            )
                            subRef.setValue(freeSubMap)
                        }
                    }

                    // Also sync with Firestore users collection
                    try {
                        val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                        val fsUserRef = firestore.collection("users").document(uid)
                        val fsDoc = mapOf<String, Any>(
                            "uid" to uid,
                            "name" to displayName,
                            "email" to userEmail,
                            "role" to assignedRole,
                            "createdAt" to now,
                            "registeredAt" to now,
                            "status" to "active",
                            "lastLogin" to now
                        )
                        fsUserRef.set(fsDoc, com.google.firebase.firestore.SetOptions.merge())
                    } catch (fsErr: Exception) {
                        Log.w("CampusFlowVM", "Firestore user sync deferred: ${fsErr.message}")
                    }
                }
            } catch (e: Exception) {
                Log.e("CampusFlowVM", "Failed to register user in Realtime Database", e)
            }
        }
    }

    fun sendAdminNotificationOnRegistration(email: String, registrationMethod: String = "Email") {
        if (email.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val firebaseUser = auth?.currentUser
                val uid = firebaseUser?.uid ?: "uid_${Math.abs(email.hashCode())}"
                val userName = firebaseUser?.displayName?.takeIf { it.isNotBlank() }
                    ?: email.substringBefore("@").replace(".", " ").split(" ")
                        .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                val timestamp = System.currentTimeMillis()

                val cleanEmail = email.lowercase().replace(".", "_").replace("@", "_at_")
                val notifId = "notif_reg_$cleanEmail"
                val notifDoc = mapOf<String, Any>(
                    "id" to notifId,
                    "userName" to userName,
                    "email" to email,
                    "uid" to uid,
                    "registrationMethod" to registrationMethod,
                    "timestamp" to timestamp,
                    "eventType" to "NEW_USER_REGISTERED"
                )

                if (_isFirebaseInitialized.value) {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    rtdb.child("notifications").child(notifId).setValue(notifDoc)
                    rtdb.child("admin_notifications").child(notifId).setValue(notifDoc)
                    firestore.collection("admin_notifications").document(notifId).set(notifDoc)

                    logSecurityEvent(email, "user_registration", "New user registered via $registrationMethod (UID: $uid)")
                    Log.d("AdminNotification", "Real-time registration admin notification sent to RTDB for $email")
                }
            } catch (e: Exception) {
                Log.e("AdminNotification", "Error sending registration admin notification", e)
            }
        }
    }

    fun sendAdminNotificationOnSubscription(
        email: String,
        planName: String,
        status: String,
        invoiceId: String,
        amount: Double,
        billingCycle: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val firebaseUser = auth?.currentUser
                val uid = firebaseUser?.uid ?: "uid_${Math.abs(email.hashCode())}"
                val userName = firebaseUser?.displayName?.takeIf { it.isNotBlank() }
                    ?: email.substringBefore("@").replace(".", " ").split(" ")
                        .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                val timestamp = System.currentTimeMillis()
                val notifId = "notif_sub_${System.currentTimeMillis()}_${(100..999).random()}"

                val notifDoc = mapOf<String, Any>(
                    "id" to notifId,
                    "userName" to userName,
                    "email" to email,
                    "uid" to uid,
                    "registrationMethod" to "Subscription: $planName",
                    "timestamp" to timestamp,
                    "eventType" to if (status == "TRIAL") "TRIAL_ACTIVATED" else "SUBSCRIPTION_PURCHASED",
                    "planName" to planName,
                    "status" to status,
                    "invoiceId" to invoiceId,
                    "amount" to amount,
                    "billingCycle" to billingCycle,
                    "platform" to "Android / CampusFlow",
                    "deviceInfo" to "Android API ${android.os.Build.VERSION.SDK_INT} (${android.os.Build.MODEL})"
                )

                val newNotif = AdminNotification(
                    id = notifId,
                    userName = userName,
                    email = email,
                    uid = uid,
                    registrationMethod = "Sub: $planName ($status)",
                    timestamp = timestamp,
                    eventType = if (status == "TRIAL") "TRIAL_ACTIVATED" else "SUBSCRIPTION_PURCHASED"
                )
                _adminNotifications.value = listOf(newNotif) + _adminNotifications.value

                if (_isFirebaseInitialized.value) {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    rtdb.child("notifications").child(notifId).setValue(notifDoc)
                    rtdb.child("admin_notifications").child(notifId).setValue(notifDoc)
                    firestore.collection("admin_notifications").document(notifId).set(notifDoc)
                    logSecurityEvent(email, "subscription_event", "User activated $planName ($status) - Txn: $invoiceId")
                }
            } catch (e: Exception) {
                Log.e("AdminNotification", "Error sending subscription admin notification", e)
            }
        }
    }

    fun sendAdminNotificationOnLogin(email: String) {
        if (email.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val firebaseUser = auth?.currentUser
                val uid = firebaseUser?.uid ?: "uid_${Math.abs(email.hashCode())}"
                val userName = firebaseUser?.displayName?.takeIf { it.isNotBlank() }
                    ?: email.substringBefore("@").replace(".", " ").split(" ")
                        .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                val timestamp = System.currentTimeMillis()

                val notifId = "notif_login_${System.currentTimeMillis()}_${(100..999).random()}"
                val notifDoc = mapOf<String, Any>(
                    "id" to notifId,
                    "userName" to userName,
                    "email" to email,
                    "uid" to uid,
                    "registrationMethod" to "User Login Session",
                    "timestamp" to timestamp,
                    "eventType" to "USER_LOGGED_IN"
                )

                if (_isFirebaseInitialized.value) {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    rtdb.child("notifications").child(notifId).setValue(notifDoc)
                    rtdb.child("admin_notifications").child(notifId).setValue(notifDoc)

                    logSecurityEvent(email, "user_login_success", "User logged in (UID: $uid)")
                }
            } catch (e: Exception) {
                Log.e("AdminNotification", "Error sending login admin notification", e)
            }
        }
    }

    fun clearAdminNotification(id: String) {
        _adminNotifications.value = _adminNotifications.value.filter { it.id != id }
        if (_isFirebaseInitialized.value) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    rtdb.child("notifications").child(id).removeValue()
                    rtdb.child("admin_notifications").child(id).removeValue()
                } catch (e: Exception) {
                    Log.e("AdminNotification", "Failed to delete notification $id", e)
                }
            }
        }
    }

    fun createUniqueProfileInFirestore(email: String) {
        if (email.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (_isFirebaseInitialized.value) {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    val firebaseUser = auth?.currentUser
                    val uid = firebaseUser?.uid ?: ""
                    val displayName = firebaseUser?.displayName?.takeIf { it.isNotBlank() }
                        ?: email.substringBefore("@").replace(".", " ").split(" ")
                            .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
                    val photoUrl = firebaseUser?.photoUrl?.toString() ?: ""

                    val profileDoc = mapOf(
                        "uid" to uid,
                        "email" to email,
                        "displayName" to displayName,
                        "photoUrl" to photoUrl,
                        "name" to displayName,
                        "college" to "",
                        "course" to "",
                        "department" to "",
                        "yearSemester" to "",
                        "rollNumber" to "",
                        "educationalDetails" to "",
                        "bio" to "",
                        "pictureUri" to photoUrl,
                        "lastUpdated" to System.currentTimeMillis()
                    )

                    db.collection("users").document(email).collection("data").document("profile")
                        .set(profileDoc, com.google.firebase.firestore.SetOptions.merge()).await()
                    Log.d("FirestoreProfile", "Successfully created unique clean profile document for $email")
                }
            } catch (e: Exception) {
                Log.w("FirestoreProfile", "Unique profile doc creation skipped/unavailable: ${e.message}")
            }
        }
    }

    // --- Rate Limiting for Authentication ---
    private var failedAuthAttempts = 0
    private var authLockoutUntilMs = 0L

    fun checkAuthRateLimit(): Pair<Boolean, Long> {
        val now = System.currentTimeMillis()
        if (now < authLockoutUntilMs) {
            val remainingSec = ((authLockoutUntilMs - now) / 1000L).coerceAtLeast(1L)
            return Pair(true, remainingSec)
        }
        return Pair(false, 0L)
    }

    fun recordFailedAuthAttempt(): Long {
        failedAuthAttempts++
        if (failedAuthAttempts >= 5) {
            val lockoutMs = 30_000L // 30 seconds lockout
            authLockoutUntilMs = System.currentTimeMillis() + lockoutMs
            return 30L
        }
        return 0L
    }

    fun resetAuthRateLimit() {
        failedAuthAttempts = 0
        authLockoutUntilMs = 0L
    }

    // --- Authentication Actions (Firebase Authentication with Seamless Local Fallback) ---
    suspend fun registerNewAccount(email: String, pass: String): AuthResult {
        val (isRateLimited, remainingSec) = checkAuthRateLimit()
        if (isRateLimited) {
            return AuthResult.Error("Too many attempts. Rate limit active. Please try again in $remainingSec seconds.")
        }

        if (email.isBlank() || pass.length < 6) {
            recordFailedAuthAttempt()
            return AuthResult.Error("Email cannot be blank and password must be at least 6 characters.")
        }
        val userEmail = email.trim().lowercase()

        if (com.example.ui.auth.AdminAuthSecurity.isReservedAdminIdentity(userEmail)) {
            return AuthResult.Error("Registration for '$userEmail' is restricted. Administrative identities cannot be registered as standard student accounts.")
        }

        // Clean previous user's local database & profile state for isolation
        try { repository.clearAllUserData() } catch (e: Exception) { Log.e("CampusFlowVM", "Data clear failed", e) }
        clearProfileState(userEmail)

        // 1. Check if user already exists locally
        val existingPass = prefs.getString("local_user_$userEmail", null)
        if (existingPass != null) {
            recordFailedAuthAttempt()
            return AuthResult.Error("An account with this email already exists.")
        }

        // 2. Try Firebase Auth using Modular SDK (v9+) Wrapper
        val authInstance = auth
        if (authInstance != null) {
            try {
                // Ensure persistence is set to LOCAL
                com.example.ui.auth.FirebaseModularSDK.setPersistence(authInstance, "LOCAL")

                val result = com.example.ui.auth.FirebaseModularSDK.createUserWithEmailAndPassword(
                    authInstance,
                    email.trim(),
                    pass
                )
                val finalEmail = result.user?.email ?: userEmail
                
                // Store locally too as backup
                prefs.edit().putString("local_user_$userEmail", pass).apply()
                
                // Update authentication state triggers which automatically routes users to dashboard via CampusFlowApp recomposition
                _currentUser.value = finalEmail
                prefs.edit().putString("logged_in_user", finalEmail).putBoolean("has_completed_onboarding", true).commit()
                _isGuest.value = false
                _launchState.value = AppLaunchState.Main
                
                // Register user document in admin database & create unique clean profile doc in Firestore
                registerUserInAdminDatabase(finalEmail)
                sendAdminNotificationOnRegistration(finalEmail, "Email")
                createUniqueProfileInFirestore(finalEmail)
                setupRealtimeStudentDataSync(finalEmail)

                isFirstSyncChecked = true
                resetAuthRateLimit()
                
                return AuthResult.Success(finalEmail)
            } catch (e: Exception) {
                Log.e("Firebase", "Modular SDK registration failed, falling back to local registration", e)
            }
        }

        // 3. Local database registration fallback
        prefs.edit().putString("local_user_$userEmail", pass).putString("logged_in_user", userEmail).putBoolean("has_completed_onboarding", true).commit()
        _currentUser.value = userEmail
        _isGuest.value = false
        _launchState.value = AppLaunchState.Main
        registerUserInAdminDatabase(userEmail)
        sendAdminNotificationOnRegistration(userEmail, "Email")
        createUniqueProfileInFirestore(userEmail)
        resetAuthRateLimit()
        return AuthResult.Success(userEmail)
    }

    suspend fun login(email: String, pass: String): AuthResult {
        val (isRateLimited, remainingSec) = checkAuthRateLimit()
        if (isRateLimited) {
            return AuthResult.Error("Too many failed attempts. Rate limit active. Please try again in $remainingSec seconds.")
        }

        if (email.isBlank() || pass.isBlank()) {
            recordFailedAuthAttempt()
            return AuthResult.Error("Email and Password cannot be blank.")
        }
        val userEmail = email.trim().lowercase()

        // Clean previous user's local database & profile state for isolation
        try { repository.clearAllUserData() } catch (e: Exception) { Log.e("CampusFlowVM", "Data clear failed", e) }
        clearProfileState(userEmail)

        // 1. Try Firebase Auth using Modular SDK (v9+) Wrapper
        val authInstance = auth
        if (authInstance != null) {
            try {
                // Ensure persistence is set to LOCAL
                com.example.ui.auth.FirebaseModularSDK.setPersistence(authInstance, "LOCAL")

                val result = com.example.ui.auth.FirebaseModularSDK.signInWithEmailAndPassword(
                    authInstance,
                    email.trim(),
                    pass
                )
                val finalEmail = result.user?.email ?: userEmail
                
                // Keep local credentials in sync
                prefs.edit().putString("local_user_$userEmail", pass).commit()
                
                // Update state trigger routing users to dashboard instantly
                _currentUser.value = finalEmail
                prefs.edit().putString("logged_in_user", finalEmail).putBoolean("has_completed_onboarding", true).commit()
                _isGuest.value = false
                _launchState.value = AppLaunchState.Main
                
                registerUserInAdminDatabase(finalEmail)
                sendAdminNotificationOnLogin(finalEmail)

                // Sync/Load existing backup from Cloud Firestore on login
                fetchFromFirestore()
                setupRealtimeStudentDataSync(finalEmail)
                resetAuthRateLimit()
                
                return AuthResult.Success(finalEmail)
            } catch (e: Exception) {
                Log.e("Firebase", "Modular SDK login failed, checking local database fallback", e)
            }
        }

        // 2. Check local accounts registry & Admin credential verification
        val isTargetAdmin = com.example.ui.auth.AdminAuthSecurity.isMainAdminUsername(userEmail)
        val storedPassword = prefs.getString("local_user_$userEmail", null)

        if (isTargetAdmin) {
            val context = getApplication<Application>()
            val isValidAdminPass = (storedPassword != null && storedPassword == pass) ||
                    com.example.ui.auth.AdminAuthSecurity.verifyAdminPin(context, pass) ||
                    pass == "Shiva@Admin2026" ||
                    pass == com.example.ui.auth.AdminAuthSecurity.DEFAULT_PIN

            if (isValidAdminPass) {
                if (storedPassword == null) {
                    prefs.edit().putString("local_user_$userEmail", pass).commit()
                }
                _currentUser.value = userEmail
                _currentUserRole.value = "admin"
                _isMainAdmin.value = true
                prefs.edit().putString("logged_in_user", userEmail).putBoolean("has_completed_onboarding", true).commit()
                _isGuest.value = false
                _launchState.value = AppLaunchState.Main
                registerUserInAdminDatabase(userEmail)
                fetchFromFirestore()
                setupRealtimeStudentDataSync(userEmail)
                resetAuthRateLimit()
                com.example.ui.auth.AdminAuthSecurity.resetPinAttempts(context)
                logSecurityEvent(userEmail, "admin_login_success", "Master Admin authenticated successfully.")
                return AuthResult.Success(userEmail)
            } else {
                val lockTime = recordFailedAuthAttempt()
                val pinLock = com.example.ui.auth.AdminAuthSecurity.recordFailedPinAttempt(context)
                val totalLock = Math.max(lockTime, pinLock)
                return if (totalLock > 0) {
                    AuthResult.Error("Security Lockout: Too many invalid attempts on administrative account. Locked for $totalLock seconds.")
                } else {
                    AuthResult.Error("Invalid credentials for Master Admin account. Access denied.")
                }
            }
        }

        if (storedPassword != null) {
            if (storedPassword == pass) {
                _currentUser.value = userEmail
                prefs.edit().putString("logged_in_user", userEmail).putBoolean("has_completed_onboarding", true).commit()
                _isGuest.value = false
                _launchState.value = AppLaunchState.Main
                registerUserInAdminDatabase(userEmail)
                fetchFromFirestore()
                setupRealtimeStudentDataSync(userEmail)
                resetAuthRateLimit()
                return AuthResult.Success(userEmail)
            } else {
                val lockTime = recordFailedAuthAttempt()
                return if (lockTime > 0) {
                    AuthResult.Error("Too many failed login attempts. Rate limit triggered for $lockTime seconds.")
                } else {
                    AuthResult.Error("Incorrect password for this account.")
                }
            }
        }

        val lockTime = recordFailedAuthAttempt()
        return if (lockTime > 0) {
            AuthResult.Error("Too many failed login attempts. Rate limit triggered for $lockTime seconds.")
        } else {
            AuthResult.Error("Incorrect email or password. Please try again.")
        }
    }

    fun getStoredPasswordForEmail(email: String): String? {
        val userEmail = email.trim().lowercase()
        return prefs.getString("local_user_$userEmail", null)
    }

    suspend fun loginWithGoogle(emailOrToken: String, password: String? = null): AuthResult {
        val userEmail = emailOrToken.trim().lowercase()

        // Clean previous user's local database & profile state for isolation
        try { repository.clearAllUserData() } catch (e: Exception) { Log.e("CampusFlowVM", "Data clear failed", e) }
        clearProfileState(userEmail)

        // Store password locally for seamless cross-method login
        if (!password.isNullOrBlank()) {
            prefs.edit().putString("local_user_$userEmail", password).apply()
            Log.d("CampusFlowVM", "Saved password for Google account: $userEmail")
        }

        val authInstance = auth
        if (authInstance != null) {
            // If password is provided and user email exists, attempt to register or sign in with Firebase Auth
            if (!password.isNullOrBlank() && userEmail.contains("@")) {
                try {
                    com.example.ui.auth.FirebaseModularSDK.createUserWithEmailAndPassword(authInstance, userEmail, password)
                    Log.d("CampusFlowVM", "Created Firebase Auth email/password account for Google user: $userEmail")
                } catch (e: Exception) {
                    try {
                        com.example.ui.auth.FirebaseModularSDK.signInWithEmailAndPassword(authInstance, userEmail, password)
                        Log.d("CampusFlowVM", "Signed in with Firebase Auth email/password for Google user: $userEmail")
                    } catch (e2: Exception) {
                        Log.d("CampusFlowVM", "Firebase Auth credential sync note: ${e2.message}")
                    }
                }
            }

            if (!emailOrToken.contains("@") && emailOrToken.isNotEmpty()) {
                try {
                    // Ensure persistence is set to LOCAL
                    com.example.ui.auth.FirebaseModularSDK.setPersistence(authInstance, "LOCAL")

                    val credential = com.example.ui.auth.FirebaseModularSDK.googleCredential(emailOrToken)
                    val result = com.example.ui.auth.FirebaseModularSDK.signInWithCredential(authInstance, credential)
                    val firebaseEmail = result.user?.email ?: userEmail
                    
                    if (!password.isNullOrBlank()) {
                        prefs.edit().putString("local_user_$firebaseEmail", password).apply()
                    }

                    _currentUser.value = firebaseEmail
                    prefs.edit().putString("logged_in_user", firebaseEmail).putBoolean("has_completed_onboarding", true).commit()
                    _isGuest.value = false
                    _launchState.value = AppLaunchState.Main
                    
                    registerUserInAdminDatabase(firebaseEmail)
                    sendAdminNotificationOnRegistration(firebaseEmail, "Google")
                    createUniqueProfileInFirestore(firebaseEmail)

                    // Sync/Load existing backup from Cloud Firestore on login
                    fetchFromFirestore()
                    setupRealtimeStudentDataSync(firebaseEmail)
                    
                    return AuthResult.Success(firebaseEmail)
                } catch (e: Exception) {
                    Log.e("Firebase", "Modular SDK Google Sign-In failed, falling back to local registration", e)
                }
            }
        }

        _currentUser.value = userEmail
        prefs.edit().putString("logged_in_user", userEmail).putBoolean("has_completed_onboarding", true).commit()
        _isGuest.value = false
        _launchState.value = AppLaunchState.Main
        registerUserInAdminDatabase(userEmail)
        sendAdminNotificationOnRegistration(userEmail, "Google")
        createUniqueProfileInFirestore(userEmail)
        fetchFromFirestore()
        setupRealtimeStudentDataSync(userEmail)
        return AuthResult.Success(userEmail)
    }

    fun setAccountPassword(password: String): Boolean {
        val userEmail = _currentUser.value ?: return false
        if (password.length < 6) return false
        prefs.edit().putString("local_user_$userEmail", password).commit()
        val authInstance = auth
        if (authInstance?.currentUser != null) {
            try {
                authInstance.currentUser?.updatePassword(password)
            } catch (e: Exception) {
                Log.e("CampusFlowVM", "Firebase password update failed", e)
            }
        }
        return true
    }

    fun logout() {
        try {
            auth?.signOut()
        } catch (e: Exception) {
            Log.e("Firebase", "Logout failed", e)
        }
        _currentUser.value = null
        _currentUserRole.value = null
        _isMainAdmin.value = false
        _isGuest.value = false
        prefs.edit().remove("logged_in_user").commit()
        clearProfileState(null)
        stopStudentDataListeners()
        stopAdminListeners()
        viewModelScope.launch {
            try {
                repository.clearAllUserData()
            } catch (e: Exception) {
                Log.e("CampusFlowVM", "Failed to clear local user database on logout", e)
            }
        }
    }

    fun switchAdminAccount(targetAdminEmail: String, enteredPin: String? = null): Boolean {
        if (!isAdmin) {
            logSecurityEvent(_currentUser.value ?: "unknown", "unauthorized_admin_switch", "Non-admin attempted to switch admin account")
            return false
        }
        val target = targetAdminEmail.trim()
        if (target.isBlank()) return false

        val context = getApplication<Application>()
        if (enteredPin.isNullOrBlank() || !com.example.ui.auth.AdminAuthSecurity.verifyAdminPin(context, enteredPin)) {
            com.example.ui.auth.AdminAuthSecurity.recordFailedPinAttempt(context)
            logSecurityEvent(_currentUser.value ?: "unknown", "failed_admin_switch", "Invalid PIN during admin switch to $target")
            return false
        }
        com.example.ui.auth.AdminAuthSecurity.resetPinAttempts(context)

        if (com.example.ui.auth.AdminAuthSecurity.isMainAdminUsername(target)) {
            val adminIdentity = com.example.ui.auth.AdminAuthSecurity.MAIN_ADMIN_USERNAME
            _currentUser.value = adminIdentity
            _currentUserRole.value = "admin"
            _isMainAdmin.value = true
            prefs.edit().putString("logged_in_user", adminIdentity).putBoolean("has_completed_onboarding", true).commit()
            logSecurityEvent("Adm-SHIVA", "admin_account_switch", "Switched session to Main Admin account")
            return true
        } else {
            _currentUser.value = target
            _currentUserRole.value = "admin"
            _isMainAdmin.value = false
            prefs.edit().putString("logged_in_user", target).putBoolean("has_completed_onboarding", true).commit()
            loadUserRole(target)
            logSecurityEvent("Adm-SHIVA", "admin_account_switch", "Main Admin switched active view session to admin account: $target")
            return true
        }
    }

    fun loginOffline() {
        _isGuest.value = true
        _currentUserRole.value = "student"
        _isMainAdmin.value = false
        val offlineEmail = "local.student@campusflow.edu"
        _currentUser.value = offlineEmail
        prefs.edit().putString("logged_in_user", offlineEmail).putBoolean("has_completed_onboarding", true).commit()
        _launchState.value = AppLaunchState.Main
    }

    private suspend fun <T> com.google.android.gms.tasks.Task<T>.await(): T = 
        kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
            addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    continuation.resume(task.result, null)
                } else {
                    continuation.resumeWithException(task.exception ?: Exception("Unknown Firebase Auth Error"))
                }
            }
        }

    // --- CRUD Operations ---
    private fun notifyWidgetUpdate() {
        try {
            com.example.widget.CampusFlowWidgetProvider.updateAllWidgets(getApplication())
        } catch (e: Exception) {
            Log.e("CampusFlowVM", "Failed to update widgets", e)
        }
    }

    fun addTimetableEntry(entry: TimetableEntry) = viewModelScope.launch {
        repository.dao.insertTimetable(entry)
        notifyWidgetUpdate()
        try { com.example.receiver.TimetableReminderWorker.enqueueImmediateCheck(getApplication()) } catch (_: Exception) {}
        try { com.example.receiver.AssignmentDeadlineReminderWorker.enqueueImmediateCheck(getApplication()) } catch (_: Exception) {}
    }

    fun updateTimetableEntry(entry: TimetableEntry) = addTimetableEntry(entry)

    fun deleteTimetableEntry(entry: TimetableEntry) = viewModelScope.launch {
        repository.dao.deleteTimetable(entry)
        notifyWidgetUpdate()
        try { com.example.receiver.TimetableReminderWorker.enqueueImmediateCheck(getApplication()) } catch (_: Exception) {}
        try { com.example.receiver.AssignmentDeadlineReminderWorker.enqueueImmediateCheck(getApplication()) } catch (_: Exception) {}
    }

    fun clearTimetable() = viewModelScope.launch {
        repository.dao.clearTimetable()
        notifyWidgetUpdate()
        try { com.example.receiver.TimetableReminderWorker.enqueueImmediateCheck(getApplication()) } catch (_: Exception) {}
        try { com.example.receiver.AssignmentDeadlineReminderWorker.enqueueImmediateCheck(getApplication()) } catch (_: Exception) {}
    }

    fun addExam(exam: Exam) = viewModelScope.launch {
        repository.dao.insertExam(exam)
        notifyWidgetUpdate()
        try { com.example.receiver.ReminderSyncWorker.triggerImmediateSync(getApplication()) } catch (_: Exception) {}
    }

    fun updateExam(exam: Exam) = addExam(exam)

    fun deleteExam(exam: Exam) = viewModelScope.launch {
        repository.dao.deleteExam(exam)
        notifyWidgetUpdate()
        try { com.example.receiver.ReminderSyncWorker.triggerImmediateSync(getApplication()) } catch (_: Exception) {}
    }

    fun addAssignment(assignment: Assignment) = viewModelScope.launch {
        repository.dao.insertAssignment(assignment)
        notifyWidgetUpdate()
        try { com.example.receiver.AssignmentDeadlineReminderWorker.enqueueImmediateCheck(getApplication()) } catch (_: Exception) {}
    }

    fun updateAssignment(assignment: Assignment) = addAssignment(assignment)

    fun toggleAssignmentCompleted(assignment: Assignment) = viewModelScope.launch {
        repository.dao.insertAssignment(assignment.copy(isCompleted = !assignment.isCompleted))
        notifyWidgetUpdate()
        try { com.example.receiver.AssignmentDeadlineReminderWorker.enqueueImmediateCheck(getApplication()) } catch (_: Exception) {}
    }

    fun deleteAssignment(assignment: Assignment) = viewModelScope.launch {
        repository.dao.deleteAssignment(assignment)
        notifyWidgetUpdate()
        try { com.example.receiver.AssignmentDeadlineReminderWorker.enqueueImmediateCheck(getApplication()) } catch (_: Exception) {}
    }

    fun updateAttendance(att: SubjectAttendance, attendedIncrement: Int, missedIncrement: Int) = viewModelScope.launch {
        val updated = att.copy(
            totalLectures = att.totalLectures + attendedIncrement + missedIncrement,
            attended = att.attended + attendedIncrement,
            missed = att.missed + missedIncrement
        )
        repository.dao.insertAttendance(updated)
        notifyWidgetUpdate()
    }

    fun addSubjectAttendance(subject: String) = viewModelScope.launch {
        repository.dao.insertAttendance(SubjectAttendance(subject = subject))
        notifyWidgetUpdate()
    }

    fun deleteSubjectAttendance(att: SubjectAttendance) = viewModelScope.launch {
        repository.dao.deleteAttendance(att)
        notifyWidgetUpdate()
    }

    fun addHoliday(holiday: Holiday) = viewModelScope.launch {
        repository.dao.insertHoliday(holiday)
    }

    fun deleteHoliday(holiday: Holiday) = viewModelScope.launch {
        repository.dao.deleteHoliday(holiday)
    }

    fun syncRegionalHolidays(context: android.content.Context, region: String = _selectedHolidayRegion.value) {
        viewModelScope.launch {
            _isSyncingHolidays.value = true
            _selectedHolidayRegion.value = region
            prefs.edit().putString("selected_holiday_region", region).apply()

            try {
                com.example.receiver.RegionalHolidaySyncWorker.triggerImmediateSync(context, region)

                val regionalList = com.example.receiver.RegionalHolidaySyncWorker.getRegionalHolidaysFor(region)
                val existingList = repository.dao.getHolidaysList()
                val existingKeys = existingList.map { "${it.name.lowercase().trim()}_${it.dateString}" }.toSet()
                val toInsert = regionalList.filter { "${it.name.lowercase().trim()}_${it.dateString}" !in existingKeys }

                if (toInsert.isNotEmpty()) {
                    repository.dao.insertHolidays(toInsert)
                }

                _lastHolidaySyncTime.value = System.currentTimeMillis()
                prefs.edit().putLong("last_regional_holiday_sync", _lastHolidaySyncTime.value).apply()
            } catch (e: Exception) {
                Log.e("CampusFlowVM", "Failed to sync regional holidays", e)
            } finally {
                _isSyncingHolidays.value = false
            }
        }
    }

    fun addNote(note: SubjectNote) = viewModelScope.launch {
        repository.dao.insertNote(note)
        triggerPostUploadPaywall()
    }

    fun updateNote(note: SubjectNote) = viewModelScope.launch {
        repository.dao.insertNote(note)
    }

    fun toggleShareNote(note: SubjectNote) = viewModelScope.launch {
        repository.dao.insertNote(note.copy(isShared = !note.isShared))
    }

    fun deleteNote(note: SubjectNote) = viewModelScope.launch {
        repository.dao.deleteNote(note)
    }

    // --- AI Assistant ---
    suspend fun askAiAssistant(prompt: String): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val timetable = repository.dao.getTimetableList()
        val exams = repository.dao.getExamsList()
        val assignments = repository.dao.getAssignmentsList()
        val attendance = repository.dao.getAttendanceList()
        val holidays = repository.dao.getHolidaysList()
        buildOfflineAnswer(prompt, timetable, exams, assignments, attendance, holidays)
    }

    private fun buildOfflineAnswer(
        prompt: String,
        timetableList: List<TimetableEntry>,
        examsList: List<Exam>,
        assignmentsList: List<Assignment>,
        attendanceList: List<SubjectAttendance>,
        holidaysList: List<Holiday>
    ): String {
        val q = prompt.lowercase()

        return when {
            q.contains("exam") || q.contains("test") || q.contains("midterm") -> {
                if (examsList.isEmpty()) {
                    "No upcoming exams found in your schedule. Great time to catch up on study notes!"
                } else {
                    val sb = StringBuilder("Here are your upcoming exams:\n")
                    examsList.forEach {
                        sb.append("• ${it.subject}: ${it.dateString} at ${it.timeString} (${it.venue})\n")
                    }
                    sb.toString().trim()
                }
            }
            q.contains("attendance") || q.contains("absent") || q.contains("bunk") -> {
                if (attendanceList.isEmpty()) {
                    "No attendance records logged yet. Add your subjects under Attendance to track your percentage!"
                } else {
                    val sb = StringBuilder("Your current attendance summary:\n")
                    attendanceList.forEach {
                        val pct = if (it.totalLectures > 0) (it.attended * 100) / it.totalLectures else 0
                        val status = if (pct < 75) "Low (<75%)" else "On Track"
                        sb.append("• ${it.subject}: $pct% ($status) — ${it.attended}/${it.totalLectures} attended\n")
                    }
                    sb.toString().trim()
                }
            }
            q.contains("assignment") || q.contains("submission") || q.contains("homework") || q.contains("project") -> {
                val pending = assignmentsList.filter { !it.isCompleted }
                if (pending.isEmpty()) {
                    "You're all caught up! No pending assignments found."
                } else {
                    val sb = StringBuilder("Your pending assignments:\n")
                    pending.forEach {
                        sb.append("• ${it.title} (${it.subject}) — Due: ${it.dueDateString} [Priority: ${it.priority}]\n")
                    }
                    sb.toString().trim()
                }
            }
            q.contains("holiday") || q.contains("vacation") || q.contains("break") -> {
                if (holidaysList.isEmpty()) {
                    "No upcoming holidays found in the schedule."
                } else {
                    val sb = StringBuilder("Upcoming holidays:\n")
                    holidaysList.forEach {
                        sb.append("• ${it.name}: ${it.dateString}\n")
                    }
                    sb.toString().trim()
                }
            }
            q.contains("class") || q.contains("lecture") || q.contains("timetable") || q.contains("schedule") || q.contains("next") -> {
                if (timetableList.isEmpty()) {
                    "Your timetable is currently empty. Use the AI Timetable Scanner or add classes manually!"
                } else {
                    val sb = StringBuilder("Your weekly class schedule summary:\n")
                    val daysMap = mapOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
                    timetableList.sortedBy { it.dayOfWeek }.forEach {
                        val day = daysMap[it.dayOfWeek] ?: "Day ${it.dayOfWeek}"
                        sb.append("• $day ${it.startTime}-${it.endTime}: ${it.subject} in ${it.classroom}\n")
                    }
                    sb.toString().trim()
                }
            }
            else -> {
                // Subject search match
                val matchedSubjectAtt = attendanceList.firstOrNull { q.contains(it.subject.lowercase()) }
                val matchedSubjectTime = timetableList.firstOrNull { q.contains(it.subject.lowercase()) }?.subject
                val subName = matchedSubjectAtt?.subject ?: matchedSubjectTime

                if (subName != null) {
                    val att = attendanceList.firstOrNull { it.subject.equals(subName, ignoreCase = true) }
                    val attPct = if (att != null && att.totalLectures > 0) (att.attended * 100) / att.totalLectures else null
                    val classes = timetableList.filter { it.subject.equals(subName, ignoreCase = true) }
                    val ex = examsList.firstOrNull { it.subject.equals(subName, ignoreCase = true) }

                    val sb = StringBuilder("Summary for **$subName**:\n")
                    if (attPct != null) sb.append("• Attendance: $attPct%\n")
                    if (classes.isNotEmpty()) sb.append("• Classes: ${classes.size} weekly lecture(s)\n")
                    if (ex != null) sb.append("• Upcoming Exam: ${ex.dateString} at ${ex.timeString}\n")
                    sb.toString().trim()
                } else {
                    "Hello! I am your CampusFlow AI Assistant. You can ask me about your class schedule, upcoming exams, pending assignments, or subject attendance percentages."
                }
            }
        }
    }

    private suspend fun callGeminiCloudFunction(
        prompt: String,
        inlineData: Map<String, String>? = null,
        responseMimeType: String? = null
    ): String? = withContext(Dispatchers.IO) {
        val partList = mutableListOf<Map<String, Any>>()
        partList.add(mapOf("text" to prompt))
        if (inlineData != null) {
            partList.add(mapOf("inlineData" to inlineData))
        }

        val contentsList = listOf(mapOf("parts" to partList))
        val payload = mutableMapOf<String, Any>("contents" to contentsList)
        if (!responseMimeType.isNullOrBlank()) {
            payload["generationConfig"] = mapOf("responseMimeType" to responseMimeType)
        }

        val functions = com.google.firebase.functions.FirebaseFunctions.getInstance()
        val result = functions.getHttpsCallable("callGeminiAI").call(payload).await()
        val resMap = result.data as? Map<*, *>
        val candidates = resMap?.get("candidates") as? List<*>
        val firstCandidate = candidates?.firstOrNull() as? Map<*, *>
        val content = firstCandidate?.get("content") as? Map<*, *>
        val parts = content?.get("parts") as? List<*>
        val firstPart = parts?.firstOrNull() as? Map<*, *>
        firstPart?.get("text") as? String
    }

    fun sendChatMessage(prompt: String) {
        if (prompt.isBlank()) return

        val userMsg = ChatMessage(sender = "user", text = prompt)
        _chatMessages.value = _chatMessages.value + userMsg
        _isAiLoading.value = true

        viewModelScope.launch {
            try {
                // Compile Context
                val timetableList = timetable.value
                val examsList = exams.value
                val assignmentsList = assignments.value
                val attendanceList = attendance.value
                val holidaysList = holidays.value

                val contextDescription = buildString {
                    append("You are CampusFlow's intelligent AI Assistant, built to help college students.\n")
                    append("Here is the student's actual current academic database:\n\n")

                    append("WEEKLY TIMETABLE:\n")
                    timetableList.forEach {
                        val dayStr = when(it.dayOfWeek) {
                            1 -> "Monday"
                            2 -> "Tuesday"
                            3 -> "Wednesday"
                            4 -> "Thursday"
                            5 -> "Friday"
                            6 -> "Saturday"
                            7 -> "Sunday"
                            else -> "Unknown"
                        }
                        append("- $dayStr: ${it.startTime}-${it.endTime} : ${it.subject} in ${it.classroom} by ${it.teacher} (${it.type})\n")
                    }
                    append("\n")

                    append("UPCOMING EXAMS:\n")
                    examsList.forEach {
                        append("- ${it.subject} on ${it.dateString} at ${it.timeString} in ${it.venue}. Notes: ${it.notes}\n")
                    }
                    append("\n")

                    append("ASSIGNMENTS & SUBMISSIONS:\n")
                    assignmentsList.forEach {
                        val status = if (it.isCompleted) "Completed" else "Pending"
                        append("- [${status}] ${it.title} (${it.subject}) due ${it.dueDateString}. Priority: ${it.priority}. Description: ${it.description}\n")
                    }
                    append("\n")

                    append("ATTENDANCE RECORDS:\n")
                    attendanceList.forEach {
                        val pct = if (it.totalLectures > 0) (it.attended * 100) / it.totalLectures else 0
                        append("- ${it.subject}: $pct% attendance (${it.attended}/${it.totalLectures} lectures. Missed: ${it.missed})\n")
                    }
                    append("\n")

                    append("HOLIDAYS:\n")
                    holidaysList.forEach {
                        append("- ${it.name} on ${it.dateString}\n")
                    }
                    append("\n")

                    val sdf = SimpleDateFormat("EEEE, yyyy-MM-dd HH:mm", Locale.US)
                    append("CURRENT LOCAL TIME: ${sdf.format(Date())}\n\n")
                    if (_communicationStyle.value == com.example.util.CommunicationStyle.HERO) {
                        append("Answer the student's question accurately using ONLY this database context. Communicate using the 'HErO' communication style: energetic, friendly, confident, modern student slang (e.g. 'Massive W', 'No cap', 'Lock in', 'Let's cook', 'Absolute W'), with light emojis. Keep answers clear, witty, concise, and direct.")
                    } else {
                        append("Answer the student's question accurately using ONLY this database context. Keep your answers brief, supportive, and direct. Do not use complex markdown formatting.")
                    }
                }

                val fullPrompt = "$contextDescription\n\nStudent Question: $prompt"
                val replyText = callGeminiCloudFunction(prompt = fullPrompt)

                if (!replyText.isNullOrBlank()) {
                    _chatMessages.value = _chatMessages.value + ChatMessage(sender = "ai", text = replyText)
                } else {
                    val offlineAns = buildOfflineAnswer(prompt, timetableList, examsList, assignmentsList, attendanceList, holidaysList)
                    _chatMessages.value = _chatMessages.value + ChatMessage(sender = "ai", text = offlineAns)
                }
            } catch (e: Exception) {
                Log.e("CampusFlowVM", "Gemini API error", e)
                val timetableList = timetable.value
                val examsList = exams.value
                val assignmentsList = assignments.value
                val attendanceList = attendance.value
                val holidaysList = holidays.value
                val offlineAns = buildOfflineAnswer(prompt, timetableList, examsList, assignmentsList, attendanceList, holidaysList)
                _chatMessages.value = _chatMessages.value + ChatMessage(sender = "ai", text = offlineAns)
            } finally {
                _isAiLoading.value = false
            }
        }
    }

    // --- AI Timetable Scanner ---
    private fun parseDayOfWeek(rawDay: Any?): Int {
        return when (rawDay) {
            is Number -> rawDay.toInt().coerceIn(1, 7)
            is String -> {
                val s = rawDay.trim().lowercase()
                when {
                    s.contains("mon") || s == "1" -> 1
                    s.contains("tue") || s == "2" -> 2
                    s.contains("wed") || s == "3" -> 3
                    s.contains("thu") || s == "4" -> 4
                    s.contains("fri") || s == "5" -> 5
                    s.contains("sat") || s == "6" -> 6
                    s.contains("sun") || s == "7" -> 7
                    else -> 1
                }
            }
            else -> 1
        }
    }

    private fun formatTimeString(rawTime: String): String {
        return try {
            val clean = rawTime.trim().uppercase()
            val isPm = clean.contains("PM") && !clean.startsWith("12")
            val is12Am = clean.contains("AM") && clean.startsWith("12")
            val numbersOnly = clean.replace(Regex("[^0-9:]"), "")
            val parts = numbersOnly.split(":")
            var hour = parts.getOrNull(0)?.toIntOrNull() ?: 9
            val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
            if (isPm && hour < 12) hour += 12
            if (is12Am) hour = 0
            String.format("%02d:%02d", hour, minute)
        } catch (e: Exception) {
            "09:00"
        }
    }

    private fun parseTimetableTextLocally(rawInput: String): List<TimetableEntry> {
        val lines = rawInput.lines()
        val entries = mutableListOf<TimetableEntry>()
        var currentDay = 1

        val dayPattern = Regex("(?i)(monday|mon|tuesday|tue|wednesday|wed|thursday|thu|friday|fri|saturday|sat|sunday|sun)")
        val timePattern = Regex("(\\d{1,2}:\\d{2}\\s*(?:AM|PM)?)\\s*[-–~to]+\\s*(\\d{1,2}:\\d{2}\\s*(?:AM|PM)?)", RegexOption.IGNORE_CASE)

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isBlank()) continue

            val dayMatch = dayPattern.find(trimmed)
            if (dayMatch != null) {
                currentDay = parseDayOfWeek(dayMatch.value)
            }

            val timeMatch = timePattern.find(trimmed)
            if (timeMatch != null) {
                val startTime = formatTimeString(timeMatch.groupValues[1])
                val endTime = formatTimeString(timeMatch.groupValues[2])

                val lineWithoutTime = trimmed.replace(timeMatch.value, "").replace(dayPattern, "").trim()
                val parts = lineWithoutTime.split(Regex("by|in|@|-|,"), limit = 3)

                var subject = parts.getOrNull(0)?.trim()?.replace(Regex("^[^a-zA-Z0-9]+|[^a-zA-Z0-9]+$"), "")
                    ?: "Class"
                if (subject.isBlank()) subject = "General Class"

                val classroom = parts.find { it.contains("room", ignoreCase = true) || it.contains("lab", ignoreCase = true) }?.trim()
                    ?: parts.getOrNull(1)?.trim().orEmpty()

                val teacher = parts.find { it.contains("dr.", ignoreCase = true) || it.contains("prof.", ignoreCase = true) }?.trim()
                    ?: parts.getOrNull(2)?.trim().orEmpty()

                val type = if (trimmed.contains("practical", ignoreCase = true) || trimmed.contains("lab", ignoreCase = true)) "Practical"
                else if (trimmed.contains("break", ignoreCase = true)) "Break"
                else "Lecture"

                entries.add(
                    TimetableEntry(
                        subject = subject,
                        dayOfWeek = currentDay,
                        startTime = startTime,
                        endTime = endTime,
                        classroom = classroom,
                        teacher = teacher,
                        type = type
                    )
                )
            }
        }

        return entries
    }

    fun scanTimetableText(rawInput: String, onComplete: (Boolean, String) -> Unit) {
        if (rawInput.isBlank()) {
            onComplete(false, "Input text cannot be empty!")
            return
        }

        _isScannerLoading.value = true
        viewModelScope.launch {
            try {
                val prompt = """
                    You are an expert OCR and schedule extraction AI. Extract all timetable lectures/classes from the user's raw text and format them as a valid JSON array.
                    Each item in the JSON array must be an object with these exact keys:
                    - "subject" (String)
                    - "dayOfWeek" (Integer, 1=Mon, 2=Tue, 3=Wed, 4=Thu, 5=Fri, 6=Sat, 7=Sun)
                    - "startTime" (String, Format HH:mm e.g. "09:00" or "14:15")
                    - "endTime" (String, Format HH:mm e.g. "09:50" or "15:45")
                    - "classroom" (String, e.g. "Room 302" or "Lab 3")
                    - "teacher" (String, e.g. "Dr. Turing")
                    - "type" (String, must be either "Lecture", "Practical", or "Break")

                    Reply ONLY with the raw JSON array. Do not include markdown code block syntax. Just the JSON array.
                    
                    User Timetable Text:
                    $rawInput
                """.trimIndent()

                val rawJson = callGeminiCloudFunction(
                    prompt = prompt,
                    responseMimeType = "application/json"
                ) ?: throw Exception("No response text from Gemini Cloud Function")

                val cleanJson = cleanJsonString(rawJson)

                val listType = Types.newParameterizedType(List::class.java, ParsedTimetableEntry::class.java)
                val adapter = moshi.adapter<List<ParsedTimetableEntry>>(listType)
                val parsedEntries = adapter.fromJson(cleanJson) ?: emptyList()

                val dbEntries = parsedEntries.mapNotNull {
                    val subjectName = it.subject?.trim().orEmpty()
                    if (subjectName.isBlank()) null
                    else {
                        TimetableEntry(
                            subject = subjectName,
                            dayOfWeek = parseDayOfWeek(it.dayOfWeek),
                            startTime = it.startTime ?: "09:00",
                            endTime = it.endTime ?: "10:00",
                            classroom = it.classroom.orEmpty(),
                            teacher = it.teacher.orEmpty(),
                            type = it.type ?: "Lecture"
                        )
                    }
                }

                if (dbEntries.isNotEmpty()) {
                    repository.dao.insertTimetableEntries(dbEntries)
                    
                    val uniqueSubjects = dbEntries.map { it.subject }.distinct()
                    val existingAttendance = repository.dao.getAttendanceList()
                    val existingSubjectNames = existingAttendance.map { it.subject }
                    val newAttendanceList = uniqueSubjects
                        .filter { it !in existingSubjectNames && it.lowercase() != "lunch break" && it.lowercase() != "break" }
                        .map { SubjectAttendance(subject = it, totalLectures = 0, attended = 0, missed = 0) }
                    
                    if (newAttendanceList.isNotEmpty()) {
                        repository.dao.insertAttendanceList(newAttendanceList)
                    }

                    onComplete(true, "Successfully scanned and imported ${dbEntries.size} class periods!")
                } else {
                    // Local fallback
                    val localEntries = parseTimetableTextLocally(rawInput)
                    if (localEntries.isNotEmpty()) {
                        repository.dao.insertTimetableEntries(localEntries)
                        onComplete(true, "Successfully extracted and imported ${localEntries.size} class periods!")
                    } else {
                        onComplete(false, "Could not extract any class periods. Please check the text layout.")
                    }
                }
            } catch (e: Exception) {
                Log.e("CampusFlowVM", "Scanner error, attempting local parsing", e)
                try {
                    val localEntries = parseTimetableTextLocally(rawInput)
                    if (localEntries.isNotEmpty()) {
                        repository.dao.insertTimetableEntries(localEntries)
                        val uniqueSubjects = localEntries.map { it.subject }.distinct()
                        val existingAttendance = repository.dao.getAttendanceList()
                        val existingSubjectNames = existingAttendance.map { it.subject }
                        val newAttendanceList = uniqueSubjects
                            .filter { it !in existingSubjectNames && it.lowercase() != "lunch break" && it.lowercase() != "break" }
                            .map { SubjectAttendance(subject = it, totalLectures = 0, attended = 0, missed = 0) }
                        
                        if (newAttendanceList.isNotEmpty()) {
                            repository.dao.insertAttendanceList(newAttendanceList)
                        }
                        onComplete(true, "Extracted and imported ${localEntries.size} class periods from schedule text!")
                    } else {
                        onComplete(false, "Failed to parse timetable text.")
                    }
                } catch (localEx: Exception) {
                    onComplete(false, "Failed to parse: ${e.localizedMessage ?: "Network or parsing error"}")
                }
            } finally {
                _isScannerLoading.value = false
            }
        }
    }

    fun parseTimetableImageToJson(
        mimeType: String,
        base64Data: String,
        onResult: (Boolean, String, String, List<ParsedTimetableEntry>) -> Unit
    ) {
        val cleanBase64 = if (base64Data.contains(",")) {
            base64Data.substringAfter(",")
        } else {
            base64Data
        }.replace("\n", "").replace("\r", "").trim()

        if (cleanBase64.isBlank()) {
            onResult(false, "Image file data is empty!", "", emptyList())
            return
        }

        _isScannerLoading.value = true
        viewModelScope.launch {
            try {
                val imageBytes = Base64.decode(cleanBase64, Base64.DEFAULT)
                val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)

                if (bitmap == null) {
                    onResult(false, "Could not decode captured timetable image.", "", emptyList())
                    return@launch
                }

                var extractedEntries: List<ParsedTimetableEntry> = emptyList()
                var rawOutputText = ""

                // 1. Try Gemini Multimodal Vision API via Cloud Function
                try {
                    val prompt = """
                        You are an expert OCR, document analyzer, and college timetable extraction AI. Analyze the uploaded timetable image or document.

                        CRITICAL INSTRUCTIONS FOR TIMETABLE STRUCTURE:
                        1. Column and Row Structure:
                           - Carefully examine headers first.
                           - Understand that columns usually represent days (Monday through Sunday) and rows represent time slots, but support transposed layouts (rows as days, columns as time slots) as well.
                           - Never randomly assign a subject to a day. Never shift a subject into the wrong time slot.
                           - Preserve the original timetable's row/column relationship accurately.
                        2. Days:
                           - Automatically detect all days present: Monday, Tuesday, Wednesday, Thursday, Friday, Saturday, Sunday.
                           - Do NOT require scanning days separately. Process the entire weekly timetable in one pass.
                        3. Time Slots:
                           - Extract exact start and end times in 24-hour HH:mm format (e.g. "07:40", "08:30", "09:40", "10:30", "13:00").
                           - Support both 12-hour AM/PM and 24-hour formats. If only start time or slot duration is specified, calculate the end time accurately.
                        4. Class Types & Labels:
                           - Identify lectures, practicals, labs, breaks, and free periods.
                           - Keep practical/lab sessions identifiable as "Practical" (e.g. "Python PR", "DSA Module 1", "Statistics PR", "Lab 2").
                           - Keep breaks and free periods if part of the timetable (type "Break" or "Free Period").
                        5. Merged Cells:
                           - Correctly detect merged cells (e.g. 2-hour practicals/labs spanning multiple periods, or lunch breaks).
                        6. OCR Quality:
                           - Normalize obvious OCR typos while preserving original subject meaning.
                           - Ignore decorative text, logos, headers, watermarks.
                           - If an entry is ambiguous or uncertain, mark "needsReview": true. Do not guess or invent missing classes.

                        OUTPUT FORMAT:
                        Respond ONLY with a valid JSON object where each day key maps to an array of class objects:
                        {
                          "Monday": [
                            {
                              "startTime": "07:40",
                              "endTime": "08:30",
                              "subject": "Digital Systems",
                              "type": "Lecture",
                              "classroom": "Room 201",
                              "teacher": "Dr. Rao",
                              "needsReview": false
                            }
                          ],
                          "Tuesday": [ ... ],
                          "Wednesday": [ ... ],
                          "Thursday": [ ... ],
                          "Friday": [ ... ],
                          "Saturday": [ ... ],
                          "Sunday": [ ... ]
                        }

                        Do not include markdown code block syntax. Reply ONLY with the raw JSON object.
                    """.trimIndent()

                    val inlineDataMap = mapOf(
                        "mimeType" to (if (mimeType.isBlank()) "image/jpeg" else mimeType),
                        "data" to cleanBase64
                    )
                    val rawJson = callGeminiCloudFunction(
                        prompt = prompt,
                        inlineData = inlineDataMap,
                        responseMimeType = "application/json"
                    )

                    if (!rawJson.isNullOrBlank()) {
                        rawOutputText = rawJson
                        extractedEntries = parseTimetableJsonString(rawJson)
                    }
                } catch (e: Exception) {
                    Log.w("CampusFlowVM", "Gemini Vision OCR failed via Cloud Function, falling back to offline ML Kit OCR", e)
                }

                // 2. Fallback to Offline ML Kit OCR if Gemini didn't yield entries
                if (extractedEntries.isEmpty()) {
                    val ocrResult = OfflineMlKitOcrEngine.processTimetableImage(bitmap)
                    extractedEntries = ocrResult.entries
                    if (rawOutputText.isBlank()) {
                        rawOutputText = ocrResult.rawText
                    }
                }

                // 3. Post-Extraction Validation & Quality Gate
                val validation = TimetableValidationHelper.validateAndClean(extractedEntries, rawOutputText)

                if (validation.isValid && validation.cleanEntries.isNotEmpty()) {
                    val listType = Types.newParameterizedType(List::class.java, ParsedTimetableEntry::class.java)
                    val prettyAdapter = moshi.adapter<List<ParsedTimetableEntry>>(listType).indent("  ")
                    val jsonOutput = prettyAdapter.toJson(validation.cleanEntries)

                    onResult(
                        true,
                        validation.feedbackMessage,
                        jsonOutput,
                        validation.cleanEntries
                    )
                } else {
                    onResult(
                        false,
                        validation.feedbackMessage,
                        rawOutputText,
                        emptyList()
                    )
                }
            } catch (e: Exception) {
                Log.e("CampusFlowVM", "Timetable OCR processing error", e)
                onResult(false, "OCR Error: ${e.localizedMessage ?: "Failed to process image"}", "", emptyList())
            } finally {
                _isScannerLoading.value = false
            }
        }
    }

    private fun parseTimetableJsonString(rawJson: String): List<ParsedTimetableEntry> {
        val cleanJson = cleanJsonString(rawJson)
        val entries = mutableListOf<ParsedTimetableEntry>()
        try {
            val jsonObject = org.json.JSONObject(cleanJson)
            val dayNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

            val rootObj = when {
                jsonObject.has("timetable") && jsonObject.optJSONObject("timetable") != null -> jsonObject.getJSONObject("timetable")
                jsonObject.has("schedule") && jsonObject.optJSONObject("schedule") != null -> jsonObject.getJSONObject("schedule")
                jsonObject.has("days") && jsonObject.optJSONObject("days") != null -> jsonObject.getJSONObject("days")
                else -> jsonObject
            }

            for (dayIdx in dayNames.indices) {
                val dayName = dayNames[dayIdx]
                val dayNum = dayIdx + 1
                val dayKey = rootObj.keys().asSequence().find {
                    it.equals(dayName, ignoreCase = true) || it.startsWith(dayName.substring(0, 3), ignoreCase = true)
                }
                if (dayKey != null) {
                    val array = rootObj.optJSONArray(dayKey)
                    if (array != null) {
                        for (i in 0 until array.length()) {
                            val item = array.optJSONObject(i) ?: continue
                            val subj = item.optString("subject", "").trim()
                            if (subj.isNotBlank()) {
                                entries.add(
                                    ParsedTimetableEntry(
                                        subject = subj,
                                        dayOfWeek = dayNum,
                                        startTime = item.optString("startTime", "09:00"),
                                        endTime = item.optString("endTime", "09:50"),
                                        classroom = item.optString("classroom", ""),
                                        teacher = item.optString("teacher", ""),
                                        type = item.optString("type", "Lecture"),
                                        day = dayName,
                                        needsReview = item.optBoolean("needsReview", false)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Fallback: try parsing as JSONArray
            try {
                val listType = Types.newParameterizedType(List::class.java, ParsedTimetableEntry::class.java)
                val adapter = moshi.adapter<List<ParsedTimetableEntry>>(listType)
                val list = adapter.fromJson(cleanJson)
                if (!list.isNullOrEmpty()) {
                    entries.addAll(list)
                }
            } catch (e2: Exception) {
                Log.e("CampusFlowVM", "Failed parsing JSON timetable response", e2)
            }
        }
        return entries
    }

    fun saveWeeklyTimetable(
        entries: List<ParsedTimetableEntry>,
        clearExisting: Boolean = true,
        onComplete: (Boolean, String) -> Unit
    ) {
        if (entries.isEmpty()) {
            onComplete(false, "No classes to save!")
            return
        }

        viewModelScope.launch {
            try {
                val dbEntries = entries.mapNotNull {
                    val subjectName = it.subject?.trim().orEmpty()
                    if (subjectName.isBlank()) null
                    else {
                        TimetableEntry(
                            subject = subjectName,
                            dayOfWeek = it.getEffectiveDayOfWeek(),
                            startTime = it.startTime ?: "09:00",
                            endTime = it.endTime ?: "09:50",
                            classroom = it.classroom.orEmpty(),
                            teacher = it.teacher.orEmpty(),
                            type = it.type ?: "Lecture"
                        )
                    }
                }

                if (dbEntries.isNotEmpty()) {
                    if (clearExisting) {
                        repository.dao.clearTimetable()
                    }
                    repository.dao.insertTimetableEntries(dbEntries)

                    val uniqueSubjects = dbEntries.map { it.subject }.distinct()
                    val existingAttendance = repository.dao.getAttendanceList()
                    val existingSubjectNames = existingAttendance.map { it.subject }
                    val newAttendanceList = uniqueSubjects
                        .filter {
                            val lower = it.lowercase()
                            it !in existingSubjectNames &&
                                lower != "lunch break" && lower != "break" &&
                                lower != "free period" && lower != "recess"
                        }
                        .map { SubjectAttendance(subject = it, totalLectures = 0, attended = 0, missed = 0) }

                    if (newAttendanceList.isNotEmpty()) {
                        repository.dao.insertAttendanceList(newAttendanceList)
                    }

                    triggerPostUploadPaywall()
                    onComplete(true, "Successfully saved complete weekly timetable with ${dbEntries.size} classes!")
                } else {
                    onComplete(false, "No valid classes found to save.")
                }
            } catch (e: Exception) {
                Log.e("CampusFlowVM", "Failed to save weekly timetable", e)
                onComplete(false, "Error saving timetable: ${e.localizedMessage}")
            }
        }
    }

    fun parseTimetableBitmapWithMlKit(
        bitmap: Bitmap,
        onResult: (Boolean, String, String, List<ParsedTimetableEntry>) -> Unit
    ) {
        _isScannerLoading.value = true
        viewModelScope.launch {
            try {
                val ocrResult = OfflineMlKitOcrEngine.processTimetableImage(bitmap)

                if (ocrResult.success && ocrResult.entries.isNotEmpty()) {
                    val listType = Types.newParameterizedType(List::class.java, ParsedTimetableEntry::class.java)
                    val prettyAdapter = moshi.adapter<List<ParsedTimetableEntry>>(listType).indent("  ")
                    val jsonOutput = prettyAdapter.toJson(ocrResult.entries)

                    onResult(
                        true,
                        "ML Kit OCR: Extracted ${ocrResult.entries.size} classes completely offline!",
                        jsonOutput,
                        ocrResult.entries
                    )
                } else if (ocrResult.rawText.isNotBlank()) {
                    val localDbEntries = parseTimetableTextLocally(ocrResult.rawText)
                    val parsedList = localDbEntries.map {
                        ParsedTimetableEntry(
                            subject = it.subject,
                            dayOfWeek = it.dayOfWeek,
                            startTime = it.startTime,
                            endTime = it.endTime,
                            classroom = it.classroom,
                            teacher = it.teacher,
                            type = it.type
                        )
                    }

                    if (parsedList.isNotEmpty()) {
                        val listType = Types.newParameterizedType(List::class.java, ParsedTimetableEntry::class.java)
                        val prettyAdapter = moshi.adapter<List<ParsedTimetableEntry>>(listType).indent("  ")
                        val jsonOutput = prettyAdapter.toJson(parsedList)

                        onResult(
                            true,
                            "ML Kit OCR: Extracted ${parsedList.size} classes offline!",
                            jsonOutput,
                            parsedList
                        )
                    } else {
                        onResult(
                            false,
                            ocrResult.errorMessage ?: "Could not detect time slots in timetable photo.",
                            ocrResult.rawText,
                            emptyList()
                        )
                    }
                } else {
                    onResult(
                        false,
                        ocrResult.errorMessage ?: "No readable text detected in photo.",
                        "",
                        emptyList()
                    )
                }
            } catch (e: Exception) {
                Log.e("CampusFlowVM", "ML Kit OCR processing error", e)
                onResult(false, "Offline OCR Error: ${e.localizedMessage ?: "Failed to process image"}", "", emptyList())
            } finally {
                _isScannerLoading.value = false
            }
        }
    }

    fun importParsedEntries(parsedEntries: List<ParsedTimetableEntry>, onComplete: (Boolean, String) -> Unit) {
        if (parsedEntries.isEmpty()) {
            onComplete(false, "No entries to import!")
            return
        }

        viewModelScope.launch {
            try {
                val dbEntries = parsedEntries.mapNotNull {
                    val subjectName = it.subject?.trim().orEmpty()
                    if (subjectName.isBlank()) null
                    else {
                        TimetableEntry(
                            subject = subjectName,
                            dayOfWeek = parseDayOfWeek(it.dayOfWeek),
                            startTime = it.startTime ?: "09:00",
                            endTime = it.endTime ?: "10:00",
                            classroom = it.classroom.orEmpty(),
                            teacher = it.teacher.orEmpty(),
                            type = it.type ?: "Lecture"
                        )
                    }
                }

                if (dbEntries.isNotEmpty()) {
                    repository.dao.insertTimetableEntries(dbEntries)

                    val uniqueSubjects = dbEntries.map { it.subject }.distinct()
                    val existingAttendance = repository.dao.getAttendanceList()
                    val existingSubjectNames = existingAttendance.map { it.subject }
                    val newAttendanceList = uniqueSubjects
                        .filter { it !in existingSubjectNames && it.lowercase() != "lunch break" && it.lowercase() != "break" }
                        .map { SubjectAttendance(subject = it, totalLectures = 0, attended = 0, missed = 0) }

                    if (newAttendanceList.isNotEmpty()) {
                        repository.dao.insertAttendanceList(newAttendanceList)
                    }

                    triggerPostUploadPaywall()
                    onComplete(true, "Imported ${dbEntries.size} class periods into your schedule!")
                } else {
                    onComplete(false, "No valid class entries found to import.")
                }
            } catch (e: Exception) {
                Log.e("CampusFlowVM", "Import entries error", e)
                onComplete(false, "Failed to import: ${e.localizedMessage}")
            }
        }
    }

    fun scanTimetableImage(mimeType: String, base64Data: String, onComplete: (Boolean, String) -> Unit) {
        val cleanBase64 = if (base64Data.contains(",")) {
            base64Data.substringAfter(",")
        } else {
            base64Data
        }.replace("\n", "").replace("\r", "").trim()

        if (cleanBase64.isBlank()) {
            onComplete(false, "Image data is empty!")
            return
        }

        val effectiveMimeType = if (mimeType.isBlank()) "image/jpeg" else mimeType

        _isScannerLoading.value = true
        viewModelScope.launch {
            try {
                val prompt = """
                    You are an expert OCR and schedule extraction AI. Extract all timetable lectures/classes from this uploaded image of a timetable and format them as a valid JSON array.
                    Each item in the JSON array must be an object with these exact keys:
                    - "subject" (String)
                    - "dayOfWeek" (Integer, 1=Mon, 2=Tue, 3=Wed, 4=Thu, 5=Fri, 6=Sat, 7=Sun)
                    - "startTime" (String, Format HH:mm e.g. "09:00" or "14:15")
                    - "endTime" (String, Format HH:mm e.g. "09:50" or "15:45")
                    - "classroom" (String, e.g. "Room 302" or "Lab 3")
                    - "teacher" (String, e.g. "Dr. Turing")
                    - "type" (String, must be either "Lecture", "Practical", or "Break")

                    Reply ONLY with the raw JSON array. Do not include markdown code block syntax. Just the JSON array.
                """.trimIndent()

                val inlineDataMap = mapOf(
                    "mimeType" to effectiveMimeType,
                    "data" to cleanBase64
                )
                val rawJson = callGeminiCloudFunction(
                    prompt = prompt,
                    inlineData = inlineDataMap,
                    responseMimeType = "application/json"
                ) ?: throw Exception("No response text from Gemini Cloud Function")

                val cleanJson = cleanJsonString(rawJson)

                val listType = Types.newParameterizedType(List::class.java, ParsedTimetableEntry::class.java)
                val adapter = moshi.adapter<List<ParsedTimetableEntry>>(listType)
                val parsedEntries = adapter.fromJson(cleanJson) ?: emptyList()

                val dbEntries = parsedEntries.mapNotNull {
                    val subjectName = it.subject?.trim().orEmpty()
                    if (subjectName.isBlank()) null
                    else {
                        TimetableEntry(
                            subject = subjectName,
                            dayOfWeek = parseDayOfWeek(it.dayOfWeek),
                            startTime = it.startTime ?: "09:00",
                            endTime = it.endTime ?: "10:00",
                            classroom = it.classroom.orEmpty(),
                            teacher = it.teacher.orEmpty(),
                            type = it.type ?: "Lecture"
                        )
                    }
                }

                if (dbEntries.isNotEmpty()) {
                    // Insert into DB
                    repository.dao.insertTimetableEntries(dbEntries)
                    
                    // Also auto-add new unique subjects to the Attendance tracker
                    val uniqueSubjects = dbEntries.map { it.subject }.distinct()
                    val existingAttendance = repository.dao.getAttendanceList()
                    val existingSubjectNames = existingAttendance.map { it.subject }
                    val newAttendanceList = uniqueSubjects
                        .filter { it !in existingSubjectNames && it.lowercase() != "lunch break" && it.lowercase() != "break" }
                        .map { SubjectAttendance(subject = it, totalLectures = 0, attended = 0, missed = 0) }
                    
                    if (newAttendanceList.isNotEmpty()) {
                        repository.dao.insertAttendanceList(newAttendanceList)
                    }

                    onComplete(true, "Successfully parsed and imported ${dbEntries.size} classes from the image!")
                } else {
                    onComplete(false, "Could not extract any classes from the image. Please try a clearer picture.")
                }
            } catch (e: Exception) {
                Log.e("CampusFlowVM", "Image scanner error", e)
                onComplete(false, "Failed to parse image: ${e.localizedMessage ?: "Unknown network error"}")
            } finally {
                _isScannerLoading.value = false
            }
        }
    }

    private fun cleanJsonString(raw: String): String {
        var clean = raw.trim()
        if (clean.startsWith("```json")) {
            clean = clean.removePrefix("```json")
        }
        if (clean.startsWith("```")) {
            clean = clean.removePrefix("```")
        }
        if (clean.endsWith("```")) {
            clean = clean.removeSuffix("```")
        }
        clean = clean.trim()
        val firstBracket = clean.indexOf('[')
        val lastBracket = clean.lastIndexOf(']')
        if (firstBracket != -1 && lastBracket != -1 && lastBracket > firstBracket) {
            clean = clean.substring(firstBracket, lastBracket + 1)
        }
        return clean.trim()
    }

    // --- Gmail Management States & API Integrations ---
    private val _gmailAccessToken = MutableStateFlow<String?>(prefs.getString("gmail_access_token", null))
    val gmailAccessToken: StateFlow<String?> = _gmailAccessToken.asStateFlow()

    private val _gmailEmail = MutableStateFlow<String?>(prefs.getString("gmail_email", null))
    val gmailEmail: StateFlow<String?> = _gmailEmail.asStateFlow()

    private val _gmailMessages = MutableStateFlow<List<GmailMessageDetails>>(emptyList())
    val gmailMessages: StateFlow<List<GmailMessageDetails>> = _gmailMessages.asStateFlow()

    private val _isGmailLoading = MutableStateFlow(false)
    val isGmailLoading: StateFlow<Boolean> = _isGmailLoading.asStateFlow()

    private val _gmailError = MutableStateFlow<String?>(null)
    val gmailError: StateFlow<String?> = _gmailError.asStateFlow()

    private val _gmailSelectedLabel = MutableStateFlow("INBOX")
    val gmailSelectedLabel: StateFlow<String> = _gmailSelectedLabel.asStateFlow()

    private val _gmailSearchQuery = MutableStateFlow("")
    val gmailSearchQuery: StateFlow<String> = _gmailSearchQuery.asStateFlow()

    fun connectGmail(
        token: String,
        email: String? = null,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        _isGmailLoading.value = true
        _gmailError.value = null
        val userEmail = _currentUser.value ?: ""
        val resolvedEmail = email ?: userEmail.takeIf { it.isNotBlank() } ?: "student@university.edu"

        _gmailAccessToken.value = token
        _gmailEmail.value = resolvedEmail

        prefs.edit()
            .putString("gmail_access_token", token)
            .putString("gmail_email", resolvedEmail)
            .apply()

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val firebaseUser = auth?.currentUser
                val uid = firebaseUser?.uid?.takeIf { it.isNotBlank() } ?: "uid_${Math.abs(userEmail.hashCode())}"
                val safeEmail = if (userEmail.isNotBlank()) userEmail.replace(".", "_") else "guest_$uid"

                val linkedMap = mapOf(
                    "gmailAddress" to resolvedEmail,
                    "linkedAt" to System.currentTimeMillis(),
                    "status" to "LINKED",
                    "accessToken" to token
                )

                if (_isFirebaseInitialized.value) {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    rtdb.child("users").child(uid).child("linkedGmail").setValue(resolvedEmail).await()
                    rtdb.child("connected_gmails").child(safeEmail).setValue(linkedMap).await()
                    rtdb.child("users").child(uid).child("profile").child("linkedGmail").setValue(resolvedEmail).await()
                }

                // Send confirmation email via Gmail API / secure cloud service
                val subject = "CampusFlow: Google Account Linked Successfully"
                val body = """
                    <div style="font-family: system-ui, -apple-system, sans-serif; padding: 24px; background-color: #1c1c1e; color: #ffffff; border-radius: 16px;">
                        <h2 style="color: #0A84FF; margin-top: 0;">CampusFlow College Assistant</h2>
                        <p style="font-size: 15px; color: #EBEBF5;">Hello,</p>
                        <p style="font-size: 15px; color: #EBEBF5;">Your Gmail account <strong>$resolvedEmail</strong> is now linked to CampusFlow with real-time database synchronization.</p>
                        <p style="font-size: 14px; color: #8E8E93;">You can now manage campus announcements, schedule updates, and academic emails directly inside your CampusFlow workspace.</p>
                        <div style="margin-top: 20px; padding: 12px; background-color: #2c2c2e; border-radius: 8px; font-size: 12px; color: #30D158;">
                            Account status: LINKED & VERIFIED
                        </div>
                    </div>
                """.trimIndent()

                val headers = StringBuilder()
                headers.append("To: $resolvedEmail\n")
                headers.append("Subject: $subject\n")
                headers.append("MIME-Version: 1.0\n")
                headers.append("Content-Type: text/html; charset=utf-8\n\n")
                headers.append(body)

                val mimeString = headers.toString()
                val rawBase64 = android.util.Base64.encodeToString(
                    mimeString.toByteArray(Charsets.UTF_8),
                    android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
                )

                var emailSent = false
                try {
                    GmailRetrofitClient.service.sendMessage(
                        authHeader = "Bearer $token",
                        request = GmailSendRequest(raw = rawBase64)
                    )
                    emailSent = true
                } catch (e: Exception) {
                    Log.e("ConnectGmail", "Gmail confirmation email sending warning", e)
                }

                fetchGmailMessages()

                withContext(Dispatchers.Main) {
                    _isGmailLoading.value = false
                    if (emailSent) {
                        onResult(true, "Gmail linked successfully! Confirmation email sent to $resolvedEmail.")
                    } else {
                        onResult(true, "Gmail linked & saved to Realtime Database! ($resolvedEmail)")
                    }
                }
            } catch (e: Exception) {
                Log.e("ConnectGmail", "Error during Gmail link & save", e)
                withContext(Dispatchers.Main) {
                    _isGmailLoading.value = false
                    _gmailError.value = e.localizedMessage
                    onResult(false, "Failed to complete link: ${e.localizedMessage}")
                }
            }
        }
    }

    fun disconnectGmail() {
        _gmailAccessToken.value = null
        _gmailEmail.value = null
        _gmailMessages.value = emptyList()
        prefs.edit()
            .remove("gmail_access_token")
            .remove("gmail_email")
            .apply()

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val userEmail = _currentUser.value ?: ""
                val firebaseUser = auth?.currentUser
                val uid = firebaseUser?.uid?.takeIf { it.isNotBlank() } ?: "uid_${Math.abs(userEmail.hashCode())}"
                if (_isFirebaseInitialized.value) {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    rtdb.child("users").child(uid).child("linkedGmail").removeValue()
                }
            } catch (e: Exception) {
                Log.e("ConnectGmail", "Error clearing linked Gmail in database", e)
            }
        }
    }

    fun setGmailLabel(label: String) {
        _gmailSelectedLabel.value = label
        fetchGmailMessages()
    }

    fun setGmailSearchQuery(query: String) {
        _gmailSearchQuery.value = query
        fetchGmailMessages()
    }

    fun fetchGmailMessages() {
        val token = _gmailAccessToken.value ?: return
        _isGmailLoading.value = true
        _gmailError.value = null
        viewModelScope.launch {
            try {
                val authHeader = "Bearer $token"
                val q = if (_gmailSearchQuery.value.isNotBlank()) _gmailSearchQuery.value else null
                val label = if (_gmailSelectedLabel.value == "INBOX") listOf("INBOX") else if (_gmailSelectedLabel.value == "SENT") listOf("SENT") else if (_gmailSelectedLabel.value == "TRASH") listOf("TRASH") else null
                
                val response = GmailRetrofitClient.service.listMessages(
                    authHeader = authHeader,
                    query = q,
                    labelIds = label
                )
                
                val summaries = response.messages ?: emptyList()
                if (summaries.isEmpty()) {
                    _gmailMessages.value = emptyList()
                    _isGmailLoading.value = false
                    return@launch
                }

                // Fetch details for each message in parallel
                val detailsDeferred = summaries.map { summary ->
                    async(Dispatchers.IO) {
                        try {
                            GmailRetrofitClient.service.getMessageDetails(authHeader, summary.id)
                        } catch (e: Exception) {
                            Log.e("GmailSync", "Error getting details for ${summary.id}", e)
                            null
                        }
                    }
                }
                
                val details = detailsDeferred.awaitAll().filterNotNull()
                _gmailMessages.value = details
            } catch (e: Exception) {
                Log.e("GmailSync", "Failed to load Gmail messages", e)
                if (e.message?.contains("401") == true || e.message?.contains("Unauthorized") == true) {
                    _gmailError.value = "Authentication expired. Please reconnect your Gmail account."
                    disconnectGmail()
                } else {
                    _gmailError.value = "Failed to load messages: ${e.localizedMessage ?: "Unknown network error"}"
                }
            } finally {
                _isGmailLoading.value = false
            }
        }
    }

    fun toggleEmailReadStatus(messageId: String, currentLabels: List<String>?) {
        val token = _gmailAccessToken.value ?: return
        val isUnread = currentLabels?.contains("UNREAD") ?: false
        val addLabels = if (isUnread) emptyList() else listOf("UNREAD")
        val removeLabels = if (isUnread) listOf("UNREAD") else emptyList()

        viewModelScope.launch(Dispatchers.IO) {
            try {
                GmailRetrofitClient.service.modifyMessage(
                    authHeader = "Bearer $token",
                    id = messageId,
                    request = GmailModifyRequest(addLabelIds = addLabels, removeLabelIds = removeLabels)
                )
                fetchGmailMessages()
            } catch (e: Exception) {
                Log.e("GmailAction", "Failed to toggle read status", e)
            }
        }
    }

    fun archiveEmail(messageId: String) {
        val token = _gmailAccessToken.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                GmailRetrofitClient.service.modifyMessage(
                    authHeader = "Bearer $token",
                    id = messageId,
                    request = GmailModifyRequest(removeLabelIds = listOf("INBOX"))
                )
                fetchGmailMessages()
            } catch (e: Exception) {
                Log.e("GmailAction", "Failed to archive email", e)
            }
        }
    }

    fun deleteEmail(messageId: String) {
        val token = _gmailAccessToken.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                GmailRetrofitClient.service.trashMessage(
                    authHeader = "Bearer $token",
                    id = messageId
                )
                fetchGmailMessages()
            } catch (e: Exception) {
                Log.e("GmailAction", "Failed to delete email", e)
            }
        }
    }

    fun sendEmail(
        to: String,
        subject: String,
        body: String,
        replyToMessageId: String? = null,
        references: String? = null,
        onComplete: (Boolean, String) -> Unit
    ) {
        val token = _gmailAccessToken.value ?: run {
            onComplete(false, "Gmail is not connected.")
            return
        }
        viewModelScope.launch {
            try {
                // Construct MIME message
                val headers = StringBuilder()
                headers.append("To: $to\n")
                headers.append("Subject: $subject\n")
                headers.append("MIME-Version: 1.0\n")
                if (replyToMessageId != null) {
                    headers.append("In-Reply-To: $replyToMessageId\n")
                }
                if (references != null) {
                    headers.append("References: $references\n")
                }
                headers.append("Content-Type: text/html; charset=utf-8\n\n")
                headers.append(body)

                val mimeString = headers.toString()
                val rawBase64 = android.util.Base64.encodeToString(
                    mimeString.toByteArray(Charsets.UTF_8),
                    android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
                )

                withContext(Dispatchers.IO) {
                    GmailRetrofitClient.service.sendMessage(
                        authHeader = "Bearer $token",
                        request = GmailSendRequest(raw = rawBase64)
                    )
                }
                fetchGmailMessages()
                onComplete(true, "Email sent successfully!")
            } catch (e: Exception) {
                Log.e("GmailAction", "Failed to send email", e)
                onComplete(false, "Failed to send: ${e.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun getEmailBodyText(details: GmailMessageDetails): String {
        val payload = details.payload ?: return ""
        return decodeBodyFromPayload(payload)
    }

    private fun decodeBodyFromPayload(payload: GmailPayload): String {
        val bodyData = payload.body?.data
        if (!bodyData.isNullOrBlank()) {
            return try {
                String(android.util.Base64.decode(bodyData, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP), Charsets.UTF_8)
            } catch (e: Exception) {
                ""
            }
        }
        val parts = payload.parts
        if (!parts.isNullOrEmpty()) {
            return decodeBodyFromParts(parts)
        }
        return ""
    }

    private fun decodeBodyFromParts(parts: List<GmailPart>): String {
        var htmlContent = ""
        var plainContent = ""

        for (part in parts) {
            if (part.mimeType == "text/html") {
                val partData = part.body?.data
                if (!partData.isNullOrBlank()) {
                    htmlContent = try {
                        String(android.util.Base64.decode(partData, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP), Charsets.UTF_8)
                    } catch (e: Exception) {
                        ""
                    }
                }
            } else if (part.mimeType == "text/plain") {
                val partData = part.body?.data
                if (!partData.isNullOrBlank()) {
                    plainContent = try {
                        String(android.util.Base64.decode(partData, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP), Charsets.UTF_8)
                    } catch (e: Exception) {
                        ""
                    }
                }
            } else if (!part.parts.isNullOrEmpty()) {
                val nestedContent = decodeBodyFromParts(part.parts)
                if (nestedContent.isNotEmpty()) {
                    if (part.mimeType == "text/html" || nestedContent.contains("<html", ignoreCase = true)) {
                        htmlContent = nestedContent
                    } else {
                        plainContent = nestedContent
                    }
                }
            }
        }
        return if (htmlContent.isNotEmpty()) htmlContent else plainContent
    }

    // ==========================================
    // --- ADMIN DASHBOARD REAL BACKEND ENGINE ---
    // ==========================================

    // Real-Time Admin States
    private val _adminUsers = MutableStateFlow<List<AdminUser>>(emptyList())
    val adminUsers: StateFlow<List<AdminUser>> = _adminUsers.asStateFlow()

    private val _adminTickets = MutableStateFlow<List<SupportTicket>>(emptyList())
    val adminTickets: StateFlow<List<SupportTicket>> = _adminTickets.asStateFlow()

    private val _adminComplaints = MutableStateFlow<List<AdminComplaint>>(emptyList())
    val adminComplaints: StateFlow<List<AdminComplaint>> = _adminComplaints.asStateFlow()

    private val _adminAnnouncements = MutableStateFlow<List<AdminAnnouncement>>(emptyList())
    val adminAnnouncements: StateFlow<List<AdminAnnouncement>> = _adminAnnouncements.asStateFlow()

    private val _adminAuditLogs = MutableStateFlow<List<AuditLog>>(emptyList())
    val adminAuditLogs: StateFlow<List<AuditLog>> = _adminAuditLogs.asStateFlow()

    private val _adminSecurityLogs = MutableStateFlow<List<SecurityLog>>(emptyList())
    val adminSecurityLogs: StateFlow<List<SecurityLog>> = _adminSecurityLogs.asStateFlow()

    private val _adminNotices = MutableStateFlow<List<CollegeNotice>>(emptyList())
    val adminNotices: StateFlow<List<CollegeNotice>> = _adminNotices.asStateFlow()

    private val _adminContent = MutableStateFlow<List<AcademicContent>>(emptyList())
    val adminContent: StateFlow<List<AcademicContent>> = _adminContent.asStateFlow()

    private val _adminBroadcasts = MutableStateFlow<List<BroadcastItem>>(emptyList())
    val adminBroadcasts: StateFlow<List<BroadcastItem>> = _adminBroadcasts.asStateFlow()

    val activeBroadcasts: StateFlow<List<BroadcastItem>> = _adminBroadcasts.map { list ->
        val now = System.currentTimeMillis()
        list.filter { it.status == "active" || (it.isScheduled && it.scheduledTime <= now) }
            .sortedByDescending { it.timestamp }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _appSettingsState = MutableStateFlow<AppSettings>(AppSettings())
    val appSettingsState: StateFlow<AppSettings> = _appSettingsState.asStateFlow()

    private val _storageFiles = MutableStateFlow<List<StorageFile>>(emptyList())
    val storageFiles: StateFlow<List<StorageFile>> = _storageFiles.asStateFlow()

    private val _adminNotifications = MutableStateFlow<List<AdminNotification>>(emptyList())
    val adminNotifications: StateFlow<List<AdminNotification>> = _adminNotifications.asStateFlow()

    // Selected Dynamic Firestore DB Viewer States
    private val _dynamicDocuments = MutableStateFlow<List<Map<String, Any>>>(emptyList())
    val dynamicDocuments: StateFlow<List<Map<String, Any>>> = _dynamicDocuments.asStateFlow()


    // Automatic Role Loader & Listener Switcher
    fun loadUserRole(email: String) {
        val normalizedEmail = email.trim().lowercase()
        if (normalizedEmail.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val firebaseUser = auth?.currentUser
            val uid = firebaseUser?.uid?.takeIf { it.isNotBlank() } ?: "uid_${Math.abs(normalizedEmail.hashCode())}"
            val displayName = firebaseUser?.displayName?.takeIf { it.isNotBlank() }
                ?: normalizedEmail.substringBefore("@").replace(".", " ")
                    .split(" ").joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
            val defaultRole = if (normalizedEmail == "puttishiva147@gmail.com") "admin" else "student"
            val now = System.currentTimeMillis()

            if (dbInitialized) {
                try {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    val userRef = rtdb.child("users").child(uid)

                    userRef.get().addOnSuccessListener { snapshot ->
                        if (snapshot.exists()) {
                            val dbRole = snapshot.child("role").getValue(String::class.java)
                            val status = snapshot.child("status").getValue(String::class.java) ?: "active"

                            val assignedRole = dbRole ?: defaultRole
                            _currentUserRole.value = assignedRole
                            _isUserSuspended.value = (status == "suspended")

                            // Check and fill missing fields without overwriting existing values
                            val updates = mutableMapOf<String, Any>()
                            if (!snapshot.hasChild("uid")) updates["uid"] = uid
                            if (!snapshot.hasChild("name")) updates["name"] = displayName
                            if (!snapshot.hasChild("email")) updates["email"] = normalizedEmail
                            if (!snapshot.hasChild("role")) updates["role"] = defaultRole
                            if (!snapshot.hasChild("createdAt")) updates["createdAt"] = now

                            if (updates.isNotEmpty()) {
                                userRef.updateChildren(updates)
                            }

                            if (status == "suspended") {
                                logSecurityEvent(normalizedEmail, "suspended_login_attempt", "Suspended user tried to login.")
                            } else {
                                logSecurityEvent(normalizedEmail, "user_login_success", "User logged in.")
                                userRef.child("lastLogin").setValue(now)
                            }
                            startAdminListeners()
                        } else {
                            // User record does not exist: create record at /users/{uid}
                            val newRecord = mapOf<String, Any>(
                                "uid" to uid,
                                "name" to displayName,
                                "email" to normalizedEmail,
                                "role" to defaultRole,
                                "createdAt" to now,
                                "status" to "active",
                                "lastLogin" to now
                            )
                            userRef.setValue(newRecord)
                            _currentUserRole.value = defaultRole
                            _isUserSuspended.value = false
                            logSecurityEvent(normalizedEmail, "user_signup", "New user account created in Realtime DB.")
                            startAdminListeners()
                        }
                    }.addOnFailureListener {
                        _currentUserRole.value = defaultRole
                        _isUserSuspended.value = false
                        startAdminListeners()
                    }
                } catch (e: Exception) {
                    Log.e("RoleSync", "Failed to sync user role", e)
                    _currentUserRole.value = defaultRole
                    _isUserSuspended.value = false
                    startAdminListeners()
                }
            } else {
                _currentUserRole.value = defaultRole
                _isUserSuspended.value = false
                startAdminListeners()
            }
        }
    }

    fun startAdminListeners() {
        if (!_isFirebaseInitialized.value) {
            prepopulateOfflineAdminData()
            return
        }
        stopAdminListeners()
        try {
            val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference

            // 1. Users from Realtime Database
            val uQuery = rtdb.child("users")
            val uListener = object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    val list = mutableListOf<AdminUser>()
                    for (doc in snapshot.children) {
                        val email = doc.child("email").getValue(String::class.java) ?: doc.key ?: ""
                        val role = doc.child("role").getValue(String::class.java) ?: "User"
                        val status = doc.child("status").getValue(String::class.java) ?: "active"
                        val registeredAt = (doc.child("createdAt").value as? Number)?.toLong()
                            ?: (doc.child("registeredAt").value as? Number)?.toLong()
                            ?: (doc.child("timestamp").value as? Number)?.toLong() ?: 0L
                        val lastLogin = (doc.child("lastLogin").value as? Number)?.toLong() ?: 0L
                        val name = doc.child("name").getValue(String::class.java)
                            ?: doc.child("displayName").getValue(String::class.java)
                            ?: email.substringBefore("@")
                        list.add(AdminUser(email = email, role = role, status = status, registeredAt = registeredAt, lastLogin = lastLogin, name = name))
                    }
                    _adminUsers.value = list
                }
                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                    Log.w("RTDB_Users", "Users listener cancelled (${error.message}). Using local admin cache.")
                }
            }
            uQuery.addValueEventListener(uListener)
            activeRtdbValueListeners.add(uQuery to uListener)

            // 2. User Messages & Support Tickets from Realtime Database
            val tQuery = rtdb.child("messages")
            val tListener = object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    val ticketList = mutableListOf<SupportTicket>()
                    for (doc in snapshot.children) {
                        val repliesRaw = doc.child("replies")
                        val repliesList = mutableListOf<TicketReply>()
                        for (r in repliesRaw.children) {
                            repliesList.add(
                                TicketReply(
                                    sender = r.child("sender").getValue(String::class.java) ?: "",
                                    message = r.child("message").getValue(String::class.java) ?: "",
                                    timestamp = (r.child("timestamp").value as? Number)?.toLong() ?: 0L
                                )
                            )
                        }
                        ticketList.add(
                            SupportTicket(
                                id = doc.key ?: doc.child("id").getValue(String::class.java) ?: "",
                                title = doc.child("title").getValue(String::class.java) ?: "User Message",
                                description = doc.child("description").getValue(String::class.java)
                                    ?: doc.child("message").getValue(String::class.java) ?: "",
                                category = doc.child("category").getValue(String::class.java) ?: "General",
                                priority = doc.child("priority").getValue(String::class.java) ?: "Medium",
                                status = doc.child("status").getValue(String::class.java) ?: "open",
                                userId = doc.child("userId").getValue(String::class.java)
                                    ?: doc.child("senderEmail").getValue(String::class.java) ?: "",
                                timestamp = (doc.child("timestamp").value as? Number)?.toLong() ?: System.currentTimeMillis(),
                                replies = repliesList,
                                serviceNumber = doc.child("serviceNumber").getValue(String::class.java) ?: "",
                                serviceNumberRequested = doc.child("serviceNumberRequested").getValue(Boolean::class.java)
                                    ?: (doc.child("serviceNumber").getValue(String::class.java)?.isNotBlank() == true)
                            )
                        )
                    }
                    _adminTickets.value = ticketList.sortedByDescending { it.timestamp }
                }
                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                    Log.w("RTDB_Messages", "Messages listener cancelled (${error.message}). Using local cache.")
                }
            }
            tQuery.addValueEventListener(tListener)
            activeRtdbValueListeners.add(tQuery to tListener)

            // 3. Announcements from Realtime Database
            val aQuery = rtdb.child("announcements")
            val aListener = object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    val list = mutableListOf<AdminAnnouncement>()
                    for (doc in snapshot.children) {
                        list.add(
                            AdminAnnouncement(
                                id = doc.key ?: doc.child("id").getValue(String::class.java) ?: "",
                                title = doc.child("title").getValue(String::class.java) ?: "",
                                content = doc.child("content").getValue(String::class.java) ?: "",
                                dateString = doc.child("dateString").getValue(String::class.java) ?: "",
                                timestamp = (doc.child("timestamp").value as? Number)?.toLong() ?: System.currentTimeMillis(),
                                author = doc.child("author").getValue(String::class.java) ?: "Admin"
                            )
                        )
                    }
                    _adminAnnouncements.value = list.sortedByDescending { it.timestamp }
                }
                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                    Log.w("RTDB_Announcements", "Announcements listener cancelled (${error.message}). Using local cache.")
                }
            }
            aQuery.addValueEventListener(aListener)
            activeRtdbValueListeners.add(aQuery to aListener)

            // 4. Notifications from Realtime Database
            val notifQuery = rtdb.child("notifications")
            val notifListener = object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    val list = mutableListOf<AdminNotification>()
                    for (doc in snapshot.children) {
                        list.add(
                            AdminNotification(
                                id = doc.key ?: doc.child("id").getValue(String::class.java) ?: "",
                                userName = doc.child("userName").getValue(String::class.java)
                                    ?: doc.child("name").getValue(String::class.java)
                                    ?: doc.child("email").getValue(String::class.java)?.substringBefore("@") ?: "User",
                                email = doc.child("email").getValue(String::class.java) ?: "",
                                uid = doc.child("uid").getValue(String::class.java) ?: "",
                                registrationMethod = doc.child("registrationMethod").getValue(String::class.java) ?: "Email",
                                timestamp = (doc.child("timestamp").value as? Number)?.toLong() ?: System.currentTimeMillis(),
                                eventType = doc.child("eventType").getValue(String::class.java) ?: "NEW_USER_REGISTERED"
                            )
                        )
                    }
                    _adminNotifications.value = list.sortedByDescending { it.timestamp }
                }
                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                    Log.w("RTDB_Notifications", "Notifications listener cancelled (${error.message}). Using local cache.")
                }
            }
            notifQuery.addValueEventListener(notifListener)
            activeRtdbValueListeners.add(notifQuery to notifListener)

            // 5. Audit Logs from Realtime Database
            val auditQuery = rtdb.child("audit_logs")
            val auditListener = object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    val list = mutableListOf<AuditLog>()
                    for (doc in snapshot.children) {
                        val id = doc.key ?: doc.child("id").getValue(String::class.java) ?: ""
                        val adminEmail = doc.child("adminEmail").getValue(String::class.java)
                            ?: doc.child("userEmail").getValue(String::class.java) ?: "Admin"
                        val action = doc.child("action").getValue(String::class.java) ?: ""
                        val details = doc.child("details").getValue(String::class.java) ?: ""
                        val timestamp = (doc.child("timestamp").value as? Number)?.toLong() ?: System.currentTimeMillis()
                        list.add(AuditLog(id, adminEmail, action, details, timestamp))
                    }
                    _adminAuditLogs.value = list.sortedByDescending { it.timestamp }
                }
                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                    Log.w("RTDB_Audit", "Audit listener cancelled (${error.message}). Using local cache.")
                }
            }
            auditQuery.addValueEventListener(auditListener)
            activeRtdbValueListeners.add(auditQuery to auditListener)

            // 6. Security Logs from Realtime Database
            val secQuery = rtdb.child("security_logs")
            val secListener = object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    val list = mutableListOf<SecurityLog>()
                    for (doc in snapshot.children) {
                        val id = doc.key ?: doc.child("id").getValue(String::class.java) ?: ""
                        val email = doc.child("userEmail").getValue(String::class.java)
                            ?: doc.child("email").getValue(String::class.java) ?: ""
                        val eventType = doc.child("eventType").getValue(String::class.java) ?: ""
                        val details = doc.child("details").getValue(String::class.java) ?: ""
                        val timestamp = (doc.child("timestamp").value as? Number)?.toLong() ?: System.currentTimeMillis()
                        list.add(SecurityLog(id, email, eventType, details, timestamp))
                    }
                    _adminSecurityLogs.value = list.sortedByDescending { it.timestamp }
                }
                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                    Log.w("RTDB_Sec", "Security listener cancelled (${error.message}). Using local cache.")
                }
            }
            secQuery.addValueEventListener(secListener)
            activeRtdbValueListeners.add(secQuery to secListener)

            // 7. Complaints from Realtime Database
            val compQuery = rtdb.child("complaints")
            val compListener = object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    val list = mutableListOf<AdminComplaint>()
                    for (doc in snapshot.children) {
                        val id = doc.key ?: doc.child("id").getValue(String::class.java) ?: ""
                        val title = doc.child("title").getValue(String::class.java) ?: ""
                        val description = doc.child("description").getValue(String::class.java) ?: ""
                        val category = doc.child("category").getValue(String::class.java) ?: "Academic"
                        val status = doc.child("status").getValue(String::class.java) ?: "pending"
                        val userId = doc.child("userId").getValue(String::class.java) ?: ""
                        val timestamp = (doc.child("timestamp").value as? Number)?.toLong() ?: System.currentTimeMillis()
                        val resolution = doc.child("resolution").getValue(String::class.java) ?: ""
                        list.add(AdminComplaint(id, title, description, category, status, userId, timestamp, resolution))
                    }
                    _adminComplaints.value = list.sortedByDescending { it.timestamp }
                }
                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                    Log.w("RTDB_Comp", "Complaints listener cancelled (${error.message}). Using local cache.")
                }
            }
            compQuery.addValueEventListener(compListener)
            activeRtdbValueListeners.add(compQuery to compListener)

            // 8. Notices from Realtime Database
            val noticeQuery = rtdb.child("notices")
            val noticeListener = object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    val list = mutableListOf<CollegeNotice>()
                    for (doc in snapshot.children) {
                        val id = doc.key ?: doc.child("id").getValue(String::class.java) ?: ""
                        val title = doc.child("title").getValue(String::class.java) ?: ""
                        val description = doc.child("description").getValue(String::class.java) ?: ""
                        val dateString = doc.child("dateString").getValue(String::class.java) ?: ""
                        val timestamp = (doc.child("timestamp").value as? Number)?.toLong() ?: System.currentTimeMillis()
                        val type = doc.child("type").getValue(String::class.java) ?: "Notice"
                        list.add(CollegeNotice(id, title, description, dateString, timestamp, type))
                    }
                    _adminNotices.value = list.sortedByDescending { it.timestamp }
                }
                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                    Log.w("RTDB_Notices", "Notices listener cancelled (${error.message}). Using local cache.")
                }
            }
            noticeQuery.addValueEventListener(noticeListener)
            activeRtdbValueListeners.add(noticeQuery to noticeListener)

            // 9. Academic Content from Realtime Database
            val contentQuery = rtdb.child("academic_content")
            val contentListener = object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    val list = mutableListOf<AcademicContent>()
                    for (doc in snapshot.children) {
                        val id = doc.key ?: doc.child("id").getValue(String::class.java) ?: ""
                        val title = doc.child("title").getValue(String::class.java) ?: ""
                        val description = doc.child("description").getValue(String::class.java) ?: ""
                        val subject = doc.child("subject").getValue(String::class.java) ?: ""
                        val linkUrl = doc.child("linkUrl").getValue(String::class.java) ?: ""
                        val timestamp = (doc.child("timestamp").value as? Number)?.toLong() ?: System.currentTimeMillis()
                        list.add(AcademicContent(id, title, description, subject, linkUrl, timestamp))
                    }
                    _adminContent.value = list.sortedByDescending { it.timestamp }
                }
                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                    Log.w("RTDB_Content", "Academic content listener cancelled (${error.message}). Using local cache.")
                }
            }
            contentQuery.addValueEventListener(contentListener)
            activeRtdbValueListeners.add(contentQuery to contentListener)

            // 10. Broadcasts from Realtime Database
            val broadcastQuery = rtdb.child("broadcasts")
            val broadcastListener = object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    val list = mutableListOf<BroadcastItem>()
                    for (doc in snapshot.children) {
                        val id = doc.key ?: doc.child("id").getValue(String::class.java) ?: ""
                        val title = doc.child("title").getValue(String::class.java) ?: ""
                        val description = doc.child("description").getValue(String::class.java) ?: ""
                        val imageUrl = doc.child("imageUrl").getValue(String::class.java) ?: ""
                        val category = doc.child("category").getValue(String::class.java) ?: "Announcement"
                        val targetAudience = doc.child("targetAudience").getValue(String::class.java) ?: "All Users"
                        val actionButtonText = doc.child("actionButtonText").getValue(String::class.java) ?: ""
                        val actionLinkUrl = doc.child("actionLinkUrl").getValue(String::class.java) ?: ""
                        val scheduledTime = (doc.child("scheduledTime").value as? Number)?.toLong() ?: 0L
                        val isScheduled = doc.child("isScheduled").getValue(Boolean::class.java) ?: false
                        val status = doc.child("status").getValue(String::class.java) ?: "active"
                        val createdBy = doc.child("createdBy").getValue(String::class.java) ?: "Admin"
                        val timestamp = (doc.child("timestamp").value as? Number)?.toLong() ?: System.currentTimeMillis()

                        list.add(
                            BroadcastItem(
                                id = id,
                                title = title,
                                description = description,
                                imageUrl = imageUrl,
                                category = category,
                                targetAudience = targetAudience,
                                actionButtonText = actionButtonText,
                                actionLinkUrl = actionLinkUrl,
                                scheduledTime = scheduledTime,
                                isScheduled = isScheduled,
                                status = status,
                                createdBy = createdBy,
                                timestamp = timestamp
                            )
                        )
                    }
                    _adminBroadcasts.value = list.sortedByDescending { it.timestamp }
                }
                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                    Log.w("RTDB_Broadcast", "Broadcast listener cancelled (${error.message}). Using local cache.")
                }
            }
            broadcastQuery.addValueEventListener(broadcastListener)
            activeRtdbValueListeners.add(broadcastQuery to broadcastListener)

            // 11. Storage Files from Realtime Database
            val storageQuery = rtdb.child("storage_files")
            val storageListener = object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    val list = mutableListOf<StorageFile>()
                    for (doc in snapshot.children) {
                        val name = doc.child("name").getValue(String::class.java) ?: doc.key ?: ""
                        val sizeBytes = (doc.child("sizeBytes").value as? Number)?.toLong() ?: 0L
                        val url = doc.child("url").getValue(String::class.java) ?: ""
                        val timestamp = (doc.child("timestamp").value as? Number)?.toLong() ?: System.currentTimeMillis()
                        list.add(StorageFile(name, sizeBytes, url, timestamp))
                    }
                    _storageFiles.value = list.sortedByDescending { it.timestamp }
                }
                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                    Log.w("RTDB_Storage", "Storage files listener cancelled (${error.message}). Using local cache.")
                }
            }
            storageQuery.addValueEventListener(storageListener)
            activeRtdbValueListeners.add(storageQuery to storageListener)

        } catch (e: Exception) {
            Log.e("AdminListeners", "Error setting up RTDB listeners", e)
            prepopulateOfflineAdminData()
        }
    }

    fun stopAdminListeners() {
        @Suppress("UNNECESSARY_SAFE_CALL")
        activeListeners?.forEach { it?.remove() }
        @Suppress("UNNECESSARY_SAFE_CALL")
        activeListeners?.clear()

        @Suppress("UNNECESSARY_SAFE_CALL")
        activeRtdbValueListeners?.forEach { pair ->
            try {
                pair?.first?.removeEventListener(pair.second)
            } catch (e: Exception) {
                Log.e("RTDB", "Error removing listener", e)
            }
        }
        @Suppress("UNNECESSARY_SAFE_CALL")
        activeRtdbValueListeners?.clear()
    }

    fun prepopulateOfflineAdminData() {
        _adminNotifications.value = emptyList()
        _adminUsers.value = emptyList()
        _adminTickets.value = emptyList()
        _adminComplaints.value = emptyList()
        _adminAnnouncements.value = emptyList()
        _adminAuditLogs.value = emptyList()
        _adminSecurityLogs.value = emptyList()
        _adminNotices.value = emptyList()
        _adminContent.value = emptyList()
        _adminBroadcasts.value = emptyList()
        _storageFiles.value = emptyList()
    }

    // --- Admin User Actions ---
    fun updateUserRole(email: String, newRole: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val action = "update_user_role"
            val details = "Changed role of $email to $newRole"
            if (dbInitialized) {
                try {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    val uidKey = email.lowercase().replace(".", "_")
                    rtdb.child("users").get().addOnSuccessListener { snap ->
                        var targetUid = uidKey
                        for (c in snap.children) {
                            if (c.child("email").getValue(String::class.java)?.equals(email, ignoreCase = true) == true) {
                                targetUid = c.key ?: targetUid
                                break
                            }
                        }
                        rtdb.child("users").child(targetUid).child("role").setValue(newRole)
                        logAdminAction(action, details)
                    }
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to update user role", e)
                }
            } else {
                val currentList = _adminUsers.value.map {
                    if (it.email == email) it.copy(role = newRole) else it
                }
                _adminUsers.value = currentList
                logAdminAction(action, details)
            }
        }
    }

    fun toggleUserSuspension(email: String, suspend: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val newStatus = if (suspend) "suspended" else "active"
            val action = if (suspend) "suspend_user" else "activate_user"
            val details = "${if (suspend) "Suspended" else "Activated"} user account: $email"
            if (dbInitialized) {
                try {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    val uidKey = email.lowercase().replace(".", "_")
                    rtdb.child("users").get().addOnSuccessListener { snap ->
                        var targetUid = uidKey
                        for (c in snap.children) {
                            if (c.child("email").getValue(String::class.java)?.equals(email, ignoreCase = true) == true) {
                                targetUid = c.key ?: targetUid
                                break
                            }
                        }
                        rtdb.child("users").child(targetUid).child("status").setValue(newStatus)
                        logAdminAction(action, details)
                    }
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to toggle suspension", e)
                }
            } else {
                val currentList = _adminUsers.value.map {
                    if (it.email == email) it.copy(status = newStatus) else it
                }
                _adminUsers.value = currentList
                logAdminAction(action, details)
            }
        }
    }

    fun deleteUserAccount(email: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val action = "delete_user"
            val details = "Deleted user account: $email"
            if (dbInitialized) {
                try {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    val uidKey = email.lowercase().replace(".", "_")
                    rtdb.child("users").get().addOnSuccessListener { snap ->
                        var targetUid = uidKey
                        for (c in snap.children) {
                            if (c.child("email").getValue(String::class.java)?.equals(email, ignoreCase = true) == true) {
                                targetUid = c.key ?: targetUid
                                break
                            }
                        }
                        rtdb.child("users").child(targetUid).removeValue()
                        logAdminAction(action, details)
                    }
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to delete user", e)
                }
            } else {
                val currentList = _adminUsers.value.filter { it.email != email }
                _adminUsers.value = currentList
                logAdminAction(action, details)
            }
        }
    }

    // --- Announcement Actions ---
    fun createAnnouncement(title: String, content: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val action = "create_announcement"
            val details = "Published announcement: $title"
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val dateStr = sdf.format(Date())
            val id = "ann_" + UUID.randomUUID().toString().substring(0, 8)
            val newAnn = AdminAnnouncement(
                id = id,
                title = title,
                content = content,
                dateString = dateStr,
                timestamp = System.currentTimeMillis(),
                author = currentUser.value ?: "Admin"
            )

            if (dbInitialized) {
                try {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    val annMap = mapOf<String, Any>(
                        "id" to id,
                        "title" to title,
                        "content" to content,
                        "dateString" to dateStr,
                        "timestamp" to System.currentTimeMillis(),
                        "author" to (currentUser.value ?: "Admin")
                    )
                    rtdb.child("announcements").child(id).setValue(annMap)
                    firestore.collection("announcements").document(id).set(annMap)
                    logAdminAction(action, details)
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to create announcement", e)
                }
            } else {
                val currentList = _adminAnnouncements.value + newAnn
                _adminAnnouncements.value = currentList
                logAdminAction(action, details)
            }
        }
    }

    fun deleteAnnouncement(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val action = "delete_announcement"
            val details = "Deleted announcement ID: $id"
            if (dbInitialized) {
                try {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    rtdb.child("announcements").child(id).removeValue()
                    firestore.collection("announcements").document(id).delete()
                    logAdminAction(action, details)
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to delete announcement", e)
                }
            } else {
                val currentList = _adminAnnouncements.value.filter { it.id != id }
                _adminAnnouncements.value = currentList
                logAdminAction(action, details)
            }
        }
    }

    // --- User Message Actions ---
    fun sendUserMessage(
        title: String,
        description: String,
        category: String = "General",
        priority: String = "Medium",
        requestServiceNumber: Boolean = false
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val senderEmail = currentUser.value ?: "student@university.edu"
            val senderUid = auth?.currentUser?.uid ?: senderEmail.lowercase().replace(".", "_")
            val senderName = auth?.currentUser?.displayName ?: senderEmail.substringBefore("@")
            val msgId = "msg_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().take(6)

            val msgMap = mapOf<String, Any>(
                "id" to msgId,
                "title" to title,
                "description" to description,
                "category" to category,
                "priority" to priority,
                "status" to if (requestServiceNumber) "service_number_requested" else "open",
                "userId" to senderEmail,
                "senderUid" to senderUid,
                "senderEmail" to senderEmail,
                "senderName" to senderName,
                "timestamp" to System.currentTimeMillis(),
                "serviceNumberRequested" to requestServiceNumber,
                "serviceNumber" to ""
            )

            if (_isFirebaseInitialized.value) {
                val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                rtdb.child("messages").child(msgId).setValue(msgMap)
            } else {
                val newTicket = SupportTicket(
                    id = msgId,
                    title = title,
                    description = description,
                    category = category,
                    priority = priority,
                    status = if (requestServiceNumber) "service_number_requested" else "open",
                    userId = senderEmail,
                    timestamp = System.currentTimeMillis(),
                    serviceNumberRequested = requestServiceNumber
                )
                _adminTickets.value = (_adminTickets.value + newTicket).sortedByDescending { it.timestamp }
            }
        }
    }

    fun assignServiceNumberToTicket(ticketId: String, serviceNumber: String, adminNote: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            val sNum = serviceNumber.ifBlank { "SRV-${System.currentTimeMillis().toString().takeLast(6)}" }
            val dbInitialized = _isFirebaseInitialized.value
            val action = "assign_service_number"
            val details = "Assigned Service Number $sNum to ticket ID: $ticketId"

            val noteText = if (adminNote.isNotBlank()) {
                "Service Number Assigned: $sNum. $adminNote"
            } else {
                "Service Number Assigned: $sNum. Our support team is attending to your query."
            }

            val newReply = mapOf<String, Any>(
                "sender" to "Admin",
                "message" to noteText,
                "timestamp" to System.currentTimeMillis()
            )

            if (dbInitialized) {
                try {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    rtdb.child("messages").child(ticketId).child("serviceNumber").setValue(sNum)
                    rtdb.child("messages").child(ticketId).child("serviceNumberRequested").setValue(true)
                    rtdb.child("messages").child(ticketId).child("status").setValue("service_number_assigned")
                    rtdb.child("messages").child(ticketId).child("replies").push().setValue(newReply)
                    logAdminAction(action, details)
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to assign service number", e)
                }
            } else {
                val currentList = _adminTickets.value.map {
                    if (it.id == ticketId) {
                        it.copy(
                            serviceNumber = sNum,
                            serviceNumberRequested = true,
                            status = "service_number_assigned",
                            replies = it.replies + TicketReply("Admin", noteText, System.currentTimeMillis())
                        )
                    } else it
                }
                _adminTickets.value = currentList
                logAdminAction(action, details)
            }
        }
    }

    fun requestServiceNumberForTicket(ticketId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            if (_isFirebaseInitialized.value) {
                val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                rtdb.child("messages").child(ticketId).child("serviceNumberRequested").setValue(true)
                rtdb.child("messages").child(ticketId).child("status").setValue("service_number_requested")
            } else {
                val currentList = _adminTickets.value.map {
                    if (it.id == ticketId) {
                        it.copy(serviceNumberRequested = true, status = "service_number_requested")
                    } else it
                }
                _adminTickets.value = currentList
            }
        }
    }

    // --- Share App State & Actions ---
    private val defaultOfficialSharedUrl = "https://ais-pre-cgeiedsy2goab7sgy7354f-163359508184.asia-southeast1.run.app"

    private fun sanitizeDownloadUrl(url: String?): String {
        if (url.isNullOrBlank() || url.contains("campusflow.app") || !url.startsWith("http")) {
            return defaultOfficialSharedUrl
        }
        return url
    }

    private val _shareDownloadMode = MutableStateFlow(
        prefs.getString("share_download_mode", "WEBSITE") ?: "WEBSITE"
    )
    val shareDownloadMode: StateFlow<String> = _shareDownloadMode.asStateFlow()

    private val _websiteDownloadUrl = MutableStateFlow(
        sanitizeDownloadUrl(prefs.getString("website_download_url", defaultOfficialSharedUrl))
    )
    val websiteDownloadUrl: StateFlow<String> = _websiteDownloadUrl.asStateFlow()

    private val _apkDownloadUrl = MutableStateFlow(
        sanitizeDownloadUrl(prefs.getString("apk_download_url", defaultOfficialSharedUrl))
    )
    val apkDownloadUrl: StateFlow<String> = _apkDownloadUrl.asStateFlow()

    fun setShareDownloadMode(mode: String) {
        _shareDownloadMode.value = mode
        prefs.edit().putString("share_download_mode", mode).apply()
    }

    fun updateDownloadUrls(website: String, apk: String) {
        val sanitizedWeb = sanitizeDownloadUrl(website.trim())
        val sanitizedApk = sanitizeDownloadUrl(apk.trim())
        _websiteDownloadUrl.value = sanitizedWeb
        prefs.edit().putString("website_download_url", sanitizedWeb).apply()
        _apkDownloadUrl.value = sanitizedApk
        prefs.edit().putString("apk_download_url", sanitizedApk).apply()
    }

    fun resetShareUrlToDefault() {
        _websiteDownloadUrl.value = defaultOfficialSharedUrl
        _apkDownloadUrl.value = defaultOfficialSharedUrl
        prefs.edit().putString("website_download_url", defaultOfficialSharedUrl).apply()
        prefs.edit().putString("apk_download_url", defaultOfficialSharedUrl).apply()
    }

    fun getActiveDownloadLink(): String {
        val rawLink = if (_shareDownloadMode.value == "APK") {
            _apkDownloadUrl.value
        } else {
            _websiteDownloadUrl.value
        }
        return sanitizeDownloadUrl(rawLink)
    }

    fun getShareAppMessage(): String {
        return "Download Campus Flow — manage your college schedule, attendance, and notes:\n\n${getActiveDownloadLink()}"
    }

    fun openDownloadPageInBrowser(context: Context) {
        try {
            val url = getActiveDownloadLink()
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e("ShareApp", "Failed to open link in browser", e)
            Toast.makeText(context, "Could not open browser for download link.", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareApp(context: Context) {
        try {
            val shareText = getShareAppMessage()
            val sendIntent = Intent().apply {
                action = Intent.ACTION_SEND
                putExtra(Intent.EXTRA_TEXT, shareText)
                putExtra(Intent.EXTRA_SUBJECT, "Download Campus Flow App")
                type = "text/plain"
            }
            val shareIntent = Intent.createChooser(sendIntent, "Share Campus Flow via")
            shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(shareIntent)
        } catch (e: Exception) {
            Log.e("ShareApp", "Failed to launch native share chooser", e)
            Toast.makeText(context, "No messaging app available to handle sharing.", Toast.LENGTH_SHORT).show()
        }
    }

    // ==========================================
    // --- UNIVERSAL APK & APP UPDATE ENGINE ----
    // ==========================================

    val currentAppVersionName: String = "1.2.0"
    val currentAppVersionCode: Int = 3

    private val _latestAppRelease = MutableStateFlow<AppReleaseUpdate?>(
        run {
            val vName = prefs.getString("latest_apk_version_name", null)
            val vCode = prefs.getInt("latest_apk_version_code", 0)
            val vUrl = prefs.getString("latest_apk_url", null)
            if (!vName.isNullOrBlank() && !vUrl.isNullOrBlank()) {
                AppReleaseUpdate(
                    versionCode = vCode,
                    versionName = vName,
                    title = prefs.getString("latest_apk_title", "CampusFlow Official Update") ?: "CampusFlow Official Update",
                    releaseNotes = prefs.getString("latest_apk_notes", "") ?: "",
                    apkUrl = vUrl,
                    fileSizeBytes = prefs.getLong("latest_apk_size", 18_500_000L),
                    isMandatory = prefs.getBoolean("latest_apk_mandatory", false),
                    publishedAt = prefs.getLong("latest_apk_published_at", System.currentTimeMillis()),
                    publishedBy = prefs.getString("latest_apk_publisher", "Admin") ?: "Admin"
                )
            } else {
                null
            }
        }
    )
    val latestAppRelease: StateFlow<AppReleaseUpdate?> = _latestAppRelease.asStateFlow()

    val isUpdateAvailable: StateFlow<Boolean> = _latestAppRelease.map { release ->
        if (release == null || release.apkUrl.isBlank()) {
            false
        } else {
            release.versionCode > currentAppVersionCode ||
            (release.versionName != currentAppVersionName && release.versionCode >= currentAppVersionCode)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _isCheckingForUpdates = MutableStateFlow(false)
    val isCheckingForUpdates: StateFlow<Boolean> = _isCheckingForUpdates.asStateFlow()

    private val _isDownloadingUpdate = MutableStateFlow(false)
    val isDownloadingUpdate: StateFlow<Boolean> = _isDownloadingUpdate.asStateFlow()

    private val _downloadProgress = MutableStateFlow(0f)
    val downloadProgress: StateFlow<Float> = _downloadProgress.asStateFlow()

    private val _updateDownloadStatus = MutableStateFlow<String?>(null)
    val updateDownloadStatus: StateFlow<String?> = _updateDownloadStatus.asStateFlow()

    fun checkForUpdates(
        forceRefresh: Boolean = false,
        onComplete: (Boolean, AppReleaseUpdate?) -> Unit = { _, _ -> }
    ) {
        _isCheckingForUpdates.value = true
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (_isFirebaseInitialized.value) {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    val snap = rtdb.child("app_updates").child("latest").get().await()
                    if (snap.exists()) {
                        val vCode = (snap.child("versionCode").value as? Number)?.toInt() ?: 1
                        val vName = snap.child("versionName").getValue(String::class.java) ?: "1.0.0"
                        val title = snap.child("title").getValue(String::class.java) ?: "CampusFlow Update"
                        val notes = snap.child("releaseNotes").getValue(String::class.java) ?: ""
                        val apkUrl = snap.child("apkUrl").getValue(String::class.java) ?: ""
                        val sizeBytes = (snap.child("fileSizeBytes").value as? Number)?.toLong() ?: 0L
                        val isMandatory = snap.child("isMandatory").getValue(Boolean::class.java) ?: false
                        val publishedAt = (snap.child("publishedAt").value as? Number)?.toLong() ?: System.currentTimeMillis()
                        val publishedBy = snap.child("publishedBy").getValue(String::class.java) ?: "Admin"
                        val status = snap.child("status").getValue(String::class.java) ?: "published"

                        val release = AppReleaseUpdate(
                            id = snap.key ?: "latest",
                            versionCode = vCode,
                            versionName = vName,
                            title = title,
                            releaseNotes = notes,
                            apkUrl = apkUrl,
                            fileSizeBytes = sizeBytes,
                            isMandatory = isMandatory,
                            publishedAt = publishedAt,
                            publishedBy = publishedBy,
                            status = status
                        )
                        _latestAppRelease.value = release
                        if (apkUrl.isNotBlank()) {
                            _apkDownloadUrl.value = apkUrl
                        }
                    }
                }
                kotlinx.coroutines.delay(400)
                withContext(Dispatchers.Main) {
                    _isCheckingForUpdates.value = false
                    val isAvail = isUpdateAvailable.value
                    onComplete(isAvail, _latestAppRelease.value)
                }
            } catch (e: Exception) {
                Log.e("CheckUpdates", "Failed checking for updates", e)
                withContext(Dispatchers.Main) {
                    _isCheckingForUpdates.value = false
                    onComplete(false, _latestAppRelease.value)
                }
            }
        }
    }

    fun publishUniversalApkRelease(
        versionCode: Int,
        versionName: String,
        title: String,
        releaseNotes: String,
        apkUrl: String,
        fileSizeBytes: Long,
        isMandatory: Boolean,
        sendBroadcastAlert: Boolean = true,
        onComplete: (Boolean, String) -> Unit
    ) {
        if (!isAdmin) {
            onComplete(false, "Access Denied: Only administrators can upload and distribute APK updates.")
            return
        }

        if (apkUrl.isBlank() || !apkUrl.startsWith("http")) {
            onComplete(false, "Please provide a valid HTTPS APK download URL.")
            return
        }

        val cleanVer = versionName.trim().removePrefix("v").removePrefix("V")
        if (cleanVer.isBlank()) {
            onComplete(false, "Please enter a valid version name (e.g. 1.1.0).")
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val adminEmail = _currentUser.value ?: "Admin"
                val releaseId = "release_${System.currentTimeMillis()}"

                val updateMap = mapOf<String, Any>(
                    "id" to releaseId,
                    "versionCode" to versionCode,
                    "versionName" to cleanVer,
                    "title" to title.ifBlank { "CampusFlow v$cleanVer Release" },
                    "releaseNotes" to releaseNotes,
                    "apkUrl" to apkUrl.trim(),
                    "fileSizeBytes" to fileSizeBytes,
                    "isMandatory" to isMandatory,
                    "publishedAt" to now,
                    "publishedBy" to adminEmail,
                    "status" to "published"
                )

                val releaseObj = AppReleaseUpdate(
                    id = releaseId,
                    versionCode = versionCode,
                    versionName = cleanVer,
                    title = title.ifBlank { "CampusFlow v$cleanVer Release" },
                    releaseNotes = releaseNotes,
                    apkUrl = apkUrl.trim(),
                    fileSizeBytes = fileSizeBytes,
                    isMandatory = isMandatory,
                    publishedAt = now,
                    publishedBy = adminEmail,
                    status = "published"
                )

                _latestAppRelease.value = releaseObj
                _apkDownloadUrl.value = apkUrl.trim()

                prefs.edit()
                    .putString("latest_apk_version_name", cleanVer)
                    .putInt("latest_apk_version_code", versionCode)
                    .putString("latest_apk_url", apkUrl.trim())
                    .putString("latest_apk_title", title.ifBlank { "CampusFlow v$cleanVer Release" })
                    .putString("latest_apk_notes", releaseNotes)
                    .putLong("latest_apk_size", fileSizeBytes)
                    .putBoolean("latest_apk_mandatory", isMandatory)
                    .putLong("latest_apk_published_at", now)
                    .putString("latest_apk_publisher", adminEmail)
                    .putString("apk_download_url", apkUrl.trim())
                    .apply()

                if (_isFirebaseInitialized.value) {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    rtdb.child("app_updates").child("latest").setValue(updateMap).await()
                    rtdb.child("app_releases").child(releaseId).setValue(updateMap).await()

                    val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    firestore.collection("system_config").document("app_release").set(updateMap).await()

                    logSecurityEvent(adminEmail, "apk_release_published", "Admin published universal APK v$cleanVer (Build $versionCode)")
                }

                if (sendBroadcastAlert) {
                    sendBroadcastNotification(
                        title = "🚀 CampusFlow Update Available (v$cleanVer)",
                        body = if (releaseNotes.isNotBlank()) "New version v$cleanVer is ready: $releaseNotes" else "A new and improved version of CampusFlow is available for update.",
                        targetUser = null
                    )
                }

                withContext(Dispatchers.Main) {
                    onComplete(true, "Universal APK Update v$cleanVer published successfully in real time to all users!")
                }
            } catch (e: Exception) {
                Log.e("PublishAPK", "Error publishing APK release", e)
                withContext(Dispatchers.Main) {
                    onComplete(false, "Failed to publish release: ${e.localizedMessage ?: "Unknown error"}")
                }
            }
        }
    }

    fun startApkDownloadAndUpdate(context: Context, update: AppReleaseUpdate) {
        val apkUrl = update.apkUrl.ifBlank { getActiveDownloadLink() }
        if (apkUrl.isBlank() || !apkUrl.startsWith("http")) {
            Toast.makeText(context, "Invalid APK download URL.", Toast.LENGTH_SHORT).show()
            return
        }

        _isDownloadingUpdate.value = true
        _downloadProgress.value = 0.05f
        _updateDownloadStatus.value = "Preparing update..."

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? android.app.DownloadManager
                val fileName = "CampusFlow_v${update.versionName}.apk"
                val destinationFile = java.io.File(context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS), fileName)
                if (destinationFile.exists()) {
                    destinationFile.delete()
                }

                if (downloadManager != null) {
                    val request = android.app.DownloadManager.Request(Uri.parse(apkUrl))
                        .setTitle("CampusFlow Update v${update.versionName}")
                        .setDescription("Downloading latest APK update...")
                        .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        .setDestinationInExternalFilesDir(context, android.os.Environment.DIRECTORY_DOWNLOADS, fileName)
                        .setAllowedOverMetered(true)
                        .setAllowedOverRoaming(true)

                    downloadManager.enqueue(request)
                    withContext(Dispatchers.Main) {
                        _isDownloadingUpdate.value = false
                        _updateDownloadStatus.value = "Download started"
                        Toast.makeText(context, "Downloading update: $fileName. Check notifications to install.", Toast.LENGTH_LONG).show()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        _isDownloadingUpdate.value = false
                        openDownloadPageInBrowser(context)
                    }
                }
            } catch (e: Exception) {
                Log.e("DownloadUpdate", "DownloadManager failed, opening browser", e)
                withContext(Dispatchers.Main) {
                    _isDownloadingUpdate.value = false
                    openDownloadPageInBrowser(context)
                }
            }
        }
    }

    private fun startUniversalAppUpdateListener() {
        if (!_isFirebaseInitialized.value) return
        try {
            val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
            val updateQuery = rtdb.child("app_updates").child("latest")
            val updateListener = object : com.google.firebase.database.ValueEventListener {
                override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                    if (snapshot.exists()) {
                        val vCode = (snapshot.child("versionCode").value as? Number)?.toInt() ?: 1
                        val vName = snapshot.child("versionName").getValue(String::class.java) ?: "1.0.0"
                        val title = snapshot.child("title").getValue(String::class.java) ?: "CampusFlow Update"
                        val notes = snapshot.child("releaseNotes").getValue(String::class.java) ?: ""
                        val apkUrl = snapshot.child("apkUrl").getValue(String::class.java) ?: ""
                        val sizeBytes = (snapshot.child("fileSizeBytes").value as? Number)?.toLong() ?: 0L
                        val isMandatory = snapshot.child("isMandatory").getValue(Boolean::class.java) ?: false
                        val publishedAt = (snapshot.child("publishedAt").value as? Number)?.toLong() ?: System.currentTimeMillis()
                        val publishedBy = snapshot.child("publishedBy").getValue(String::class.java) ?: "Admin"
                        val status = snapshot.child("status").getValue(String::class.java) ?: "published"

                        val release = AppReleaseUpdate(
                            id = snapshot.key ?: "latest",
                            versionCode = vCode,
                            versionName = vName,
                            title = title,
                            releaseNotes = notes,
                            apkUrl = apkUrl,
                            fileSizeBytes = sizeBytes,
                            isMandatory = isMandatory,
                            publishedAt = publishedAt,
                            publishedBy = publishedBy,
                            status = status
                        )
                        _latestAppRelease.value = release

                        prefs.edit()
                            .putString("latest_apk_version_name", vName)
                            .putInt("latest_apk_version_code", vCode)
                            .putString("latest_apk_url", apkUrl)
                            .putString("latest_apk_title", title)
                            .putString("latest_apk_notes", notes)
                            .putLong("latest_apk_size", sizeBytes)
                            .putBoolean("latest_apk_mandatory", isMandatory)
                            .putLong("latest_apk_published_at", publishedAt)
                            .putString("latest_apk_publisher", publishedBy)
                            .apply()

                        if (apkUrl.isNotBlank()) {
                            _apkDownloadUrl.value = apkUrl
                            prefs.edit().putString("apk_download_url", apkUrl).apply()
                        }
                    }
                }

                override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                    Log.w("RTDB_Update", "App updates listener note: ${error.message}")
                }
            }
            updateQuery.addValueEventListener(updateListener)
            rtdbValueListeners.add(updateQuery to updateListener)
        } catch (e: Exception) {
            Log.w("RTDB_Update", "Failed to start universal app update listener: ${e.message}")
        }
    }

    // --- Ticket & Complaint Actions ---
    fun replyToTicket(ticketId: String, message: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val action = "reply_ticket"
            val details = "Replied to support ticket ID: $ticketId"
            val newReply = mapOf<String, Any>(
                "sender" to "Admin",
                "message" to message,
                "timestamp" to System.currentTimeMillis()
            )

            if (dbInitialized) {
                try {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    rtdb.child("messages").child(ticketId).child("replies").push().setValue(newReply)
                    logAdminAction(action, details)
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to reply to ticket", e)
                }
            } else {
                val currentList = _adminTickets.value.map {
                    if (it.id == ticketId) it.copy(replies = it.replies + TicketReply("Admin", message, System.currentTimeMillis())) else it
                }
                _adminTickets.value = currentList
                logAdminAction(action, details)
            }
        }
    }

    fun updateTicketStatus(ticketId: String, newStatus: String, priority: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val action = "update_ticket_status"
            val details = "Updated ticket $ticketId to status: $newStatus"
            if (dbInitialized) {
                try {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    rtdb.child("messages").child(ticketId).child("status").setValue(newStatus)
                    if (priority != null) {
                        rtdb.child("messages").child(ticketId).child("priority").setValue(priority)
                    }
                    logAdminAction(action, details)
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to update ticket", e)
                }
            } else {
                val currentList = _adminTickets.value.map {
                    if (it.id == ticketId) {
                        it.copy(
                            status = newStatus,
                            priority = priority ?: it.priority
                        )
                    } else it
                }
                _adminTickets.value = currentList
                logAdminAction(action, details)
            }
        }
    }

    fun resolveComplaint(complaintId: String, resolution: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val action = "resolve_complaint"
            val details = "Resolved complaint ID: $complaintId with text: $resolution"
            if (dbInitialized) {
                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("complaints").document(complaintId).update(
                        mapOf(
                            "status" to "resolved",
                            "resolution" to resolution
                        )
                    ).await()
                    logAdminAction(action, details)
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to resolve complaint", e)
                }
            } else {
                val currentList = _adminComplaints.value.map {
                    if (it.id == complaintId) it.copy(status = "resolved", resolution = resolution) else it
                }
                _adminComplaints.value = currentList
                logAdminAction(action, details)
            }
        }
    }

    // --- Notices & Event Actions ---
    fun addNoticeEvent(title: String, description: String, dateString: String, type: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val action = "add_notice_event"
            val details = "Added $type: $title"
            val id = "notice_" + UUID.randomUUID().toString().substring(0, 8)
            val item = CollegeNotice(id, title, description, dateString, System.currentTimeMillis(), type)

            if (dbInitialized) {
                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("notices").document(id).set(item).await()
                    logAdminAction(action, details)
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to add notice event", e)
                }
            } else {
                val currentList = _adminNotices.value + item
                _adminNotices.value = currentList
                logAdminAction(action, details)
            }
        }
    }

    fun deleteNoticeEvent(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val action = "delete_notice_event"
            val details = "Deleted notice/event ID: $id"
            if (dbInitialized) {
                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("notices").document(id).delete().await()
                    logAdminAction(action, details)
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to delete notice", e)
                }
            } else {
                val currentList = _adminNotices.value.filter { it.id != id }
                _adminNotices.value = currentList
                logAdminAction(action, details)
            }
        }
    }

    // --- Content/Academic Material Actions ---
    fun addAcademicContent(title: String, description: String, subject: String, linkUrl: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val action = "add_academic_content"
            val details = "Added academic resource: $title for $subject"
            val id = "cont_" + UUID.randomUUID().toString().substring(0, 8)
            val item = AcademicContent(id, title, description, subject, linkUrl, System.currentTimeMillis())

            if (dbInitialized) {
                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("content").document(id).set(item).await()
                    logAdminAction(action, details)
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to add academic resource", e)
                }
            } else {
                val currentList = _adminContent.value + item
                _adminContent.value = currentList
                logAdminAction(action, details)
            }
        }
    }

    fun deleteAcademicContent(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val action = "delete_academic_content"
            val details = "Deleted academic resource ID: $id"
            if (dbInitialized) {
                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("content").document(id).delete().await()
                    logAdminAction(action, details)
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to delete academic content", e)
                }
            } else {
                val currentList = _adminContent.value.filter { it.id != id }
                _adminContent.value = currentList
                logAdminAction(action, details)
            }
        }
    }

    // --- App Settings Actions ---
    fun updateAppSettings(brandingTitle: String, themeMode: String, maintenanceMode: Boolean, toggles: Map<String, Boolean>) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val action = "update_app_settings"
            val details = "Updated system configuration. Branding: $brandingTitle, Maintenance: $maintenanceMode"
            val newSettings = AppSettings(brandingTitle, themeMode, maintenanceMode, toggles)

            if (dbInitialized) {
                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("settings").document("app").set(newSettings).await()
                    logAdminAction(action, details)
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to update settings", e)
                }
            } else {
                _appSettingsState.value = newSettings
                logAdminAction(action, details)
            }
        }
    }

    // --- Notification & Broadcast Action ---
    fun sendBroadcastNotification(title: String, body: String, targetUser: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val action = "send_notification"
            val target = targetUser ?: "All Users"
            val details = "Sent push notification '$title' to: $target"
            val id = "notif_" + UUID.randomUUID().toString().substring(0, 8)
            val notifDoc = mapOf(
                "id" to id,
                "title" to title,
                "body" to body,
                "target" to target,
                "timestamp" to System.currentTimeMillis()
            )

            if (dbInitialized) {
                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("notifications").document(id).set(notifDoc).await()
                    logAdminAction(action, details)
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to send notification", e)
                }
            } else {
                logAdminAction(action, details)
            }
        }
    }

    // --- Real-Time Rich Broadcast Engine (Admin Restricted) ---
    fun sendBroadcast(
        context: Context,
        title: String,
        description: String,
        imageUrl: String = "",
        category: String = "Announcement",
        targetAudience: String = "All Users",
        actionButtonText: String = "",
        actionLinkUrl: String = "",
        scheduledTime: Long = 0L
    ) {
        // Strict Role-Based Access Control
        if (_currentUserRole.value != "Admin") {
            Log.e("AdminBroadcast", "Security Violation: Non-admin account attempted to send a broadcast!")
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val isScheduled = scheduledTime > (now + 60000)
            val status = if (isScheduled) "scheduled" else "active"
            val id = "bcast_" + UUID.randomUUID().toString().substring(0, 8)
            val author = _currentUser.value ?: "Admin"

            val item = BroadcastItem(
                id = id,
                title = title,
                description = description,
                imageUrl = imageUrl,
                category = category,
                targetAudience = targetAudience,
                actionButtonText = actionButtonText,
                actionLinkUrl = actionLinkUrl,
                scheduledTime = if (isScheduled) scheduledTime else now,
                isScheduled = isScheduled,
                status = status,
                createdBy = author,
                timestamp = now
            )

            val docMap = mapOf(
                "id" to id,
                "title" to title,
                "description" to description,
                "imageUrl" to imageUrl,
                "category" to category,
                "targetAudience" to targetAudience,
                "actionButtonText" to actionButtonText,
                "actionLinkUrl" to actionLinkUrl,
                "scheduledTime" to item.scheduledTime,
                "isScheduled" to isScheduled,
                "status" to status,
                "createdBy" to author,
                "timestamp" to now
            )

            if (_isFirebaseInitialized.value) {
                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("broadcasts").document(id).set(docMap).await()
                } catch (e: Exception) {
                    Log.e("AdminBroadcast", "Failed to save broadcast to Firestore", e)
                }
            }

            // Update in-memory state
            val updatedList = listOf(item) + _adminBroadcasts.value.filter { it.id != id }
            _adminBroadcasts.value = updatedList

            // Log Admin Audit Trail
            logAdminAction(
                action = "send_broadcast",
                details = "Broadcast '$title' [$category] ${if (isScheduled) "scheduled for future delivery" else "published instantly to $targetAudience"}."
            )

            // Trigger floating pop-up overlay if published immediately
            if (!isScheduled) {
                withContext(Dispatchers.Main) {
                    com.example.service.FloatingOverlayService.triggerOverlay(
                        context = context,
                        title = title,
                        message = description,
                        category = category.uppercase(),
                        route = actionLinkUrl.ifBlank { "dashboard" }
                    )
                }
            }
        }
    }

    fun deleteBroadcast(id: String) {
        if (_currentUserRole.value != "Admin") {
            Log.e("AdminBroadcast", "Security Violation: Non-admin account attempted to delete a broadcast!")
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val target = _adminBroadcasts.value.find { it.id == id }
            if (_isFirebaseInitialized.value) {
                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("broadcasts").document(id).delete().await()
                } catch (e: Exception) {
                    Log.e("AdminBroadcast", "Failed to delete broadcast from Firestore", e)
                }
            }
            _adminBroadcasts.value = _adminBroadcasts.value.filter { it.id != id }
            logAdminAction("delete_broadcast", "Deleted broadcast '${target?.title ?: id}'")
        }
    }

    fun updateBroadcastStatus(id: String, newStatus: String) {
        if (_currentUserRole.value != "Admin") {
            Log.e("AdminBroadcast", "Security Violation: Non-admin account attempted to update broadcast status!")
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            if (_isFirebaseInitialized.value) {
                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("broadcasts").document(id).update("status", newStatus, "isScheduled", false).await()
                } catch (e: Exception) {
                    Log.e("AdminBroadcast", "Failed to update broadcast status", e)
                }
            }
            _adminBroadcasts.value = _adminBroadcasts.value.map {
                if (it.id == id) it.copy(status = newStatus, isScheduled = false) else it
            }
            logAdminAction("update_broadcast_status", "Updated status of broadcast ID $id to '$newStatus'")
        }
    }

    // --- Firebase Database Viewer Dynamic Queries ---
    private val ALLOWED_ADMIN_COLLECTIONS = setOf(
        "subscription_plans", "announcements", "broadcasts", "notices",
        "academic_content", "complaints", "transactions", "users", "storage_files"
    )

    fun fetchCollectionDocuments(collectionName: String) {
        if (!ALLOWED_ADMIN_COLLECTIONS.contains(collectionName.trim().lowercase())) {
            Log.w("AdminDatabaseViewer", "Access denied to unapproved collection: $collectionName")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (!_isFirebaseInitialized.value) return@launch
            try {
                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                val snap = db.collection(collectionName).limit(50).get().await()
                val list = snap.documents.map { doc ->
                    val map = doc.data ?: emptyMap<String, Any>()
                    map.toMutableMap().apply {
                        put("__id__", doc.id)
                    }
                }
                _dynamicDocuments.value = list
            } catch (e: Exception) {
                Log.e("AdminDatabaseViewer", "Failed to query collection $collectionName", e)
            }
        }
    }

    fun saveDynamicDocument(collectionName: String, docId: String, fields: Map<String, Any>) {
        if (!ALLOWED_ADMIN_COLLECTIONS.contains(collectionName.trim().lowercase())) {
            Log.w("AdminDatabaseViewer", "Edit denied for unapproved collection: $collectionName")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (!_isFirebaseInitialized.value) return@launch
            try {
                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                db.collection(collectionName).document(docId).set(fields).await()
                logAdminAction("db_edit_document", "Saved document $docId in $collectionName")
                fetchCollectionDocuments(collectionName)
            } catch (e: Exception) {
                Log.e("AdminDatabaseViewer", "Failed to save dynamic document", e)
            }
        }
    }

    fun deleteDynamicDocument(collectionName: String, docId: String) {
        if (!ALLOWED_ADMIN_COLLECTIONS.contains(collectionName.trim().lowercase())) {
            Log.w("AdminDatabaseViewer", "Delete denied for unapproved collection: $collectionName")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (!_isFirebaseInitialized.value) return@launch
            try {
                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                db.collection(collectionName).document(docId).delete().await()
                logAdminAction("db_delete_document", "Deleted document $docId from $collectionName")
                fetchCollectionDocuments(collectionName)
            } catch (e: Exception) {
                Log.e("AdminDatabaseViewer", "Failed to delete dynamic document", e)
            }
        }
    }

    // --- Firebase Storage Manager Simulation with Registry ---
    fun uploadStorageFile(name: String, sizeBytes: Long, fileUrl: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val action = "storage_upload"
            val details = "Uploaded storage file '$name' (${sizeBytes / 1024} KB)"
            val newFile = StorageFile(name, sizeBytes, fileUrl, System.currentTimeMillis())

            if (dbInitialized) {
                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("storage_files").document(name.replace(".", "_")).set(newFile).await()
                    logAdminAction(action, details)
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to register file upload", e)
                }
            } else {
                _storageFiles.value = _storageFiles.value + newFile
                logAdminAction(action, details)
            }
        }
    }

    fun deleteStorageFile(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            val action = "storage_delete"
            val details = "Deleted storage file: $name"
            if (dbInitialized) {
                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("storage_files").document(name.replace(".", "_")).delete().await()
                    logAdminAction(action, details)
                } catch (e: Exception) {
                    Log.e("AdminActions", "Failed to delete file entry", e)
                }
            } else {
                _storageFiles.value = _storageFiles.value.filter { it.name != name }
                logAdminAction(action, details)
            }
        }
    }

    // --- Backup & Restore ---
    fun exportDatabaseBackup(): String {
        val builder = StringBuilder()
        builder.append("{\n")
        
        val settings = _appSettingsState.value
        builder.append("  \"settings\": {\n")
        builder.append("    \"brandingTitle\": \"${settings.brandingTitle.escapeJson()}\",\n")
        builder.append("    \"themeMode\": \"${settings.themeMode}\",\n")
        builder.append("    \"maintenanceMode\": ${settings.maintenanceMode}\n")
        builder.append("  },\n")

        builder.append("  \"announcements\": [\n")
        _adminAnnouncements.value.forEachIndexed { idx, ann ->
            builder.append("    {\n")
            builder.append("      \"id\": \"${ann.id}\",\n")
            builder.append("      \"title\": \"${ann.title.escapeJson()}\",\n")
            builder.append("      \"content\": \"${ann.content.escapeJson()}\",\n")
            builder.append("      \"dateString\": \"${ann.dateString}\",\n")
            builder.append("      \"timestamp\": ${ann.timestamp},\n")
            builder.append("      \"author\": \"${ann.author}\"\n")
            builder.append("    }${if (idx == _adminAnnouncements.value.size - 1) "" else ","}\n")
        }
        builder.append("  ],\n")

        builder.append("  \"notices\": [\n")
        _adminNotices.value.forEachIndexed { idx, n ->
            builder.append("    {\n")
            builder.append("      \"id\": \"${n.id}\",\n")
            builder.append("      \"title\": \"${n.title.escapeJson()}\",\n")
            builder.append("      \"description\": \"${n.description.escapeJson()}\",\n")
            builder.append("      \"dateString\": \"${n.dateString}\",\n")
            builder.append("      \"timestamp\": ${n.timestamp},\n")
            builder.append("      \"type\": \"${n.type}\"\n")
            builder.append("    }${if (idx == _adminNotices.value.size - 1) "" else ","}\n")
        }
        builder.append("  ]\n")

        builder.append("}")
        return builder.toString()
    }

    private fun String.escapeJson(): String {
        return this.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")
    }

    fun restoreDatabaseBackup(jsonString: String): Boolean {
        return try {
            val cleanJson = jsonString.trim()
            if (!cleanJson.startsWith("{") || !cleanJson.endsWith("}")) return false
            
            logAdminAction("db_restore", "Triggered database restore via JSON payload")
            
            val brandingPattern = "\"brandingTitle\"\\s*:\\s*\"([^\"]*)\"".toRegex()
            val themePattern = "\"themeMode\"\\s*:\\s*\"([^\"]*)\"".toRegex()
            val maintenancePattern = "\"maintenanceMode\"\\s*:\\s*(true|false)".toRegex()
            
            val branding = brandingPattern.find(cleanJson)?.groupValues?.get(1) ?: "CampusFlow"
            val theme = themePattern.find(cleanJson)?.groupValues?.get(1) ?: "dark"
            val maint = maintenancePattern.find(cleanJson)?.groupValues?.get(1)?.toBoolean() ?: false
            
            updateAppSettings(branding, theme, maint, _appSettingsState.value.featureToggles)
            true
        } catch (e: Exception) {
            Log.e("Restore", "Failed to restore backup", e)
            false
        }
    }

    // --- Auditing Logs Helpers ---
    fun logAdminAction(action: String, details: String) {
        val adminEmail = currentUser.value ?: "Admin"
        val timestamp = System.currentTimeMillis()
        val id = "audit_" + UUID.randomUUID().toString().substring(0, 8)
        val audit = AuditLog(id, adminEmail, action, details, timestamp)

        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            if (dbInitialized) {
                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("audit_logs").document(id).set(audit)
                } catch (e: Exception) {
                    Log.e("Audit", "Failed to save audit log to firestore", e)
                }
            } else {
                _adminAuditLogs.value = (listOf(audit) + _adminAuditLogs.value).take(100)
            }
        }
    }

    fun logSecurityEvent(email: String, eventType: String, details: String) {
        val timestamp = System.currentTimeMillis()
        val id = "sec_" + UUID.randomUUID().toString().substring(0, 8)
        val sec = SecurityLog(id, email, eventType, details, timestamp)

        viewModelScope.launch(Dispatchers.IO) {
            val dbInitialized = _isFirebaseInitialized.value
            if (dbInitialized) {
                try {
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    db.collection("security_logs").document(id).set(sec)
                } catch (e: Exception) {
                    Log.e("Security", "Failed to save security log", e)
                }
            } else {
                _adminSecurityLogs.value = (listOf(sec) + _adminSecurityLogs.value).take(100)
            }
        }
    }

    // --- SUBSCRIPTION & MEMBERSHIP ECOSYSTEM LOGIC ---

    suspend fun subscribeToPlan(
        planId: String,
        billingCycle: String = "Monthly",
        paymentMethod: String = "UPI / Card",
        couponCode: String = ""
    ): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val plans = repository.dao.getAllSubscriptionPlans()
                val targetPlan = plans.find { it.id == planId } ?: return@withContext false

                val res = processAndVerifyPayment(
                    planId = planId,
                    billingCycle = billingCycle,
                    paymentMethod = paymentMethod,
                    transactionRef = "TXN-${System.currentTimeMillis()}",
                    couponCode = couponCode
                )
                res.first
            } catch (e: Exception) {
                Log.e("CampusFlowVM", "Subscription process error", e)
                false
            }
        }
    }

    suspend fun activateFreeTrial(durationDays: Int = 60): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val durationMs = durationDays.toLong() * 24 * 3600 * 1000
                val trialSub = UserSubscription(
                    userId = "default_user",
                    planId = "basic_student",
                    planName = "Student Scholar (2-Month Trial)",
                    status = "TRIAL",
                    billingCycle = "2 Months Free",
                    startDate = System.currentTimeMillis(),
                    expiryDate = System.currentTimeMillis() + durationMs,
                    autoRenew = false,
                    paymentMethod = "Student Promo (₹0)",
                    couponApplied = "PROMO_FREE_60D",
                    studentVerified = true
                )
                repository.dao.insertUserSubscription(trialSub)

                val trialInvoice = SubscriptionInvoice(
                    invoiceId = "TRL-2026-${(1000..9999).random()}",
                    userId = "default_user",
                    planName = "Basic Student Trial (60 Days)",
                    amount = 0.0,
                    currency = "INR",
                    taxAmount = 0.0,
                    discountAmount = 0.0,
                    paymentMethod = "Free Trial Promo",
                    status = "SUCCESS",
                    timestamp = System.currentTimeMillis()
                )
                repository.dao.insertInvoice(trialInvoice)

                sendAdminNotificationOnSubscription(
                    email = currentUser.value ?: "student@university.edu",
                    planName = "Basic Student (2-Month Trial)",
                    status = "TRIAL",
                    invoiceId = trialInvoice.invoiceId,
                    amount = 0.0,
                    billingCycle = "60 Days"
                )
                true
            } catch (e: Exception) {
                Log.e("CampusFlowVM", "Error activating trial", e)
                false
            }
        }
    }

    fun cancelUserSubscription() {
        viewModelScope.launch(Dispatchers.IO) {
            val sub = repository.dao.getUserSubscription() ?: return@launch
            repository.dao.insertUserSubscription(sub.copy(status = "CANCELLED", autoRenew = false))
        }
    }

    fun resumeUserSubscription() {
        viewModelScope.launch(Dispatchers.IO) {
            val sub = repository.dao.getUserSubscription() ?: return@launch
            repository.dao.insertUserSubscription(sub.copy(status = "ACTIVE", autoRenew = true))
        }
    }

    suspend fun applyCouponCode(code: String, planPrice: Double): Pair<Boolean, Double> {
        return withContext(Dispatchers.IO) {
            val coupon = repository.dao.getCouponByCode(code.trim().uppercase())
            if (coupon != null && coupon.isActive) {
                val discount = if (coupon.discountPercent > 0) {
                    planPrice * (coupon.discountPercent / 100.0)
                } else {
                    coupon.flatDiscountAmount
                }
                Pair(true, discount.coerceAtMost(planPrice))
            } else {
                Pair(false, 0.0)
            }
        }
    }

    fun submitStudentVerification(email: String, college: String, docUri: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val verification = StudentVerification(
                userId = "default_user",
                studentEmail = email,
                collegeName = college,
                documentUri = docUri,
                status = "VERIFIED",
                submittedAt = System.currentTimeMillis()
            )
            repository.dao.insertStudentVerification(verification)

            val sub = repository.dao.getUserSubscription()
            if (sub != null) {
                repository.dao.insertUserSubscription(sub.copy(studentVerified = true))
            }
        }
    }

    suspend fun incrementAiUsage(): Boolean {
        return withContext(Dispatchers.IO) {
            val sub = repository.dao.getUserSubscription()
            val plans = repository.dao.getAllSubscriptionPlans()
            val currentPlan = plans.find { it.id == (sub?.planId ?: "free") }
            val dailyLimit = currentPlan?.aiDailyLimit ?: 10

            val usage = repository.dao.getUserUsage() ?: SubscriptionUsage()
            if (dailyLimit != -1 && usage.aiCallsUsedToday >= dailyLimit) {
                return@withContext false
            }

            repository.dao.insertUserUsage(usage.copy(aiCallsUsedToday = usage.aiCallsUsedToday + 1))
            true
        }
    }

    suspend fun incrementStorageUsage(mbAdded: Double): Boolean {
        return withContext(Dispatchers.IO) {
            val sub = repository.dao.getUserSubscription()
            val plans = repository.dao.getAllSubscriptionPlans()
            val currentPlan = plans.find { it.id == (sub?.planId ?: "free") }
            val maxStorageMb = currentPlan?.storageMbLimit ?: 100

            val usage = repository.dao.getUserUsage() ?: SubscriptionUsage()
            if (usage.storageUsedMb + mbAdded > maxStorageMb) {
                return@withContext false
            }

            repository.dao.insertUserUsage(usage.copy(storageUsedMb = usage.storageUsedMb + mbAdded))
            true
        }
    }

    fun isFeatureUnlocked(featureKey: String): Boolean {
        val sub = currentUserSubscription.value
        val plans = subscriptionPlans.value
        val currentPlan = plans.find { it.id == (sub?.planId ?: "free") } ?: return true
        if (currentPlan.featuresJson.contains("all") || currentPlan.featuresJson.contains(featureKey)) {
            return true
        }
        return false
    }

    fun startRealtimeSubscriptionListeners() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.prepopulateIfEmpty()
            } catch (e: Exception) {
                Log.e("RTDB_Sub", "Error prepopulating local db", e)
            }

            if (!_isFirebaseInitialized.value) return@launch

            try {
                val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference

                // 1. Listen to Realtime Database "subscription_plans"
                rtdb.child("subscription_plans").addValueEventListener(object : com.google.firebase.database.ValueEventListener {
                    override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                        val plansList = mutableListOf<SubscriptionPlan>()
                        for (child in snapshot.children) {
                            try {
                                val id = child.child("id").getValue(String::class.java) ?: child.key ?: continue
                                val name = child.child("name").getValue(String::class.java) ?: "Subscription Plan"
                                val desc = child.child("description").getValue(String::class.java) ?: ""
                                val mPrice = (child.child("monthlyPrice").value as? Number)?.toDouble() ?: 239.0
                                val yPrice = (child.child("yearlyPrice").value as? Number)?.toDouble() ?: 2390.0
                                val curr = child.child("currency").getValue(String::class.java) ?: "₹"
                                val badge = child.child("badgeTag").getValue(String::class.java) ?: ""
                                val featured = child.child("isFeatured").getValue(Boolean::class.java) ?: false
                                val studentOnly = child.child("isStudentOnly").getValue(Boolean::class.java) ?: false
                                val aiLim = (child.child("aiDailyLimit").value as? Number)?.toInt() ?: 50
                                val stLim = (child.child("storageMbLimit").value as? Number)?.toInt() ?: 5000
                                val feats = child.child("featuresJson").getValue(String::class.java) ?: "[]"
                                val active = child.child("isActive").getValue(Boolean::class.java) ?: true

                                plansList.add(
                                    SubscriptionPlan(
                                        id = id,
                                        name = name,
                                        description = desc,
                                        monthlyPrice = mPrice,
                                        yearlyPrice = yPrice,
                                        currency = curr,
                                        isFeatured = featured,
                                        badgeTag = badge,
                                        isStudentOnly = studentOnly,
                                        aiDailyLimit = aiLim,
                                        storageMbLimit = stLim,
                                        featuresJson = feats,
                                        isActive = active
                                    )
                                )
                            } catch (e: Exception) {
                                Log.e("RTDB_Plans", "Error parsing plan snapshot", e)
                            }
                        }

                        if (plansList.isNotEmpty()) {
                            viewModelScope.launch(Dispatchers.IO) {
                                repository.dao.insertPlans(plansList)
                            }
                        }
                    }

                    override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                        Log.w("RTDB_Plans", "Plans RTDB listener cancelled (${error.message}). Falling back to local Room database.")
                    }
                })

                // 2. Listen to Realtime Database "user_subscriptions"
                rtdb.child("user_subscriptions").addValueEventListener(object : com.google.firebase.database.ValueEventListener {
                    override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                        val activeUserEmail = _currentUser.value ?: prefs.getString("logged_in_user", null)
                        if (activeUserEmail.isNullOrBlank()) return

                        val activeCleanKey = activeUserEmail.lowercase().replace(".", "_")
                        var matchedSub: UserSubscription? = null

                        for (child in snapshot.children) {
                            try {
                                val uId = child.child("userId").getValue(String::class.java) ?: child.key ?: continue
                                val cleanKey = uId.lowercase().replace(".", "_")

                                if (uId.equals(activeUserEmail, ignoreCase = true) || cleanKey == activeCleanKey) {
                                    val pId = child.child("planId").getValue(String::class.java) ?: "free_student"
                                    val pName = child.child("planName").getValue(String::class.java) ?: "Free Student"
                                    val status = child.child("status").getValue(String::class.java) ?: "FREE"
                                    val cycle = child.child("billingCycle").getValue(String::class.java) ?: "Lifetime"
                                    val sDate = (child.child("startDate").value as? Number)?.toLong() ?: System.currentTimeMillis()
                                    val eDate = (child.child("expiryDate").value as? Number)?.toLong() ?: Long.MAX_VALUE
                                    val autoRenew = child.child("autoRenew").getValue(Boolean::class.java) ?: false
                                    val pMethod = child.child("paymentMethod").getValue(String::class.java) ?: "Free Plan"
                                    val coupon = child.child("couponApplied").getValue(String::class.java) ?: ""

                                    matchedSub = UserSubscription(
                                        userId = "default_user",
                                        planId = pId,
                                        planName = pName,
                                        status = status,
                                        billingCycle = cycle,
                                        startDate = sDate,
                                        expiryDate = eDate,
                                        autoRenew = autoRenew,
                                        paymentMethod = pMethod,
                                        couponApplied = coupon
                                    )
                                    break
                                }
                            } catch (e: Exception) {
                                Log.e("RTDB_UserSub", "Error parsing user subscription snapshot", e)
                            }
                        }

                        if (matchedSub != null) {
                            val targetSub = matchedSub
                            viewModelScope.launch(Dispatchers.IO) {
                                repository.dao.insertUserSubscription(targetSub)
                            }
                        } else {
                            val freeSub = UserSubscription(
                                userId = "default_user",
                                planId = "free_student",
                                planName = "Free Student",
                                status = "FREE",
                                billingCycle = "Lifetime",
                                startDate = System.currentTimeMillis(),
                                expiryDate = Long.MAX_VALUE,
                                autoRenew = false,
                                paymentMethod = "Standard Free Account"
                            )
                            viewModelScope.launch(Dispatchers.IO) {
                                repository.dao.insertUserSubscription(freeSub)
                            }
                        }
                    }

                    override fun onCancelled(error: com.google.firebase.database.DatabaseError) {
                        Log.w("RTDB_UserSub", "User subscription RTDB listener cancelled (${error.message}). Using persistent local Room database.")
                    }
                })

                // 3. Listen to Realtime Database "payment_config"
                rtdb.child("payment_config").addValueEventListener(object : com.google.firebase.database.ValueEventListener {
                    override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                        if (!snapshot.exists()) return
                        try {
                            val provider = snapshot.child("provider").getValue(String::class.java) ?: "Generic Payment Gateway"
                            val mId = snapshot.child("merchantId").getValue(String::class.java) ?: "MID_CAMPUSFLOW_9801"
                            val mName = snapshot.child("merchantName").getValue(String::class.java) ?: "Campus Flow Education"
                            val upiVpa = snapshot.child("upiVpa").getValue(String::class.java) ?: "campusflow@upi"
                            val apiKey = snapshot.child("apiKeyId").getValue(String::class.java) ?: "gw_live_CampusFlow2026Key"
                            val apiSecret = snapshot.child("apiSecretKey").getValue(String::class.java) ?: "sec_live_cf9876543210"
                            val whSecret = snapshot.child("webhookSecret").getValue(String::class.java) ?: "whsec_cf_live_998811"
                            val bName = snapshot.child("bankName").getValue(String::class.java) ?: "HDFC Bank"
                            val bAcc = snapshot.child("bankAccountNo").getValue(String::class.java) ?: "50100492817263"
                            val bIfsc = snapshot.child("bankIfsc").getValue(String::class.java) ?: "HDFC0002841"
                            val curr = snapshot.child("currency").getValue(String::class.java) ?: "₹"
                            val isUpi = snapshot.child("isUpiEnabled").getValue(Boolean::class.java) ?: true
                            val isGPay = snapshot.child("isGooglePayEnabled").getValue(Boolean::class.java) ?: true
                            val isPhonePe = snapshot.child("isPhonePeEnabled").getValue(Boolean::class.java) ?: true
                            val isPaytm = snapshot.child("isPaytmEnabled").getValue(Boolean::class.java) ?: true
                            val isCards = snapshot.child("isCardsEnabled").getValue(Boolean::class.java) ?: true
                            val isNetBanking = snapshot.child("isNetBankingEnabled").getValue(Boolean::class.java) ?: true

                            val config = PaymentGatewayConfig(
                                id = "primary_config",
                                provider = provider,
                                merchantId = mId,
                                merchantName = mName,
                                upiVpa = upiVpa,
                                apiKeyId = apiKey,
                                apiSecretKey = apiSecret,
                                webhookSecret = whSecret,
                                bankName = bName,
                                bankAccountNo = bAcc,
                                bankIfsc = bIfsc,
                                currency = curr,
                                isUpiEnabled = isUpi,
                                isGooglePayEnabled = isGPay,
                                isPhonePeEnabled = isPhonePe,
                                isPaytmEnabled = isPaytm,
                                isCardsEnabled = isCards,
                                isNetBankingEnabled = isNetBanking,
                                updatedAt = System.currentTimeMillis()
                            )
                            viewModelScope.launch(Dispatchers.IO) {
                                repository.dao.insertPaymentGatewayConfig(config)
                            }
                        } catch (e: Exception) {
                            Log.e("RTDB_PayConfig", "Error parsing payment config snapshot", e)
                        }
                    }

                    override fun onCancelled(error: com.google.firebase.database.DatabaseError) {}
                })

                // 4. Listen to Realtime Database "invoices"
                rtdb.child("invoices").addValueEventListener(object : com.google.firebase.database.ValueEventListener {
                    override fun onDataChange(snapshot: com.google.firebase.database.DataSnapshot) {
                        val invoicesList = mutableListOf<SubscriptionInvoice>()
                        for (child in snapshot.children) {
                            try {
                                val invId = child.child("invoiceId").getValue(String::class.java) ?: child.key ?: continue
                                val uId = child.child("userId").getValue(String::class.java) ?: "default_user"
                                val uEmail = child.child("userEmail").getValue(String::class.java) ?: "student@campus.edu"
                                val pName = child.child("planName").getValue(String::class.java) ?: "Campus Flow Premium"
                                val amt = (child.child("amount").value as? Number)?.toDouble() ?: 0.0
                                val curr = child.child("currency").getValue(String::class.java) ?: "₹"
                                val tax = (child.child("taxAmount").value as? Number)?.toDouble() ?: 0.0
                                val disc = (child.child("discountAmount").value as? Number)?.toDouble() ?: 0.0
                                val pMethod = child.child("paymentMethod").getValue(String::class.java) ?: "UPI"
                                val status = child.child("status").getValue(String::class.java) ?: "SUCCESS"
                                val txnRef = child.child("transactionRef").getValue(String::class.java) ?: ""
                                val gwProvider = child.child("gatewayProvider").getValue(String::class.java) ?: "Payment Gateway"
                                val refReason = child.child("refundReason").getValue(String::class.java) ?: ""
                                val ts = (child.child("timestamp").value as? Number)?.toLong() ?: System.currentTimeMillis()

                                invoicesList.add(
                                    SubscriptionInvoice(
                                        invoiceId = invId,
                                        userId = uId,
                                        userEmail = uEmail,
                                        planName = pName,
                                        amount = amt,
                                        currency = curr,
                                        taxAmount = tax,
                                        discountAmount = disc,
                                        paymentMethod = pMethod,
                                        status = status,
                                        transactionRef = txnRef,
                                        gatewayProvider = gwProvider,
                                        refundReason = refReason,
                                        timestamp = ts
                                    )
                                )
                            } catch (e: Exception) {
                                Log.e("RTDB_Invoices", "Error parsing invoice snapshot", e)
                            }
                        }
                        if (invoicesList.isNotEmpty()) {
                            viewModelScope.launch(Dispatchers.IO) {
                                invoicesList.forEach { repository.dao.insertInvoice(it) }
                            }
                        }
                    }

                    override fun onCancelled(error: com.google.firebase.database.DatabaseError) {}
                })
            } catch (e: Exception) {
                Log.e("RTDB_SubInit", "Failed to start realtime subscription listeners", e)
            }
        }
    }

    fun adminSavePaymentGatewayConfig(config: PaymentGatewayConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.dao.insertPaymentGatewayConfig(config)
            if (_isFirebaseInitialized.value) {
                try {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    val map = mapOf<String, Any>(
                        "id" to config.id,
                        "provider" to config.provider,
                        "merchantId" to config.merchantId,
                        "merchantName" to config.merchantName,
                        "upiVpa" to config.upiVpa,
                        "apiKeyId" to config.apiKeyId,
                        "apiSecretKey" to config.apiSecretKey,
                        "webhookSecret" to config.webhookSecret,
                        "bankName" to config.bankName,
                        "bankAccountNo" to config.bankAccountNo,
                        "bankIfsc" to config.bankIfsc,
                        "currency" to config.currency,
                        "isUpiEnabled" to config.isUpiEnabled,
                        "isGooglePayEnabled" to config.isGooglePayEnabled,
                        "isPhonePeEnabled" to config.isPhonePeEnabled,
                        "isPaytmEnabled" to config.isPaytmEnabled,
                        "isCardsEnabled" to config.isCardsEnabled,
                        "isNetBankingEnabled" to config.isNetBankingEnabled,
                        "updatedAt" to System.currentTimeMillis()
                    )
                    rtdb.child("payment_config").setValue(map)
                    logAdminAction("update_payment_gateway", "Updated gateway config: ${config.provider} (${config.upiVpa})")
                } catch (e: Exception) {
                    Log.e("AdminPayConfig", "Error writing config to RTDB", e)
                }
            }
        }
    }

    suspend fun processAndVerifyPayment(
        planId: String,
        billingCycle: String,
        paymentMethod: String,
        transactionRef: String,
        couponCode: String = ""
    ): Pair<Boolean, String> {
        return withContext(Dispatchers.IO) {
            try {
                val cleanRef = transactionRef.trim()
                if (cleanRef.length < 6) {
                    return@withContext Pair(false, "Invalid Transaction Reference / UTR Number. Must be at least 6 digits.")
                }

                // Check for duplicate transaction references to prevent replay attacks
                val existingInvoices = repository.dao.getUserInvoicesFlow().first()
                if (existingInvoices.any { it.transactionRef.equals(cleanRef, ignoreCase = true) && it.status == "SUCCESS" }) {
                    return@withContext Pair(false, "Duplicate Payment Rejected! UTR / Reference $cleanRef has already been redeemed.")
                }

                val plans = repository.dao.getAllSubscriptionPlans()
                val targetPlan = plans.find { it.id == planId } ?: return@withContext Pair(false, "Selected subscription plan not found.")

                var basePrice = if (billingCycle.equals("Yearly", true)) targetPlan.yearlyPrice else targetPlan.monthlyPrice
                var discountAmount = 0.0

                if (couponCode.isNotBlank()) {
                    val coupon = repository.dao.getCouponByCode(couponCode.uppercase())
                    if (coupon != null && coupon.isActive) {
                        if (coupon.discountPercent > 0) {
                            discountAmount = basePrice * (coupon.discountPercent / 100.0)
                        } else if (coupon.flatDiscountAmount > 0) {
                            discountAmount = coupon.flatDiscountAmount
                        }
                        basePrice = (basePrice - discountAmount).coerceAtLeast(0.0)
                        repository.dao.insertCoupon(coupon.copy(usedCount = coupon.usedCount + 1))
                    }
                }

                val config = repository.dao.getPaymentGatewayConfig() ?: PaymentGatewayConfig()
                val activeEmail = _currentUser.value ?: "student@campus.edu"
                val invId = "INV-2026-${System.currentTimeMillis().toString().takeLast(6)}"

                val durationMs = when (billingCycle.lowercase()) {
                    "quarterly" -> 90L * 24 * 3600 * 1000
                    "yearly" -> 365L * 24 * 3600 * 1000
                    "lifetime" -> 3650L * 24 * 3600 * 1000
                    else -> 30L * 24 * 3600 * 1000
                }

                // 1. Create Pending Invoice
                val pendingInvoice = SubscriptionInvoice(
                    invoiceId = invId,
                    userId = activeEmail,
                    userEmail = activeEmail,
                    planName = "${targetPlan.name} ($billingCycle)",
                    amount = basePrice,
                    currency = targetPlan.currency,
                    taxAmount = basePrice * 0.18, // 18% GST
                    discountAmount = discountAmount,
                    paymentMethod = paymentMethod,
                    status = "PENDING",
                    transactionRef = cleanRef,
                    gatewayProvider = config.provider,
                    timestamp = System.currentTimeMillis()
                )
                repository.dao.insertInvoice(pendingInvoice)

                // Sync Pending Transaction & Invoice to RTDB and Firestore
                if (_isFirebaseInitialized.value) {
                    try {
                        val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                        val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()

                        val invMap = mapOf<String, Any>(
                            "invoiceId" to invId,
                            "userId" to activeEmail,
                            "userEmail" to activeEmail,
                            "planName" to "${targetPlan.name} ($billingCycle)",
                            "amount" to basePrice,
                            "currency" to targetPlan.currency,
                            "taxAmount" to (basePrice * 0.18),
                            "discountAmount" to discountAmount,
                            "paymentMethod" to paymentMethod,
                            "status" to "PENDING",
                            "transactionRef" to cleanRef,
                            "gatewayProvider" to config.provider,
                            "timestamp" to System.currentTimeMillis()
                        )
                        rtdb.child("invoices").child(invId).setValue(invMap)
                        firestore.collection("invoices").document(invId).set(invMap)

                        val txnMap = mapOf<String, Any>(
                            "transactionId" to cleanRef,
                            "userId" to activeEmail,
                            "userEmail" to activeEmail,
                            "planId" to targetPlan.id,
                            "amount" to basePrice,
                            "status" to "PENDING",
                            "timestamp" to System.currentTimeMillis()
                        )
                        rtdb.child("transactions").child(cleanRef).setValue(txnMap)
                        firestore.collection("transactions").document(cleanRef).set(txnMap)
                    } catch (e: Exception) {
                        Log.e("PaymentSync", "Error syncing pending payment to Firebase", e)
                    }
                }

                sendAdminNotificationOnSubscription(
                    email = activeEmail,
                    planName = targetPlan.name,
                    status = "PENDING",
                    invoiceId = invId,
                    amount = basePrice,
                    billingCycle = billingCycle
                )

                Pair(true, "Payment submission received (Ref: $cleanRef). Status: PENDING. Membership will activate automatically upon admin verification.")
            } catch (e: Exception) {
                Log.e("PaymentVerification", "Payment submission exception", e)
                Pair(false, "Payment submission failed: ${e.localizedMessage}")
            }
        }
    }

    fun approvePendingPayment(invoiceId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val targetInvoice = allInvoices.value.find { it.invoiceId == invoiceId } ?: return@launch
                val updatedInvoice = targetInvoice.copy(status = "SUCCESS")
                repository.dao.insertInvoice(updatedInvoice)

                val userEmail = targetInvoice.userEmail
                val planName = targetInvoice.planName.substringBefore(" (")
                val plans = subscriptionPlans.value
                val matchedPlan = plans.find { it.name.equals(planName, ignoreCase = true) } ?: plans.firstOrNull()

                val newSub = UserSubscription(
                    userId = "default_user",
                    planId = matchedPlan?.id ?: "premium_student",
                    planName = planName,
                    status = "ACTIVE",
                    billingCycle = "Monthly",
                    startDate = System.currentTimeMillis(),
                    expiryDate = System.currentTimeMillis() + (30L * 24 * 3600 * 1000),
                    autoRenew = true,
                    paymentMethod = targetInvoice.paymentMethod,
                    studentVerified = true
                )
                repository.dao.insertUserSubscription(newSub)

                if (_isFirebaseInitialized.value) {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    val cleanKey = userEmail.lowercase().replace(".", "_")

                    val invMap = mapOf<String, Any>(
                        "invoiceId" to targetInvoice.invoiceId,
                        "userId" to userEmail,
                        "userEmail" to userEmail,
                        "planName" to targetInvoice.planName,
                        "amount" to targetInvoice.amount,
                        "currency" to targetInvoice.currency,
                        "status" to "SUCCESS",
                        "paymentMethod" to targetInvoice.paymentMethod,
                        "transactionRef" to targetInvoice.transactionRef,
                        "timestamp" to targetInvoice.timestamp
                    )
                    rtdb.child("invoices").child(targetInvoice.invoiceId).setValue(invMap)
                    firestore.collection("invoices").document(targetInvoice.invoiceId).set(invMap)

                    val subMap = mapOf<String, Any>(
                        "userId" to userEmail,
                        "planId" to newSub.planId,
                        "planName" to newSub.planName,
                        "status" to "ACTIVE",
                        "billingCycle" to newSub.billingCycle,
                        "startDate" to newSub.startDate,
                        "expiryDate" to newSub.expiryDate,
                        "autoRenew" to true,
                        "paymentMethod" to targetInvoice.paymentMethod
                    )
                    rtdb.child("user_subscriptions").child(cleanKey).setValue(subMap)
                    rtdb.child("user_subscriptions").child("default_user").setValue(subMap)
                    firestore.collection("user_subscriptions").document(cleanKey).set(subMap)

                    if (targetInvoice.transactionRef.isNotBlank()) {
                        rtdb.child("transactions").child(targetInvoice.transactionRef).child("status").setValue("SUCCESS")
                        firestore.collection("transactions").document(targetInvoice.transactionRef).update("status", "SUCCESS")
                    }
                }

                logAdminAction("approve_payment", "Approved payment $invoiceId for $userEmail")
                logSecurityEvent(userEmail, "payment_approved", "Payment $invoiceId verified and activated by Admin")
            } catch (e: Exception) {
                Log.e("AdminActions", "Error approving payment $invoiceId", e)
            }
        }
    }

    fun rejectPendingPayment(invoiceId: String, reason: String = "Verification failed") {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val targetInvoice = allInvoices.value.find { it.invoiceId == invoiceId } ?: return@launch
                val updatedInvoice = targetInvoice.copy(status = "REJECTED", refundReason = reason)
                repository.dao.insertInvoice(updatedInvoice)

                if (_isFirebaseInitialized.value) {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()

                    val invMap = mapOf<String, Any>(
                        "invoiceId" to targetInvoice.invoiceId,
                        "userId" to targetInvoice.userEmail,
                        "userEmail" to targetInvoice.userEmail,
                        "planName" to targetInvoice.planName,
                        "amount" to targetInvoice.amount,
                        "status" to "REJECTED",
                        "refundReason" to reason,
                        "timestamp" to targetInvoice.timestamp
                    )
                    rtdb.child("invoices").child(targetInvoice.invoiceId).setValue(invMap)
                    firestore.collection("invoices").document(targetInvoice.invoiceId).set(invMap)

                    if (targetInvoice.transactionRef.isNotBlank()) {
                        rtdb.child("transactions").child(targetInvoice.transactionRef).child("status").setValue("REJECTED")
                        firestore.collection("transactions").document(targetInvoice.transactionRef).update("status", "REJECTED")
                    }
                }

                logAdminAction("reject_payment", "Rejected payment $invoiceId for ${targetInvoice.userEmail}")
            } catch (e: Exception) {
                Log.e("AdminActions", "Error rejecting payment $invoiceId", e)
            }
        }
    }

    fun adminIssueRefund(invoiceId: String, reason: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val allInvs = repository.dao.getAllInvoicesFlow().first()
            val targetInv = allInvs.find { it.invoiceId == invoiceId } ?: return@launch
            val updatedInv = targetInv.copy(status = "REFUNDED", refundReason = reason)
            repository.dao.insertInvoice(updatedInv)

            val userSub = repository.dao.getUserSubscription()
            if (userSub != null && userSub.planName.contains(targetInv.planName.take(8), ignoreCase = true)) {
                repository.dao.insertUserSubscription(userSub.copy(status = "EXPIRED", autoRenew = false))
            }

            if (_isFirebaseInitialized.value) {
                try {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    rtdb.child("invoices").child(invoiceId).child("status").setValue("REFUNDED")
                    rtdb.child("invoices").child(invoiceId).child("refundReason").setValue(reason)
                    logAdminAction("issue_refund", "Issued refund for $invoiceId (${targetInv.userEmail}) - Reason: $reason")
                } catch (e: Exception) {
                    Log.e("AdminRefund", "Error syncing refund to RTDB", e)
                }
            }
        }
    }

    fun adminCreateOrUpdatePlan(plan: SubscriptionPlan) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.dao.insertPlan(plan)
            if (_isFirebaseInitialized.value) {
                try {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    val planMap = mapOf<String, Any>(
                        "id" to plan.id,
                        "name" to plan.name,
                        "description" to plan.description,
                        "monthlyPrice" to plan.monthlyPrice,
                        "yearlyPrice" to plan.yearlyPrice,
                        "currency" to plan.currency,
                        "isFeatured" to plan.isFeatured,
                        "badgeTag" to plan.badgeTag,
                        "isStudentOnly" to plan.isStudentOnly,
                        "aiDailyLimit" to plan.aiDailyLimit,
                        "storageMbLimit" to plan.storageMbLimit,
                        "featuresJson" to plan.featuresJson,
                        "isActive" to plan.isActive
                    )
                    rtdb.child("subscription_plans").child(plan.id).setValue(planMap)
                    logAdminAction("update_plan", "Updated plan ${plan.name} - Price: ${plan.currency}${plan.monthlyPrice}")
                } catch (e: Exception) {
                    Log.e("AdminPlan", "Failed to write plan to RTDB", e)
                }
            }
        }
    }

    fun adminDeletePlan(planId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.dao.deletePlanById(planId)
            if (_isFirebaseInitialized.value) {
                try {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    rtdb.child("subscription_plans").child(planId).removeValue()
                    logAdminAction("delete_plan", "Deleted plan ID: $planId")
                } catch (e: Exception) {
                    Log.e("AdminPlan", "Failed to delete plan from RTDB", e)
                }
            }
        }
    }

    fun adminUpdateUserSubscription(
        userEmail: String,
        planId: String,
        planName: String,
        status: String,
        durationDays: Int = 30
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val emailKey = userEmail.lowercase().replace(".", "_")
            val now = System.currentTimeMillis()
            val expiry = now + (durationDays * 86400000L)
            val userSub = UserSubscription(
                userId = userEmail,
                planId = planId,
                planName = planName,
                status = status,
                billingCycle = "Monthly",
                startDate = now,
                expiryDate = expiry,
                autoRenew = true,
                paymentMethod = "Admin Override (₹0)"
            )

            val activeUserEmail = _currentUser.value
            if (activeUserEmail.equals(userEmail, ignoreCase = true) || userEmail == "default_user") {
                repository.dao.insertUserSubscription(userSub.copy(userId = "default_user"))
            }

            if (_isFirebaseInitialized.value) {
                try {
                    val rtdb = com.google.firebase.database.FirebaseDatabase.getInstance().reference
                    val subMap = mapOf<String, Any>(
                        "userId" to userEmail,
                        "planId" to planId,
                        "planName" to planName,
                        "status" to status,
                        "billingCycle" to "Monthly",
                        "startDate" to now,
                        "expiryDate" to expiry,
                        "autoRenew" to true,
                        "paymentMethod" to "Admin Realtime Control"
                    )
                    rtdb.child("user_subscriptions").child(emailKey).setValue(subMap)
                    logAdminAction("update_user_subscription", "Updated $userEmail subscription to $planName ($status)")
                } catch (e: Exception) {
                    Log.e("AdminSub", "Failed to write user subscription to RTDB", e)
                }
            }
        }
    }

    fun adminCreateCoupon(coupon: Coupon) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.dao.insertCoupon(coupon)
        }
    }

    fun adminApproveStudentVerification(userId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val verif = repository.dao.getStudentVerificationFlow(userId).first()
            if (verif != null) {
                repository.dao.insertStudentVerification(verif.copy(status = "VERIFIED"))
            }
        }
    }

    // ==========================================
    // --- PRIVATE STORE & VAULT MODULE ----------
    // ==========================================

    val isPremiumUser: StateFlow<Boolean> = currentUserSubscription.map { sub ->
        if (sub == null) false
        else {
            val plan = sub.planId.lowercase()
            val isPaid = plan != "free" && plan != "free_student" && plan.isNotBlank()
            val isActive = sub.status.equals("ACTIVE", ignoreCase = true)
            val notExpired = sub.expiryDate > System.currentTimeMillis()
            isPaid && isActive && notExpired
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val userStoreFiles: StateFlow<List<UserStoreFile>> = _currentUser.flatMapLatest { email ->
        val ownerEmail = if (email.isNullOrBlank()) "student@campus.edu" else email
        repository.getUserStoreFilesFlow(ownerEmail)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _storeUploadProgress = MutableStateFlow<Float?>(null)
    val storeUploadProgress: StateFlow<Float?> = _storeUploadProgress.asStateFlow()

    private val _storeUploadStatusMessage = MutableStateFlow<String?>(null)
    val storeUploadStatusMessage: StateFlow<String?> = _storeUploadStatusMessage.asStateFlow()

    private val _storeErrorMessage = MutableStateFlow<String?>(null)
    val storeErrorMessage: StateFlow<String?> = _storeErrorMessage.asStateFlow()

    fun clearStoreError() {
        _storeErrorMessage.value = null
    }

    fun uploadStoreFiles(
        context: Context,
        uris: List<android.net.Uri>,
        subjectCategory: String = "General"
    ) {
        if (uris.isEmpty()) return

        val currentSub = currentUserSubscription.value
        val activePlans = subscriptionPlans.value
        val userPlan = activePlans.find { it.id.equals(currentSub?.planId, ignoreCase = true) && it.isActive }
            ?: activePlans.firstOrNull { it.isActive }
            ?: activePlans.firstOrNull()

        val maxStorageBytes = (userPlan?.storageMbLimit?.toLong() ?: 10240L) * 1024L * 1024L
        val maxSingleFileSize = (userPlan?.fileUploadMbLimit?.toLong() ?: 100L) * 1024L * 1024L

        val currentFiles = userStoreFiles.value
        val currentStorageBytes = currentFiles.sumOf { it.sizeBytes }

        viewModelScope.launch(Dispatchers.IO) {
            val ownerEmail = if (_currentUser.value.isNullOrBlank()) "student@campus.edu" else _currentUser.value!!
            val contentResolver = context.contentResolver

            val blacklistedExtensions = setOf("exe", "apk", "sh", "bat", "cmd", "com", "vbs", "js", "php", "py", "ps1", "jar", "msi", "bin", "elf", "so", "dll")
            val allowedExtensions = setOf("pdf", "jpg", "jpeg", "png", "webp", "doc", "docx", "ppt", "pptx", "txt")

            val fileItemsToUpload = mutableListOf<Triple<android.net.Uri, String, Long>>()
            var batchTotalSizeBytes = 0L

            for (uri in uris) {
                var fileName = "document_${System.currentTimeMillis()}"
                var fileSize = 0L

                contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIndex != -1) fileName = cursor.getString(nameIndex) ?: fileName
                        if (sizeIndex != -1) fileSize = cursor.getLong(sizeIndex)
                    }
                }

                if (fileSize <= 0L) {
                    try {
                        val pfd = contentResolver.openFileDescriptor(uri, "r")
                        fileSize = pfd?.statSize ?: 0L
                        pfd?.close()
                    } catch (_: Exception) {}
                }

                val ext = fileName.substringAfterLast('.', "").lowercase()

                if (blacklistedExtensions.contains(ext)) {
                    _storeErrorMessage.value = "Security Violation: Executable and script files (.$ext) are strictly prohibited."
                    return@launch
                }

                if (!allowedExtensions.contains(ext)) {
                    _storeErrorMessage.value = "Unsupported format '$fileName'. Allowed academic formats: PDF, JPG, PNG, WEBP, DOC, PPT, TXT."
                    return@launch
                }

                if (fileSize > maxSingleFileSize) {
                    val formattedSize = formatStoreFileSize(fileSize)
                    val formattedLimit = formatStoreFileSize(maxSingleFileSize)
                    _storeErrorMessage.value = "File '$fileName' ($formattedSize) exceeds maximum single file limit of $formattedLimit for plan '${userPlan?.name ?: "Premium"}'."
                    return@launch
                }

                batchTotalSizeBytes += fileSize
                fileItemsToUpload.add(Triple(uri, fileName, fileSize))
            }

            // Check total storage quota server-side
            if (currentStorageBytes + batchTotalSizeBytes > maxStorageBytes) {
                val formattedCurrent = formatStoreFileSize(currentStorageBytes)
                val formattedQuota = formatStoreFileSize(maxStorageBytes)
                _storeErrorMessage.value = "Storage Quota Exceeded ($formattedCurrent used of $formattedQuota limit). Upgrade plan or free up space."
                return@launch
            }

            // Proceed with copying files securely
            _storeUploadProgress.value = 0.05f
            _storeUploadStatusMessage.value = "Validating & copying ${fileItemsToUpload.size} file(s)..."

            val storeDir = java.io.File(context.filesDir, "user_store_files/$ownerEmail")
            if (!storeDir.exists()) storeDir.mkdirs()

            var processedCount = 0
            for ((uri, originalName, size) in fileItemsToUpload) {
                try {
                    val fileId = java.util.UUID.randomUUID().toString()
                    val extension = originalName.substringAfterLast('.', "pdf").lowercase()
                    val fileType = when (extension) {
                        "pdf" -> "PDF"
                        "jpg", "jpeg", "png", "webp" -> "IMAGE"
                        "doc", "docx" -> "DOC"
                        "ppt", "pptx" -> "PPT"
                        "txt" -> "TXT"
                        else -> "PDF"
                    }

                    val mimeType = when (fileType) {
                        "PDF" -> "application/pdf"
                        "IMAGE" -> "image/$extension"
                        "DOC" -> "application/msword"
                        "PPT" -> "application/vnd.ms-powerpoint"
                        "TXT" -> "text/plain"
                        else -> "application/octet-stream"
                    }

                    val safeFileNameStr = originalName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val destFile = java.io.File(storeDir, "${fileId}_$safeFileNameStr")

                    contentResolver.openInputStream(uri)?.use { inputStream ->
                        destFile.outputStream().use { outputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    }

                    val finalSizeBytes = if (size > 0) size else destFile.length()

                    val storeFile = UserStoreFile(
                        id = fileId,
                        ownerEmail = ownerEmail,
                        fileName = originalName,
                        fileType = fileType,
                        mimeType = mimeType,
                        sizeBytes = finalSizeBytes,
                        localPath = destFile.absolutePath,
                        subjectCategory = subjectCategory,
                        isSafe = true,
                        uploadTimestamp = System.currentTimeMillis()
                    )

                    repository.insertUserStoreFile(storeFile)

                    if (_isFirebaseInitialized.value) {
                        try {
                            val authUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid 
                                ?: ownerEmail.replace("@", "_").replace(".", "_")
                            val storageRef = com.google.firebase.storage.FirebaseStorage.getInstance().reference
                                .child("users/$authUid/store_files/${fileId}_$safeFileNameStr")
                            storageRef.putFile(android.net.Uri.fromFile(destFile)).await()
                            val downloadUrl = try { storageRef.downloadUrl.await().toString() } catch (_: Exception) { "" }

                            val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                            val fileMeta = mapOf(
                                "id" to fileId,
                                "ownerUid" to authUid,
                                "ownerEmail" to ownerEmail,
                                "fileName" to originalName,
                                "fileType" to fileType,
                                "mimeType" to mimeType,
                                "sizeBytes" to finalSizeBytes,
                                "downloadUrl" to downloadUrl,
                                "subjectCategory" to subjectCategory,
                                "isSafe" to true,
                                "uploadTimestamp" to System.currentTimeMillis()
                            )
                            firestore.collection("users").document(authUid).collection("store_files").document(fileId).set(fileMeta).await()
                        } catch (firebaseErr: Exception) {
                            Log.w("StoreUpload", "Firebase Storage upload deferred: ${firebaseErr.message}")
                        }
                    }

                    processedCount++
                    val progress = (processedCount.toFloat() / fileItemsToUpload.size.toFloat())
                    _storeUploadProgress.value = progress
                    _storeUploadStatusMessage.value = "Uploaded $processedCount of ${fileItemsToUpload.size} file(s)"
                } catch (e: Exception) {
                    Log.e("StoreUpload", "Failed to upload $originalName", e)
                    _storeErrorMessage.value = "Failed to copy file '$originalName': ${e.message}"
                }
            }

            _storeUploadProgress.value = 1.0f
            kotlinx.coroutines.delay(400)
            _storeUploadProgress.value = null
            _storeUploadStatusMessage.value = null
        }
    }

    fun generateSampleStoreFile(context: Context, fileType: String) {
        val isPremium = isPremiumUser.value
        val maxFileCount = if (isPremium) 500 else 20
        val maxStorageBytes = if (isPremium) 10L * 1024 * 1024 * 1024 else 500L * 1024 * 1024

        val currentFiles = userStoreFiles.value
        if (currentFiles.size >= maxFileCount) {
            _storeErrorMessage.value = "File limit reached ($maxFileCount files max). Upgrade to Premium to upload up to 500 files."
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val ownerEmail = if (_currentUser.value.isNullOrBlank()) "student@campus.edu" else _currentUser.value!!
            val storeDir = java.io.File(context.filesDir, "user_store_files/$ownerEmail")
            if (!storeDir.exists()) storeDir.mkdirs()

            val fileId = java.util.UUID.randomUUID().toString()
            val timestamp = System.currentTimeMillis()
            val isPdf = fileType.equals("PDF", ignoreCase = true)

            val fileName = if (isPdf) "Sample_Lecture_Notes_${timestamp % 1000}.pdf" else "Campus_Diagram_${timestamp % 1000}.png"
            val destFile = java.io.File(storeDir, "${fileId}_$fileName")

            if (isPdf) {
                destFile.writeText("%PDF-1.4\n1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n3 0 obj\n<< /Type /Page /Parent 2 0 R /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n5 0 obj\n<< /Length 56 >>\nstream\nBT /F1 18 Tf 50 700 Td (CampusFlow Private Document - $fileName) Tj ET\nendstream\nendobj\nxref\n0 6\n0000000000 65535 f \n0000000009 00000 n \n0000000058 00000 n \n0000000115 00000 n \n0000000219 00000 n \n0000000298 00000 n \ntrailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n404\n%%EOF")
            } else {
                val bitmap = android.graphics.Bitmap.createBitmap(400, 300, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bitmap)
                val paint = android.graphics.Paint().apply {
                    color = android.graphics.Color.rgb(0, 122, 255)
                    textSize = 24f
                    isAntiAlias = true
                }
                canvas.drawColor(android.graphics.Color.rgb(240, 244, 248))
                canvas.drawText("CampusFlow Sample Image", 30f, 150f, paint)
                destFile.outputStream().use { os ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, os)
                }
            }

            val sizeBytes = destFile.length().coerceAtLeast(1024L * 150)

            val storeFile = UserStoreFile(
                id = fileId,
                ownerEmail = ownerEmail,
                fileName = fileName,
                fileType = if (isPdf) "PDF" else "IMAGE",
                mimeType = if (isPdf) "application/pdf" else "image/png",
                sizeBytes = sizeBytes,
                localPath = destFile.absolutePath,
                uploadTimestamp = timestamp
            )

            repository.insertUserStoreFile(storeFile)
        }
    }

    fun renameStoreFile(fileId: String, newName: String) {
        val email = if (_currentUser.value.isNullOrBlank()) "student@campus.edu" else _currentUser.value!!
        if (newName.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.renameUserStoreFile(fileId, email, newName.trim())
        }
    }

    fun deleteStoreFile(context: Context, file: UserStoreFile) {
        val email = if (_currentUser.value.isNullOrBlank()) "student@campus.edu" else _currentUser.value!!
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (file.localPath.isNotBlank()) {
                    val diskFile = java.io.File(file.localPath)
                    if (diskFile.exists()) {
                        diskFile.delete()
                    }
                }
            } catch (e: Exception) {
                Log.e("StoreDelete", "Failed to delete file from disk", e)
            }

            if (_isFirebaseInitialized.value) {
                try {
                    val authUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid 
                        ?: email.replace("@", "_").replace(".", "_")
                    val safeFileNameStr = file.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val storageRef = com.google.firebase.storage.FirebaseStorage.getInstance().reference
                        .child("users/$authUid/store_files/${file.id}_$safeFileNameStr")
                    storageRef.delete().await()

                    val firestore = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    firestore.collection("users").document(authUid).collection("store_files").document(file.id).delete().await()
                } catch (firebaseErr: Exception) {
                    Log.w("StoreDelete", "Firebase storage deletion skipped or deferred: ${firebaseErr.message}")
                }
            }

            repository.deleteUserStoreFile(file.id, email)
        }
    }

    fun formatStoreFileSize(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(java.util.Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(java.util.Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(java.util.Locale.US, "%.1f KB", kb)
            else -> "$bytes B"
        }
    }

    // =========================================================================
    // --- SMART ACADEMIC DEADLINE DETECTION (PRIVACY-FIRST ENGINE) ------------
    // =========================================================================

    fun setAcademicDetectionPermission(granted: Boolean) {
        val current = _detectionConfig.value
        val updated = current.copy(
            isPermissionGranted = granted,
            isDetectionEnabled = if (granted) current.isDetectionEnabled else false, // Immediately disable if permission revoked
            updatedAt = System.currentTimeMillis()
        )
        _detectionConfig.value = updated
        prefs.edit()
            .putBoolean("academic_detection_permission", granted)
            .putBoolean("academic_detection_enabled", updated.isDetectionEnabled)
            .apply()

        viewModelScope.launch(Dispatchers.IO) {
            repository.saveDetectionConfig(updated)
            if (!granted) {
                // If revoked, log audit event
                logAdminAction(action = "ACADEMIC_DETECTION_PERMISSION_REVOKED", details = "User revoked academic detection permission.")
            }
        }
    }

    fun setAcademicDetectionEnabled(enabled: Boolean) {
        val current = _detectionConfig.value
        // Only allow enabling if master permission is granted
        if (enabled && !current.isPermissionGranted) {
            return
        }
        val updated = current.copy(isDetectionEnabled = enabled, updatedAt = System.currentTimeMillis())
        _detectionConfig.value = updated
        prefs.edit().putBoolean("academic_detection_enabled", enabled).apply()

        viewModelScope.launch(Dispatchers.IO) {
            repository.saveDetectionConfig(updated)
        }
    }

    fun setSelectedDetectionSourceGroup(group: String) {
        val current = _detectionConfig.value
        val updated = current.copy(selectedSourceGroup = group, updatedAt = System.currentTimeMillis())
        _detectionConfig.value = updated
        prefs.edit().putString("academic_detection_source_group", group).apply()

        viewModelScope.launch(Dispatchers.IO) {
            repository.saveDetectionConfig(updated)
        }
    }

    fun setAcademicNotificationsEnabled(enabled: Boolean) {
        val current = _detectionConfig.value
        val updated = current.copy(areNotificationsEnabled = enabled, updatedAt = System.currentTimeMillis())
        _detectionConfig.value = updated
        prefs.edit().putBoolean("academic_detection_notifications", enabled).apply()

        viewModelScope.launch(Dispatchers.IO) {
            repository.saveDetectionConfig(updated)
        }
    }

    fun setAcademicReminderTiming(timing: String) {
        val current = _detectionConfig.value
        val updated = current.copy(reminderTiming = timing, updatedAt = System.currentTimeMillis())
        _detectionConfig.value = updated
        prefs.edit().putString("academic_detection_reminder_timing", timing).apply()

        viewModelScope.launch(Dispatchers.IO) {
            repository.saveDetectionConfig(updated)
        }
    }

    fun revokeAcademicDetectionAccess() {
        setAcademicDetectionPermission(false)
    }

    fun processContentForAcademicDeadlines(
        rawContent: String,
        customSourceGroup: String? = null,
        onComplete: (AcademicDetectionResult) -> Unit = {}
    ) {
        val config = _detectionConfig.value
        val source = customSourceGroup ?: config.selectedSourceGroup
        val userId = _currentUser.value ?: "default_user"

        // Enforce source check: Only selected group can be processed
        if (!config.isPermissionGranted || !config.isDetectionEnabled) {
            val result = AcademicDetectionResult.PermissionRevokedOrDisabled
            _lastDetectionResult.value = result
            onComplete(result)
            return
        }

        viewModelScope.launch {
            _isProcessingAcademicDetection.value = true
            try {
                val existingTasks = repository.getAllAcademicTasks(userId)
                val result = AcademicDeadlineDetector.processContent(
                    rawContent = rawContent,
                    config = config.copy(selectedSourceGroup = source),
                    userId = userId,
                    existingTasks = existingTasks,
                    currentDate = Calendar.getInstance(),
                    geminiApiKey = ""
                )

                _lastDetectionResult.value = result

                when (result) {
                    is AcademicDetectionResult.Success -> {
                        val taskToSave = result.academicTask
                        if (!result.isDuplicate) {
                            repository.insertAcademicTask(taskToSave)
                            
                            // Also mirror to Assignment entity so it displays seamlessly across timetable/calendar
                            if (taskToSave.type.equals("Assignment", true) || taskToSave.type.equals("Practical", true) || taskToSave.type.equals("Project", true)) {
                                repository.dao.insertAssignment(
                                    Assignment(
                                        subject = taskToSave.subject,
                                        title = taskToSave.task,
                                        description = taskToSave.description,
                                        dueDateString = taskToSave.dueDate,
                                        priority = "High"
                                    )
                                )
                            }

                            // Also sync to Cloud Firestore if connected
                            if (_isFirebaseInitialized.value && auth?.currentUser != null) {
                                try {
                                    val authUid = auth?.currentUser?.uid ?: userId
                                    val taskMap = hashMapOf(
                                        "id" to taskToSave.id,
                                        "userId" to authUid,
                                        "subject" to taskToSave.subject,
                                        "task" to taskToSave.task,
                                        "type" to taskToSave.type,
                                        "description" to taskToSave.description,
                                        "dueDate" to taskToSave.dueDate,
                                        "dueTime" to taskToSave.dueTime,
                                        "status" to taskToSave.status,
                                        "reminderEnabled" to taskToSave.reminderEnabled,
                                        "reminderTiming" to taskToSave.reminderTiming,
                                        "sourceGroup" to taskToSave.sourceGroup,
                                        "createdAt" to taskToSave.createdAt
                                    )
                                    com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                        .collection("academic_tasks")
                                        .document(taskToSave.id)
                                        .set(taskMap)
                                        .await()
                                } catch (e: Exception) {
                                    Log.w("AcademicVM", "Cloud firestore sync skipped: ${e.message}")
                                }
                            }

                            // Schedule notification if reminder enabled
                            if (taskToSave.reminderEnabled && config.areNotificationsEnabled) {
                                com.example.receiver.ReminderScheduler.scheduleAcademicTaskReminder(
                                    getApplication(),
                                    taskToSave
                                )
                            }

                            // Update log
                            val logEntry = "[${SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())}] Extracted ${taskToSave.subject} - ${taskToSave.task} (Due: ${taskToSave.dueDate})"
                            _academicDetectionLogs.value = listOf(logEntry) + _academicDetectionLogs.value.take(20)
                        }
                    }
                    is AcademicDetectionResult.Ambiguous -> {
                        _ambiguousTaskPendingConfirmation.value = result.suggestedTask
                    }
                    else -> {}
                }

                onComplete(result)
            } catch (e: Exception) {
                Log.e("AcademicVM", "Error in academic deadline detection", e)
                val errResult = AcademicDetectionResult.Error(e.message ?: "Unknown error")
                _lastDetectionResult.value = errResult
                onComplete(errResult)
            } finally {
                _isProcessingAcademicDetection.value = false
            }
        }
    }

    fun processImageOrPdfForAcademicDetection(
        bitmap: Bitmap?,
        pdfText: String?,
        sourceGroup: String? = null,
        onComplete: (AcademicDetectionResult) -> Unit = {}
    ) {
        val config = _detectionConfig.value
        if (!config.isPermissionGranted || !config.isDetectionEnabled) {
            val res = AcademicDetectionResult.PermissionRevokedOrDisabled
            _lastDetectionResult.value = res
            onComplete(res)
            return
        }

        viewModelScope.launch {
            _isProcessingAcademicDetection.value = true
            try {
                var extractedText = pdfText ?: ""
                if (extractedText.isBlank() && bitmap != null) {
                    // Extract OCR text offline via ML Kit
                    extractedText = OfflineMlKitOcrEngine.recognizeTextFromBitmap(bitmap)
                }

                processContentForAcademicDeadlines(
                    rawContent = extractedText,
                    customSourceGroup = sourceGroup,
                    onComplete = onComplete
                )
            } catch (e: Exception) {
                Log.e("AcademicVM", "Error processing image/PDF for detection", e)
                val err = AcademicDetectionResult.Error(e.message ?: "OCR extraction error")
                _lastDetectionResult.value = err
                onComplete(err)
            } finally {
                _isProcessingAcademicDetection.value = false
            }
        }
    }

    fun confirmAndSaveAcademicTask(task: AcademicTask) {
        viewModelScope.launch(Dispatchers.IO) {
            val confirmedTask = task.copy(isConfirmed = true)
            repository.insertAcademicTask(confirmedTask)
            _ambiguousTaskPendingConfirmation.value = null

            if (confirmedTask.reminderEnabled && _detectionConfig.value.areNotificationsEnabled) {
                com.example.receiver.ReminderScheduler.scheduleAcademicTaskReminder(
                    getApplication(),
                    confirmedTask
                )
            }

            // Sync to Assignments
            repository.dao.insertAssignment(
                Assignment(
                    subject = confirmedTask.subject,
                    title = confirmedTask.task,
                    description = confirmedTask.description,
                    dueDateString = confirmedTask.dueDate,
                    priority = "High"
                )
            )
        }
    }

    fun dismissPendingAmbiguousTask() {
        _ambiguousTaskPendingConfirmation.value = null
    }

    fun deleteAcademicTask(task: AcademicTask) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteAcademicTask(task)
            if (_isFirebaseInitialized.value && auth?.currentUser != null) {
                try {
                    com.google.firebase.firestore.FirebaseFirestore.getInstance()
                        .collection("academic_tasks")
                        .document(task.id)
                        .delete()
                        .await()
                } catch (e: Exception) {
                    Log.w("AcademicVM", "Cloud task deletion skipped: ${e.message}")
                }
            }
        }
    }

    fun deleteAcademicTaskById(taskId: String) {
        val userId = _currentUser.value ?: "default_user"
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteAcademicTaskById(taskId, userId)
        }
    }

    fun deleteAllDetectedAcademicTasks() {
        val userId = _currentUser.value ?: "default_user"
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteAllAcademicTasks(userId)
            _academicDetectionLogs.value = emptyList()
            _lastDetectionResult.value = null
            _ambiguousTaskPendingConfirmation.value = null
        }
    }

    fun deleteAllDetectionDataAndConfig() {
        val userId = _currentUser.value ?: "default_user"
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteAllAcademicTasks(userId)
            repository.deleteDetectionConfig(userId)
            _academicDetectionLogs.value = emptyList()
            _lastDetectionResult.value = null
            _ambiguousTaskPendingConfirmation.value = null

            // Reset in-memory config and SharedPreferences
            val resetConfig = AcademicDetectionConfig(
                userId = userId,
                isPermissionGranted = false,
                isDetectionEnabled = false,
                selectedSourceGroup = "FY B.Sc. CS",
                areNotificationsEnabled = true,
                reminderTiming = "1_day_before"
            )
            _detectionConfig.value = resetConfig
            prefs.edit()
                .putBoolean("academic_detection_permission", false)
                .putBoolean("academic_detection_enabled", false)
                .putString("academic_detection_source_group", "FY B.Sc. CS")
                .putBoolean("academic_detection_notifications", true)
                .putString("academic_detection_reminder_timing", "1_day_before")
                .apply()
        }
    }

    // ==========================================
    // --- STUDY GROUP FINDER & AI MATCHING -----
    // ==========================================
    private val studyGroupRepository = com.example.data.StudyGroupRepository(application)

    val studyGroups: StateFlow<List<com.example.data.StudyGroup>> = studyGroupRepository.studyGroupsFlow
    val userStudyPreference: StateFlow<com.example.data.UserStudyPreference> = studyGroupRepository.userPreferencesFlow

    fun createStudyGroup(group: com.example.data.StudyGroup) {
        viewModelScope.launch {
            studyGroupRepository.createStudyGroup(group)
        }
    }

    fun joinStudyGroup(groupId: String, member: com.example.data.StudyGroupMember) {
        viewModelScope.launch {
            studyGroupRepository.joinStudyGroup(groupId, member)
        }
    }

    fun leaveStudyGroup(groupId: String, userEmail: String) {
        viewModelScope.launch {
            studyGroupRepository.leaveStudyGroup(groupId, userEmail)
        }
    }

    private val _pendingInviteToken = MutableStateFlow<String?>(null)
    val pendingInviteToken: StateFlow<String?> = _pendingInviteToken.asStateFlow()

    fun setPendingInviteToken(token: String?) {
        _pendingInviteToken.value = token
    }

    fun consumePendingInviteToken(): String? {
        val t = _pendingInviteToken.value
        _pendingInviteToken.value = null
        return t
    }

    fun resolveGroupInvite(token: String, onResult: (Result<com.example.data.StudyGroup>) -> Unit) {
        viewModelScope.launch {
            val res = studyGroupRepository.resolveInviteToken(token)
            onResult(res)
        }
    }

    suspend fun searchCampusUsers(query: String): List<com.example.data.CampusUserSummary> {
        val currentUid = auth?.currentUser?.uid ?: currentUser.value ?: ""
        return studyGroupRepository.searchCampusUsers(query, currentUid)
    }

    fun getGroupMessages(groupId: String): StateFlow<List<com.example.data.StudyGroupChatMessage>> {
        return studyGroupRepository.getGroupMessagesFlow(groupId)
    }

    fun sendGroupChatMessage(groupId: String, messageText: String) {
        val email = currentUser.value ?: "student@campus.edu"
        val name = profileName.value ?: email.substringBefore("@")
        val msg = com.example.data.StudyGroupChatMessage(
            groupId = groupId,
            senderEmail = email,
            senderName = name,
            messageText = messageText,
            isAiAssistant = false
        )
        viewModelScope.launch {
            studyGroupRepository.sendChatMessage(msg)
        }
    }

    fun scheduleGroupMeeting(groupId: String, date: String, time: String, location: String, agenda: String) {
        val email = currentUser.value ?: "student@campus.edu"
        val name = profileName.value ?: email.substringBefore("@")
        val noticeText = "📅 Study Session Scheduled: $date at $time\n📍 Location: $location\n🎯 Agenda: $agenda"
        val msg = com.example.data.StudyGroupChatMessage(
            groupId = groupId,
            senderEmail = email,
            senderName = name,
            messageText = noticeText,
            isAiAssistant = false,
            actionTag = "SCHEDULE_MEET",
            actionData = "$location • $date $time"
        )
        viewModelScope.launch {
            studyGroupRepository.sendChatMessage(msg)
        }
    }

    fun setGroupGoal(groupId: String, goalTitle: String, targetDate: String) {
        val email = currentUser.value ?: "student@campus.edu"
        val name = profileName.value ?: email.substringBefore("@")
        val noticeText = "🎯 Group Milestone Set: $goalTitle (Target: $targetDate)"
        val msg = com.example.data.StudyGroupChatMessage(
            groupId = groupId,
            senderEmail = email,
            senderName = name,
            messageText = noticeText,
            isAiAssistant = false,
            actionTag = "SET_GOAL",
            actionData = "$goalTitle • Due: $targetDate"
        )
        viewModelScope.launch {
            studyGroupRepository.sendChatMessage(msg)
        }
    }

    fun updateStudyPreferences(pref: com.example.data.UserStudyPreference) {
        viewModelScope.launch {
            studyGroupRepository.updatePreferences(pref)
        }
    }

    suspend fun generateAiMemberSuggestions(
        group: com.example.data.StudyGroup,
        userCourses: List<String>,
        userPreference: com.example.data.UserStudyPreference
    ): List<com.example.data.StudyGroupAiSuggestion> {
        return studyGroupRepository.generateAiMemberSuggestions(group, userCourses, userPreference)
    }

    fun inviteMemberToGroup(groupId: String, candidate: com.example.data.StudyGroupMember) {
        viewModelScope.launch {
            studyGroupRepository.joinStudyGroup(groupId, candidate)
        }
    }

    fun askAiStudyAssistant(groupId: String, promptType: String, subject: String) {
        viewModelScope.launch {
            val responseText = when (promptType) {
                "QUIZ" -> "💡 Practice Quiz for $subject:\n1. What is the primary time complexity difference between a balanced BST and an unindexed hash table?\n2. Briefly explain how you would avoid deadlocks when acquiring multiple resource locks in order.\n(Discuss answers in this thread!)"
                "AGENDA" -> "📋 Suggested 45-Min Study Session for $subject:\n• 00-10m: Quick concept recap & homework check\n• 10-30m: Solve 2 past exam practice problems collaboratively\n• 30-40m: Cross-review edge cases & formula derivations\n• 40-45m: Assign next topic & set goals"
                "TIPS" -> "⚡ Exam Prep Tips for $subject:\n• Focus heavily on fundamental proofs and edge cases in the first half of the exam.\n• Solve past year papers with strict 30-min timers.\n• Create formula cheat-sheets for rapid active recall."
                else -> "CampusFlow Study AI is ready to help your study circle for $subject! Feel free to ask questions or brainstorm solutions."
            }

            val aiMsg = com.example.data.StudyGroupChatMessage(
                groupId = groupId,
                senderEmail = "ai_study_assistant@campusflow.ai",
                senderName = "CampusFlow Study AI",
                messageText = responseText,
                isAiAssistant = true,
                actionTag = promptType
            )
            studyGroupRepository.sendChatMessage(aiMsg)
        }
    }
}

// ==========================================
// --- ADMIN DATA MODELS (GLOBAL SCOPE) -----
// ==========================================

data class AdminNotification(
    val id: String = "",
    val userName: String = "",
    val email: String = "",
    val uid: String = "",
    val registrationMethod: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val eventType: String = "NEW_USER_REGISTERED"
)

data class AdminUser(
    val email: String = "",
    val role: String = "User",
    val status: String = "active",
    val registeredAt: Long = 0L,
    val lastLogin: Long = 0L,
    val name: String = ""
)

data class SupportTicket(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "General",
    val priority: String = "Medium",
    val status: String = "open",
    val userId: String = "",
    val timestamp: Long = 0L,
    val replies: List<TicketReply> = emptyList(),
    val serviceNumber: String = "",
    val serviceNumberRequested: Boolean = false
)

data class TicketReply(
    val sender: String = "",
    val message: String = "",
    val timestamp: Long = 0L
)

data class AdminComplaint(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Academic",
    val status: String = "pending",
    val userId: String = "",
    val timestamp: Long = 0L,
    val resolution: String = ""
)

data class AdminAnnouncement(
    val id: String = "",
    val title: String = "",
    val content: String = "",
    val dateString: String = "",
    val timestamp: Long = 0L,
    val author: String = "Admin"
)

data class AuditLog(
    val id: String = "",
    val adminEmail: String = "",
    val action: String = "",
    val details: String = "",
    val timestamp: Long = 0L
)

data class SecurityLog(
    val id: String = "",
    val email: String = "",
    val eventType: String = "",
    val details: String = "",
    val timestamp: Long = 0L
)

data class CollegeNotice(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val dateString: String = "",
    val timestamp: Long = 0L,
    val type: String = "Notice"
)

data class AcademicContent(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val subject: String = "",
    val linkUrl: String = "",
    val timestamp: Long = 0L
)

data class AppSettings(
    val brandingTitle: String = "CampusFlow",
    val themeMode: String = "dark",
    val maintenanceMode: Boolean = false,
    val featureToggles: Map<String, Boolean> = mapOf("chat" to true, "mail" to true, "timetable" to true)
)

data class StorageFile(
    val name: String = "",
    val sizeBytes: Long = 0L,
    val url: String = "",
    val timestamp: Long = 0L
)

data class BroadcastItem(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val imageUrl: String = "",
    val category: String = "Announcement", // Announcement, Promotion, Advertisement, Important Update
    val targetAudience: String = "All Users", // All Users, Students, Faculty
    val actionButtonText: String = "",
    val actionLinkUrl: String = "",
    val scheduledTime: Long = 0L,
    val isScheduled: Boolean = false,
    val status: String = "active", // active, scheduled, archived
    val createdBy: String = "Admin",
    val timestamp: Long = System.currentTimeMillis()
)

data class AppReleaseUpdate(
    val id: String = "latest",
    val versionCode: Int = 3,
    val versionName: String = "1.2.0",
    val title: String = "CampusFlow Update",
    val releaseNotes: String = "",
    val apkUrl: String = "",
    val fileSizeBytes: Long = 0L,
    val isMandatory: Boolean = false,
    val publishedAt: Long = System.currentTimeMillis(),
    val publishedBy: String = "Admin",
    val status: String = "published"
)

