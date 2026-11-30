package com.pbschool.routine.routine

import com.pbschool.routine.data.DefaultSubjectsCatalog
import com.pbschool.routine.database.*
import com.pbschool.routine.model.*
import com.pbschool.routine.utils.TimeUtils
import kotlin.math.abs

/**
 * Central validation engine used by BOTH Auto Routine Maker and Manual Routine Maker.
 */
class RoutineValidator {

    data class ValidationContext(
        val profile: SchoolProfile,
        val workingDays: List<SchoolWorkingDay>,
        val periods: List<SchoolPeriod>,
        val schoolBreak: SchoolBreak?,
        val classes: List<ClassEntity>,
        val sections: List<SectionEntity>,
        val subjects: List<SubjectEntity>,
        val sectionSubjects: List<SectionSubject>,
        val teachers: List<TeacherProfileFull>
    )

    fun validateSchoolTimingAndPeriods(
        openTime: String,
        closeTime: String,
        periods: List<SchoolPeriod>,
        schoolBreak: SchoolBreak?
    ): ValidationResult {
        val issues = mutableListOf<ValidationIssue>()
        val openMin = TimeUtils.parseTimeMinutes(openTime)
        val closeMin = TimeUtils.parseTimeMinutes(closeTime)

        if (openMin == null || closeMin == null) {
            issues.add(
                ValidationIssue(
                    errorCode = "INVALID_SCHOOL_TIME_FORMAT",
                    severity = ValidationSeverity.ERROR,
                    explanation = "ERROR: School opening or closing time has an invalid format.",
                    suggestedCorrection = "Use 24-hour HH:mm or 12-hour hh:mm AM/PM format."
                )
            )
            return ValidationResult(false, issues)
        }

        if (closeMin <= openMin) {
            issues.add(
                ValidationIssue(
                    errorCode = "SCHOOL_CLOSE_BEFORE_OPEN",
                    severity = ValidationSeverity.ERROR,
                    explanation = "ERROR: School closing time ($closeTime) must be after opening time ($openTime).",
                    suggestedCorrection = "Set closing time later than opening time."
                )
            )
        }

        val sorted = periods.sortedBy { it.periodNumber }
        var prevEnd: Int? = null
        var prevNum: Int? = null

        val breakStart = schoolBreak?.let { TimeUtils.parseTimeMinutes(it.startTime) }
        val breakEnd = schoolBreak?.let { TimeUtils.parseTimeMinutes(it.endTime) }

        if (schoolBreak != null && (breakStart == null || breakEnd == null || breakEnd <= breakStart)) {
            issues.add(
                ValidationIssue(
                    errorCode = "INVALID_TIFFIN_TIMING",
                    severity = ValidationSeverity.ERROR,
                    explanation = "ERROR: Tiffin break start (${schoolBreak.startTime}) and end (${schoolBreak.endTime}) times are invalid.",
                    suggestedCorrection = "Ensure tiffin end time is after tiffin start time."
                )
            )
        } else if (breakStart != null && breakEnd != null && (breakStart < openMin || breakEnd > closeMin)) {
            issues.add(
                ValidationIssue(
                    errorCode = "TIFFIN_OUTSIDE_SCHOOL_HOURS",
                    severity = ValidationSeverity.ERROR,
                    explanation = "ERROR: Tiffin break (${schoolBreak.startTime} - ${schoolBreak.endTime}) falls outside school hours ($openTime - $closeTime).",
                    suggestedCorrection = "Adjust tiffin timing to fit within school hours."
                )
            )
        }

        for (p in sorted) {
            val s = TimeUtils.parseTimeMinutes(p.startTime)
            val e = TimeUtils.parseTimeMinutes(p.endTime)
            if (s == null || e == null || e <= s) {
                issues.add(
                    ValidationIssue(
                        errorCode = "INVALID_PERIOD_TIMING",
                        severity = ValidationSeverity.ERROR,
                        explanation = "ERROR: Period ${p.periodNumber} (${p.startTime} - ${p.endTime}) has invalid start or end time.",
                        periodNumber = p.periodNumber,
                        suggestedCorrection = "Set Period ${p.periodNumber} end time after start time."
                    )
                )
                continue
            }
            if (s < openMin || e > closeMin) {
                issues.add(
                    ValidationIssue(
                        errorCode = "PERIOD_OUTSIDE_SCHOOL_HOURS",
                        severity = ValidationSeverity.ERROR,
                        explanation = "ERROR: Period ${p.periodNumber} (${p.startTime} - ${p.endTime}) exceeds school hours ($openTime - $closeTime).",
                        periodNumber = p.periodNumber,
                        suggestedCorrection = "Adjust Period ${p.periodNumber} to lie within $openTime to $closeTime."
                    )
                )
            }
            if (prevEnd != null && s < prevEnd) {
                issues.add(
                    ValidationIssue(
                        errorCode = "PERIOD_OVERLAP",
                        severity = ValidationSeverity.ERROR,
                        explanation = "ERROR: Period ${p.periodNumber} (${p.startTime}) overlaps with Period $prevNum ending at ${TimeUtils.formatMinutes24(prevEnd)}.",
                        periodNumber = p.periodNumber,
                        suggestedCorrection = "Start Period ${p.periodNumber} at or after ${TimeUtils.formatMinutes24(prevEnd)}."
                    )
                )
            }
            if (breakStart != null && breakEnd != null && s < breakEnd && e > breakStart) {
                issues.add(
                    ValidationIssue(
                        errorCode = "TIFFIN_OVERLAP",
                        severity = ValidationSeverity.ERROR,
                        explanation = "ERROR: Period ${p.periodNumber} (${p.startTime} - ${p.endTime}) overlaps with Tiffin break (${schoolBreak?.startTime} - ${schoolBreak?.endTime}).",
                        periodNumber = p.periodNumber,
                        suggestedCorrection = "Move Period ${p.periodNumber} before ${schoolBreak?.startTime} or after ${schoolBreak?.endTime}."
                    )
                )
            }
            prevEnd = e
            prevNum = p.periodNumber
        }

        return ValidationResult(issues.none { it.severity == ValidationSeverity.ERROR }, issues)
    }

