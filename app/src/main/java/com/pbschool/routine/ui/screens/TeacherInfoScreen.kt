package com.pbschool.routine.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pbschool.routine.database.TeacherEntity
import com.pbschool.routine.model.*
import com.pbschool.routine.ui.components.ConfirmActionDialog
import com.pbschool.routine.ui.components.RedErrorBox
import com.pbschool.routine.ui.theme.*
import com.pbschool.routine.viewmodel.TeacherInfoUiState
import com.pbschool.routine.viewmodel.TeacherViewModel

@Composable
fun TeacherInfoScreen(viewModel: TeacherViewModel) {
    val state by viewModel.uiState.collectAsState()
    var teacherToDelete by remember { mutableStateOf<TeacherEntity?>(null) }

    if (teacherToDelete != null) {
        ConfirmActionDialog(
            title = "Delete Teacher",
            message = "Delete ${teacherToDelete!!.name}? Existing routine slots for this teacher will become unassigned.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteTeacher(teacherToDelete!!)
                teacherToDelete = null
            },
            onDismiss = { teacherToDelete = null }
        )
    }

    if (state.isEditorOpen) {
        TeacherEditorScreen(
            state = state,
            viewModel = viewModel,
            onRequestDelete = { teacherToDelete = it }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NeutralBackground)
            .padding(16.dp)
    ) {
        Button(
            onClick = { viewModel.openAddTeacher() },
            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Add Teacher", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (state.teachers.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("No teachers registered yet.", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Tap 'Add Teacher' above to register teachers with their Role, Appointment, Subjects, and Availability.", color = TextMuted, fontSize = 13.sp)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.teachers, key = { it.teacher.id }) { profile ->
                    val palette = teacherCardPaletteFor(profile.teacher.cardColorIndex)
                    val roleLabel = profile.role?.roleType?.label ?: "AT"
                    val apptLabel = profile.appointment?.appointmentGroup?.label ?: "Normal Section"
                    val classTeacherText = profile.classTeacherAssignment?.let { cta ->
                        val c = state.classes.firstOrNull { it.id == cta.classId }?.className ?: ""
                        val s = state.sections.firstOrNull { it.id == cta.sectionId }?.sectionName ?: ""
                        "Class Teacher: $c-$s"
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.container)
                            .border(1.5.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .clickable { viewModel.openEditTeacher(profile) }
                            .padding(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile.teacher.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextDark)
                            Text(
                                text = "$roleLabel • $apptLabel • ${profile.teacher.stream.label}",
                                fontSize = 12.5.sp,
                                color = palette.accent,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "WhatsApp: ${profile.teacher.whatsappMobile}",
                                fontSize = 12.sp,
                                color = TextMuted
                            )
                            if (profile.appointedSubjectNames.isNotEmpty()) {
                                Text(
                                    text = "Subjects: ${profile.appointedSubjectNames.joinToString(", ")}",
                                    fontSize = 12.sp,
                                    color = TextDark
                                )
                            }
                            if (classTeacherText != null) {
                                Text(
                                    text = classTeacherText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NavyPrimary
                                )
                            }
                        }
                        IconButton(onClick = { teacherToDelete = profile.teacher }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Teacher", tint = ErrorRed)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TeacherEditorScreen(
    state: TeacherInfoUiState,
    viewModel: TeacherViewModel,
    onRequestDelete: (TeacherEntity) -> Unit
) {
    val ed = state.editor
    var roleExpanded by remember { mutableStateOf(false) }
    var apptExpanded by remember { mutableStateOf(false) }
    var ctClassExpanded by remember { mutableStateOf(false) }
    var ctSecExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NeutralBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { viewModel.closeEditor() }) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = NavyPrimary)
            }
            Text(
                text = if (ed.editingTeacherId == null) "Add New Teacher" else "Edit Teacher Profile",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = NavyPrimary,
                modifier = Modifier.weight(1f)
            )
            if (ed.editingTeacherId != null) {
                IconButton(onClick = {
                    state.teachers.firstOrNull { it.teacher.id == ed.editingTeacherId }?.teacher?.let(onRequestDelete)
                    viewModel.closeEditor()
                }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorRed)
                }
            }
        }

        if (ed.errorMessage != null) {
            RedErrorBox(title = "Validation Error", messages = listOf(ed.errorMessage))
        }

        // A. Basic Information
        EditorSectionCard("A. Basic Information") {
            OutlinedTextField(
                value = ed.name,
                onValueChange = { v -> viewModel.updateEditor { it.copy(name = v) } },
                label = { Text("Teacher Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = ed.whatsappMobile,
                onValueChange = { v -> viewModel.updateEditor { it.copy(whatsappMobile = v) } },
                label = { Text("WhatsApp Mobile Number *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text("Teacher Stream *", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                TeacherStream.entries.forEach { stream ->
                    FilterChip(
                        selected = ed.stream == stream,
                        onClick = { viewModel.updateEditor { it.copy(stream = stream) } },
                        label = { Text(stream.label) }
                    )
                }
            }
        }

        // B. Teacher Role (Exact 5 options)
        EditorSectionCard("B. Teacher Role") {
            ExposedDropdownMenuBox(
                expanded = roleExpanded,
                onExpandedChange = { roleExpanded = !roleExpanded }
            ) {
                OutlinedTextField(
                    value = ed.roleType.label,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Select Teacher Role") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = roleExpanded,
                    onDismissRequest = { roleExpanded = false }
                ) {
                    TeacherRoleType.entries.forEach { role ->
                        DropdownMenuItem(
                            text = { Text(role.label) },
                            onClick = {
                                viewModel.updateEditor { it.copy(roleType = role) }
                                roleExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // C. Appointment (Exact 5 options)
        EditorSectionCard("C. Appointment") {
            ExposedDropdownMenuBox(
                expanded = apptExpanded,
                onExpandedChange = { apptExpanded = !apptExpanded }
            ) {
                OutlinedTextField(
                    value = ed.appointmentGroup.label,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Select Appointment") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = apptExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = apptExpanded,
                    onDismissRequest = { apptExpanded = false }
                ) {
                    AppointmentGroup.entries.forEach { grp ->
                        DropdownMenuItem(
                            text = { Text(grp.label) },
                            onClick = {
                                viewModel.updateEditor { it.copy(appointmentGroup = grp) }
                                apptExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // D. Class Teacher Assignment
        EditorSectionCard("D. Class Teacher Assignment (Optional)") {
            val selectedClass = state.classes.firstOrNull { it.id == ed.classTeacherClassId }
            val matchingSections = state.sections.filter { it.classId == ed.classTeacherClassId }
            val selectedSection = matchingSections.firstOrNull { it.id == ed.classTeacherSectionId }

            ExposedDropdownMenuBox(
                expanded = ctClassExpanded,
                onExpandedChange = { ctClassExpanded = !ctClassExpanded }
            ) {
                OutlinedTextField(
                    value = selectedClass?.className ?: "None (Leave Blank)",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Class") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = ctClassExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = ctClassExpanded,
                    onDismissRequest = { ctClassExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("None (Leave Blank)") },
                        onClick = {
                            viewModel.updateEditor { it.copy(classTeacherClassId = null, classTeacherSectionId = null) }
                            ctClassExpanded = false
                        }
                    )
                    state.classes.forEach { cls ->
                        DropdownMenuItem(
                            text = { Text(cls.className) },
                            onClick = {
                                val firstSec = state.sections.firstOrNull { it.classId == cls.id }?.id
                                viewModel.updateEditor { it.copy(classTeacherClassId = cls.id, classTeacherSectionId = firstSec) }
                                ctClassExpanded = false
                            }
                        )
                    }
                }
            }

            if (selectedClass != null) {
                Spacer(modifier = Modifier.height(8.dp))
                ExposedDropdownMenuBox(
                    expanded = ctSecExpanded,
                    onExpandedChange = { ctSecExpanded = !ctSecExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedSection?.sectionName ?: "Select Section",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Section") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = ctSecExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = ctSecExpanded,
                        onDismissRequest = { ctSecExpanded = false }
                    ) {
                        matchingSections.forEach { sec ->
                            DropdownMenuItem(
                                text = { Text("Section ${sec.sectionName}") },
                                onClick = {
                                    viewModel.updateEditor { it.copy(classTeacherSectionId = sec.id) }
                                    ctSecExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // E. Appointment Subject (Categorized for Indian & West Bengal Schools)
        EditorSectionCard("E. Appointment Subjects (Multi-select)") {
            SubjectCategory.entries.forEach { cat ->
                val catSubjects = state.subjects.filter { it.category == cat }
                if (catSubjects.isNotEmpty()) {
                    Text(
                        text = cat.label,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        color = NavyPrimary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        catSubjects.forEach { subj ->
                            val selected = ed.selectedSubjectIds.contains(subj.id)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val updated = if (selected) ed.selectedSubjectIds - subj.id else ed.selectedSubjectIds + subj.id
                                    viewModel.updateEditor { it.copy(selectedSubjectIds = updated) }
                                },
                                label = { Text(subj.name, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }
        }

        // F. Part-Time Teacher Rules
        if (ed.roleType == TeacherRoleType.PART_TIMER) {
            EditorSectionCard("F. Part-Time Teacher Rules") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Attends every selected school day?", modifier = Modifier.weight(1f), fontSize = 13.5.sp)
                    Switch(
                        checked = ed.attendsAllSchoolDays,
                        onCheckedChange = { all ->
                            viewModel.updateEditor {
                                it.copy(
                                    attendsAllSchoolDays = all,
                                    availableDays = if (all) state.schoolWorkingDays.map { d -> d.dayName }.toSet() else it.availableDays
                                )
                            }
                        }
                    )
                }

                if (!ed.attendsAllSchoolDays) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Select days this part-time teacher attends school:", fontSize = 12.5.sp, color = TextMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.schoolWorkingDays.forEach { d ->
                            val sel = ed.availableDays.contains(d.dayName)
                            FilterChip(
                                selected = sel,
                                onClick = {
                                    val next = if (sel) ed.availableDays - d.dayName else ed.availableDays + d.dayName
                                    viewModel.updateEditor { it.copy(availableDays = next) }
                                },
                                label = { Text(d.dayName) }
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Part-Time Scheduling Preference:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    PartTimeScheduleMode.entries.forEach { mode ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.updateEditor { it.copy(partTimeScheduleMode = mode) } }
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(
                                selected = ed.partTimeScheduleMode == mode,
                                onClick = { viewModel.updateEditor { it.copy(partTimeScheduleMode = mode) } }
                            )
                            Text(mode.label, fontSize = 13.sp)
                        }
                    }
                    if (ed.partTimeScheduleMode == PartTimeScheduleMode.FIXED_CLASS_ASSIGNMENT) {
                        Text("Select Fixed Class:", fontSize = 12.5.sp, color = TextMuted)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.classes.forEach { cls ->
                                FilterChip(
                                    selected = ed.fixedClassId == cls.id,
                                    onClick = { viewModel.updateEditor { it.copy(fixedClassId = cls.id) } },
                                    label = { Text(cls.className) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // G. HT and TIC Teaching Preferences
        if (ed.roleType == TeacherRoleType.HT || ed.roleType == TeacherRoleType.TIC) {
            EditorSectionCard("G. ${ed.roleType.label} Teaching Preferences") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Does this person want to take classes?", modifier = Modifier.weight(1f), fontSize = 13.5.sp)
                    Switch(
                        checked = ed.headWantsToTeach,
                        onCheckedChange = { wants -> viewModel.updateEditor { it.copy(headWantsToTeach = wants) } }
                    )
                }
                if (ed.headWantsToTeach) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Classes they can teach (leave empty for all):", fontSize = 12.5.sp, color = TextMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.classes.forEach { cls ->
                            val sel = ed.headPreferredClassIds.contains(cls.id)
                            FilterChip(
                                selected = sel,
                                onClick = {
                                    val next = if (sel) ed.headPreferredClassIds - cls.id else ed.headPreferredClassIds + cls.id
                                    viewModel.updateEditor { it.copy(headPreferredClassIds = next) }
                                },
                                label = { Text(cls.className) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Available Teaching Days:", fontSize = 12.5.sp, color = TextMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.schoolWorkingDays.forEach { d ->
                            val sel = ed.availableDays.contains(d.dayName)
                            FilterChip(
                                selected = sel,
                                onClick = {
                                    val next = if (sel) ed.availableDays - d.dayName else ed.availableDays + d.dayName
                                    viewModel.updateEditor { it.copy(availableDays = next) }
                                },
                                label = { Text(d.dayName) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ed.headMaxPeriodsPerDayText,
                            onValueChange = { v -> viewModel.updateEditor { it.copy(headMaxPeriodsPerDayText = v.filter(Char::isDigit)) } },
                            label = { Text("Preferred Max / Day") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ed.headMaxPeriodsPerWeekText,
                            onValueChange = { v -> viewModel.updateEditor { it.copy(headMaxPeriodsPerWeekText = v.filter(Char::isDigit)) } },
                            label = { Text("Preferred Max / Week") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Text(
                        text = "${ed.roleType.label} will NOT be assigned normal teaching periods, while remaining active for attendance and administrative oversight.",
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { viewModel.closeEditor() },
                modifier = Modifier.weight(1f)
            ) {
                Text("Cancel")
            }
            Button(
                onClick = { viewModel.saveTeacher() },
                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                modifier = Modifier.weight(1.5f)
            ) {
                Text("Save Teacher Profile", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun EditorSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = NavyPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}
