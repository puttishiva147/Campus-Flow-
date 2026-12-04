package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun InstitutionalNetworkScreen(onNavigateBack: () -> Unit) {
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val functions = FirebaseFunctions.getInstance()
    val scope = rememberCoroutineScope()
    var institutionId by remember { mutableStateOf("") }
    var institutionName by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var departmentOptions by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var departmentName by remember { mutableStateOf("") }
    var departmentCode by remember { mutableStateOf("") }
    var recipientEmail by remember { mutableStateOf("") }
    var recipientRole by remember { mutableStateOf("student") }
    var departmentId by remember { mutableStateOf("") }
    var className by remember { mutableStateOf("") }
    var classSection by remember { mutableStateOf("") }
    var classId by remember { mutableStateOf("") }
    var inviteToken by remember { mutableStateOf("") }
    var joinToken by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Loading institutional membership…") }
    var busy by remember { mutableStateOf(false) }

    fun refresh() {
        scope.launch {
            busy = true
            try {
                val uid = auth.currentUser?.uid ?: error("Sign in first.")
                val result = db.collectionGroup("members").whereEqualTo("uid", uid).get().await()
                val member = result.documents.firstOrNull { it.getString("status") == "active" }
                if (member == null) {
                    institutionId = ""; institutionName = ""; role = ""
                    status = "No institution connected. Create an institution or join with an invitation token."
                } else {
                    val parent = member.reference.parent.parent ?: error("Institution record missing.")
                    val institution = parent.get().await()
                    institutionId = parent.id
                    institutionName = institution.getString("name") ?: "Institution"
                    role = member.getString("role") ?: "member"
                    departmentId = member.getString("departmentId") ?: ""
                    val deptSnap = parent.collection("departments").whereEqualTo("status", "active").get().await()
                    departmentOptions = deptSnap.documents.map { (it.getString("name") ?: "Department") to it.id }
                    status = "Connected: " + institutionName + " (" + role.replace('_', ' ') + ")"
                }
            } catch (e: Exception) { status = e.localizedMessage ?: "Could not load membership." }
            busy = false
        }
    }

    LaunchedEffect(auth.currentUser?.uid) { refresh() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Institutional Network", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (institutionId.isBlank()) {
            OutlinedTextField(institutionName, { institutionName = it }, label = { Text("Official college / institution name") }, modifier = Modifier.fillMaxWidth())
            var type by remember { mutableStateOf("college") }
            OutlinedTextField(type, { type = it.lowercase() }, label = { Text("Type: college, university, school, institute, tutorial") }, modifier = Modifier.fillMaxWidth())
            Button(enabled = !busy && institutionName.trim().length >= 3, onClick = {
                scope.launch {
                    busy = true
                    try {
                        val res = functions.getHttpsCallable("createInstitution").call(mapOf("name" to institutionName.trim(), "institutionType" to type.trim())).await()
                        val data = res.data as? Map<*, *>
                        status = "Institution created. Code: " + (data?.get("institutionCode")?.toString() ?: "created")
                        refresh()
                    } catch (e: Exception) { status = e.localizedMessage ?: "Creation failed." }
                    busy = false
                }
            }) { Text("Create Institution") }
        } else {
            Text(institutionName, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text("Role: " + role.replace('_', ' '), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Departments / branches", fontWeight = FontWeight.SemiBold, color = Color.White)
            if (departmentOptions.isEmpty()) Text("No departments created yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            departmentOptions.forEach { item ->
                Text(item.first + "  •  ID: " + item.second, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            if (role == "institution_admin") {
                Text("Add a department / branch", fontWeight = FontWeight.SemiBold, color = Color.White)
                OutlinedTextField(departmentName, { departmentName = it }, label = { Text("Department name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(departmentCode, { departmentCode = it }, label = { Text("Short code (optional)") }, modifier = Modifier.fillMaxWidth())
                Button(enabled = !busy && departmentName.isNotBlank(), onClick = {
                    scope.launch {
                        busy = true
                        try {
                            functions.getHttpsCallable("createInstitutionDepartment").call(mapOf("institutionId" to institutionId, "name" to departmentName.trim(), "shortCode" to departmentCode.trim())).await()
                            departmentName = ""; departmentCode = ""; status = "Department added."
                        } catch (e: Exception) { status = e.localizedMessage ?: "Could not add department." }
                        busy = false
                    }
                }) { Text("Add Department") }
            }
            if (role == "institution_admin" || role == "hod") {
                Text("Create a class", fontWeight = FontWeight.SemiBold, color = Color.White)
                OutlinedTextField(className, { className = it }, label = { Text("Class / year / section name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(classSection, { classSection = it }, label = { Text("Section (optional)") }, modifier = Modifier.fillMaxWidth())
                Button(enabled = !busy && departmentId.isNotBlank() && className.trim().length >= 2, onClick = {
                    scope.launch {
                        busy = true
                        try {
                            val result = functions.getHttpsCallable("createInstitutionClass").call(mapOf("institutionId" to institutionId, "departmentId" to departmentId.trim(), "name" to className.trim(), "section" to classSection.trim())).await()
                            val data = result.data as? Map<*, *>
                            classId = data?.get("classId")?.toString() ?: ""
                            status = if (classId.isNotBlank()) "Class created. Use its ID for class-teacher assignment." else "Class created."
                            className = ""; classSection = ""
                        } catch (e: Exception) { status = e.localizedMessage ?: "Could not create class." }
                        busy = false
                    }
                }) { Text("Create Class") }
                if (classId.isNotBlank()) {
                    Text("New class ID: $classId", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SelectionContainer { Text(classId, color = Color.White, fontWeight = FontWeight.Bold) }
                }
                Text("Invite a member", fontWeight = FontWeight.SemiBold, color = Color.White)
                OutlinedTextField(recipientEmail, { recipientEmail = it }, label = { Text("Recipient email") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(recipientRole, { recipientRole = it.lowercase() }, label = { Text("Role: hod, department_admin, faculty, class_teacher, student") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(departmentId, { departmentId = it }, label = { Text("Department ID (required for department roles)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(classId, { classId = it }, label = { Text("Class ID (required for class_teacher)") }, modifier = Modifier.fillMaxWidth())
                Button(enabled = !busy && recipientEmail.contains("@"), onClick = {
                    scope.launch {
                        busy = true
                        try {
                            val res = functions.getHttpsCallable("createInstitutionInvite").call(mapOf("institutionId" to institutionId, "departmentId" to departmentId.trim(), "classId" to classId.trim(), "email" to recipientEmail.trim(), "role" to recipientRole.trim())).await()
                            val data = res.data as? Map<*, *>
                            inviteToken = data?.get("inviteToken")?.toString() ?: ""
                            status = "Invitation created. Share the token privately."
                        } catch (e: Exception) { status = e.localizedMessage ?: "Invitation failed." }
                        busy = false
                    }
                }) { Text("Generate Invitation") }
                if (inviteToken.isNotBlank()) {
                    Text("One-time invitation token (expires in 7 days)", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SelectionContainer { Text(inviteToken, color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
        }
        HorizontalDivider()
        Text("Join an institution", fontWeight = FontWeight.SemiBold, color = Color.White)
        OutlinedTextField(joinToken, { joinToken = it.trim() }, label = { Text("Invitation token") }, modifier = Modifier.fillMaxWidth())
        Button(enabled = !busy && joinToken.length == 48, onClick = {
            scope.launch {
                busy = true
                try {
                    functions.getHttpsCallable("acceptInstitutionInvite").call(mapOf("inviteToken" to joinToken.trim())).await()
                    joinToken = ""; inviteToken = ""; status = "Invitation accepted. Your institutional membership is active."
                    com.example.service.InstitutionPushRegistration.registerCurrentDevice()
                    refresh()
                } catch (e: Exception) { status = e.localizedMessage ?: "Could not join institution." }
                busy = false
            }
        }) { Text("Join Institution") }
        OutlinedButton(onClick = { refresh() }, enabled = !busy) { Text("Refresh") }
        OutlinedButton(onClick = onNavigateBack) { Text("Back") }
    }
}