    /**
     * Validates a single manual routine edit/creation against all existing entries and school rules.
     */
    fun validateManualEntry(
        candidate: RoutineEntry,
        existingEntries: List<RoutineEntry>,
        context: ValidationContext,
        editingEntryId: Long? = null,
        allowFallbackWithExplicitAcceptance: Boolean = false
    ): ValidationResult {
        val issues = mutableListOf<ValidationIssue>()

        val classMap = context.classes.associateBy { it.id }
        val sectionMap = context.sections.associateBy { it.id }
        val subjectMap = context.subjects.associateBy { it.id }
        val teacherMap = context.teachers.associateBy { it.teacher.id }

        val targetClass = classMap[candidate.classId]
        val targetSection = sectionMap[candidate.sectionId]
        val className = targetClass?.className ?: "Class ${candidate.classId}"
        val sectionName = targetSection?.sectionName ?: "Section ${candidate.sectionId}"
        val classLabel = "$className-$sectionName"

        val periodInfo = context.periods.firstOrNull { it.periodNumber == candidate.periodNumber }
        if (periodInfo == null) {
            issues.add(
                ValidationIssue(
                    errorCode = "INVALID_PERIOD_NUMBER",
                    severity = ValidationSeverity.ERROR,
                    explanation = "ERROR: Period ${candidate.periodNumber} does not exist in School Profile.",
                    day = candidate.dayOfWeek,
                    periodNumber = candidate.periodNumber,
                    className = className,
                    sectionName = sectionName,
                    suggestedCorrection = "Select a valid period between 1 and ${context.profile.periodsPerDay}."
                )
            )
        }

        val workingDay = context.workingDays.firstOrNull {
            it.dayName.equals(candidate.dayOfWeek, ignoreCase = true)
        }
        if (workingDay == null || !workingDay.isWorkingDay) {
            issues.add(
                ValidationIssue(
                    errorCode = "NON_WORKING_DAY",
                    severity = ValidationSeverity.ERROR,
                    explanation = "ERROR: ${candidate.dayOfWeek} is not configured as a working school day.",
                    day = candidate.dayOfWeek,
                    periodNumber = candidate.periodNumber,
                    className = className,
                    sectionName = sectionName,
                    suggestedCorrection = "Choose one of the active school working days."
                )
            )
        }

        val otherEntries = existingEntries.filter { it.id != editingEntryId && !(it.sectionId == candidate.sectionId && it.dayOfWeek == candidate.dayOfWeek && it.periodNumber == candidate.periodNumber && editingEntryId == null && it.id == candidate.id) }

        // Check Class/Section Period Duplication
        val slotConflict = otherEntries.firstOrNull {
            it.sectionId == candidate.sectionId &&
                it.dayOfWeek.equals(candidate.dayOfWeek, ignoreCase = true) &&
                it.periodNumber == candidate.periodNumber &&
                !it.isUnassigned
        }
        if (slotConflict != null) {
            val existingSubj = slotConflict.subjectId?.let { subjectMap[it]?.name } ?: "a subject"
            issues.add(
                ValidationIssue(
                    errorCode = "CLASS_PERIOD_DUPLICATION",
                    severity = ValidationSeverity.ERROR,
                    explanation = "ERROR: $classLabel already has $existingSubj assigned in Period ${candidate.periodNumber} on ${candidate.dayOfWeek}.",
                    day = candidate.dayOfWeek,
                    periodNumber = candidate.periodNumber,
                    className = className,
                    sectionName = sectionName,
                    suggestedCorrection = "Update or delete the existing Period ${candidate.periodNumber} entry for $classLabel, or pick another period."
                )
            )
        }

        if (candidate.subjectId == null) {
            issues.add(
                ValidationIssue(
                    errorCode = "SUBJECT_REQUIRED",
                    severity = ValidationSeverity.ERROR,
                    explanation = "ERROR: No subject selected for $classLabel during Period ${candidate.periodNumber} on ${candidate.dayOfWeek}.",
                    day = candidate.dayOfWeek,
                    periodNumber = candidate.periodNumber,
                    className = className,
                    sectionName = sectionName,
                    suggestedCorrection = "Select a subject assigned to $classLabel."
                )
            )
        }

        val subject = candidate.subjectId?.let { subjectMap[it] }
        val teacherProfile = candidate.teacherId?.let { teacherMap[it] }

        if (candidate.teacherId == null || teacherProfile == null) {
            issues.add(
                ValidationIssue(
                    errorCode = "TEACHER_REQUIRED",
                    severity = ValidationSeverity.ERROR,
                    explanation = "ERROR: No teacher selected for $classLabel (${subject?.name ?: "Subject"}) during Period ${candidate.periodNumber} on ${candidate.dayOfWeek}.",
                    day = candidate.dayOfWeek,
                    periodNumber = candidate.periodNumber,
                    className = className,
                    sectionName = sectionName,
                    suggestedCorrection = "Select an eligible available teacher."
                )
            )
            return ValidationResult(false, issues)
        }

        val teacherName = teacherProfile.teacher.name

        // 1. Teacher Double Booking
        val doubleBooking = otherEntries.firstOrNull {
            it.teacherId == candidate.teacherId &&
                it.dayOfWeek.equals(candidate.dayOfWeek, ignoreCase = true) &&
                it.periodNumber == candidate.periodNumber
        }
        if (doubleBooking != null) {
            val otherCls = classMap[doubleBooking.classId]?.className ?: "Class ${doubleBooking.classId}"
            val otherSec = sectionMap[doubleBooking.sectionId]?.sectionName ?: ""
            issues.add(
                ValidationIssue(
                    errorCode = "TEACHER_DOUBLE_BOOKING",
                    severity = ValidationSeverity.ERROR,
                    explanation = "ERROR: $teacherName is already assigned to $otherCls-$otherSec during Period ${candidate.periodNumber} on ${candidate.dayOfWeek}.",
                    day = candidate.dayOfWeek,
                    periodNumber = candidate.periodNumber,
                    className = className,
                    sectionName = sectionName,
                    teacherName = teacherName,
                    suggestedCorrection = "Choose a teacher who is free during Period ${candidate.periodNumber} on ${candidate.dayOfWeek}."
                )
            )
        }

        // 2. Same Subject, Same Teacher Within One Day
        if (candidate.subjectId != null) {
            val sameDaySameSubjectDifferentTeacher = otherEntries.firstOrNull {
                it.sectionId == candidate.sectionId &&
                    it.dayOfWeek.equals(candidate.dayOfWeek, ignoreCase = true) &&
                    it.subjectId == candidate.subjectId &&
                    it.teacherId != null &&
                    it.teacherId != candidate.teacherId
            }
            if (sameDaySameSubjectDifferentTeacher != null) {
                val prevTeacher = teacherMap[sameDaySameSubjectDifferentTeacher.teacherId]?.teacher?.name ?: "another teacher"
                issues.add(
                    ValidationIssue(
                        errorCode = "SAME_SUBJECT_DIFFERENT_TEACHER_SAME_DAY",
                        severity = ValidationSeverity.ERROR,
                        explanation = "ERROR: $prevTeacher is already teaching ${subject?.name ?: "this subject"} to $classLabel on ${candidate.dayOfWeek} (Period ${sameDaySameSubjectDifferentTeacher.periodNumber}). The same subject must be taught by the same teacher throughout the same day.",
                        day = candidate.dayOfWeek,
                        periodNumber = candidate.periodNumber,
                        className = className,
                        sectionName = sectionName,
                        teacherName = teacherName,
                        suggestedCorrection = "Assign $prevTeacher to this period, or change the earlier period to $teacherName."
                    )
                )
            }
        }

        // 3. Teacher Availability & Role Restrictions (Part-Time & HT/TIC)
        issues.addAll(
            checkTeacherAvailabilityAndRole(
                teacherProfile = teacherProfile,
                dayOfWeek = candidate.dayOfWeek,
                targetClass = targetClass,
                targetSection = targetSection,
                subject = subject,
                dayEntriesForTeacher = otherEntries.count {
                    it.teacherId == teacherProfile.teacher.id &&
                        it.dayOfWeek.equals(candidate.dayOfWeek, ignoreCase = true)
                },
                weekEntriesForTeacher = otherEntries.count { it.teacherId == teacherProfile.teacher.id },
                periodNumber = candidate.periodNumber
            )
        )

        // 4. Appointment Subject Compatibility
        if (candidate.subjectId != null && !teacherProfile.appointedSubjectIds.contains(candidate.subjectId)) {
            if (!allowFallbackWithExplicitAcceptance && !candidate.isFallbackAssignment) {
                issues.add(
                    ValidationIssue(
                        errorCode = "APPOINTMENT_SUBJECT_MISMATCH",
                        severity = ValidationSeverity.ERROR,
                        explanation = "ERROR: $teacherName is not appointed to teach ${subject?.name ?: "this subject"}.",
                        day = candidate.dayOfWeek,
                        periodNumber = candidate.periodNumber,
                        className = className,
                        sectionName = sectionName,
                        teacherName = teacherName,
                        suggestedCorrection = "Select a teacher appointed for ${subject?.name ?: "this subject"} or explicitly confirm a fallback assignment."
                    )
                )
            } else {
                issues.add(
                    ValidationIssue(
                        errorCode = "FALLBACK_SUBJECT_ASSIGNMENT",
                        severity = ValidationSeverity.WARNING,
                        explanation = "WARNING: $teacherName is assigned to ${subject?.name ?: "this subject"} as an accepted fallback outside their appointed subjects.",
                        day = candidate.dayOfWeek,
                        periodNumber = candidate.periodNumber,
                        className = className,
                        sectionName = sectionName,
                        teacherName = teacherName,
                        suggestedCorrection = "Replace with an appointed subject teacher if one becomes available."
                    )
                )
            }
        }

        // 5. Appointment Group Compatibility
        val groupIssue = checkAppointmentGroupCompatibility(
            teacherProfile = teacherProfile,
            targetClass = targetClass,
            sectionName = sectionName,
            day = candidate.dayOfWeek,
            periodNumber = candidate.periodNumber,
            allowFallback = allowFallbackWithExplicitAcceptance || candidate.isFallbackAssignment
        )
        if (groupIssue != null) {
            issues.add(groupIssue)
        }

        return ValidationResult(issues.none { it.severity == ValidationSeverity.ERROR }, issues)
    }

