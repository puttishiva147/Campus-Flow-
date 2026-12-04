package com.example.ui.screens

import com.example.data.getMyInstitutionMembership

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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private data class InstitutionUpdateItem(val id: String, val type: String, val title: String, val body: String, val eventDate: String)

@Composable
fun InstitutionUpdatesScreen(onNavigateBack: () -> Unit) {
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val scope = rememberCoroutineScope()
    var institutionId by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var departmentId by remember { mutableStateOf("") }
    var classId by remember { mutableStateOf("") }
    var updates by remember { mutableStateOf<List<InstitutionUpdateItem>>(emptyList()) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var updateType by remember { mutableStateOf("notice") }
    var targetDepartment by remember { mutableStateOf("") }
    var targetClass by remember { mutableStateOf("") }
    var eventDate by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Loading notices and events…") }

    fun load() {
        scope.launch {
            loading = true
            try {
                auth.currentUser ?: error("Sign in to view institution updates.")
                val member = getMyInstitutionMembership() ?: error("No active institution membership found.")
                val institutionRef = db.collection("institutions").document(member.institutionId)
                institutionId = member.institutionId
                role = member.role
                departmentId = member.departmentId
                classId = member.classId
                val collection = institutionRef.collection("announcements")
                val docs = linkedMapOf<String, com.google.firebase.firestore.DocumentSnapshot>()
                fun add(result: com.google.firebase.firestore.QuerySnapshot) { result.documents.forEach { docs[it.id] = it } }
                if (role == "institution_admin") add(collection.get().await()) else {
                    add(collection.whereEqualTo("departmentId", null).whereEqualTo("classId", null).get().await())
                    if (departmentId.isNotBlank()) {
                        if (role in listOf("hod", "department_admin", "faculty")) add(collection.whereEqualTo("departmentId", departmentId).get().await())
                        else add(collection.whereEqualTo("departmentId", departmentId).whereEqualTo("classId", null).get().await())
                    }
                    if (classId.isNotBlank() && role in listOf("class_teacher", "student")) add(collection.whereEqualTo("departmentId", departmentId).whereEqualTo("classId", classId).get().await())
                }
                updates = docs.values.map {
                    InstitutionUpdateItem(it.id, it.getString("type") ?: "notice", it.getString("title") ?: "Campus update", it.getString("body") ?: it.getString("description").orEmpty(), it.getString("eventDate").orEmpty())
                }.sortedByDescending { it.id }
                status = if (updates.isEmpty()) "No notices or events have been published in your scope yet." else "${updates.size} update(s)"
            } catch (e: Exception) {
                updates = emptyList()
                status = e.localizedMessage ?: "Could not load updates."
            } finally { loading = false }
        }
    }

    LaunchedEffect(auth.currentUser?.uid) { load() }

    Column(Modifier.fillMaxSize().background(Color(0xFF080B12)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("CAMPUS BULLETIN", color = Color(0xFFB7D5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                Text("Notices & Events", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onNavigateBack) { Icon(Icons.Outlined.ArrowBack, null, tint = Color.White) }
            IconButton(onClick = { load() }) { Icon(Icons.Outlined.Refresh, null, tint = Color.White) }
        }
        if (role in listOf("institution_admin", "hod", "department_admin", "faculty", "class_teacher")) {
            OutlinedButton(onClick = { showCreate = true }) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(6.dp)); Text("Publish Update") }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(status, color = Color.LightGray, fontSize = 12.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(updates, key = { it.id }) { update ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF101722)), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (update.type == "event") "EVENT" else "NOTICE", color = Color(0xFFB7D5FF), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text(update.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        if (update.eventDate.isNotBlank()) Text(update.eventDate, color = Color(0xFFB7D5FF), fontSize = 12.sp)
                        Text(update.body, color = Color.LightGray, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Publish a campus update") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = updateType == "notice", onClick = { updateType = "notice" }, label = { Text("Notice") })
                        FilterChip(selected = updateType == "event", onClick = { updateType = "event" }, label = { Text("Event") })
                    }
                    OutlinedTextField(title, { title = it }, label = { Text("Title") })
                    OutlinedTextField(body, { body = it }, label = { Text("Details") }, minLines = 3)
                    if (updateType == "event") OutlinedTextField(eventDate, { eventDate = it }, label = { Text("Event date / time") })
                    if (role == "institution_admin") OutlinedTextField(targetDepartment, { targetDepartment = it }, label = { Text("Department ID (blank = institution-wide)") })
                    if (role in listOf("institution_admin", "hod", "department_admin", "faculty")) OutlinedTextField(targetClass, { targetClass = it }, label = { Text("Class ID (optional)") })
                    if (role == "class_teacher") Text("This update will be shared with your assigned class: $classId", color = Color.LightGray, fontSize = 11.sp)
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && title.trim().length >= 3 && body.isNotBlank(), onClick = {
                    scope.launch {
                        busy = true
                        try {
                            val uid = auth.currentUser?.uid ?: error("Sign in first.")
                            val dept = if (role == "institution_admin") targetDepartment.trim() else departmentId
                            val klass = if (role == "class_teacher") classId else targetClass.trim()
                            val data = mutableMapOf<String, Any?>(
                                "type" to updateType, "title" to title.trim(), "body" to body.trim(),
                                "authorUid" to uid, "departmentId" to (dept.ifBlank { null }),
                                "classId" to (klass.ifBlank { null }),
                                "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                            )
                            if (eventDate.isNotBlank() && updateType == "event") data["eventDate"] = eventDate.trim()
                            db.collection("institutions").document(institutionId).collection("announcements").add(data).await()
                            title = ""; body = ""; eventDate = ""; targetDepartment = ""; targetClass = ""; showCreate = false
                            status = "Campus update published."
                            load()
                        } catch (e: Exception) { status = e.localizedMessage ?: "Could not publish update." }
                        busy = false
                    }
                }) { Text("Publish") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}
