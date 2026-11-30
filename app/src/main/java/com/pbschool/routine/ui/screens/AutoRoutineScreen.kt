package com.pbschool.routine.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pbschool.routine.database.RoutineEntry
import com.pbschool.routine.model.RoutineMode
import com.pbschool.routine.ui.components.ConfirmActionDialog
import com.pbschool.routine.ui.components.GreenSuccessBanner
import com.pbschool.routine.ui.components.RedErrorBox
import com.pbschool.routine.ui.components.WarningBox
import com.pbschool.routine.ui.theme.*
import com.pbschool.routine.viewmodel.AutoRoutineViewModel

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AutoRoutineScreen(viewModel: AutoRoutineViewModel) {
    val state by viewModel.uiState.collectAsState()
    var editingSlot by remember { mutableStateOf<RoutineEntry?>(null) }
    var showPublishIncompleteConfirm by remember { mutableStateOf(false) }

    if (showPublishIncompleteConfirm) {
        ConfirmActionDialog(
            title = "Publish Routine With Warnings/Unassigned Slots?",
            message = "This generated routine still has unassigned periods or validation errors. It is recommended to resolve them first. Save anyway?",
            confirmLabel = "Save Reviewed Routine",
            isDestructive = true,
            onConfirm = {
                viewModel.publishGeneratedRoutine(allowIncompletePublish = true)
                showPublishIncompleteConfirm = false
            },
            onDismiss = { showPublishIncompleteConfirm = false }
        )
    }

    if (editingSlot != null) {
        val slot = editingSlot!!
        var selSubj by remember { mutableStateOf(slot.subjectId) }
        var selTeacher by remember { mutableStateOf(slot.teacherId) }
        var subjExp by remember { mutableStateOf(false) }
        var teacherExp by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { editingSlot = null },
            title = { Text("Edit Generated Slot (${slot.dayOfWeek} P${slot.periodNumber})", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExposedDropdownMenuBox(expanded = subjExp, onExpandedChange = { subjExp = !subjExp }) {
                        val sName = state.subjects.firstOrNull { it.id == selSubj }?.name ?: "Select Subject"
                        OutlinedTextField(
                            value = sName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Subject") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subjExp) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = subjExp, onDismissRequest = { subjExp = false }) {
                            state.subjects.forEach { subj ->
                                DropdownMenuItem(
                                    text = { Text(subj.name) },
                                    onClick = { selSubj = subj.id; subjExp = false }
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(expanded = teacherExp, onExpandedChange = { teacherExp = !teacherExp }) {
                        val tName = state.teachers.firstOrNull { it.teacher.id == selTeacher }?.teacher?.name ?: "Select Teacher"
                        OutlinedTextField(
                            value = tName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Teacher") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = teacherExp) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = teacherExp, onDismissRequest = { teacherExp = false }) {
                            state.teachers.forEach { tp ->
                                DropdownMenuItem(
                                    text = { Text("${tp.teacher.name} (${tp.role?.roleType?.label ?: "AT"})") },
                                    onClick = { selTeacher = tp.teacher.id; teacherExp = false }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateDraftSlot(slot.sectionId, slot.dayOfWeek, slot.periodNumber, selSubj, selTeacher)
                        editingSlot = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) { Text("Update Slot") }
            },
            dismissButton = {
                TextButton(onClick = { editingSlot = null }) { Text("Cancel") }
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
                GreenSuccessBanner(message = state.statusMessage!!, onDismiss = { viewModel.clearMessages() })
            }
        }
        if (state.errorMessage != null) {
            item {
                RedErrorBox(title = "Generation Notice", messages = listOf(state.errorMessage!!))
            }
        }

        // Mode Selection Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Automatic Routine Generator", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NavyPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Generates flexible daily routines (no fixed identical weekly column), avoids double-booking, enforces same-subject same-day teacher consistency, prioritizes Bengali/English/Math before tiffin, and balances teacher workloads.",
                        fontSize = 12.5.sp,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.mode == RoutineMode.ALL_CLASSES,
                            onClick = { viewModel.setMode(RoutineMode.ALL_CLASSES) },
                            label = { Text("Mode A: All Classes & Sections") }
                        )
                        FilterChip(
                            selected = state.mode == RoutineMode.SINGLE_CLASS,
                            onClick = { viewModel.setMode(RoutineMode.SINGLE_CLASS) },
                            label = { Text("Mode B: Single Class & Section") }
                        )
                    }

                    if (state.mode == RoutineMode.SINGLE_CLASS) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Select Class:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.classes.forEach { cls ->
                                FilterChip(
                                    selected = state.selectedClassId == cls.id,
                                    onClick = { viewModel.selectClass(cls.id) },
                                    label = { Text(cls.className) }
                                )
                            }
                        }
                        val secs = state.sections.filter { it.classId == state.selectedClassId }
                        Text("Select Section:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            secs.forEach { sec ->
                                FilterChip(
                                    selected = state.selectedSectionId == sec.id,
                                    onClick = { viewModel.selectSection(sec.id) },
                                    label = { Text("Section ${sec.sectionName}") }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { viewModel.generateRoutine() },
                        enabled = !state.isGenerating,
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (state.isGenerating) "Generating..." else "Generate Routine Preview", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        val report = state.generationReport
        if (report != null) {
            // Generation Summary Card
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Generation Report: ${report.targetDescription}", fontWeight = FontWeight.Bold, fontSize = 15.5.sp, color = NavyPrimary)
                        Text("Total Period Slots: ${report.totalSlots}", fontSize = 13.5.sp)
                        Text("Successful Assignments: ${report.successfulAssignments}", color = SuccessGreen, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        if (report.fallbackAssignments > 0) {
                            Text("Fallback Assignments (Marked): ${report.fallbackAssignments}", color = WarningAmber, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        }
                        if (report.unassignedPeriods > 0) {
                            Text("Unassigned Periods: ${report.unassignedPeriods}", color = ErrorRed, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        }

                        if (report.validationResult.errors.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            RedErrorBox(
                                title = "Routine Errors (${report.validationResult.errors.size})",
                                messages = report.validationResult.errors.map { it.explanation }
                            )
                        }

                        if (report.validationResult.warnings.isNotEmpty() || report.shortageNotes.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            WarningBox(
                                title = "Warnings & Shortage Notes",
                                messages = (report.shortageNotes + report.validationResult.warnings.map { it.explanation }).distinct()
                            )
                        }

                        if (report.specialSubjectStatuses.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Sports / Computer / Drawing Status (Classes V–X):", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = NavyPrimary)
                            report.specialSubjectStatuses.forEach { st ->
                                val col = if (st.satisfied) SuccessGreen else ErrorRed
                                Text(
                                    text = "• ${st.className}-${st.sectionName} ${st.subjectName}: ${st.note}",
                                    color = col,
                                    fontSize = 12.5.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Weekly Teacher Workload Distribution:", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = NavyPrimary)
                        report.teacherWorkloads.forEach { wl ->
                            Text(
                                text = "• ${wl.teacherName} (${wl.roleType.label}): ${wl.totalWeeklyPeriods} periods/week (daily ${wl.minDailyPeriods}–${wl.maxDailyPeriods})",
                                fontSize = 12.5.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                if (report.canPublishDirectly) {
                                    viewModel.publishGeneratedRoutine(false)
                                } else {
                                    showPublishIncompleteConfirm = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (report.canPublishDirectly) SuccessGreen else WarningAmber
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Publish, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (report.canPublishDirectly) "Approve & Publish Routine" else "Review Complete — Save Routine",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Editable Routine Grid Preview per Section
            val classMap = state.classes.associateBy { it.id }
            val sectionMap = state.sections.associateBy { it.id }
            val subjectMap = state.subjects.associateBy { it.id }
            val teacherMap = state.teachers.associateBy { it.teacher.id }
            val groupedBySection = state.editableDraftEntries.groupBy { it.sectionId }

            groupedBySection.forEach { (secId, entries) ->
                item(key = "preview_$secId") {
                    val sec = sectionMap[secId]
                    val cls = sec?.let { classMap[it.classId] }
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(12.dp)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "${cls?.className ?: "Class"} - Section ${sec?.sectionName ?: ""} (Tap any cell to edit)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                color = NavyPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                Row {
                                    DraftGridCell("Day", "", 80.dp, true, false, false) {}
                                    state.periods.sortedBy { it.periodNumber }.forEach { p ->
                                        DraftGridCell("P${p.periodNumber}", "${p.startTime}-${p.endTime}", 104.dp, true, false, false) {}
                                    }
                                }
                                state.workingDays.forEach { d ->
                                    Row {
                                        DraftGridCell(d.dayName, "", 80.dp, true, false, false) {}
                                        state.periods.sortedBy { it.periodNumber }.forEach { p ->
                                            val e = entries.firstOrNull { it.dayOfWeek == d.dayName && it.periodNumber == p.periodNumber }
                                            if (e == null) {
                                                DraftGridCell("—", "", 104.dp, false, false, false) {}
                                            } else {
                                                val sName = e.subjectId?.let { subjectMap[it]?.name } ?: "UNASSIGNED"
                                                val tName = if (e.isUnassigned) "UNASSIGNED" else e.teacherId?.let { teacherMap[it]?.teacher?.name } ?: ""
                                                DraftGridCell(
                                                    line1 = sName,
                                                    line2 = tName,
                                                    width = 104.dp,
                                                    isHeader = false,
                                                    isRed = e.isUnassigned,
                                                    isFallback = e.isFallbackAssignment,
                                                    onClick = { editingSlot = e }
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
        }
    }
}

@Composable
private fun DraftGridCell(
    line1: String,
    line2: String,
    width: androidx.compose.ui.unit.Dp,
    isHeader: Boolean,
    isRed: Boolean,
    isFallback: Boolean,
    onClick: () -> Unit
) {
    val bg = when {
        isRed -> ErrorRedBg
        isFallback -> WarningAmberBg
        isHeader -> NavyLightContainer
        else -> Color.White
    }
    Column(
        modifier = Modifier
            .width(width)
            .height(54.dp)
            .background(bg)
            .border(0.6.dp, BorderGray)
            .clickable(enabled = !isHeader, onClick = onClick)
            .padding(5.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = line1,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (isRed) ErrorRed else if (isFallback) WarningAmber else NavyPrimary,
            maxLines = 1
        )
        if (line2.isNotBlank()) {
            Text(text = line2, fontSize = 10.sp, color = TextMuted, maxLines = 1)
        }
    }
}
