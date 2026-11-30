package com.pbschool.routine.notification

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.pbschool.routine.database.*
import com.pbschool.routine.model.AffectedPeriodSlot
import com.pbschool.routine.model.DailyReportPayload
import com.pbschool.routine.model.NotificationStatus
import com.pbschool.routine.utils.TimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Handles Teacher WhatsApp Group notifications.
 *
 * Capability & Limitation Note (as required by specification):
 * - Standard WhatsApp groups do NOT provide a public automated group-send REST API.
 * - When Official WhatsApp Business Cloud API is configured by the School Admin (Phone Number ID,
 *   Business Recipient ID, and runtime Bearer token), this manager sends via Meta Graph API v20.0.
 * - For ordinary WhatsApp Teacher Groups, this manager launches WhatsApp / WhatsApp Business via
 *   Android's official ACTION_SEND Intent pre-filled with the formatted message so the School Admin
 *   selects the configured Teacher Group and confirms sending.
 * - Individual WhatsApp messages are NEVER sent by default.
 */
class WhatsAppNotificationManager(private val context: Context) {

    fun formatSubstituteGroupMessage(
        schoolName: String,
        groupName: String,
        slot: AffectedPeriodSlot,
        substituteTeacherName: String
    ): String {
        return buildString {
            appendLine("*$schoolName*")
            appendLine("Group: $groupName")
            appendLine("SUBSTITUTE CLASS ASSIGNMENT")
            appendLine("----------------------------")
            appendLine("Date: ${slot.dateIso} (${slot.dayOfWeek})")
            appendLine("Class & Section: ${slot.className}-${slot.sectionName}")
            appendLine("Period: Period ${slot.periodNumber} (${slot.periodTiming})")
            appendLine("Subject: ${slot.subjectName}")
            appendLine("Original Absent Teacher: ${slot.originalTeacherName}")
            appendLine("Assigned Substitute Teacher: $substituteTeacherName")
            appendLine("----------------------------")
            append("Please acknowledge in the group.")
        }
    }

