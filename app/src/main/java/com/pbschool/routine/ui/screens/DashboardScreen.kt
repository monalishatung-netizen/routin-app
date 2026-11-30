package com.pbschool.routine.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pbschool.routine.model.AffectedPeriodSlot
import com.pbschool.routine.model.DashboardTeacherItem
import com.pbschool.routine.model.SubstituteCandidate
import com.pbschool.routine.ui.components.GreenSuccessBanner
import com.pbschool.routine.ui.theme.*
import com.pbschool.routine.viewmodel.DashboardUiState
import com.pbschool.routine.viewmodel.DashboardViewModel

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onNavigateToTeachers: () -> Unit,
    onNavigateToAutoRoutine: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    // Substitute Picker Bottom Sheet / Dialog when Admin taps a RED affected period box
    if (state.selectedSlotForSubstitute != null) {
        SubstitutePickerDialog(
            slot = state.selectedSlotForSubstitute!!,
            candidates = state.rankedSubstitutes,
            onConfirmSubstitute = { viewModel.confirmSubstitute(it) },
            onDismiss = { viewModel.dismissSubstitutePicker() }
        )
    }

    // Admin confirmation dialog before sending substitute message to Teacher WhatsApp Group
    if (state.pendingSubstituteNotification != null) {
        val pending = state.pendingSubstituteNotification!!
        var cloudToken by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { viewModel.dismissPendingSubstituteWhatsApp() },
            title = { Text("Notify Teacher WhatsApp Group?", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = "Target Group: ${pending.groupName}",
                        fontWeight = FontWeight.SemiBold,
                        color = NavyPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = NeutralBackground,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = pending.messageBody,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    if (state.whatsAppSettings?.enableCloudApiIntegration == true) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = cloudToken,
                            onValueChange = { cloudToken = it },
                            label = { Text("Cloud API Bearer Token (leave blank for WhatsApp Share)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.sendPendingSubstituteWhatsApp(cloudToken) },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send to Group")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPendingSubstituteWhatsApp() }) {
                    Text("Skip Notification")
                }
            }
        )
    }

    // Daily HT/TIC Report Dialog
    if (state.showDailyReportDialog && state.dailyReportPayload != null) {
        val payload = state.dailyReportPayload!!
        var cloudToken by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { viewModel.dismissDailyReportDialog() },
            title = { Text("Daily HT/TIC Class & Substitute Report", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Review before sending to ${state.whatsAppSettings?.groupName ?: "Teacher Group"}:",
                        fontSize = 12.5.sp,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = NeutralBackground,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = payload.formattedWhatsAppText,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    if (state.whatsAppSettings?.enableCloudApiIntegration == true) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = cloudToken,
                            onValueChange = { cloudToken = it },
                            label = { Text("Cloud API Bearer Token (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.sendDailyReportToWhatsAppGroup(cloudToken) },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Confirm & Send to Group")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissDailyReportDialog() }) {
                    Text("Close")
                }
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
                GreenSuccessBanner(
                    message = state.statusMessage!!,
                    onDismiss = { viewModel.clearStatusMessage() }
                )
            }
        }

        // Live Date & Live Auto-Refreshing Clock Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.currentDateText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (state.isWorkingDayToday) {
                                "Active School Day (${state.todayDayName})"
                            } else {
                                "Holiday / Non-Working Day (${state.todayDayName})"
                            },
                            fontSize = 13.sp,
                            color = if (state.isWorkingDayToday) SuccessGreen else WarningAmber,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Surface(
                        color = NavyLightContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = state.currentTimeText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // Daily HT/TIC Summary Action Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { viewModel.openDailyReportDialog() },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Daily HT/TIC Chart & WhatsApp", fontSize = 13.sp)
                }
            }
        }

        // Affected Periods Section (RED = Unassigned, GREEN = Substitute Confirmed)
        if (state.affectedPeriods.isNotEmpty()) {
            item {
                Text(
                    text = "Affected Periods for Absent Teachers (${state.affectedPeriods.count { it.substituteAssignment == null }} Unassigned)",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )
            }
            items(state.affectedPeriods, key = { it.routineEntryId }) { slot ->
                AffectedPeriodCard(
                    slot = slot,
                    onClick = { viewModel.openSubstitutePicker(slot) }
                )
            }
        }

        // Teacher Attendance List (Colourful Cards + Absent Button)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Teacher Attendance (${state.teacherItems.size})",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )
                val absentCount = state.teacherItems.count { it.isAbsentToday }
                if (absentCount > 0) {
                    Text(
                        text = "$absentCount Absent",
                        color = ErrorRed,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        if (state.teacherItems.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No teachers added yet.",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Add teachers in Teacher Information and generate a routine to manage daily attendance and substitutes.",
                            fontSize = 13.sp,
                            color = TextMuted
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onNavigateToTeachers,
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                            ) {
                                Text("Add Teachers")
                            }
                            OutlinedButton(onClick = onNavigateToAutoRoutine) {
                                Text("Auto Routine")
                            }
                        }
                    }
                }
            }
        } else {
            items(state.teacherItems, key = { it.teacher.id }) { item ->
                DashboardTeacherCard(
                    item = item,
                    onToggleAbsent = { markAbsent ->
                        viewModel.toggleTeacherAbsent(item.teacher.id, markAbsent)
                    },
                    onTapAffectedSlot = { slot ->
                        viewModel.openSubstitutePicker(slot)
                    }
                )
            }
        }
    }
}

