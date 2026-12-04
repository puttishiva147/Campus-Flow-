package com.example.ui.screens

import com.example.data.getMyInstitutionMembership

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private data class InstitutionalDashboardState(
    val institutionName: String = "",
    val role: String = "",
    val departmentName: String = "",
    val className: String = "",
    val email: String = "",
    val memberRows: List<Pair<String, String>> = emptyList(),
    val loading: Boolean = true,
    val error: String = ""
)

@Composable
fun InstitutionalRoleDashboardScreen(
    onNavigateToNetwork: () -> Unit,
    onNavigateToTimetable: () -> Unit,
    onNavigateToMessages: () -> Unit,
    onNavigateToUpdates: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToStudyMaterials: () -> Unit
) {
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(InstitutionalDashboardState()) }

    fun refresh() {
        scope.launch {
            state = state.copy(loading = true, error = "")
            try {
                val uid = auth.currentUser?.uid ?: error("Sign in to view your institution workspace.")
                val member = getMyInstitutionMembership()
                    ?: error("No active institution membership found. Join an institution or ask its administrator for an invitation.")
                val institutionRef = db.collection("institutions").document(member.institutionId)
                val department = if (member.departmentId.isNotBlank()) institutionRef.collection("departments").document(member.departmentId).get().await() else null
                val classDoc = if (member.classId.isNotBlank()) institutionRef.collection("classes").document(member.classId).get().await() else null
                val membersQuery = institutionRef.collection("members").whereEqualTo("status", "active")
                val scopedMembers = when {
                    member.role == "institution_admin" -> membersQuery.get().await()
                    member.role in listOf("hod", "department_admin", "faculty") && member.departmentId.isNotBlank() -> membersQuery.whereEqualTo("departmentId", member.departmentId).get().await()
                    member.role == "class_teacher" && member.classId.isNotBlank() -> membersQuery.whereEqualTo("departmentId", member.departmentId).whereEqualTo("classId", member.classId).get().await()
                    else -> null
                }
                val memberRows = scopedMembers?.documents?.map {
                    (it.getString("displayName") ?: it.getString("email") ?: "Campus member") to (it.getString("role") ?: "member")
                }.orEmpty()
                state = InstitutionalDashboardState(
                    institutionName = member.institutionName,
                    role = member.role,
                    departmentName = department?.getString("name").orEmpty(),
                    className = classDoc?.getString("name").orEmpty(),
                    email = member.email.ifBlank { auth.currentUser?.email.orEmpty() },
                    memberRows = memberRows,
                    loading = false
                )
            } catch (e: Exception) {
                state = state.copy(loading = false, error = e.localizedMessage ?: "Could not load institutional workspace.")
            }
        }
    }

    LaunchedEffect(auth.currentUser?.uid) { refresh() }

    val roleTitle = when (state.role) {
        "institution_admin" -> "College / Institution Admin"
        "hod" -> "Head of Department"
        "department_admin" -> "Department Admin"
        "class_teacher" -> "Class Teacher / Mentor"
        "faculty" -> "Lecturer / Faculty"
        "student" -> "Student"
        else -> state.role.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
    val roleDescription = when (state.role) {
        "institution_admin" -> "Institution-wide overview for departments, HODs, faculty, students, schedules, notices and events."
        "hod" -> "Department workspace for faculty coordination, class organisation and department-level academic updates."
        "department_admin" -> "Department operations, member coordination and academic administration."
        "class_teacher" -> "Your assigned class, student follow-up, class communication and academic coordination."
        "faculty" -> "Teaching workspace for schedules, connected classes, academic communication and learning resources."
        "student" -> "Your timetable, connected teachers, notices, events, teacher messages and study materials."
        else -> "Your institution workspace and connected academic tools."
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF080B12)).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("INSTITUTION WORKSPACE", color = Color(0xFFB7D5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text(state.institutionName.ifBlank { "Campus Flow" }, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = { refresh() }) { Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", tint = Color.White) }
        }

        if (state.loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Loading your institutional role and workspace…", color = Color.LightGray)
        } else if (state.error.isNotBlank()) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171F2B)), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Workspace unavailable", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(state.error, color = Color.LightGray)
                    Button(onClick = onNavigateToNetwork) { Text("Open Institutional Network") }
                }
            }
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF172232)), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(roleTitle.uppercase(), color = Color(0xFFB7D5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Text(roleDescription, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text(state.email, color = Color.LightGray, fontSize = 12.sp)
                    if (state.departmentName.isNotBlank()) Text("Department: ${state.departmentName}", color = Color.LightGray, fontSize = 13.sp)
                    if (state.className.isNotBlank()) Text("Assigned class: ${state.className}", color = Color.LightGray, fontSize = 13.sp)
                }
            }

            if (state.memberRows.isNotEmpty()) {
                Text(if (state.role == "class_teacher") "ASSIGNED CLASS ROSTER" else "PEOPLE IN YOUR SCOPE", color = Color(0xFFB7D5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                state.memberRows.forEach { person ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF101722)), shape = RoundedCornerShape(10.dp)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(person.first, color = Color.White, fontWeight = FontWeight.Medium)
                            Text(person.second.replace('_', ' '), color = Color.LightGray, fontSize = 11.sp)
                        }
                    }
                }
            }
            Text("YOUR WORKSPACE", color = Color(0xFFB7D5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            val modules = when (state.role) {
                "institution_admin" -> listOf(
                    Triple("Institution structure", "Manage departments, classes and invitations", "network"),
                    Triple("Academic schedules", "Review the institution timetable", "timetable"),
                    Triple("Attendance", "Open attendance records", "attendance"),
                    Triple("Messages", "Open campus communication", "messages"),
                    Triple("Notices & events", "Read institution and class updates", "updates"),
                    Triple("Study materials", "Keep learning resources in a separate area", "materials")
                )
                "hod", "department_admin" -> listOf(
                    Triple("Department structure", "Manage your institutional membership and classes", "network"),
                    Triple("Academic schedules", "Review teaching and class schedules", "timetable"),
                    Triple("Attendance", "Open attendance tools", "attendance"),
                    Triple("Messages", "Coordinate department communication", "messages"),
                    Triple("Notices & events", "Read department and class updates", "updates"),
                    Triple("Study materials", "Access the learning-resource area", "materials")
                )
                "class_teacher" -> listOf(
                    Triple("Class workspace", "View your assigned class and membership", "network"),
                    Triple("Class timetable", "Review the academic schedule", "timetable"),
                    Triple("Attendance", "Open attendance tools", "attendance"),
                    Triple("Class messages", "Open campus communication", "messages"),
                    Triple("Notices & events", "Read updates for your assigned class", "updates"),
                    Triple("Study materials", "Access learning resources separately", "materials")
                )
                "faculty" -> listOf(
                    Triple("Teaching schedule", "Review your academic timetable", "timetable"),
                    Triple("Connected classes", "Open your institution workspace", "network"),
                    Triple("Messages", "Communicate with your campus", "messages"),
                    Triple("Notices & events", "Read department and class updates", "updates"),
                    Triple("Study materials", "Access learning resources separately", "materials")
                )
                else -> listOf(
                    Triple("My timetable", "See your academic schedule", "timetable"),
                    Triple("Teacher messages", "Open campus communication", "messages"),
                    Triple("Notices & events", "Read updates for your department and class", "updates"),
                    Triple("Attendance", "View attendance tools", "attendance"),
                    Triple("Study materials", "Find notes and learning resources separately", "materials"),
                    Triple("Institution details", "View your connected institution", "network")
                )
            }

            modules.forEach { (title, description, route) ->
                Card(
                    onClick = {
                        when (route) {
                            "network" -> onNavigateToNetwork()
                            "timetable" -> onNavigateToTimetable()
                            "attendance" -> onNavigateToAttendance()
                            "messages" -> onNavigateToMessages()
                            "updates" -> onNavigateToUpdates()
                            "materials" -> onNavigateToStudyMaterials()
                        }
                    },
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF101722)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(description, color = Color.LightGray, fontSize = 12.sp)
                        }
                        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = Color(0xFFB7D5FF))
                    }
                }
            }
            Text("Access is determined by your active institution membership. Institution administration does not grant global platform-owner privileges.", color = Color.LightGray, fontSize = 11.sp)
        }
    }
}
