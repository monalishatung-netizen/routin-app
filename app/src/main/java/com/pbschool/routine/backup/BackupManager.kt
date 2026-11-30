package com.pbschool.routine.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.google.gson.GsonBuilder
import com.pbschool.routine.database.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SchoolBackupBundle(
    val formatVersion: Int = 1,
    val appName: String = "PB School Routine v1.0",
    val exportedAt: Long = System.currentTimeMillis(),
    val schoolProfile: SchoolProfile? = null,
    val workingDays: List<SchoolWorkingDay> = emptyList(),
    val periods: List<SchoolPeriod> = emptyList(),
    val schoolBreak: SchoolBreak? = null,
    val whatsAppSettings: WhatsAppGroupSettings? = null,
    val classes: List<ClassEntity> = emptyList(),
    val sections: List<SectionEntity> = emptyList(),
    val subjects: List<SubjectEntity> = emptyList(),
    val sectionSubjects: List<SectionSubject> = emptyList(),
    val teachers: List<TeacherEntity> = emptyList(),
    val teacherRoles: List<TeacherRole> = emptyList(),
    val teacherAppointments: List<TeacherAppointment> = emptyList(),
    val teacherAvailabilities: List<TeacherAvailability> = emptyList(),
    val teacherSubjects: List<TeacherSubject> = emptyList(),
    val classTeacherAssignments: List<ClassTeacherAssignment> = emptyList(),
    val routineEntries: List<RoutineEntry> = emptyList(),
    val generationReports: List<RoutineGenerationReport> = emptyList(),
    val attendance: List<TeacherAttendance> = emptyList(),
    val substitutes: List<SubstituteAssignment> = emptyList(),
    val notificationHistory: List<NotificationHistory> = emptyList(),
    val routineHistory: List<RoutineHistory> = emptyList()
)

class BackupManager(
    private val context: Context,
    private val db: AppDatabase
) {
    private val gson = GsonBuilder().setPrettyPrinting().create()

    suspend fun exportBackupToUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bundle = SchoolBackupBundle(
                schoolProfile = db.schoolProfileDao().getProfile(),
                workingDays = db.schoolProfileDao().getWorkingDays(),
                periods = db.schoolProfileDao().getPeriods(),
                schoolBreak = db.schoolProfileDao().getBreak(),
                whatsAppSettings = db.schoolProfileDao().getWhatsAppSettings(),
                classes = db.classSectionDao().getClasses(),
                sections = db.classSectionDao().getAllSections(),
                subjects = db.subjectDao().getSubjects(),
                sectionSubjects = db.subjectDao().getSectionSubjects(),
                teachers = db.teacherDao().getTeachers(),
                teacherRoles = db.teacherDao().getRoles(),
                teacherAppointments = db.teacherDao().getAppointments(),
                teacherAvailabilities = db.teacherDao().getAvailabilities(),
                teacherSubjects = db.teacherDao().getTeacherSubjects(),
                classTeacherAssignments = db.teacherDao().getClassTeacherAssignments(),
                routineEntries = db.routineDao().getAllEntries(),
                generationReports = db.routineDao().getGenerationReports(),
                attendance = db.attendanceSubstituteDao().getAllAttendance(),
                substitutes = db.attendanceSubstituteDao().getAllSubstitutes(),
                notificationHistory = db.attendanceSubstituteDao().getNotificationHistory(),
                routineHistory = db.routineDao().getRoutineHistory()
            )
            val json = gson.toJson(bundle)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("Could not write to selected backup file.")
            "Backup exported (${bundle.teachers.size} teachers, ${bundle.classes.size} classes, ${bundle.routineEntries.size} routine slots)."
        }
    }

    suspend fun restoreBackupFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val json = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Could not open selected backup file.")

            val bundle = gson.fromJson(json, SchoolBackupBundle::class.java)
                ?: error("Invalid backup file format.")

            if (bundle.formatVersion != 1 || bundle.appName.isBlank()) {
                error("Unsupported or corrupted backup file.")
            }

            db.withTransaction {
                // Clear child tables first, preserving AdminAccount credentials
                db.attendanceSubstituteDao().deleteAllSubstitutes()
                db.attendanceSubstituteDao().deleteAllAttendance()
                db.attendanceSubstituteDao().deleteAllNotificationHistory()
                db.routineDao().deleteAllEntries()
                db.routineDao().deleteAllGenerationReports()
                db.routineDao().deleteAllRoutineHistory()
                db.teacherDao().deleteAllTeachers()
                db.classSectionDao().deleteAllClasses()
                db.subjectDao().deleteAllSubjects()
                db.schoolProfileDao().deleteWorkingDays()
                db.schoolProfileDao().deletePeriods()

                bundle.schoolProfile?.let { db.schoolProfileDao().upsertProfile(it) }
                if (bundle.workingDays.isNotEmpty()) db.schoolProfileDao().insertWorkingDays(bundle.workingDays)
                if (bundle.periods.isNotEmpty()) db.schoolProfileDao().insertPeriods(bundle.periods)
                bundle.schoolBreak?.let { db.schoolProfileDao().upsertBreak(it) }
                bundle.whatsAppSettings?.let { db.schoolProfileDao().upsertWhatsAppSettings(it) }

                bundle.classes.forEach { db.classSectionDao().insertClass(it) }
                bundle.sections.forEach { db.classSectionDao().insertSection(it) }
                if (bundle.subjects.isNotEmpty()) db.subjectDao().insertSubjects(bundle.subjects)
                if (bundle.sectionSubjects.isNotEmpty()) db.subjectDao().upsertSectionSubjects(bundle.sectionSubjects)

                bundle.teachers.forEach { db.teacherDao().insertTeacher(it) }
                bundle.teacherRoles.forEach { db.teacherDao().upsertRole(it) }
                bundle.teacherAppointments.forEach { db.teacherDao().upsertAppointment(it) }
                bundle.teacherAvailabilities.forEach { db.teacherDao().upsertAvailability(it) }
                if (bundle.teacherSubjects.isNotEmpty()) db.teacherDao().insertTeacherSubjects(bundle.teacherSubjects)
                bundle.classTeacherAssignments.forEach { db.teacherDao().upsertClassTeacherAssignment(it) }

                if (bundle.routineEntries.isNotEmpty()) db.routineDao().insertEntries(bundle.routineEntries)
                bundle.generationReports.forEach { db.routineDao().insertGenerationReport(it) }
                bundle.routineHistory.forEach { db.routineDao().insertRoutineHistory(it) }
                bundle.attendance.forEach { db.attendanceSubstituteDao().upsertAttendance(it) }
                bundle.substitutes.forEach { db.attendanceSubstituteDao().upsertSubstitute(it) }
                bundle.notificationHistory.forEach { db.attendanceSubstituteDao().insertNotificationHistory(it) }
            }

            "Restored ${bundle.schoolProfile?.schoolName ?: "school"} backup (${bundle.teachers.size} teachers, ${bundle.routineEntries.size} routine entries)."
        }
    }
}
