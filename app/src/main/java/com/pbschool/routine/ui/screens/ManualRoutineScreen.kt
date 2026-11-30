package com.pbschool.routine.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pbschool.routine.ui.components.GreenSuccessBanner
import com.pbschool.routine.ui.components.RedErrorBox
import com.pbschool.routine.ui.components.WarningBox
import com.pbschool.routine.ui.theme.*
import com.pbschool.routine.viewmodel.ManualRoutineViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ManualRoutineScreen(viewModel: ManualRoutineViewModel) {
    val state by viewModel.uiState.collectAsState()

    var dayExp by remember { mutableStateOf(false) }
    var periodExp by remember { mutableStateOf(false) }
    var subjectExp by remember { mutableStateOf(false) }
    var teacherExp by remember { mutableStateOf(false) }

    val subjectMap = state.allSubjects.associateBy { it.id }
    val teacherMap = state.teachers.associateBy { it.teacher.id }
    val sectionSubjects = state.sectionSubjects.mapNotNull { subjectMap[it.subjectId] }
        .ifEmpty { state.allSubjects }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NeutralBackground),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.statusMessage != null) {
            item {
                GreenSuccessBanner(message = state.statusMessage!!, onDismiss = { viewModel.clearStatus() })
            }
        }

        // Immediate RED Error Messages from Central RoutineValidator
        if (state.redErrors.isNotEmpty()) {
            item {
                RedErrorBox(
                    title = "Routine Validation Error",
                    messages = state.redErrors.map { err ->
                        if (err.suggestedCorrection.isNotBlank()) {
                            "${err.explanation} Fix: ${err.suggestedCorrection}"
                        } else {
                            err.explanation
                        }
                    }
                )
            }
        }

        if (state.warnings.isNotEmpty()) {
            item {
                WarningBox(
                    title = "Routine Warnings",
                    messages = state.warnings.map { it.explanation }
                )
            }
        }

        // Structured Timetable Editor Form
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Manual Routine Editor", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NavyPrimary)

                    // Day Selector
                    ExposedDropdownMenuBox(expanded = dayExp, onExpandedChange = { dayExp = !dayExp }) {
                        OutlinedTextField(
                            value = state.selectedDay,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("1. School Day") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dayExp) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = dayExp, onDismissRequest = { dayExp = false }) {
                            state.workingDays.forEach { d ->
                                DropdownMenuItem(
                                    text = { Text(d.dayName) },
                                    onClick = { viewModel.selectDay(d.dayName); dayExp = false }
                                )
                            }
                        }
                    }

                    // Class Selector
                    Text("2. Class:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.classes.forEach { cls ->
                            FilterChip(
                                selected = state.selectedClassId == cls.id,
                                onClick = { viewModel.selectClass(cls.id) },
                                label = { Text(cls.className) }
                            )
                        }
                    }

                    // Section Selector
                    Text("3. Section:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    val matchingSecs = state.sections.filter { it.classId == state.selectedClassId }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        matchingSecs.forEach { sec ->
                            FilterChip(
                                selected = state.selectedSectionId == sec.id,
                                onClick = { viewModel.selectSection(sec.id) },
                                label = { Text("Section ${sec.sectionName}") }
                            )
                        }
                    }

                    // Period Selector
                    ExposedDropdownMenuBox(expanded = periodExp, onExpandedChange = { periodExp = !periodExp }) {
                        val pObj = state.periods.firstOrNull { it.periodNumber == state.selectedPeriodNumber }
                        OutlinedTextField(
                            value = "Period ${state.selectedPeriodNumber}" + (pObj?.let { " (${it.startTime}–${it.endTime})" } ?: ""),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("4. Period") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = periodExp) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = periodExp, onDismissRequest = { periodExp = false }) {
                            state.periods.sortedBy { it.periodNumber }.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text("Period ${p.periodNumber} (${p.startTime}–${p.endTime})") },
                                    onClick = { viewModel.selectPeriod(p.periodNumber); periodExp = false }
                                )
                            }
                        }
                    }

                    // Subject Selector
                    ExposedDropdownMenuBox(expanded = subjectExp, onExpandedChange = { subjectExp = !subjectExp }) {
                        val sName = state.selectedSubjectId?.let { subjectMap[it]?.name } ?: "Select Subject"
                        OutlinedTextField(
                            value = sName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("5. Subject") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subjectExp) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = subjectExp, onDismissRequest = { subjectExp = false }) {
                            sectionSubjects.forEach { subj ->
                                DropdownMenuItem(
                                    text = { Text("${subj.name} (${subj.category.label})") },
                                    onClick = { viewModel.selectSubject(subj.id); subjectExp = false }
                                )
                            }
                        }
                    }

                    // Teacher Selector
                    ExposedDropdownMenuBox(expanded = teacherExp, onExpandedChange = { teacherExp = !teacherExp }) {
                        val tName = state.selectedTeacherId?.let { teacherMap[it]?.teacher?.name } ?: "Select Teacher"
                        OutlinedTextField(
                            value = tName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("6. Teacher") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = teacherExp) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = teacherExp, onDismissRequest = { teacherExp = false }) {
                            state.teachers.forEach { tp ->
                                val suitableTag = if (state.selectedSubjectId != null && tp.appointedSubjectIds.contains(state.selectedSubjectId)) {
                                    " [Appointed]"
                                } else ""
                                DropdownMenuItem(
                                    text = { Text("${tp.teacher.name} (${tp.role?.roleType?.label ?: "AT"})$suitableTag") },
                                    onClick = { viewModel.selectTeacher(tp.teacher.id); teacherExp = false }
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = state.acceptFallbackOverride,
                            onCheckedChange = { viewModel.setAcceptFallback(it) }
                        )
                        Text("Explicitly accept documented fallback assignment if outside teacher's appointed subject/group", fontSize = 12.sp)
                    }

                    // Save, Update, Delete Buttons
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { viewModel.saveOrUpdateEntry() },
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                            modifier = Modifier.weight(1.4f)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (state.editingEntryId != null) "Update Entry" else "Save Entry", fontWeight = FontWeight.Bold)
                        }
                        if (state.editingEntryId != null) {
                            OutlinedButton(
                                onClick = { viewModel.deleteCurrentEntry() },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        }

        // Current Section Day Schedule (Tap to load into editor)
        item {
            val cName = state.classes.firstOrNull { it.id == state.selectedClassId }?.className ?: "Class"
            val sName = state.sections.firstOrNull { it.id == state.selectedSectionId }?.sectionName ?: ""
            Text(
                text = "Current Entries: $cName-$sName on ${state.selectedDay} (Tap to Edit)",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = NavyPrimary
            )
        }

        val dayEntries = state.routineEntries.filter {
            it.sectionId == state.selectedSectionId && it.dayOfWeek.equals(state.selectedDay, ignoreCase = true)
        }.sortedBy { it.periodNumber }

        if (dayEntries.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = "No entries yet for ${state.selectedDay}. Use the form above to add periods.",
                        color = TextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(dayEntries, key = { it.id }) { entry ->
                val subjName = entry.subjectId?.let { subjectMap[it]?.name } ?: "UNASSIGNED"
                val tName = entry.teacherId?.let { teacherMap[it]?.teacher?.name } ?: "No Teacher"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (entry.isUnassigned) ErrorRedBg else Color.White, RoundedCornerShape(10.dp))
                        .border(1.dp, if (entry.isUnassigned) ErrorRed else BorderGray, RoundedCornerShape(10.dp))
                        .clickable { viewModel.loadEntryForEditing(entry) }
                        .padding(12.dp)
                ) {
                    Text(
                        text = "P${entry.periodNumber}",
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary,
                        modifier = Modifier.width(36.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(subjName, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(tName, fontSize = 12.5.sp, color = TextMuted)
                    }
                    Text("Tap to Edit", fontSize = 11.5.sp, color = NavySecondary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