    /**
     * Full validation of an entire school routine (or single section routine).
     */
    fun validateRoutine(
        entries: List<RoutineEntry>,
        context: ValidationContext,
        targetSectionIds: Set<Long>? = null
    ): ValidationResult {
        val issues = mutableListOf<ValidationIssue>()

        // 1. Validate School Timing, Periods, and Tiffin Break
        issues.addAll(
            validateSchoolTimingAndPeriods(
                openTime = context.profile.openTime,
                closeTime = context.profile.closeTime,
                periods = context.periods,
                schoolBreak = context.schoolBreak
            ).issues
        )

        val classMap = context.classes.associateBy { it.id }
        val sectionMap = context.sections.associateBy { it.id }
        val subjectMap = context.subjects.associateBy { it.id }
        val teacherMap = context.teachers.associateBy { it.teacher.id }

        val activeEntries = entries.filter { targetSectionIds == null || targetSectionIds.contains(it.sectionId) }

        // 2. Teacher Double Booking across ALL entries (even when generating for a single class,
        // we check against all other classes' existing entries)
        val byTeacherDayPeriod = entries
            .filter { it.teacherId != null && !it.isUnassigned }
            .groupBy { Triple(it.teacherId!!, it.dayOfWeek, it.periodNumber) }

        for ((key, group) in byTeacherDayPeriod) {
            if (group.size > 1 && (targetSectionIds == null || group.any { targetSectionIds.contains(it.sectionId) })) {
                val teacherName = teacherMap[key.first]?.teacher?.name ?: "Teacher ${key.first}"
                val classLabels = group.joinToString(", ") {
                    val c = classMap[it.classId]?.className ?: "Class"
                    val s = sectionMap[it.sectionId]?.sectionName ?: ""
                    "$c-$s"
                }
                issues.add(
                    ValidationIssue(
                        errorCode = "TEACHER_DOUBLE_BOOKING",
                        severity = ValidationSeverity.ERROR,
                        explanation = "ERROR: $teacherName is double-booked on ${key.second} Period ${key.third} across $classLabels.",
                        day = key.second,
                        periodNumber = key.third,
                        teacherName = teacherName,
                        suggestedCorrection = "Reassign one of the conflicting classes to another free teacher."
                    )
                )
            }
        }

        // 3. Class/Section Period Duplication
        val bySectionDayPeriod = activeEntries.groupBy { Triple(it.sectionId, it.dayOfWeek, it.periodNumber) }
        for ((key, group) in bySectionDayPeriod) {
            if (group.size > 1) {
                val c = classMap[group.first().classId]?.className ?: "Class"
                val s = sectionMap[key.first]?.sectionName ?: ""
                issues.add(
                    ValidationIssue(
                        errorCode = "CLASS_PERIOD_DUPLICATION",
                        severity = ValidationSeverity.ERROR,
                        explanation = "ERROR: $c-$s has ${group.size} entries scheduled in Period ${key.third} on ${key.second}.",
                        day = key.second,
                        periodNumber = key.third,
                        className = c,
                        sectionName = s,
                        suggestedCorrection = "Keep only one subject entry per period for $c-$s."
                    )
                )
            }
        }

        // 4. Same Subject, Same Teacher Within One Day
        val bySectionDaySubject = activeEntries
            .filter { it.subjectId != null && it.teacherId != null && !it.isUnassigned }
            .groupBy { Triple(it.sectionId, it.dayOfWeek, it.subjectId!!) }

        for ((key, group) in bySectionDaySubject) {
            val distinctTeachers = group.mapNotNull { it.teacherId }.distinct()
            if (distinctTeachers.size > 1) {
                val c = classMap[group.first().classId]?.className ?: "Class"
                val s = sectionMap[key.first]?.sectionName ?: ""
                val subj = subjectMap[key.third]?.name ?: "Subject"
                val names = distinctTeachers.mapNotNull { teacherMap[it]?.teacher?.name }.joinToString(" & ")
                issues.add(
                    ValidationIssue(
                        errorCode = "SAME_SUBJECT_DIFFERENT_TEACHER_SAME_DAY",
                        severity = ValidationSeverity.ERROR,
                        explanation = "ERROR: Multiple teachers ($names) are assigned to teach $subj in $c-$s on ${key.second}.",
                        day = key.second,
                        className = c,
                        sectionName = s,
                        teacherName = names,
                        suggestedCorrection = "Assign the same teacher for all $subj periods of $c-$s on ${key.second}."
                    )
                )
            }
        }

        // 5. Per-entry checks: Unassigned, Availability, Part-Time, HT/TIC, Appointment Subject & Group
        val teacherDailyCounts = mutableMapOf<Pair<Long, String>, Int>()
        val teacherWeeklyCounts = mutableMapOf<Long, Int>()
        for (entry in entries) {
            val tid = entry.teacherId ?: continue
            if (entry.isUnassigned) continue
            teacherDailyCounts[tid to entry.dayOfWeek] = (teacherDailyCounts[tid to entry.dayOfWeek] ?: 0) + 1
            teacherWeeklyCounts[tid] = (teacherWeeklyCounts[tid] ?: 0) + 1
        }

        for (entry in activeEntries) {
            val cls = classMap[entry.classId]
            val sec = sectionMap[entry.sectionId]
            val subj = entry.subjectId?.let { subjectMap[it] }
            val className = cls?.className ?: "Class ${entry.classId}"
            val sectionName = sec?.sectionName ?: ""

            if (entry.isUnassigned || entry.teacherId == null) {
                issues.add(
                    ValidationIssue(
                        errorCode = "UNASSIGNED_PERIOD",
                        severity = ValidationSeverity.ERROR,
                        explanation = "ERROR: Period ${entry.periodNumber} on ${entry.dayOfWeek} for $className-$sectionName (${subj?.name ?: "No Subject"}) is UNASSIGNED. ${entry.unassignedReason ?: ""}".trim(),
                        day = entry.dayOfWeek,
                        periodNumber = entry.periodNumber,
                        className = className,
                        sectionName = sectionName,
                        suggestedCorrection = "Assign an eligible teacher manually or add more teachers for ${subj?.name ?: "this subject"}."
                    )
                )
                continue
            }

            val tp = teacherMap[entry.teacherId]
            if (tp != null) {
                issues.addAll(
                    checkTeacherAvailabilityAndRole(
                        teacherProfile = tp,
                        dayOfWeek = entry.dayOfWeek,
                        targetClass = cls,
                        targetSection = sec,
                        subject = subj,
                        dayEntriesForTeacher = teacherDailyCounts[tp.teacher.id to entry.dayOfWeek] ?: 0,
                        weekEntriesForTeacher = teacherWeeklyCounts[tp.teacher.id] ?: 0,
                        periodNumber = entry.periodNumber,
                        isAggregateCount = true
                    )
                )
                if (entry.subjectId != null && !tp.appointedSubjectIds.contains(entry.subjectId)) {
                    issues.add(
                        ValidationIssue(
                            errorCode = if (entry.isFallbackAssignment) "FALLBACK_SUBJECT_ASSIGNMENT" else "APPOINTMENT_SUBJECT_MISMATCH",
                            severity = if (entry.isFallbackAssignment) ValidationSeverity.WARNING else ValidationSeverity.ERROR,
                            explanation = "${if (entry.isFallbackAssignment) "WARNING" else "ERROR"}: ${tp.teacher.name} is assigned to ${subj?.name ?: "Subject"} in $className-$sectionName (${entry.dayOfWeek} P${entry.periodNumber}) outside their appointed subjects.",
                            day = entry.dayOfWeek,
                            periodNumber = entry.periodNumber,
                            className = className,
                            sectionName = sectionName,
                            teacherName = tp.teacher.name,
                            suggestedCorrection = "Assign an appointed subject teacher if available."
                        )
                    )
                }
                val groupIssue = checkAppointmentGroupCompatibility(
                    teacherProfile = tp,
                    targetClass = cls,
                    sectionName = sectionName,
                    day = entry.dayOfWeek,
                    periodNumber = entry.periodNumber,
                    allowFallback = entry.isFallbackAssignment
                )
                if (groupIssue != null) issues.add(groupIssue)
            }
        }

        // 6. Weekly Sports / Computer / Drawing requirements for Classes V to X
        val targetSections = context.sections.filter { targetSectionIds == null || targetSectionIds.contains(it.id) }
        for (sec in targetSections) {
            val cls = classMap[sec.classId] ?: continue
            val level = cls.numericLevel ?: TimeUtils.parseClassNumericLevel(cls.className)
            if (level != null && level in 5..10) {
                val secEntries = activeEntries.filter { it.sectionId == sec.id && !it.isUnassigned && it.subjectId != null }
                val secSubjNames = secEntries.mapNotNull { subjectMap[it.subjectId]?.name }

                if (context.profile.requireSportsWeeklyForVToX && secSubjNames.none { DefaultSubjectsCatalog.isSportsSubject(it) }) {
                    issues.add(
                        ValidationIssue(
                            errorCode = "MISSING_WEEKLY_SPORTS",
                            severity = ValidationSeverity.ERROR,
                            explanation = "ERROR: ${cls.className}-${sec.sectionName} (Class V–X) does not have at least one Sports/Physical Education period scheduled this week.",
                            className = cls.className,
                            sectionName = sec.sectionName,
                            suggestedCorrection = "Add Sports to ${cls.className}-${sec.sectionName} subjects and ensure a suitable teacher is available."
                        )
                    )
                }
                if (context.profile.requireComputerWeeklyForVToX && secSubjNames.none { DefaultSubjectsCatalog.isComputerSubject(it) }) {
                    issues.add(
                        ValidationIssue(
                            errorCode = "MISSING_WEEKLY_COMPUTER",
                            severity = ValidationSeverity.ERROR,
                            explanation = "ERROR: ${cls.className}-${sec.sectionName} (Class V–X) does not have at least one Computer period scheduled this week.",
                            className = cls.className,
                            sectionName = sec.sectionName,
                            suggestedCorrection = "Add Computer to ${cls.className}-${sec.sectionName} subjects and ensure a suitable teacher is available."
                        )
                    )
                }
                if (context.profile.requireDrawingWeeklyForVToX && secSubjNames.none { DefaultSubjectsCatalog.isDrawingSubject(it) }) {
                    issues.add(
                        ValidationIssue(
                            errorCode = "MISSING_WEEKLY_DRAWING",
                            severity = ValidationSeverity.ERROR,
                            explanation = "ERROR: ${cls.className}-${sec.sectionName} (Class V–X) does not have at least one Drawing period scheduled this week.",
                            className = cls.className,
                            sectionName = sec.sectionName,
                            suggestedCorrection = "Add Drawing to ${cls.className}-${sec.sectionName} subjects and ensure a suitable teacher is available."
                        )
                    )
                }
            }
        }

        // 7. Weekly & Daily Workload Balance Warnings
        val teachingCandidates = context.teachers.filter { tp ->
            val role = tp.role?.roleType ?: TeacherRoleType.AT
            when (role) {
                TeacherRoleType.HT, TeacherRoleType.TIC -> tp.availability?.headWantsToTeach == true
                TeacherRoleType.PART_TIMER -> false // part timers have partial schedules
                else -> true
            }
        }
        if (teachingCandidates.size >= 2) {
            val weeklyLoads = teachingCandidates.map { tp ->
                tp to (teacherWeeklyCounts[tp.teacher.id] ?: 0)
            }
            val maxLoad = weeklyLoads.maxOf { it.second }
            val minLoad = weeklyLoads.minOf { it.second }
            if (maxLoad - minLoad > 6 && maxLoad > 0) {
                val highest = weeklyLoads.maxBy { it.second }
                val lowest = weeklyLoads.minBy { it.second }
                issues.add(
                    ValidationIssue(
                        errorCode = "WEEKLY_WORKLOAD_IMBALANCE",
                        severity = ValidationSeverity.WARNING,
                        explanation = "WARNING: Weekly workload varies significantly (${highest.first.teacher.name}: ${highest.second} periods vs ${lowest.first.teacher.name}: ${lowest.second} periods).",
                        teacherName = highest.first.teacher.name,
                        suggestedCorrection = "Review teacher subject assignments to balance weekly periods."
                    )
                )
            }
        }

        for (tp in teachingCandidates) {
            val activeDays = context.workingDays.filter { it.isWorkingDay }.map { it.dayName }
            val dailyLoads = activeDays.map { d -> teacherDailyCounts[tp.teacher.id to d] ?: 0 }
            if (dailyLoads.isNotEmpty()) {
                val diff = dailyLoads.max() - dailyLoads.min()
                if (diff > 3 && dailyLoads.max() >= 5) {
                    issues.add(
                        ValidationIssue(
                            errorCode = "DAILY_WORKLOAD_IMBALANCE",
                            severity = ValidationSeverity.WARNING,
                            explanation = "WARNING: ${tp.teacher.name}'s daily teaching load is uneven across the week (min ${dailyLoads.min()} to max ${dailyLoads.max()} periods/day).",
                            teacherName = tp.teacher.name,
                            suggestedCorrection = "Redistribute periods across working days for ${tp.teacher.name}."
                        )
                    )
                }
            }
        }

        return ValidationResult(issues.none { it.severity == ValidationSeverity.ERROR }, issues)
    }

