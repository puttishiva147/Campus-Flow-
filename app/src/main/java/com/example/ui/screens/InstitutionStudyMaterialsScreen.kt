package com.example.ui.screens

import com.example.data.getMyInstitutionMembership

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private data class StudyMaterialItem(
    val id: String,
    val title: String,
    val description: String,
    val subject: String,
    val url: String
)

@Composable
fun InstitutionStudyMaterialsScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val scope = rememberCoroutineScope()
    var institutionId by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var departmentId by remember { mutableStateOf("") }
    var classId by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var fileUrl by remember { mutableStateOf("") }
    var targetClassId by remember { mutableStateOf("") }
    var showPublish by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<StudyMaterialItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("Loading your learning resources…") }

    fun load() {
        scope.launch {
            loading = true
            try {
                auth.currentUser ?: error("Sign in to access study materials.")
                val membership = getMyInstitutionMembership() ?: error("No active institution membership found.")
                val institutionRef = db.collection("institutions").document(membership.institutionId)
                institutionId = membership.institutionId
                role = membership.role
                departmentId = membership.departmentId
                classId = membership.classId
                targetClassId = membership.classId
                val collection = institutionRef.collection("studyMaterials")
                val docs = linkedMapOf<String, com.google.firebase.firestore.DocumentSnapshot>()
                fun add(result: com.google.firebase.firestore.QuerySnapshot) {
                    result.documents.forEach { docs[it.id] = it }
                }
                if (role == "institution_admin") {
                    add(collection.get().await())
                } else if (role in listOf("hod", "department_admin", "faculty")) {
                    if (departmentId.isNotBlank()) add(collection.whereEqualTo("departmentId", departmentId).get().await())
                } else if (classId.isNotBlank()) {
                    add(collection.whereEqualTo("classId", classId).get().await())
                }
                items = docs.values.map { doc ->
                    StudyMaterialItem(
                        id = doc.id,
                        title = doc.getString("title") ?: "Study material",
                        description = doc.getString("description").orEmpty(),
                        subject = doc.getString("subject").orEmpty(),
                        url = doc.getString("fileUrl") ?: doc.getString("url").orEmpty()
                    )
                }.sortedBy { it.title.lowercase() }
                status = if (items.isEmpty()) "No study materials are available for your institution, department or class yet." else "${items.size} learning resource(s)"
            } catch (e: Exception) {
                items = emptyList()
                status = e.localizedMessage ?: "Could not load study materials."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(auth.currentUser?.uid) { load() }

    Column(Modifier.fillMaxSize().background(Color(0xFF080B12)).padding(18.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("LEARNING LIBRARY", color = Color(0xFFB7D5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                Text("Study Materials", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onNavigateBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White) }
            IconButton(onClick = { load() }) { Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", tint = Color.White) }
        }
        Text("A dedicated space for class notes, documents and learning resources—separate from messages and notification feeds.", color = Color.LightGray, fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
        if (role in listOf("institution_admin", "hod", "department_admin", "faculty", "class_teacher")) {
            OutlinedButton(onClick = { showPublish = true }) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(6.dp)); Text("Add study material") }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(status, color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items, key = { it.id }) { material ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF101722)), shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.Description, contentDescription = null, tint = Color(0xFFB7D5FF))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(material.title, color = Color.White, fontWeight = FontWeight.SemiBold)
                            if (material.subject.isNotBlank()) Text(material.subject, color = Color(0xFFB7D5FF), fontSize = 11.sp)
                            if (material.description.isNotBlank()) Text(material.description, color = Color.LightGray, fontSize = 12.sp)
                        }
                        if (material.url.startsWith("https://") || material.url.startsWith("http://")) {
                            IconButton(onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(material.url))) }
                            }) { Icon(Icons.Outlined.OpenInNew, contentDescription = "Open material", tint = Color.White) }
                        }
                    }
                }
            }
        }
    }
}
