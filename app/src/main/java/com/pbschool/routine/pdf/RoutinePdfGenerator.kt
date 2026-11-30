package com.pbschool.routine.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.pbschool.routine.database.*
import com.pbschool.routine.model.PdfReportType
import com.pbschool.routine.utils.TimeUtils
import java.io.File
import java.io.FileOutputStream

/**
 * Generates clean, printable multi-page PDF documents for all 6 required routine formats:
 * 1. Class-wise Routine
 * 2. Section-wise Routine
 * 3. Teacher-wise Routine
 * 4. Full School Routine (Master routine combining all classes & sections for HT/TIC)
 * 5. Daily Routine
 * 6. Weekly Routine
 */
class RoutinePdfGenerator(private val context: Context) {

    data class PdfInputData(
        val reportType: PdfReportType,
        val profile: SchoolProfile,
        val workingDays: List<SchoolWorkingDay>,
        val periods: List<SchoolPeriod>,
        val schoolBreak: SchoolBreak?,
        val classes: List<ClassEntity>,
        val sections: List<SectionEntity>,
        val subjects: List<SubjectEntity>,
        val teachers: List<TeacherEntity>,
        val entries: List<RoutineEntry>,
        val selectedClassId: Long? = null,
        val selectedSectionId: Long? = null,
        val selectedTeacherId: Long? = null,
        val selectedDayName: String? = null
    )

    // A4 Landscape dimensions in PostScript points (72 dpi)
    private val pageWidth = 842
    private val pageHeight = 595
    private val margin = 28f

    private val navyPaint = Paint().apply {
        color = Color.parseColor("#0D2447")
        style = Paint.Style.FILL
    }
    private val headerTextPaint = Paint().apply {
        color = Color.WHITE
        textSize = 15f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isAntiAlias = true
    }
    private val subHeaderPaint = Paint().apply {
        color = Color.parseColor("#DCE6F5")
        textSize = 10.5f
        isAntiAlias = true
    }
    private val sectionTitlePaint = Paint().apply {
        color = Color.parseColor("#0D2447")
        textSize = 12.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isAntiAlias = true
    }
    private val cellHeaderBgPaint = Paint().apply {
        color = Color.parseColor("#E6ECF5")
        style = Paint.Style.FILL
    }
    private val breakBgPaint = Paint().apply {
        color = Color.parseColor("#FFF4D6")
        style = Paint.Style.FILL
    }
    private val unassignedBgPaint = Paint().apply {
        color = Color.parseColor("#FFEBEE")
        style = Paint.Style.FILL
    }
    private val cellBorderPaint = Paint().apply {
        color = Color.parseColor("#90A4AE")
        style = Paint.Style.STROKE
        strokeWidth = 0.8f
    }
    private val cellBoldPaint = Paint().apply {
        color = Color.parseColor("#111827")
        textSize = 8.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isAntiAlias = true
    }
    private val cellSubPaint = Paint().apply {
        color = Color.parseColor("#37474F")
        textSize = 7.5f
        isAntiAlias = true
    }
    private val redTextPaint = Paint().apply {
        color = Color.parseColor("#C62828")
        textSize = 7.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        isAntiAlias = true
    }

    fun generatePdfToCache(data: PdfInputData): File {
        val dir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val fileName = "PB_Routine_${data.reportType.name}_${System.currentTimeMillis()}.pdf"
        val outFile = File(dir, fileName)

        val pdf = PdfDocument()
        try {
            when (data.reportType) {
                PdfReportType.CLASS_WISE -> renderClassWise(pdf, data)
                PdfReportType.SECTION_WISE -> renderSectionWise(pdf, data)
                PdfReportType.TEACHER_WISE -> renderTeacherWise(pdf, data)
                PdfReportType.FULL_SCHOOL -> renderFullSchoolMaster(pdf, data)
                PdfReportType.DAILY -> renderDaily(pdf, data)
                PdfReportType.WEEKLY -> renderWeeklyAllSections(pdf, data)
            }
            FileOutputStream(outFile).use { fos ->
                pdf.writeTo(fos)
            }
        } finally {
            pdf.close()
        }
        return outFile
    }

    private fun drawPageBanner(canvas: Canvas, profile: SchoolProfile, subtitle: String, pageNum: Int) {
        canvas.drawRect(margin, margin, pageWidth - margin, margin + 52f, navyPaint)
        canvas.drawText(profile.schoolName.uppercase(), margin + 12f, margin + 21f, headerTextPaint)
        val headInfo = "${profile.headDesignation.label}: ${profile.headName}  |  $subtitle  |  Date: ${TimeUtils.todayIso()}"
        canvas.drawText(headInfo, margin + 12f, margin + 40f, subHeaderPaint)
        val pageLabel = "Page $pageNum"
        canvas.drawText(pageLabel, pageWidth - margin - 55f, margin + 21f, subHeaderPaint)
    }