    fun buildDailyReportPayload(
        profile: SchoolProfile,
        dateIso: String,
        dayOfWeek: String,
        periods: List<SchoolPeriod>,
        classes: List<ClassEntity>,
        sections: List<SectionEntity>,
        subjects: List<SubjectEntity>,
        teachers: List<TeacherEntity>,
        dayEntries: List<RoutineEntry>,
        absentTeacherIds: Set<Long>,
        substitutesToday: List<SubstituteAssignment>,
        groupName: String
    ): DailyReportPayload {
        val classMap = classes.associateBy { it.id }
        val sectionMap = sections.associateBy { it.id }
        val subjectMap = subjects.associateBy { it.id }
        val teacherMap = teachers.associateBy { it.id }
        val periodMap = periods.associateBy { it.periodNumber }
        val subByEntryId = substitutesToday.associateBy { it.routineEntryId }

        val absentNames = teachers.filter { absentTeacherIds.contains(it.id) }.map { it.name }

        val classWiseLines = mutableListOf<String>()
        val sortedSections = sections.sortedWith(
            compareBy({ classMap[it.classId]?.displayOrder ?: 0 }, { it.sectionName })
        )
        for (sec in sortedSections) {
            val cls = classMap[sec.classId] ?: continue
            val secEntries = dayEntries.filter { it.sectionId == sec.id }.sortedBy { it.periodNumber }
            if (secEntries.isEmpty()) continue
            val items = secEntries.joinToString(" | ") { entry ->
                val subj = entry.subjectId?.let { subjectMap[it]?.name } ?: "Free"
                val sub = subByEntryId[entry.id]
                val tName = when {
                    entry.isUnassigned -> "UNASSIGNED"
                    sub != null -> "${teacherMap[sub.substituteTeacherId]?.name ?: "Sub"} (Sub for ${teacherMap[sub.originalTeacherId]?.name ?: ""})"
                    entry.teacherId != null && absentTeacherIds.contains(entry.teacherId) -> "${teacherMap[entry.teacherId]?.name ?: ""} [ABSENT - UNASSIGNED]"
                    entry.teacherId != null -> teacherMap[entry.teacherId]?.name ?: "Teacher"
                    else -> "UNASSIGNED"
                }
                "P${entry.periodNumber}: $subj ($tName)"
            }
            classWiseLines.add("${cls.className}-${sec.sectionName}: $items")
        }

        val teacherWiseLines = mutableListOf<String>()
        for (teacher in teachers.sortedBy { it.name }) {
            if (absentTeacherIds.contains(teacher.id)) {
                teacherWiseLines.add("${teacher.name}: ABSENT")
                continue
            }
            val regularSlots = dayEntries.filter { it.teacherId == teacher.id && !it.isUnassigned }
            val subSlots = substitutesToday.filter { it.substituteTeacherId == teacher.id }
            val slotParts = mutableListOf<String>()
            for (e in regularSlots.sortedBy { it.periodNumber }) {
                val c = classMap[e.classId]?.className ?: ""
                val s = sectionMap[e.sectionId]?.sectionName ?: ""
                val subj = e.subjectId?.let { subjectMap[it]?.name } ?: ""
                slotParts.add("P${e.periodNumber} $c-$s ($subj)")
            }
            for (sub in subSlots.sortedBy { it.periodNumber }) {
                val c = classMap[sub.classId]?.className ?: ""
                val s = sectionMap[sub.sectionId]?.sectionName ?: ""
                val subj = sub.subjectId?.let { subjectMap[it]?.name } ?: ""
                slotParts.add("P${sub.periodNumber} $c-$s ($subj) [SUB]")
            }
            if (slotParts.isNotEmpty()) {
                teacherWiseLines.add("${teacher.name}: ${slotParts.joinToString(", ")}")
            } else {
                teacherWiseLines.add("${teacher.name}: No scheduled periods today")
            }
        }

        val substituteLines = substitutesToday.sortedBy { it.periodNumber }.map { sub ->
            val c = classMap[sub.classId]?.className ?: ""
            val s = sectionMap[sub.sectionId]?.sectionName ?: ""
            val subj = sub.subjectId?.let { subjectMap[it]?.name } ?: ""
            val orig = teacherMap[sub.originalTeacherId]?.name ?: ""
            val subT = teacherMap[sub.substituteTeacherId]?.name ?: ""
            val pTime = periodMap[sub.periodNumber]?.let { "${TimeUtils.format24To12(it.startTime)}-${TimeUtils.format24To12(it.endTime)}" } ?: ""
            "P${sub.periodNumber} ($pTime) $c-$s $subj: $subT in place of $orig"
        }

        val unassignedLines = dayEntries.filter { entry ->
            entry.isUnassigned || (entry.teacherId != null && absentTeacherIds.contains(entry.teacherId) && !subByEntryId.containsKey(entry.id))
        }.sortedBy { it.periodNumber }.map { entry ->
            val c = classMap[entry.classId]?.className ?: ""
            val s = sectionMap[entry.sectionId]?.sectionName ?: ""
            val subj = entry.subjectId?.let { subjectMap[it]?.name } ?: "Subject"
            "P${entry.periodNumber} $c-$s ($subj) - Needs teacher"
        }

        val formatted = buildString {
            appendLine("*${profile.schoolName}*")
            appendLine("DAILY CLASS & SUBSTITUTE REPORT")
            appendLine("${profile.headDesignation.label}: ${profile.headName}")
            appendLine("Date: $dateIso ($dayOfWeek)")
            appendLine("Target Group: $groupName")
            appendLine("============================")
            appendLine("*ABSENT TEACHERS:*")
            if (absentNames.isEmpty()) appendLine("None") else absentNames.forEach { appendLine("- $it") }
            appendLine()
            appendLine("*SUBSTITUTE ASSIGNMENTS:*")
            if (substituteLines.isEmpty()) appendLine("None") else substituteLines.forEach { appendLine("- $it") }
            appendLine()
            appendLine("*UNASSIGNED PERIODS:*")
            if (unassignedLines.isEmpty()) appendLine("None") else unassignedLines.forEach { appendLine("- $it") }
            appendLine()
            appendLine("*CLASS-WISE DAILY ROUTINE:*")
            if (classWiseLines.isEmpty()) appendLine("No routine scheduled") else classWiseLines.forEach { appendLine(it) }
            appendLine()
            appendLine("*TEACHER-WISE DAILY ROUTINE:*")
            teacherWiseLines.forEach { appendLine(it) }
        }

        return DailyReportPayload(
            schoolName = profile.schoolName,
            headTitleAndName = "${profile.headDesignation.label}: ${profile.headName}",
            dateIso = dateIso,
            dayOfWeek = dayOfWeek,
            classWiseLines = classWiseLines,
            teacherWiseLines = teacherWiseLines,
            absentTeachers = absentNames,
            substituteLines = substituteLines,
            unassignedLines = unassignedLines,
            formattedWhatsAppText = formatted
        )
    }

