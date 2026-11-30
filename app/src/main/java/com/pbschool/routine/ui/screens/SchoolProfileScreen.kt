package com.pbschool.routine.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pbschool.routine.model.DayName
import com.pbschool.routine.model.HeadDesignation
import com.pbschool.routine.ui.components.ConfirmActionDialog
import com.pbschool.routine.ui.components.GreenSuccessBanner
import com.pbschool.routine.ui.components.RedErrorBox
import com.pbschool.routine.ui.components.WarningBox
import com.pbschool.routine.ui.theme.*
import com.pbschool.routine.utils.TimeUtils
import com.pbschool.routine.viewmodel.BackupUiState
import com.pbschool.routine.viewmodel.SchoolProfileFormState
import com.pbschool.routine.viewmodel.SchoolProfileViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SchoolProfileScreen(
    viewModel: SchoolProfileViewModel,
    backupState: BackupUiState,
    isFirstTimeSetup: Boolean,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onProfileSaved: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    if (state.showImpactConfirmDialog && state.impactWarning != null) {
        ConfirmActionDialog(
            title = "Routine Regeneration Notice",
            message = state.impactWarning!!.warningMessages.joinToString("\n\n") +
                "\n\nExisting academic data will NOT be deleted. Proceed with saving School Profile?",
            confirmLabel = "Save Profile",
            onConfirm = { viewModel.confirmSaveWithImpact(onProfileSaved) },
            onDismiss = { viewModel.dismissImpactDialog() }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NeutralBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (isFirstTimeSetup) {
            Card(
                colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "First-Time School Profile Setup",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Complete and save your school details below to unlock the School Admin Dashboard.",
                        color = Color(0xFFDCE6F5),
                        fontSize = 13.sp
                    )
                }
            }
        }

        if (state.saveSuccessMessage != null) {
            GreenSuccessBanner(message = state.saveSuccessMessage!!)
        }

        if (state.validationErrors.isNotEmpty()) {
            RedErrorBox(
                title = "Please Fix School Profile Errors",
                messages = state.validationErrors
            )
        }

        // Section 1: School Identity & Head
        ProfileCard(title = "1. School Identity & Head") {
            OutlinedTextField(
                value = state.schoolName,
                onValueChange = { v -> viewModel.updateField { it.copy(schoolName = v) } },
                label = { Text("School Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text("Head Designation *", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 6.dp)) {
                HeadDesignation.entries.forEach { desig ->
                    FilterChip(
                        selected = state.headDesignation == desig,
                        onClick = { viewModel.updateField { it.copy(headDesignation = desig) } },
                        label = { Text(desig.label) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = state.headName,
                onValueChange = { v -> viewModel.updateField { it.copy(headName = v) } },
                label = { Text("Name of ${state.headDesignation.label} *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = state.totalTeachersText,
                onValueChange = { v -> viewModel.updateField { it.copy(totalTeachersText = v.filter(Char::isDigit)) } },
                label = { Text("Total Number of Teachers") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Section 2: Classes & Sections
        ProfileCard(title = "2. Classes & Sections") {
            OutlinedTextField(
                value = state.totalClassesText,
                onValueChange = { v -> viewModel.applyTotalClasses(v.filter(Char::isDigit)) },
                label = { Text("Total Number of Classes (1–20)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            state.classConfigs.forEachIndexed { idx, cfg ->
                Surface(
                    color = NeutralBackground,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Class #${idx + 1}", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = NavyPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = cfg.className,
                                onValueChange = { name ->
                                    viewModel.updateClassConfig(idx, cfg.copy(className = name))
                                },
                                label = { Text("Class Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f)
                            )
                            OutlinedTextField(
                                value = cfg.sectionCount.toString(),
                                onValueChange = { sc ->
                                    val num = sc.filter(Char::isDigit).toIntOrNull()?.coerceIn(1, 10) ?: 1
                                    viewModel.updateClassConfig(idx, cfg.copy(sectionCount = num))
                                },
                                label = { Text("Sections") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = cfg.sectionNamesCsv,
                            onValueChange = { csv ->
                                viewModel.updateClassConfig(idx, cfg.copy(sectionNamesCsv = csv))
                            },
                            label = { Text("Section Names (comma-separated, e.g. A, B, C)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Section 3: Working Days
        ProfileCard(title = "3. School Working Days") {
            Text("Default is Monday to Saturday. Tap to customize:", fontSize = 12.5.sp, color = TextMuted)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DayName.entries.forEach { day ->
                    val selected = state.selectedWorkingDays.contains(day)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val updated = if (selected) state.selectedWorkingDays - day else state.selectedWorkingDays + day
                            viewModel.updateField { it.copy(selectedWorkingDays = updated) }
                        },
                        label = { Text(day.fullName) }
                    )
                }
            }
        }

        // Section 4: School Timings, Periods & Tiffin Break
        ProfileCard(title = "4. School Timings, Periods & Tiffin") {
            Text(
                text = "Use 24-hour HH:mm (e.g. 11:00, 16:00) or 12-hour hh:mm AM/PM.",
                fontSize = 12.sp,
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.openTime,
                    onValueChange = { v -> viewModel.updateField { it.copy(openTime = v) } },
                    label = { Text("Opening (${TimeUtils.format24To12(state.openTime)})") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.closeTime,
                    onValueChange = { v -> viewModel.updateField { it.copy(closeTime = v) } },
                    label = { Text("Closing (${TimeUtils.format24To12(state.closeTime)})") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.periodsPerDayText,
                    onValueChange = { v -> viewModel.updateField { it.copy(periodsPerDayText = v.filter(Char::isDigit)) } },
                    label = { Text("Periods / Day") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.tiffinAfterPeriodText,
                    onValueChange = { v -> viewModel.updateField { it.copy(tiffinAfterPeriodText = v.filter(Char::isDigit)) } },
                    label = { Text("Tiffin After Period #") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.tiffinStartTime,
                    onValueChange = { v -> viewModel.updateField { it.copy(tiffinStartTime = v) } },
                    label = { Text("Tiffin Start") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = state.tiffinEndTime,
                    onValueChange = { v -> viewModel.updateField { it.copy(tiffinEndTime = v) } },
                    label = { Text("Tiffin End") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = { viewModel.recalculatePeriodTimingsAutomatically() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Calculate, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Auto-Calculate All Period Timings")
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Period Schedule (Manually Editable)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(6.dp))
            state.periodSlots.forEach { slot ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Text(
                        text = "P${slot.periodNumber}",
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary,
                        modifier = Modifier.width(34.dp)
                    )
                    OutlinedTextField(
                        value = slot.startTime,
                        onValueChange = { s -> viewModel.updateSinglePeriodTime(slot.periodNumber, s, slot.endTime) },
                        label = { Text("Start") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = slot.endTime,
                        onValueChange = { e -> viewModel.updateSinglePeriodTime(slot.periodNumber, slot.startTime, e) },
                        label = { Text("End") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (slot.periodNumber.toString() == state.tiffinAfterPeriodText) {
                    Surface(
                        color = WarningAmberBg,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = "TIFFIN BREAK: ${TimeUtils.format24To12(state.tiffinStartTime)} – ${TimeUtils.format24To12(state.tiffinEndTime)}",
                            color = WarningAmber,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Section 5: Weekly Sports, Computer, Drawing Requirements (Classes V-X)
        ProfileCard(title = "5. Classes V–X Weekly Requirements") {
            SwitchRow(
                label = "Require at least 1 Sports / PE period per week",
                checked = state.requireSportsWeeklyForVToX,
                onCheckedChange = { c -> viewModel.updateField { it.copy(requireSportsWeeklyForVToX = c) } }
            )
            SwitchRow(
                label = "Require at least 1 Computer period per week",
                checked = state.requireComputerWeeklyForVToX,
                onCheckedChange = { c -> viewModel.updateField { it.copy(requireComputerWeeklyForVToX = c) } }
            )
            SwitchRow(
                label = "Require at least 1 Drawing period per week",
                checked = state.requireDrawingWeeklyForVToX,
                onCheckedChange = { c -> viewModel.updateField { it.copy(requireDrawingWeeklyForVToX = c) } }
            )
        }

        // Section 6: WhatsApp Teacher Group Configuration
        ProfileCard(title = "6. WhatsApp Teacher Group Configuration") {
            OutlinedTextField(
                value = state.whatsappGroupName,
                onValueChange = { v -> viewModel.updateField { it.copy(whatsappGroupName = v) } },
                label = { Text("Configured Teacher WhatsApp Group Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.whatsappGroupNote,
                onValueChange = { v -> viewModel.updateField { it.copy(whatsappGroupNote = v) } },
                label = { Text("Group Invite Link / Notes (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            SwitchRow(
                label = "Enable Official WhatsApp Business Cloud API (Optional)",
                checked = state.enableCloudApiIntegration,
                onCheckedChange = { c -> viewModel.updateField { it.copy(enableCloudApiIntegration = c) } }
            )
            if (state.enableCloudApiIntegration) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = state.cloudApiPhoneNumberId,
                    onValueChange = { v -> viewModel.updateField { it.copy(cloudApiPhoneNumberId = v) } },
                    label = { Text("Meta Cloud API Phone Number ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = state.cloudApiRecipientId,
                    onValueChange = { v -> viewModel.updateField { it.copy(cloudApiRecipientId = v) } },
                    label = { Text("Official Business Recipient / Channel ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(
                    text = "Standard WhatsApp groups do not support automated REST messaging. The app uses Android's official Share-to-WhatsApp workflow pre-filled for your configured Teacher Group after Admin confirmation.",
                    fontSize = 12.sp,
                    color = TextMuted
                )
            }
        }

        // Section 7: Offline Backup & Restore
        if (!isFirstTimeSetup) {
            ProfileCard(title = "7. Offline Local Backup & Restore") {
                if (backupState.statusMessage != null) {
                    if (backupState.isError) {
                        RedErrorBox(title = "Backup Error", messages = listOf(backupState.statusMessage!!))
                    } else {
                        GreenSuccessBanner(message = backupState.statusMessage!!)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onExportBackup,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export Backup")
                    }
                    OutlinedButton(
                        onClick = onRestoreBackup,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore Backup")
                    }
                }
            }
        }

        Button(
            onClick = { viewModel.saveProfile(onProfileSaved) },
            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Icon(Icons.Default.Save, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isFirstTimeSetup) "Save School Profile & Open Dashboard" else "Update School Profile",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun ProfileCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.5.sp, color = NavyPrimary)
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(label, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