    private fun renderSectionWise(pdf: PdfDocument, data: PdfInputData) {
        val targetSections = data.sections.filter { data.selectedSectionId == null || it.id == data.selectedSectionId }
        renderSectionsWeeklyPages(pdf, data, targetSections, "Section-wise Routine")
    }

    private fun renderClassWise(pdf: PdfDocument, data: PdfInputData) {
        val targetSections = data.sections.filter { data.selectedClassId == null || it.classId == data.selectedClassId }
        renderSectionsWeeklyPages(pdf, data, targetSections, "Class-wise Routine")
    }

    private fun renderWeeklyAllSections(pdf: PdfDocument, data: PdfInputData) {
        renderSectionsWeeklyPages(pdf, data, data.sections, "Weekly School Routine")
    }

    private fun renderSectionsWeeklyPages(
        pdf: PdfDocument,
        data: PdfInputData,
        targetSections: List<SectionEntity>,
        bannerSubtitle: String
    ) {
        val classMap = data.classes.associateBy { it.id }
        val subjectMap = data.subjects.associateBy { it.id }
        val teacherMap = data.teachers.associateBy { it.id }
        val days = data.workingDays.filter { it.isWorkingDay }.sortedBy { it.dayNumber }
        val periods = data.periods.sortedBy { it.periodNumber }
        val sortedSections = targetSections.sortedWith(compareBy({ classMap[it.classId]?.displayOrder ?: 0 }, { it.sectionName }))

        if (sortedSections.isEmpty()) {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
            drawPageBanner(page.canvas, data.profile, bannerSubtitle, 1)
            page.canvas.drawText("No sections available to print.", margin, margin + 85f, sectionTitlePaint)
            pdf.finishPage(page)
            return
        }

        sortedSections.forEachIndexed { idx, sec ->
            val pageNum = idx + 1
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            val canvas = page.canvas
            val cls = classMap[sec.classId]
            val title = "Class: ${cls?.className ?: ""} - Section ${sec.sectionName}"
            drawPageBanner(canvas, data.profile, "$bannerSubtitle ($title)", pageNum)
            canvas.drawText(title, margin, margin + 74f, sectionTitlePaint)

            val secEntries = data.entries.filter { it.sectionId == sec.id }
            drawWeeklyMatrix(
                canvas = canvas,
                startY = margin + 84f,
                days = days,
                periods = periods,
                schoolBreak = data.schoolBreak,
                lookupCell = { dayName, periodNum ->
                    val entry = secEntries.firstOrNull { it.dayOfWeek == dayName && it.periodNumber == periodNum }
                    if (entry == null) {
                        "—" to ""
                    } else if (entry.isUnassigned) {
                        "UNASSIGNED" to (entry.subjectId?.let { subjectMap[it]?.name } ?: "")
                    } else {
                        val sName = entry.subjectId?.let { subjectMap[it]?.name } ?: "Subject"
                        val tName = entry.teacherId?.let { teacherMap[it]?.name } ?: ""
                        sName to tName
                    }
                },
                isUnassignedCell = { dayName, periodNum ->
                    secEntries.firstOrNull { it.dayOfWeek == dayName && it.periodNumber == periodNum }?.isUnassigned == true
                }
            )
            pdf.finishPage(page)
        }
    }

    private fun renderTeacherWise(pdf: PdfDocument, data: PdfInputData) {
        val classMap = data.classes.associateBy { it.id }
        val sectionMap = data.sections.associateBy { it.id }
        val subjectMap = data.subjects.associateBy { it.id }
        val days = data.workingDays.filter { it.isWorkingDay }.sortedBy { it.dayNumber }
        val periods = data.periods.sortedBy { it.periodNumber }
        val targetTeachers = data.teachers.filter { data.selectedTeacherId == null || it.id == data.selectedTeacherId }

        if (targetTeachers.isEmpty()) {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
            drawPageBanner(page.canvas, data.profile, "Teacher-wise Routine", 1)
            page.canvas.drawText("No teachers registered.", margin, margin + 85f, sectionTitlePaint)
            pdf.finishPage(page)
            return
        }

        targetTeachers.forEachIndexed { idx, teacher ->
            val pageNum = idx + 1
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            val canvas = page.canvas
            drawPageBanner(canvas, data.profile, "Teacher-wise Routine: ${teacher.name}", pageNum)
            canvas.drawText("Teacher: ${teacher.name} (${teacher.stream.label})", margin, margin + 74f, sectionTitlePaint)

            val tEntries = data.entries.filter { it.teacherId == teacher.id && !it.isUnassigned }
            drawWeeklyMatrix(
                canvas = canvas,
                startY = margin + 84f,
                days = days,
                periods = periods,
                schoolBreak = data.schoolBreak,
                lookupCell = { dayName, periodNum ->
                    val entry = tEntries.firstOrNull { it.dayOfWeek == dayName && it.periodNumber == periodNum }
                    if (entry == null) {
                        "Free" to ""
                    } else {
                        val c = classMap[entry.classId]?.className ?: ""
                        val s = sectionMap[entry.sectionId]?.sectionName ?: ""
                        val subj = entry.subjectId?.let { subjectMap[it]?.name } ?: ""
                        "$c-$s" to subj
                    }
                },
                isUnassignedCell = { _, _ -> false }
            )
            pdf.finishPage(page)
        }
    }

