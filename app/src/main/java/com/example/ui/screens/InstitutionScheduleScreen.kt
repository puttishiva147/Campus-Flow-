package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.getMyInstitutionMembership
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private data class InstitutionScheduleItem(val id: String, val day: String, val start: String, val end: String, val subject: String, val teacher: String, val room: String)

@Composable
fun InstitutionScheduleScreen(onNavigateBack: () -> Unit) {
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val scope = rememberCoroutineScope()
    var institutionId by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var departmentId by remember { mutableStateOf("") }
    var classId by remember { mutableStateOf("") }
    var targetDepartment by remember { mutableStateOf("") }
    var targetClass by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var day by remember { mutableStateOf("Monday") }
    var start by remember { mutableStateOf("09:00") }
    var end by remember { mutableStateOf("10:00") }
    var teacher by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("Loading institutional timetable…") }
    var entries by remember { mutableStateOf<List<InstitutionScheduleItem>>(emptyList()) }

    fun load() {
        scope.launch {
            loading = true
            try {
                auth.currentUser ?: error("Sign in first.")
                val member = getMyInstitutionMembership() ?: error("No active institution membership found.")
                institutionId = member.institutionId
                role = member.role
                departmentId = member.departmentId
                classId = member.classId
                targetDepartment = member.departmentId
                targetClass = member.classId
                val collection = db.collection("institutions").document(institutionId).collection("academicSchedules")
                val docs = when {
                    role == "institution_admin" -> collection.get().await().documents
                    role in listOf("hod", "department_admin", "faculty") && departmentId.isNotBlank() -> collection.whereEqualTo("departmentId", departmentId).get().await().documents
                    departmentId.isNotBlank() && classId.isNotBlank() -> collection.whereEqualTo("departmentId", departmentId).whereEqualTo("classId", classId).get().await().documents
                    else -> emptyList()
                }
                entries = docs.map { doc -> InstitutionScheduleItem(doc.id, doc.getString("day") ?: "", doc.getString("startTime") ?: "", doc.getString("endTime") ?: "", doc.getString("subject") ?: "Class", doc.getString("teacherName") ?: "", doc.getString("room") ?: "") }
                    .sortedWith(compareBy<InstitutionScheduleItem> { listOf("Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday").indexOf(it.day) }.thenBy { it.start })
                status = if (entries.isEmpty()) "No timetable entries have been published for your assigned scope." else "${entries.size} scheduled class(es)"
            } catch (e: Exception) { entries = emptyList(); status = e.localizedMessage ?: "Could not load timetable." }
            finally { loading = false }
        }
    }

    LaunchedEffect(auth.currentUser?.uid) { load() }
    Column(Modifier.fillMaxSize().background(Color(0xFF080B12)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("ACADEMIC PLANNER", color = Color(0xFFB7D5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                Text("Institution Timetable", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onNavigateBack) { Icon(Icons.Outlined.ArrowBack, null, tint = Color.White) }
            IconButton(onClick = { load() }) { Icon(Icons.Outlined.Refresh, null, tint = Color.White) }
        }
        Text("Class schedules are scoped to your institution, department and assigned class.", color = Color.LightGray, fontSize = 12.sp)
        if (role in listOf("institution_admin", "hod", "department_admin", "faculty", "class_teacher")) {
            OutlinedButton(onClick = { showCreate = true }) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(6.dp)); Text("Add class schedule") }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(status, color = Color.LightGray, fontSize = 12.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(entries, key = { it.id }) { item ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF101722)), shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(item.day, color = Color(0xFFB7D5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(item.subject, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(listOf(item.teacher, item.room).filter { it.isNotBlank() }.joinToString(" · "), color = Color.LightGray, fontSize = 12.sp)
                        }
                        Text("${item.start} – ${item.end}", color = Color.White, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                    }
                }
            }
        }
    }
    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Add a class schedule") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedTextField(subject, { subject = it }, label = { Text("Subject / lecture") })
                    OutlinedTextField(day, { day = it }, label = { Text("Day (Monday, Tuesday…)") })
                    OutlinedTextField(start, { start = it }, label = { Text("Start time (HH:MM)") })
                    OutlinedTextField(end, { end = it }, label = { Text("End time (HH:MM)") })
                    OutlinedTextField(teacher, { teacher = it }, label = { Text("Lecturer / teacher") })
                    OutlinedTextField(room, { room = it }, label = { Text("Room / location") })
                    if (role == "institution_admin") OutlinedTextField(targetDepartment, { targetDepartment = it }, label = { Text("Department ID") })
                    if (role in listOf("institution_admin", "hod", "department_admin", "faculty")) OutlinedTextField(targetClass, { targetClass = it }, label = { Text("Class ID") })
                    if (role == "class_teacher") Text("This schedule will be assigned to your class: $classId", color = Color.LightGray, fontSize = 11.sp)
                }
            },
            confirmButton = {
                TextButton(enabled = !loading && subject.trim().length >= 2 && day.isNotBlank() && start.matches(Regex("\\d{2}:\\d{2}")) && end.matches(Regex("\\d{2}:\\d{2}")), onClick = {
                    scope.launch {
                        loading = true
                        try {
                            val uid = auth.currentUser?.uid ?: error("Sign in first.")
                            val dept = if (role == "institution_admin") targetDepartment.trim() else departmentId
                            val klass = if (role == "class_teacher") classId else targetClass.trim()
                            if (dept.isBlank() || klass.isBlank()) error("Select a department and class before publishing a class schedule.")
                            db.collection("institutions").document(institutionId).collection("academicSchedules").add(mapOf(
                                "subject" to subject.trim(), "day" to day.trim().replaceFirstChar { it.uppercase() },
                                "startTime" to start.trim(), "endTime" to end.trim(), "teacherName" to teacher.trim(),
                                "room" to room.trim(), "departmentId" to dept, "classId" to klass, "createdBy" to uid,
                                "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                            )).await()
                            subject = ""; teacher = ""; room = ""; showCreate = false; status = "Class schedule published."
                            load()
                        } catch (e: Exception) { status = e.localizedMessage ?: "Could not publish schedule."; loading = false }
                    }
                }) { Text("Publish schedule") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}