package com.pbschool.routine.substitute

import com.pbschool.routine.database.*
import com.pbschool.routine.model.*
import com.pbschool.routine.routine.RoutineValidator
import com.pbschool.routine.utils.TimeUtils

/**
 * Ranks suitable available substitute teachers for an absent teacher's affected period.
 * Accounts for multiple simultaneous absent teachers on the same day, existing period bookings,
 * already confirmed substitute assignments in the same period, part-time availability,
 * and HT/TIC substitute eligibility.
 */
class SubstituteRanker {

    fun rankSubstitutesForSlot(
        affectedSlot: AffectedPeriodSlot,
        targetClass: ClassEntity?,
        targetSubject: SubjectEntity?,
        allTeachers: List<TeacherProfileFull>,
        absentTeacherIdsToday: Set<Long>,
        dayRoutineEntries: List<RoutineEntry>,
        confirmedSubstitutesToday: List<SubstituteAssignment>,
        allWeekRoutineEntries: List<RoutineEntry>
    ): List<SubstituteCandidate> {
        val period = affectedSlot.periodNumber
        val dayName = affectedSlot.dayOfWeek
        val classLevel = targetClass?.numericLevel ?: targetClass?.let { TimeUtils.parseClassNumericLevel(it.className) }

        // Teachers already teaching a regular class during this period (and not absent)
        val regularBusyTeacherIds = dayRoutineEntries
            .filter {
                it.periodNumber == period &&
                    !it.isUnassigned &&
                    it.teacherId != null &&
                    !absentTeacherIdsToday.contains(it.teacherId)
            }
            .mapNotNull { it.teacherId }
            .toSet()

        // Teachers already assigned as a substitute during this exact period today
        val substituteBusyTeacherIds = confirmedSubstitutesToday
            .filter { it.periodNumber == period && it.routineEntryId != affectedSlot.routineEntryId }
            .map { it.substituteTeacherId }
            .toSet()

        val busyTeacherIds = regularBusyTeacherIds + substituteBusyTeacherIds

        val candidates = mutableListOf<SubstituteCandidate>()

        for (tp in allTeachers) {
            val tid = tp.teacher.id
            if (!tp.teacher.isActive) continue
            if (absentTeacherIdsToday.contains(tid)) continue
            if (busyTeacherIds.contains(tid)) continue

            val role = tp.role?.roleType ?: TeacherRoleType.AT
            val avail = tp.availability

            // Day availability check (especially for part-timers)
            if (avail != null) {
                val allowedDays = avail.availableDaysCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
                if (allowedDays.isNotEmpty() && allowedDays.none { it.equals(dayName, ignoreCase = true) }) {
                    continue
                }
            }

            // Part-timer fixed class restriction
            if (role == TeacherRoleType.PART_TIMER && avail != null && avail.attendsAllSchoolDays &&
                avail.partTimeScheduleMode == PartTimeScheduleMode.FIXED_CLASS_ASSIGNMENT &&
                avail.fixedClassId != null && targetClass != null && avail.fixedClassId != targetClass.id
            ) {
                continue
            }

            // HT / TIC eligibility: eligible as substitute when available and permitted (opted to teach or available for substitution)
            // Note from spec: "HT and TIC must also be eligible as substitutes when available and permitted to teach."
            if ((role == TeacherRoleType.HT || role == TeacherRoleType.TIC) && avail != null && !avail.headWantsToTeach) {
                continue
            }

            val dayLoad = dayRoutineEntries.count { it.teacherId == tid && !it.isUnassigned } +
                confirmedSubstitutesToday.count { it.substituteTeacherId == tid }
            val weekLoad = allWeekRoutineEntries.count { it.teacherId == tid && !it.isUnassigned }

            val teachesSubject = affectedSlot.subjectId != null && tp.appointedSubjectIds.contains(affectedSlot.subjectId)
            val apptGroup = tp.appointment?.appointmentGroup ?: AppointmentGroup.NORMAL_SECTION
            val sameGroup = RoutineValidator.isClassCompatibleWithAppointment(classLevel, apptGroup)
            val isClassTeacher = tp.classTeacherAssignment?.sectionId == affectedSlot.sectionId
            val sameStream = when (targetSubject?.category) {
                SubjectCategory.SCIENCE -> tp.teacher.stream == TeacherStream.SCIENCE
                SubjectCategory.COMMERCE -> tp.teacher.stream == TeacherStream.COMMERCE
                SubjectCategory.ARTS -> tp.teacher.stream == TeacherStream.ARTS
                else -> false
            }

            var score = 0
            val reasons = mutableListOf<String>()

            if (teachesSubject) {
                score += 100
                reasons.add("Appointed for ${affectedSlot.subjectName}")
            }
            if (sameGroup) {
                score += 40
                reasons.add("Matches ${apptGroup.label}")
            }
            if (isClassTeacher) {
                score += 25
                reasons.add("Class Teacher of ${affectedSlot.className}-${affectedSlot.sectionName}")
            }
            if (sameStream) {
                score += 20
                reasons.add("Same stream (${tp.teacher.stream.label})")
            }

            // Workload fairness bonus (lower daily & weekly load ranks higher)
            val workloadBonus = (30 - (dayLoad * 4) - (weekLoad / 3)).coerceIn(0, 30)
            score += workloadBonus
            reasons.add("Free in P$period ($dayLoad periods today)")

            if (role == TeacherRoleType.HT || role == TeacherRoleType.TIC) {
                reasons.add("${role.label} available for substitution")
            }

            candidates.add(
                SubstituteCandidate(
                    teacherId = tid,
                    teacherName = tp.teacher.name,
                    roleType = role,
                    stream = tp.teacher.stream,
                    appointmentGroup = apptGroup,
                    score = score,
                    suitabilityReason = reasons.joinToString(" • "),
                    currentDayPeriods = dayLoad,
                    currentWeekPeriods = weekLoad,
                    isClassTeacherOfSection = isClassTeacher,
                    teachesAppointedSubject = teachesSubject
                )
            )
        }

        return candidates.sortedWith(
            compareByDescending<SubstituteCandidate> { it.score }
                .thenBy { it.currentDayPeriods }
                .thenBy { it.currentWeekPeriods }
                .thenBy { it.teacherName }
        )
    }
}