    private fun checkTeacherAvailabilityAndRole(
        teacherProfile: TeacherProfileFull,
        dayOfWeek: String,
        targetClass: ClassEntity?,
        targetSection: SectionEntity?,
        subject: SubjectEntity?,
        dayEntriesForTeacher: Int,
        weekEntriesForTeacher: Int,
        periodNumber: Int,
        isAggregateCount: Boolean = false
    ): List<ValidationIssue> {
        val issues = mutableListOf<ValidationIssue>()
        val role = teacherProfile.role?.roleType ?: TeacherRoleType.AT
        val avail = teacherProfile.availability
        val teacherName = teacherProfile.teacher.name
        val className = targetClass?.className ?: ""
        val sectionName = targetSection?.sectionName ?: ""

        // Available days check
        if (avail != null) {
            val allowedDays = avail.availableDaysCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
            if (allowedDays.isNotEmpty() && allowedDays.none { it.equals(dayOfWeek, ignoreCase = true) }) {
                issues.add(
                    ValidationIssue(
                        errorCode = "TEACHER_NOT_AVAILABLE_ON_DAY",
                        severity = ValidationSeverity.ERROR,
                        explanation = "ERROR: $teacherName is not available on $dayOfWeek.",
                        day = dayOfWeek,
                        periodNumber = periodNumber,
                        className = className,
                        sectionName = sectionName,
                        teacherName = teacherName,
                        suggestedCorrection = "Assign a teacher who attends school on $dayOfWeek."
                    )
                )
            }
        }

        // Part-Time fixed class rule
        if (role == TeacherRoleType.PART_TIMER && avail != null && avail.attendsAllSchoolDays &&
            avail.partTimeScheduleMode == PartTimeScheduleMode.FIXED_CLASS_ASSIGNMENT &&
            avail.fixedClassId != null && targetClass != null && avail.fixedClassId != targetClass.id
        ) {
            issues.add(
                ValidationIssue(
                    errorCode = "PART_TIME_FIXED_CLASS_VIOLATION",
                    severity = ValidationSeverity.ERROR,
                    explanation = "ERROR: Part-time teacher $teacherName is configured for a fixed class assignment and cannot be scheduled in $className-$sectionName.",
                    day = dayOfWeek,
                    periodNumber = periodNumber,
                    className = className,
                    sectionName = sectionName,
                    teacherName = teacherName,
                    suggestedCorrection = "Assign $teacherName only to their fixed class or switch their rule to 'Any suitable available class'."
                )
            )
        }

        // HT / TIC rules
        if ((role == TeacherRoleType.HT || role == TeacherRoleType.TIC)) {
            if (avail == null || !avail.headWantsToTeach) {
                issues.add(
                    ValidationIssue(
                        errorCode = "HEAD_OPTED_OUT_OF_TEACHING",
                        severity = ValidationSeverity.ERROR,
                        explanation = "ERROR: $teacherName (${role.label}) has opted NOT to take normal teaching classes.",
                        day = dayOfWeek,
                        periodNumber = periodNumber,
                        className = className,
                        sectionName = sectionName,
                        teacherName = teacherName,
                        suggestedCorrection = "Enable 'Does this person want to take classes?' in ${teacherName}'s profile or assign another teacher."
                    )
                )
            } else {
                val prefClasses = avail.headPreferredClassIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }
                if (prefClasses.isNotEmpty() && targetClass != null && !prefClasses.contains(targetClass.id)) {
                    issues.add(
                        ValidationIssue(
                            errorCode = "HEAD_PREFERRED_CLASS_MISMATCH",
                            severity = ValidationSeverity.ERROR,
                            explanation = "ERROR: $teacherName (${role.label}) is configured to teach only selected classes, excluding $className.",
                            day = dayOfWeek,
                            periodNumber = periodNumber,
                            className = className,
                            sectionName = sectionName,
                            teacherName = teacherName,
                            suggestedCorrection = "Add $className to ${teacherName}'s preferred classes or choose another teacher."
                        )
                    )
                }
                val projectedDaily = if (isAggregateCount) dayEntriesForTeacher else dayEntriesForTeacher + 1
                val projectedWeekly = if (isAggregateCount) weekEntriesForTeacher else weekEntriesForTeacher + 1
                if (avail.headMaxPeriodsPerDay > 0 && projectedDaily > avail.headMaxPeriodsPerDay) {
                    issues.add(
                        ValidationIssue(
                            errorCode = "HEAD_DAILY_LIMIT_EXCEEDED",
                            severity = ValidationSeverity.WARNING,
                            explanation = "WARNING: $teacherName (${role.label}) exceeds their preferred daily limit (${avail.headMaxPeriodsPerDay} periods/day) on $dayOfWeek ($projectedDaily periods).",
                            day = dayOfWeek,
                            periodNumber = periodNumber,
                            className = className,
                            sectionName = sectionName,
                            teacherName = teacherName,
                            suggestedCorrection = "Reduce daily classes assigned to $teacherName."
                        )
                    )
                }
                if (avail.headMaxPeriodsPerWeek > 0 && projectedWeekly > avail.headMaxPeriodsPerWeek) {
                    issues.add(
                        ValidationIssue(
                            errorCode = "HEAD_WEEKLY_LIMIT_EXCEEDED",
                            severity = ValidationSeverity.WARNING,
                            explanation = "WARNING: $teacherName (${role.label}) exceeds their preferred weekly limit (${avail.headMaxPeriodsPerWeek} periods/week).",
                            day = dayOfWeek,
                            periodNumber = periodNumber,
                            className = className,
                            sectionName = sectionName,
                            teacherName = teacherName,
                            suggestedCorrection = "Reduce weekly classes assigned to $teacherName."
                        )
                    )
                }
            }
        }