    private fun renderDaily(pdf: PdfDocument, data: PdfInputData) {
        val dayName = data.selectedDayName ?: TimeUtils.currentDayFullName()
        renderDayMasterTable(pdf, data, listOf(dayName), "Daily School Routine — $dayName")
    }

    private fun renderFullSchoolMaster(pdf: PdfDocument, data: PdfInputData) {
        val days = data.workingDays.filter { it.isWorkingDay }.sortedBy { it.dayNumber }.map { it.dayName }
        renderDayMasterTable(pdf, data, days, "Full School Master Routine (HT/TIC)")
    }

    private fun renderDayMasterTable(
        pdf: PdfDocument,
        data: PdfInputData,
        dayNames: List<String>,
        bannerTitle: String
    ) {
        val classMap = data.classes.associateBy { it.id }
        val subjectMap = data.subjects.associateBy { it.id }
        val teacherMap = data.teachers.associateBy { it.id }
        val periods = data.periods.sortedBy { it.periodNumber }
        val sortedSections = data.sections.sortedWith(compareBy({ classMap[it.classId]?.displayOrder ?: 0 }, { it.sectionName }))

        if (dayNames.isEmpty() || sortedSections.isEmpty()) {
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
            drawPageBanner(page.canvas, data.profile, bannerTitle, 1)
            page.canvas.drawText("No classes or working days configured.", margin, margin + 85f, sectionTitlePaint)
            pdf.finishPage(page)
            return
        }

        val rowsPerPage = 10
        var pageNum = 0

        for (day in dayNames) {
            val chunks = sortedSections.chunked(rowsPerPage)
            for (chunk in chunks) {
                pageNum++
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                val canvas = page.canvas
                drawPageBanner(canvas, data.profile, "$bannerTitle ($day)", pageNum)
                canvas.drawText("Master Routine — $day", margin, margin + 74f, sectionTitlePaint)

                val tableTop = margin + 84f
                val tableWidth = pageWidth - (2 * margin)
                val firstColW = 78f
                val tiffinAfter = data.schoolBreak?.afterPeriodNumber
                val hasBreakCol = data.schoolBreak != null
                val colCount = periods.size + (if (hasBreakCol) 1 else 0)
                val colW = (tableWidth - firstColW) / colCount.coerceAtLeast(1)
                val headerH = 32f
                val rowH = 38f

                // Header Row
                var curX = margin
                drawCell(canvas, curX, tableTop, firstColW, headerH, "Class-Sec", "", cellHeaderBgPaint, false)
                curX += firstColW
                for (p in periods) {
                    val timeLabel = "${TimeUtils.format24To12(p.startTime)}-${TimeUtils.format24To12(p.endTime)}"
                    drawCell(canvas, curX, tableTop, colW, headerH, "Period ${p.periodNumber}", timeLabel, cellHeaderBgPaint, false)
                    curX += colW
                    if (hasBreakCol && tiffinAfter == p.periodNumber) {
                        val bTime = "${TimeUtils.format24To12(data.schoolBreak!!.startTime)}-${TimeUtils.format24To12(data.schoolBreak.endTime)}"
                        drawCell(canvas, curX, tableTop, colW, headerH, "TIFFIN", bTime, breakBgPaint, false)
                        curX += colW
                    }
                }

                // Data Rows
                chunk.forEachIndexed { rIdx, sec ->
                    val y = tableTop + headerH + (rIdx * rowH)
                    val clsName = classMap[sec.classId]?.className ?: ""
                    curX = margin
                    drawCell(canvas, curX, y, firstColW, rowH, "$clsName-${sec.sectionName}", "", cellHeaderBgPaint, false)
                    curX += firstColW

                    for (p in periods) {
                        val entry = data.entries.firstOrNull {
                            it.sectionId == sec.id && it.dayOfWeek == day && it.periodNumber == p.periodNumber
                        }
                        val line1 = when {
                            entry == null -> "—"
                            entry.isUnassigned -> "UNASSIGNED"
                            else -> entry.subjectId?.let { subjectMap[it]?.name } ?: "Subj"
                        }
                        val line2 = when {
                            entry == null -> ""
                            entry.isUnassigned -> entry.subjectId?.let { subjectMap[it]?.name } ?: ""
                            else -> entry.teacherId?.let { teacherMap[it]?.name } ?: ""
                        }
                        val bg = if (entry?.isUnassigned == true) unassignedBgPaint else null
                        drawCell(canvas, curX, y, colW, rowH, line1, line2, bg, entry?.isUnassigned == true)
                        curX += colW

                        if (hasBreakCol && tiffinAfter == p.periodNumber) {
                            drawCell(canvas, curX, y, colW, rowH, "BREAK", "", breakBgPaint, false)
                            curX += colW
                        }
                    }
                }

                pdf.finishPage(page)
            }
        }
    }