    /**
     * Launches WhatsApp (or WhatsApp Business) share sheet with the prepared Teacher Group message.
     */
    fun launchWhatsAppGroupShare(message: String): Pair<NotificationStatus, String> {
        val whatsappPackage = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            isPackageInstalled(pkg)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            if (whatsappPackage != null) {
                setPackage(whatsappPackage)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            if (whatsappPackage != null) {
                context.startActivity(intent)
                NotificationStatus.SENT_VIA_WHATSAPP_SHARE to "Opened WhatsApp ($whatsappPackage) for Admin to select Teacher Group."
            } else {
                val chooser = Intent.createChooser(intent, "Share to Teacher WhatsApp Group").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                NotificationStatus.SENT_VIA_WHATSAPP_SHARE to "WhatsApp package not detected; opened Android share chooser."
            }
        } catch (e: Exception) {
            NotificationStatus.FAILED to "Unable to open WhatsApp share: ${e.message}"
        }
    }

    /**
     * Optional official WhatsApp Business Cloud API dispatch using a runtime bearer token
     * provided by the School Admin (never hardcoded in source code).
     */
    suspend fun sendViaOfficialCloudApi(
        settings: WhatsAppGroupSettings,
        bearerToken: String,
        message: String
    ): Pair<NotificationStatus, String> = withContext(Dispatchers.IO) {
        if (!settings.enableCloudApiIntegration ||
            settings.cloudApiPhoneNumberId.isBlank() ||
            settings.cloudApiRecipientId.isBlank() ||
            bearerToken.isBlank()
        ) {
            return@withContext NotificationStatus.FAILED to "Official WhatsApp Business Cloud API credentials are incomplete."
        }
        try {
            val url = URL("https://graph.facebook.com/v20.0/${settings.cloudApiPhoneNumberId.trim()}/messages")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer ${bearerToken.trim()}")
                setRequestProperty("Content-Type", "application/json")
            }
            val payload = JSONObject().apply {
                put("messaging_product", "whatsapp")
                put("to", settings.cloudApiRecipientId.trim())
                put("type", "text")
                put("text", JSONObject().put("body", message))
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
            }
            val code = conn.responseCode
            val body = runCatching {
                (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.readText().orEmpty()
            }.getOrDefault("")
            conn.disconnect()
            if (code in 200..299) {
                NotificationStatus.SENT_VIA_CLOUD_API to "Sent via WhatsApp Business Cloud API (HTTP $code)."
            } else {
                NotificationStatus.FAILED to "Cloud API returned HTTP $code: $body"
            }
        } catch (e: Exception) {
            NotificationStatus.FAILED to "Cloud API request failed: ${e.message}"
        }
    }

    private fun isPackageInstalled(packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}