        return issues
    }

    fun checkAppointmentGroupCompatibility(
        teacherProfile: TeacherProfileFull,
        targetClass: ClassEntity?,
        sectionName: String,
        day: String,
        periodNumber: Int,
        allowFallback: Boolean
    ): ValidationIssue? {
        val appt = teacherProfile.appointment?.appointmentGroup ?: AppointmentGroup.NORMAL_SECTION
        val level = targetClass?.numericLevel ?: targetClass?.let { TimeUtils.parseClassNumericLevel(it.className) }
        val className = targetClass?.className ?: ""

        val compatible = isClassCompatibleWithAppointment(level, appt)
        if (!compatible) {
            return ValidationIssue(
                errorCode = if (allowFallback) "APPOINTMENT_GROUP_FALLBACK" else "APPOINTMENT_GROUP_MISMATCH",
                severity = if (allowFallback) ValidationSeverity.WARNING else ValidationSeverity.ERROR,
                explanation = "${if (allowFallback) "WARNING" else "ERROR"}: ${teacherProfile.teacher.name} (Appointment: ${appt.label}) is assigned to $className-$sectionName on $day Period $periodNumber.",
                day = day,
                periodNumber = periodNumber,
                className = className,
                sectionName = sectionName,
                teacherName = teacherProfile.teacher.name,
                suggestedCorrection = "Assign a teacher whose Appointment matches $className."
            )
        }
        return null
    }

    companion object {
        fun isClassCompatibleWithAppointment(numericLevel: Int?, appointmentGroup: AppointmentGroup): Boolean {
            if (numericLevel == null) return true
            return when (appointmentGroup) {
                AppointmentGroup.PRIMARY -> numericLevel in 1..4
                AppointmentGroup.CLASS_V_VIII -> numericLevel in 5..8
                AppointmentGroup.CLASS_IX_X -> numericLevel in 9..10
                AppointmentGroup.CLASS_XI_XII -> numericLevel in 11..12
                AppointmentGroup.NORMAL_SECTION -> numericLevel in 5..12
            }
        }
    }
}
