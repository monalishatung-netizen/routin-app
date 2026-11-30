package com.pbschool.routine.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pbschool.routine.model.PdfReportType
import com.pbschool.routine.ui.components.GreenSuccessBanner
import com.pbschool.routine.ui.theme.NavyPrimary
import com.pbschool.routine.ui.theme.NeutralBackground
import com.pbschool.routine.ui.theme.TextMuted
import com.pbschool.routine.viewmodel.PrintSaveViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrintSaveScreen(
    viewModel: PrintSaveViewModel,
    onRequestSavePdfDocument: (suggestedFileName: String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NeutralBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.statusMessage != null) {
            GreenSuccessBanner(message = state.statusMessage!!, onDismiss = { viewModel.clearStatus() })
        }

        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Print & Save Routine PDFs", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = NavyPrimary)
                Text(
                    text = "Select one of the 6 clean printable PDF formats containing School Name, HT/TIC header, timings, subjects, and teachers.",
                    fontSize = 12.5.sp,
                    color = TextMuted
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PdfReportType.entries.forEach { type ->
                        FilterChip(
                            selected = state.selectedType == type,
                            onClick = { viewModel.selectType(type) },
                            label = { Text(type.label, fontSize = 12.5.sp) }
                        )
                    }
                }

                // Contextual filters
                when (state.selectedType) {
                    PdfReportType.CLASS_WISE, PdfReportType.SECTION_WISE -> {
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
                        if (state.selectedType == PdfReportType.SECTION_WISE) {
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
                    }
                    PdfReportType.TEACHER_WISE -> {
                        Text("Select Teacher:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.teachers.forEach { tp ->
                                FilterChip(
                                    selected = state.selectedTeacherId == tp.teacher.id,
                                    onClick = { viewModel.selectTeacher(tp.teacher.id) },
                                    label = { Text(tp.teacher.name) }
                                )
                            }
                        }
                    }
                    PdfReportType.DAILY -> {
                        Text("Select School Day:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.workingDays.forEach { d ->
                                FilterChip(
                                    selected = state.selectedDayName.equals(d.dayName, ignoreCase = true),
                                    onClick = { viewModel.selectDay(d.dayName) },
                                    label = { Text(d.dayName) }
                                )
                            }
                        }
                    }
                    PdfReportType.FULL_SCHOOL -> {
                        Text("Combines ALL classes and sections into one complete master routine for HT/TIC.", fontSize = 12.5.sp, color = NavyPrimary)
                    }
                    PdfReportType.WEEKLY -> {
                        Text("Exports complete weekly timetable pages for every class section.", fontSize = 12.5.sp, color = NavyPrimary)
                    }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(12.dp)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Actions", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = NavyPrimary)

                Button(
                    onClick = {
                        viewModel.generateAndDo { file ->
                            onRequestSavePdfDocument(file.name)
                        }
                    },
                    enabled = !state.isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save PDF (Storage Picker)", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        viewModel.generateAndDo { file ->
                            viewModel.sharePdf(context, file)
                        }
                    },
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share PDF", fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = {
                        viewModel.generateAndDo { file ->
                            viewModel.printPdf(context, file)
                        }
                    },
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Print, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Print PDF", fontWeight = FontWeight.SemiBold)
                }

                if (state.lastGeneratedPdf != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(18.dp))
                        Text("Last generated: ${state.lastGeneratedPdf!!.name}", fontSize = 12.sp, color = TextMuted)
                    }
                }
            }
        }
    }
}
