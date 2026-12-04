package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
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
import com.google.firebase.firestore.Query
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private data class InstitutionChannelItem(val id: String, val name: String, val departmentId: String, val classId: String)
private data class InstitutionMessageItem(val id: String, val author: String, val text: String)

@Composable
fun InstitutionMessagesScreen(onNavigateBack: () -> Unit) {
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val scope = rememberCoroutineScope()
    var institutionId by remember { mutableStateOf("") }
    var memberRole by remember { mutableStateOf("") }
    var departmentId by remember { mutableStateOf("") }
    var classId by remember { mutableStateOf("") }
    var channels by remember { mutableStateOf<List<InstitutionChannelItem>>(emptyList()) }
    var selected by remember { mutableStateOf<InstitutionChannelItem?>(null) }
    var messages by remember { mutableStateOf<List<InstitutionMessageItem>>(emptyList()) }
    var messageText by remember { mutableStateOf("") }
    var channelName by remember { mutableStateOf("") }
    var channelDepartment by remember { mutableStateOf("") }
    var channelClass by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("Loading institutional messages…") }
    var busy by remember { mutableStateOf(false) }

    fun loadChannels() {
        scope.launch {
            loading = true
            try {
                val uid = auth.currentUser?.uid ?: error("Sign in to access institutional messages.")
                val memberSnap = db.collectionGroup("members").whereEqualTo("uid", uid).get().await()
                val member = memberSnap.documents.firstOrNull { it.getString("status") == "active" }
                    ?: error("No active institutional membership found.")
                val institutionRef = member.reference.parent.parent ?: error("Institution record unavailable.")
                institutionId = institutionRef.id
                memberRole = member.getString("role") ?: "student"
                departmentId = member.getString("departmentId").orEmpty()
                classId = member.getString("classId").orEmpty()
                val collection = institutionRef.collection("channels")
                val docs = linkedMapOf<String, com.google.firebase.firestore.DocumentSnapshot>()
                fun add(result: com.google.firebase.firestore.QuerySnapshot) { result.documents.forEach { docs[it.id] = it } }
                if (memberRole == "institution_admin") {
                    add(collection.get().await())
                } else {
                    add(collection.whereEqualTo("departmentId", null).whereEqualTo("classId", null).get().await())
                    if (departmentId.isNotBlank()) {
                        if (memberRole in listOf("hod", "department_admin", "faculty")) {
                            add(collection.whereEqualTo("departmentId", departmentId).get().await())
                        } else {
                            add(collection.whereEqualTo("departmentId", departmentId).whereEqualTo("classId", null).get().await())
                        }
                    }
                    if (classId.isNotBlank() && memberRole in listOf("class_teacher", "student")) {
                        add(collection.whereEqualTo("classId", classId).get().await())
                    }
                }
                channels = docs.values.filter { it.getString("status") != "inactive" }.map {
                    InstitutionChannelItem(it.id, it.getString("name") ?: it.getString("title") ?: "Campus channel", it.getString("departmentId").orEmpty(), it.getString("classId").orEmpty())
                }.sortedBy { it.name.lowercase() }
                selected = selected?.let { old -> channels.firstOrNull { it.id == old.id } }
                status = if (channels.isEmpty()) "No channels are available in your assigned institution scope yet." else "${channels.size} channel(s) available"
            } catch (e: Exception) {
                channels = emptyList()
                status = e.localizedMessage ?: "Could not load institutional channels."
            } finally { loading = false }
        }
    }

    fun loadMessages(channel: InstitutionChannelItem) {
        scope.launch {
            try {
                val ref = db.collection("institutions").document(institutionId).collection("channels").document(channel.id)
                val snap = ref.collection("messages").orderBy("createdAt", Query.Direction.ASCENDING).limitToLast(100).get().await()
                messages = snap.documents.map {
                    InstitutionMessageItem(it.id, it.getString("authorName") ?: "Campus member", it.getString("text").orEmpty())
                }
            } catch (e: Exception) {
                status = e.localizedMessage ?: "Could not load messages."
                messages = emptyList()
            }
        }
    }

    LaunchedEffect(auth.currentUser?.uid) { loadChannels() }
    LaunchedEffect(selected?.id, institutionId) { selected?.let { loadMessages(it) } }

    Column(Modifier.fillMaxSize().background(Color(0xFF080B12)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("CAMPUS COMMUNICATION", color = Color(0xFFB7D5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                Text(if (selected == null) "Messages & Notices" else selected?.name.orEmpty(), color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = { if (selected != null) selected = null else onNavigateBack() }) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            IconButton(onClick = { if (selected == null) loadChannels() else selected?.let { loadMessages(it) } }) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", tint = Color.White)
            }
        }
        if (selected == null) {
            if (memberRole in listOf("institution_admin", "hod", "department_admin", "faculty", "class_teacher")) {
                OutlinedButton(onClick = { showCreate = true }) { Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(6.dp)); Text("Create Channel") }
            }
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(status, color = Color.LightGray, fontSize = 12.sp)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(channels, key = { it.id }) { channel ->
                    Card(onClick = { selected = channel }, colors = CardDefaults.cardColors(containerColor = Color(0xFF101722)), shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(channel.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text(if (channel.classId.isNotBlank()) "Class channel" else if (channel.departmentId.isNotBlank()) "Department channel" else "Institution-wide channel", color = Color.LightGray, fontSize = 11.sp)
                            }
                            Icon(Icons.Outlined.ChevronRight, null, tint = Color(0xFFB7D5FF))
                        }
                    }
                }
            }
        } else {
            Text(status, color = Color.LightGray, fontSize = 11.sp)
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(messages, key = { it.id }) { item ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121B28)), shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(item.author, color = Color(0xFFB7D5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(item.text, color = Color.White, fontSize = 14.sp)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(messageText, { messageText = it }, modifier = Modifier.weight(1f), placeholder = { Text("Write a message…") }, maxLines = 4)
                IconButton(enabled = !busy && messageText.isNotBlank(), onClick = {
                    val channel = selected ?: return@IconButton
                    scope.launch {
                        busy = true
                        try {
                            val user = auth.currentUser ?: error("Sign in first.")
                            db.collection("institutions").document(institutionId).collection("channels").document(channel.id)
                                .collection("messages").add(mapOf(
                                    "authorUid" to user.uid,
                                    "authorName" to (user.displayName ?: user.email ?: "Campus member"),
                                    "text" to messageText.trim(),
                                    "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                                )).await()
                            messageText = ""
                            loadMessages(channel)
                        } catch (e: Exception) { status = e.localizedMessage ?: "Message could not be sent." }
                        busy = false
                    }
                }) { Icon(Icons.Outlined.Send, contentDescription = "Send message", tint = if (messageText.isNotBlank()) Color(0xFFB7D5FF) else Color.Gray) }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create a communication channel") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(channelName, { channelName = it }, label = { Text("Channel name") })
                    if (memberRole != "class_teacher") OutlinedTextField(channelDepartment, { channelDepartment = it }, label = { Text("Department ID (blank for institution-wide admin channel)") })
                    else Text("Class assignment: ${classId}", color = Color.Gray, fontSize = 11.sp)
                    if (memberRole in listOf("institution_admin", "hod", "department_admin", "faculty")) OutlinedTextField(channelClass, { channelClass = it }, label = { Text("Class ID (optional)") })
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && channelName.trim().length >= 2, onClick = {
                    scope.launch {
                        busy = true
                        try {
                            val dept = if (memberRole == "class_teacher") departmentId else channelDepartment.trim()
                            val klass = if (memberRole == "class_teacher") classId else channelClass.trim()
                            val result = com.google.firebase.functions.FirebaseFunctions.getInstance()
                                .getHttpsCallable("createInstitutionChannel")
                                .call(mapOf("institutionId" to institutionId, "name" to channelName.trim(), "departmentId" to dept, "classId" to klass))
                                .await()
                            status = "Channel created."
                            channelName = ""; channelDepartment = ""; channelClass = ""; showCreate = false
                            loadChannels()
                        } catch (e: Exception) { status = e.localizedMessage ?: "Could not create channel." }
                        busy = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}