@Composable
private fun DashboardTeacherCard(
    item: DashboardTeacherItem,
    onToggleAbsent: (Boolean) -> Unit,
    onTapAffectedSlot: (AffectedPeriodSlot) -> Unit
) {
    val palette = teacherCardPaletteFor(item.cardColorIndex)
    val bgColor = if (item.isAbsentToday) ErrorRedBg else palette.container
    val borderColor = if (item.isAbsentToday) ErrorRed else palette.accent.copy(alpha = 0.45f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.teacher.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (item.isAbsentToday) ErrorRed else TextDark
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${item.roleType.label} • ${item.appointmentGroup.label} • ${item.assignedPeriodCountToday} period(s) today",
                    fontSize = 12.5.sp,
                    color = TextMuted
                )
            }
            if (item.isAbsentToday) {
                Button(
                    onClick = { onToggleAbsent(false) },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Mark Present", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = { onToggleAbsent(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("Absent", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (item.isAbsentToday && item.affectedSlots.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            item.affectedSlots.forEach { slot ->
                AffectedPeriodCard(
                    slot = slot,
                    onClick = { onTapAffectedSlot(slot) },
                    modifier = Modifier.padding(vertical = 3.dp)
                )
            }
        } else if (item.isAbsentToday) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Marked Absent today (No scheduled periods in today's routine).",
                fontSize = 12.sp,
                color = ErrorRed,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun AffectedPeriodCard(
    slot: AffectedPeriodSlot,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasSubstitute = slot.substituteAssignment != null && slot.substituteTeacherName != null
    val boxBg = if (hasSubstitute) SuccessGreenBg else ErrorRedBg
    val boxBorder = if (hasSubstitute) SuccessGreen else ErrorRed
    val titleColor = if (hasSubstitute) SuccessGreen else ErrorRed

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(boxBg)
            .border(1.5.dp, boxBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Period ${slot.periodNumber} (${slot.periodTiming}) • ${slot.className}-${slot.sectionName}",
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = titleColor
            )
            Text(
                text = "Subject: ${slot.subjectName} | Original Absent: ${slot.originalTeacherName}",
                fontSize = 12.5.sp,
                color = TextDark
            )
            if (hasSubstitute) {
                Text(
                    text = "Substitute Assigned: ${slot.substituteTeacherName} (Confirmed)",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SuccessGreen
                )
            } else {
                Text(
                    text = "UNASSIGNED — Tap to select substitute teacher",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = ErrorRed
                )
            }
        }
        Icon(
            imageVector = if (hasSubstitute) Icons.Default.CheckCircle else Icons.Default.PersonSearch,
            contentDescription = null,
            tint = titleColor
        )
    }
}

@Composable
private fun SubstitutePickerDialog(
    slot: AffectedPeriodSlot,
    candidates: List<SubstituteCandidate>,
    onConfirmSubstitute: (SubstituteCandidate) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Assign Substitute Teacher", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(
                    text = "${slot.className}-${slot.sectionName} • Period ${slot.periodNumber} (${slot.subjectName})",
                    fontSize = 13.sp,
                    color = TextMuted
                )
                Text(
                    text = "Original Teacher: ${slot.originalTeacherName}",
                    fontSize = 12.sp,
                    color = ErrorRed
                )
            }
        },
        text = {
            if (candidates.isEmpty()) {
                Text(
                    text = "No free suitable teachers are available during Period ${slot.periodNumber} on ${slot.dayOfWeek}.",
                    color = ErrorRed,
                    fontWeight = FontWeight.Medium
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(candidates.size) { index ->
                        val c = candidates[index]
                        val isTop = index == 0
                        Surface(
                            color = if (isTop) SuccessGreenBg else NeutralBackground,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isTop) 1.5.dp else 1.dp,
                                    color = if (isTop) SuccessGreen else BorderGray,
                                    shape = RoundedCornerShape(10.dp)
                                )
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (isTop) "#1 Recommended: ${c.teacherName}" else "#${index + 1} ${c.teacherName}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = if (isTop) SuccessGreen else NavyPrimary
                                    )
                                    Text(
                                        text = c.roleType.label,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextMuted
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "Why suitable: ${c.suitabilityReason}",
                                    fontSize = 12.sp,
                                    color = TextDark
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Button(
                                    onClick = { onConfirmSubstitute(c) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isTop) SuccessGreen else NavyPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Confirm ${c.teacherName} as Substitute", fontSize = 12.5.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
