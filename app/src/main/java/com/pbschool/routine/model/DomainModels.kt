package com.pbschool.routine.model

import com.pbschool.routine.database.*

data class ValidationIssue(
    val errorCode: String,
    val severity: ValidationSeverity,
    val explanation: String,
    val day: String? = null,
    val periodNumber: Int? = null,
    val className: String? = null,
    val sectionName: String? = null,
    val teacherName: String? = null,
    val suggestedCorrection: String = ""
)

data class ValidationResult(
    val isValid: Boolean,
    val issues: List<ValidationIssue>
) {
    val errors: List<ValidationIssue> get() = issues.filter { it.severity == ValidationSeverity.ERROR }
    val warnings: List<ValidationIssue> get() = issues.filter { it.severity == ValidationSeverity.WARNING }
}

data class TeacherProfileFull(
    val teacher: TeacherEntity,
    val role: TeacherRole?,
    val appointment: TeacherAppointment?,
    val availability: TeacherAvailability?,
    val appointedSubjectIds: List<Long>,
    val appointedSubjectNames: List<String>,
    val classTeacherAssignment: ClassTeacherAssignment?
)

data class ClassWithSections(
    val classEntity: ClassEntity,
    val sections: List<SectionEntity>
)

data class SectionDetailFull(
    val classEntity: ClassEntity,
    val section: SectionEntity,
    val classTeacherName: String?,
    val classTeacherId: Long?,
    val subjects: List<SubjectWithWeeklyLoad>,
    val routineEntries: List<RoutineEntryDisplay>
)

data class SubjectWithWeeklyLoad(
    val subject: SubjectEntity,
    val periodsPerWeek: Int,
    val preferBeforeTiffin: Boolean
)

data class RoutineEntryDisplay(
    val id: Long,
    val dayOfWeek: String,
    val periodNumber: Int,
    val startTime: String,
    val endTime: String,
    val classId: Long,
    val className: String,
    val sectionId: Long,
    val sectionName: String,
    val subjectId: Long?,
    val subjectName: String,
    val teacherId: Long?,
    val teacherName: String,
    val isFallbackAssignment: Boolean,
    val fallbackReason: String?,
    val isUnassigned: Boolean,
    val unassignedReason: String?,
    val isManual: Boolean,
    val status: RoutineStatus
)

data class PeriodSlotDraft(
    val periodNumber: Int,
    val startTime: String,
    val endTime: String
)

data class GenerationReportSummary(
    val mode: RoutineMode,
    val targetDescription: String,
    val totalSlots: Int,
    val successfulAssignments: Int,
    val fallbackAssignments: Int,
    val unassignedPeriods: Int,
    val validationResult: ValidationResult,
    val teacherWorkloads: List<TeacherWorkloadStat>,
    val specialSubjectStatuses: List<SpecialSubjectStatus>,
    val shortageNotes: List<String>,
    val generatedEntries: List<RoutineEntry>,
    val canPublishDirectly: Boolean
)

data class TeacherWorkloadStat(
    val teacherId: Long,
    val teacherName: String,
    val roleType: TeacherRoleType,
    val totalWeeklyPeriods: Int,
    val periodsPerDay: Map<String, Int>,
    val maxDailyPeriods: Int,
    val minDailyPeriods: Int
)

data class SpecialSubjectStatus(
    val className: String,
    val sectionName: String,
    val subjectName: String,
    val required: Boolean,
    val assignedCount: Int,
    val satisfied: Boolean,
    val note: String
)

data class SubstituteCandidate(
    val teacherId: Long,
    val teacherName: String,
    val roleType: TeacherRoleType,
    val stream: TeacherStream,
    val appointmentGroup: AppointmentGroup,
    val score: Int,
    val suitabilityReason: String,
    val currentDayPeriods: Int,
    val currentWeekPeriods: Int,
    val isClassTeacherOfSection: Boolean,
    val teachesAppointedSubject: Boolean
)

data class AffectedPeriodSlot(
    val routineEntryId: Long,
    val dateIso: String,
    val dayOfWeek: String,
    val periodNumber: Int,
    val periodTiming: String,
    val classId: Long,
    val className: String,
    val sectionId: Long,
    val sectionName: String,
    val subjectId: Long?,
    val subjectName: String,
    val originalTeacherId: Long,
    val originalTeacherName: String,
    val substituteAssignment: SubstituteAssignment? = null,
    val substituteTeacherName: String? = null
)

data class DashboardTeacherItem(
    val teacher: TeacherEntity,
    val roleType: TeacherRoleType,
    val appointmentGroup: AppointmentGroup,
    val cardColorIndex: Int,
    val isAbsentToday: Boolean,
    val assignedPeriodCountToday: Int,
    val affectedSlots: List<AffectedPeriodSlot>
)

data class DailyReportPayload(
    val schoolName: String,
    val headTitleAndName: String,
    val dateIso: String,
    val dayOfWeek: String,
    val classWiseLines: List<String>,
    val teacherWiseLines: List<String>,
    val absentTeachers: List<String>,
    val substituteLines: List<String>,
    val unassignedLines: List<String>,
    val formattedWhatsAppText: String
)

data class ProfileUpdateImpactWarning(
    val hasImpact: Boolean,
    val warningMessages: List<String>,
    val affectedClassSections: List<String>
)
