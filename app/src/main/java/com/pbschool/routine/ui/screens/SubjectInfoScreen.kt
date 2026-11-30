package com.pbschool.routine.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pbschool.routine.database.SubjectEntity
import com.pbschool.routine.model.SubjectCategory
import com.pbschool.routine.ui.components.ConfirmActionDialog
import com.pbschool.routine.ui.components.GreenSuccessBanner
import com.pbschool.routine.ui.theme.*
import com.pbschool.routine.viewmodel.SubjectViewModel

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SubjectInfoScreen(viewModel: SubjectViewModel) {
    val state by viewModel.uiState.collectAsState()
    var showAssignDialog by remember { mutableStateOf(false) }
    var showAddCustomDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<SubjectEntity?>(null) }

    if (state.pendingDeletionPrompt != null) {
        val prompt = state.pendingDeletionPrompt!!
        ConfirmActionDialog(
            title = "Subject Used in Published Routine",
            message = "'${prompt.subject.name}' is currently used in ${prompt.affectedCount} routine slot(s). Removing it will mark those routine slots as UNASSIGNED so you can review or reassign them.",
            confirmLabel = "Remove & Mark Unassigned",
            isDestructive = true,
            onConfirm = { viewModel.confirmPendingDeletion() },
            onDismiss = { viewModel.dismissPendingDeletion() }
        )
    }

    if (showAssignDialog) {
        val initialSelected = state.sectionSubjects.map { it.subjectId }.toSet()
        var selectedIds by remember(initialSelected) { mutableStateOf(initialSelected) }
        AlertDialog(
            onDismissRequest = { showAssignDialog = false },
            title = { Text("Assign Subjects to Section", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    SubjectCategory.entries.forEach { cat ->
                        val items = state.allSubjects.filter { it.category == cat }
                        if (items.isNotEmpty()) {
                            Text(cat.label, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = NavyPrimary, modifier = Modifier.padding(top = 8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items.forEach { subj ->
                                    val sel = selectedIds.contains(subj.id)
                                    FilterChip(
                                        selected = sel,
                                        onClick = {
                                            selectedIds = if (sel) selectedIds - subj.id else selectedIds + subj.id
                                        },
                                        label = { Text(subj.name, fontSize = 12.sp) }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.assignSubjectsToSelectedSection(selectedIds)
                        showAssignDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) {
                    Text("Assign Selected (${selectedIds.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAssignDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddCustomDialog) {
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf(SubjectCategory.GENERAL) }
        var beforeTiffin by remember { mutableStateOf(false) }
        var catExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddCustomDialog = false },
            title = { Text("Add Custom Subject", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Subject Name *") }, singleLine = true)
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Short Code (e.g. BNG)") }, singleLine = true)
                    ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                        OutlinedTextField(
                            value = cat.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Category") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                            SubjectCategory.entries.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(c.label) },
                                    onClick = { cat = c; catExpanded = false }
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = beforeTiffin, onCheckedChange = { beforeTiffin = it })
                        Text("Prefer before Tiffin break", fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addCustomSubject(name, code, cat, beforeTiffin)
                        showAddCustomDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) { Text("Add Subject") }
            },
            dismissButton = {
                TextButton(onClick = { showAddCustomDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (editingSubject != null) {
        var name by remember { mutableStateOf(editingSubject!!.name) }
        var code by remember { mutableStateOf(editingSubject!!.code) }
        var beforeTiffin by remember { mutableStateOf(editingSubject!!.isImportantBeforeTiffin) }
        AlertDialog(
            onDismissRequest = { editingSubject = null },
            title = { Text("Edit Subject", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Subject Name") }, singleLine = true)
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Subject Code") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = beforeTiffin, onCheckedChange = { beforeTiffin = it })
                        Text("Prefer before Tiffin break", fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateMasterSubject(
                            editingSubject!!.copy(name = name.trim(), code = code.trim().uppercase(), isImportantBeforeTiffin = beforeTiffin)
                        )
                        editingSubject = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { editingSubject = null }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NeutralBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.statusMessage != null) {
            item {
                GreenSuccessBanner(message = state.statusMessage!!, onDismiss = { viewModel.clearStatusMessage() })
            }
        }

        // Class & Section Selector
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("1. Select Class & Section", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = NavyPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.classes.forEach { cls ->
                            FilterChip(
                                selected = state.selectedClassId == cls.id,
                                onClick = { viewModel.selectClass(cls.id) },
                                label = { Text(cls.className) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val matchingSecs = state.sections.filter { it.classId == state.selectedClassId }
                    Text("Section:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        matchingSecs.forEach { sec ->
                            FilterChip(
                                selected = state.selectedSectionId == sec.id,
                                onClick = { viewModel.selectSection(sec.id) },
                                label = { Text("Section ${sec.sectionName}") }
                            )
                        }
                    }
                }
            }
        }

        // Action Buttons
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { showAssignDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Assign Subjects", fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = { showAddCustomDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("New Subject", fontSize = 13.sp)
                }
            }
        }

        // Assigned Section Subjects
        item {
            Text(
                text = "Subjects in Selected Section (${state.sectionSubjects.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = NavyPrimary
            )
        }

        val subjectMap = state.allSubjects.associateBy { it.id }
        items(state.sectionSubjects, key = { "${it.sectionId}_${it.subjectId}" }) { ss ->
            val subj = subjectMap[ss.subjectId] ?: return@items
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(10.dp)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${subj.name} (${subj.code})", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Category: ${subj.category.label}", fontSize = 12.sp, color = TextMuted)
                        }
                        IconButton(onClick = { editingSubject = subj }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Subject", tint = NavyPrimary)
                        }
                        IconButton(onClick = { viewModel.requestRemoveSubjectFromSection(subj) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove from Section", tint = ErrorRed)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Periods/week:", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        OutlinedButton(
                            onClick = {
                                if (ss.periodsPerWeek > 1) {
                                    viewModel.updateSectionSubjectLoad(subj.id, ss.periodsPerWeek - 1, ss.preferBeforeTiffin)
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                        ) { Text("-") }
                        Text("${ss.periodsPerWeek}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = NavyPrimary)
                        OutlinedButton(
                            onClick = {
                                viewModel.updateSectionSubjectLoad(subj.id, ss.periodsPerWeek + 1, ss.preferBeforeTiffin)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                        ) { Text("+") }
                    }
                }
            }
        }
    }
}