    private fun drawWeeklyMatrix(
        canvas: Canvas,
        startY: Float,
        days: List<SchoolWorkingDay>,
        periods: List<SchoolPeriod>,
        schoolBreak: SchoolBreak?,
        lookupCell: (String, Int) -> Pair<String, String>,
        isUnassignedCell: (String, Int) -> Boolean
    ) {
        val tableWidth = pageWidth - (2 * margin)
        val firstColW = 74f
        val hasBreak = schoolBreak != null
        val tiffinAfter = schoolBreak?.afterPeriodNumber
        val colCount = periods.size + (if (hasBreak) 1 else 0)
        val colW = (tableWidth - firstColW) / colCount.coerceAtLeast(1)
        val headerH = 34f
        val rowH = ((pageHeight - startY - margin - headerH) / days.size.coerceAtLeast(1)).coerceIn(36f, 64f)

        var curX = margin
        drawCell(canvas, curX, startY, firstColW, headerH, "Day", "", cellHeaderBgPaint, false)
        curX += firstColW

        for (p in periods) {
            val timeStr = "${TimeUtils.format24To12(p.startTime)}-${TimeUtils.format24To12(p.endTime)}"
            drawCell(canvas, curX, startY, colW, headerH, "P${p.periodNumber}", timeStr, cellHeaderBgPaint, false)
            curX += colW
            if (hasBreak && tiffinAfter == p.periodNumber) {
                val bStr = "${TimeUtils.format24To12(schoolBreak!!.startTime)}-${TimeUtils.format24To12(schoolBreak.endTime)}"
                drawCell(canvas, curX, startY, colW, headerH, "TIFFIN", bStr, breakBgPaint, false)
                curX += colW
            }
        }

        days.forEachIndexed { dIdx, day ->
            val y = startY + headerH + (dIdx * rowH)
            curX = margin
            drawCell(canvas, curX, y, firstColW, rowH, day.dayName, "", cellHeaderBgPaint, false)
            curX += firstColW

            for (p in periods) {
                val (line1, line2) = lookupCell(day.dayName, p.periodNumber)
                val unassigned = isUnassignedCell(day.dayName, p.periodNumber)
                val bg = if (unassigned) unassignedBgPaint else null
                drawCell(canvas, curX, y, colW, rowH, line1, line2, bg, unassigned)
                curX += colW

                if (hasBreak && tiffinAfter == p.periodNumber) {
                    drawCell(canvas, curX, y, colW, rowH, "TIFFIN", "Break", breakBgPaint, false)
                    curX += colW
                }
            }
        }
    }

    private fun drawCell(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        line1: String,
        line2: String,
        bgPaint: Paint?,
        isRed: Boolean
    ) {
        if (bgPaint != null) {
            canvas.drawRect(x, y, x + w, y + h, bgPaint)
        }
        canvas.drawRect(x, y, x + w, y + h, cellBorderPaint)
        val maxChars = ((w - 8f) / 4.6f).toInt().coerceAtLeast(6)
        val l1 = if (line1.length > maxChars) line1.take(maxChars - 1) + "…" else line1
        val l2 = if (line2.length > maxChars) line2.take(maxChars - 1) + "…" else line2
        val paint1 = if (isRed) redTextPaint else cellBoldPaint
        if (l2.isBlank()) {
            canvas.drawText(l1, x + 4f, y + h / 2f + 3f, paint1)
        } else {
            canvas.drawText(l1, x + 4f, y + h / 2f - 2f, paint1)
            canvas.drawText(l2, x + 4f, y + h / 2f + 10f, cellSubPaint)
        }
    }
}
