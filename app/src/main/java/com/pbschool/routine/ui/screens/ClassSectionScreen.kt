package com.pbschool.routine.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pbschool.routine.ui.theme.*
import com.pbschool.routine.viewmodel.ClassSectionViewModel

@Composable
fun ClassSectionScreen(viewModel: ClassSectionViewModel) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NeutralBackground)
            .padding(16.dp)
    ) {
        // Section Detail View
        if (state.sectionDetail != null) {
            val detail = state.sectionDetail!!
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.selectSection(null) }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back to Sections", tint = NavyPrimary)
                }
                Text(
                    text = "${detail.classEntity.className} — Section ${detail.section.sectionName}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Class: ${detail.classEntity.className}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Section: ${detail.section.sectionName}", fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Class Teacher: ${detail.classTeacherName ?: "Not Assigned"}",
                                fontWeight = FontWeight.SemiBold,
                                color = if (detail.classTeacherName != null) NavyPrimary else TextMuted,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Subjects Taught (${detail.subjects.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = NavyPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            if (detail.subjects.isEmpty()) {
                                Text("No subjects assigned yet. Go to Subject Information to add subjects.", color = TextMuted, fontSize = 13.sp)
                            } else {
                                detail.subjects.forEach { sw ->
                                    Text(
                                        text = "• ${sw.subject.name} (${sw.periodsPerWeek} periods/week)",
                                        fontSize = 13.5.sp,
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Section Routine", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = NavyPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            if (detail.routineEntries.isEmpty()) {
                                Surface(
                                    color = WarningAmberBg,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Routine Not Created",
                                        color = WarningAmber,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            } else {
                                val days = state.workingDays.map { it.dayName }
                                val periods = state.periods.sortedBy { it.periodNumber }
                                Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    // Header
                                    Row {
                                        GridCell("Day", "", 84.dp, true, false)
                                        periods.forEach { p ->
                                            GridCell("P${p.periodNumber}", "${p.startTime}-${p.endTime}", 104.dp, true, false)
                                        }
                                    }
                                    days.forEach { dayName ->
                                        Row {
                                            GridCell(dayName, "", 84.dp, true, false)
                                            periods.forEach { p ->
                                                val entry = detail.routineEntries.firstOrNull {
                                                    it.dayOfWeek.equals(dayName, ignoreCase = true) && it.periodNumber == p.periodNumber
                                                }
                                                if (entry == null) {
                                                    GridCell("—", "", 104.dp, false, false)
                                                } else if (entry.isUnassigned) {
                                                    GridCell("UNASSIGNED", entry.subjectName, 104.dp, false, true)
                                                } else {
                                                    GridCell(entry.subjectName, entry.teacherName, 104.dp, false, false)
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
            return
        }

        // Section List for Selected Class
        if (state.selectedClassId != null) {
            val selectedCls = state.classes.firstOrNull { it.classEntity.id == state.selectedClassId }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.selectClass(null) }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back to Classes", tint = NavyPrimary)
                }
                Text(
                    text = "${selectedCls?.classEntity?.className ?: "Class"} — Sections",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            val secs = selectedCls?.sections ?: emptyList()
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(secs, key = { it.id }) { sec ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.selectSection(sec.id) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = "Section ${sec.sectionName}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = NavyPrimary)
                        }
                    }
                }
            }
            return
        }

        // Class Cards List
        Text("Configured Classes (${state.classes.size})", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = NavyPrimary)
        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.classes, key = { it.classEntity.id }) { item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.selectClass(item.classEntity.id) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.classEntity.className,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
                            Text(
                                text = "Sections: ${item.sections.joinToString(", ") { it.sectionName }}",
                                fontSize = 13.sp,
                                color = TextMuted
                            )
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = NavyPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun GridCell(
    line1: String,
    line2: String,
    width: androidx.compose.ui.unit.Dp,
    isHeader: Boolean,
    isRed: Boolean
) {
    val bg = when {
        isRed -> ErrorRedBg
        isHeader -> NavyLightContainer
        else -> Color.White
    }
    Column(
        modifier = Modifier
            .width(width)
            .height(54.dp)
            .background(bg)
            .border(0.6.dp, BorderGray)
            .padding(6.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = line1,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (isRed) ErrorRed else NavyPrimary,
            maxLines = 1
        )
        if (line2.isNotBlank()) {
            Text(
                text = line2,
                fontSize = 10.5.sp,
                color = TextMuted,
                maxLines = 1
            )
        }
    }
}
