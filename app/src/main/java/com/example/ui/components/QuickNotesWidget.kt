package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SubjectNote
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickNotesWidget(
    notesList: List<SubjectNote>,
    availableSubjects: List<String>,
    onAddNote: (subject: String, title: String, content: String) -> Unit,
    onDeleteNote: (note: SubjectNote) -> Unit,
    modifier: Modifier = Modifier
) {
    var isAddingNote by remember { mutableStateOf(false) }
    var noteContent by remember { mutableStateOf("") }
    
    // Default subject choice
    val defaultSubject = remember(availableSubjects) {
        if (availableSubjects.isNotEmpty()) availableSubjects.first() else "General"
    }
    var selectedSubject by remember { mutableStateOf(defaultSubject) }

    // Synchronize if availableSubjects change
    LaunchedEffect(availableSubjects) {
        if (selectedSubject !in availableSubjects && availableSubjects.isNotEmpty()) {
            selectedSubject = availableSubjects.first()
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = AppleSurface),
        shape = RoundedCornerShape(24.dp),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("quick_notes_widget")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFFFFFFFF), Color(0xFF86868B))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.StickyNote2,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "QUICK SUBJECT NOTES",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppleTextTertiary,
                                letterSpacing = 0.8.sp
                            )

                            if (notesList.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(ApplePrimary.copy(alpha = 0.15f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${notesList.size} notes",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ApplePrimary
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Ephemeral Snippets & Reminders",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleTextPrimary
                        )
                    }
                }

                // Add Note Toggle Button
                IconButton(
                    onClick = { isAddingNote = !isAddingNote },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isAddingNote) AppleTextTertiary.copy(alpha = 0.15f)
                            else ApplePrimary.copy(alpha = 0.12f)
                        )
                        .testTag("toggle_add_quick_note")
                ) {
                    Icon(
                        imageVector = if (isAddingNote) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = "Add Note",
                        tint = if (isAddingNote) AppleTextSecondary else ApplePrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HorizontalDivider(color = AppleBorderLight.copy(alpha = 0.6f))

            // Expandable Add Note Input Form
            AnimatedVisibility(
                visible = isAddingNote,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    color = AppleCardBg,
                    shape = RoundedCornerShape(16.dp),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "ASSOCIATED CLASS SUBJECT:",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleTextTertiary,
                            letterSpacing = 0.6.sp
                        )

                        // Subject Selection Chips
                        val subjectOptions = remember(availableSubjects) {
                            if (availableSubjects.isEmpty()) listOf("General") else availableSubjects
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(subjectOptions) { subj ->
                                val isSelected = subj.equals(selectedSubject, ignoreCase = true)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedSubject = subj },
                                    label = {
                                        Text(
                                            text = subj,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ApplePrimary,
                                        selectedLabelColor = Color.Black,
                                        containerColor = AppleSurface,
                                        labelColor = AppleTextPrimary
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(32.dp)
                                )
                            }
                        }

                        // Note Content Input
                        OutlinedTextField(
                            value = noteContent,
                            onValueChange = { noteContent = it },
                            placeholder = {
                                Text(
                                    "Type quick snippet or reminder (e.g. Bring lab coat, Quiz on Ch 3)...",
                                    fontSize = 12.sp,
                                    color = AppleTextTertiary
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_note_input_field"),
                            maxLines = 3,
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (noteContent.isNotBlank()) {
                                        onAddNote(
                                            selectedSubject,
                                            "Quick Note",
                                            noteContent.trim()
                                        )
                                        noteContent = ""
                                        isAddingNote = false
                                    }
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ApplePrimary,
                                unfocusedBorderColor = AppleBorderLight,
                                focusedContainerColor = AppleSurface,
                                unfocusedContainerColor = AppleSurface
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = {
                                    if (noteContent.isNotBlank()) {
                                        onAddNote(
                                            selectedSubject,
                                            "Quick Note",
                                            noteContent.trim()
                                        )
                                        noteContent = ""
                                        isAddingNote = false
                                    }
                                },
                                enabled = noteContent.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ApplePrimary,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("save_quick_note_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Note", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // List of Notes
            if (notesList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.StickyNote2,
                            contentDescription = null,
                            tint = AppleTextTertiary,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "No Quick Notes Saved",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleTextPrimary
                        )
                        Text(
                            text = "Tap the '+' button above to save quick reminders per class",
                            fontSize = 11.sp,
                            color = AppleTextSecondary
                        )
                    }
                }
            } else {
                val dateFormat = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    notesList.take(5).forEach { note ->
                        Surface(
                            color = AppleCardBg,
                            shape = RoundedCornerShape(14.dp),
                            border = CardDefaults.outlinedCardBorder().copy(
                                brush = Brush.verticalGradient(listOf(AppleBorderLight, Color.White))
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_note_item_${note.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        // Subject Tag Pill
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(ApplePrimary.copy(alpha = 0.15f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = note.subject,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ApplePrimary
                                            )
                                        }

                                        Text(
                                            text = dateFormat.format(Date(note.timestamp)),
                                            fontSize = 10.sp,
                                            color = AppleTextTertiary
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = note.content,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = AppleTextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                IconButton(
                                    onClick = { onDeleteNote(note) },
                                    modifier = Modifier
                                        .size(30.dp)
                                        .testTag("delete_quick_note_${note.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Done / Delete Note",
                                        tint = ColorSuccess,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
