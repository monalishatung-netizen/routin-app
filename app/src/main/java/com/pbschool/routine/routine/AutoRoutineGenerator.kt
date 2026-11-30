package com.pbschool.routine.routine

import com.pbschool.routine.data.DefaultSubjectsCatalog
import com.pbschool.routine.database.*
import com.pbschool.routine.model.*
import com.pbschool.routine.utils.TimeUtils
import kotlin.random.Random

/**
 * Automatic School Routine Generator.
 *
 * Key scheduling guarantees:
 * 1. Flexible daily schedules (no fixed weekly subject-period lock).
 * 2. Zero teacher double booking across all classes/sections.
 * 3. Zero class/section period duplication.
 * 4. Same Subject, Same Teacher Within One Day rule per class/section.
 * 5. Priority for Bengali, English, Mathematics before tiffin break.
 * 6. Weekly Sports, Computer, Drawing enforcement for Classes V–X when enabled.
 * 7. Part-time & HT/TIC preferences strictly respected.
 * 8. Fair daily & weekly teacher workload distribution.
 * 9. 4-tier shortage/fallback resolution (never silently assigns unsuitable teachers).
 */
class AutoRoutineGenerator(
    private val validator: RoutineValidator = RoutineValidator()
) {

    fun generate(
        mode: RoutineMode,
        targetSectionId: Long?,
        context: RoutineValidator.ValidationContext,
        existingEntriesOutsideTarget: List<RoutineEntry>,
        seed: Long = System.currentTimeMillis()
    ): GenerationReportSummary {
        val rng = Random(seed)
        val workingDays = context.workingDays.filter { it.isWorkingDay }.sortedBy { it.dayNumber }
        val periods = context.periods.sortedBy { it.periodNumber }
        val tiffinAfter = context.schoolBreak?.afterPeriodNumber ?: (periods.size / 2)

        val targetSections = when (mode) {
            RoutineMode.ALL_CLASSES -> context.sections
            RoutineMode.SINGLE_CLASS -> context.sections.filter { it.id == targetSectionId }
        }

        val classMap = context.classes.associateBy { it.id }
        val subjectMap = context.subjects.associateBy { it.id }

        // Track occupied (teacherId, dayName, periodNumber) across BOTH existing preserved entries & new ones
        val teacherBusy = mutableSetOf<Triple<Long, String, Int>>()
        val teacherDailyCount = mutableMapOf<Pair<Long, String>, Int>()
        val teacherWeeklyCount = mutableMapOf<Long, Int>()

        for (entry in existingEntriesOutsideTarget) {
            val tid = entry.teacherId ?: continue
            if (entry.isUnassigned) continue
            teacherBusy.add(Triple(tid, entry.dayOfWeek, entry.periodNumber))
            teacherDailyCount[tid to entry.dayOfWeek] = (teacherDailyCount[tid to entry.dayOfWeek] ?: 0) + 1
            teacherWeeklyCount[tid] = (teacherWeeklyCount[tid] ?: 0) + 1
        }

        // Same Subject, Same Teacher Within One Day cache: (sectionId, dayName, subjectId) -> teacherId
        val sectionDaySubjectTeacher = mutableMapOf<Triple<Long, String, Long>, Long>()

        val generatedEntries = mutableListOf<RoutineEntry>()
        val shortageNotes = mutableListOf<String>()
        val specialStatuses = mutableListOf<SpecialSubjectStatus>()

        // Build weekly subject slot plans per section
        for (section in targetSections) {
            val cls = classMap[section.classId] ?: continue
            val classLevel = cls.numericLevel ?: TimeUtils.parseClassNumericLevel(cls.className)
            val totalSlotsPerWeek = workingDays.size * periods.size
            if (totalSlotsPerWeek == 0) continue

            val configuredSectionSubjects = context.sectionSubjects
                .filter { it.sectionId == section.id }
                .mapNotNull { ss ->
                    val subj = subjectMap[ss.subjectId] ?: return@mapNotNull null
                    ss to subj
                }
                .toMutableList()

            // Auto-inject required Sports / Computer / Drawing for Classes V–X if enabled & missing
            if (classLevel != null && classLevel in 5..10) {
                if (context.profile.requireSportsWeeklyForVToX &&
                    configuredSectionSubjects.none { DefaultSubjectsCatalog.isSportsSubject(it.second.name) }
                ) {
                    val sports = context.subjects.firstOrNull { DefaultSubjectsCatalog.isSportsSubject(it.name) }
                    if (sports != null) {
                        configuredSectionSubjects.add(SectionSubject(section.id, sports.id, periodsPerWeek = 1) to sports)
                    } else {
                        shortageNotes.add("${cls.className}-${section.sectionName}: Sports subject missing from master subject list.")
                    }
                }
                if (context.profile.requireComputerWeeklyForVToX &&
                    configuredSectionSubjects.none { DefaultSubjectsCatalog.isComputerSubject(it.name) }
                ) {
                    val comp = context.subjects.firstOrNull { DefaultSubjectsCatalog.isComputerSubject(it.name) }
                    if (comp != null) {
                        configuredSectionSubjects.add(SectionSubject(section.id, comp.id, periodsPerWeek = 1) to comp)
                    } else {
                        shortageNotes.add("${cls.className}-${section.sectionName}: Computer subject missing from master subject list.")
                    }
                }
                if (context.profile.requireDrawingWeeklyForVToX &&
                    configuredSectionSubjects.none { DefaultSubjectsCatalog.isDrawingSubject(it.name) }
                ) {
                    val draw = context.subjects.firstOrNull { DefaultSubjectsCatalog.isDrawingSubject(it.name) }
                    if (draw != null) {
                        configuredSectionSubjects.add(SectionSubject(section.id, draw.id, periodsPerWeek = 1) to draw)
                    } else {
                        shortageNotes.add("${cls.className}-${section.sectionName}: Drawing subject missing from master subject list.")
                    }
                }
            }

            if (configuredSectionSubjects.isEmpty()) {
                // Leave note for admin
                shortageNotes.add("${cls.className}-${section.sectionName}: No subjects assigned to this section.")
                continue
            }

            // Expand weekly subject quota across slots
            val subjectQuota = mutableMapOf<Long, Int>()
            for ((ss, _) in configuredSectionSubjects) {
                subjectQuota[ss.subjectId] = ss.periodsPerWeek.coerceAtLeast(1)
            }

            val totalRequested = subjectQuota.values.sum()
            // Distribute into day buckets with daily variation (not fixed same period every day)
            val daySubjectGrid = buildFlexibleWeeklySubjectPlan(
                workingDays = workingDays,
                periods = periods,
                tiffinAfter = tiffinAfter,
                configuredSubjects = configuredSectionSubjects,
                rng = rng
            )

            // Assign teachers to each (day, period) slot in this section
            for (day in workingDays) {
                val dayName = day.dayName
                val daySubjects = daySubjectGrid[dayName] ?: emptyList()

                for (pIndex in periods.indices) {
                    val period = periods[pIndex]
                    val subjPair = daySubjects.getOrNull(pIndex)
                    if (subjPair == null) {
                        if (totalRequested < totalSlotsPerWeek) {
                            // Unallocated free/activity slot if requested periods < total slots
                            generatedEntries.add(
                                RoutineEntry(
                                    classId = cls.id,
                                    sectionId = section.id,
                                    dayOfWeek = dayName,
                                    periodNumber = period.periodNumber,
                                    subjectId = null,
                                    teacherId = null,
                                    isUnassigned = true,
                                    unassignedReason = "Total weekly subject periods ($totalRequested) less than available weekly periods ($totalSlotsPerWeek).",
                                    status = RoutineStatus.DRAFT
                                )
                            )
                        }
                        continue
                    }

                    val subject = subjPair.second
                    val lockedTeacherId = sectionDaySubjectTeacher[Triple(section.id, dayName, subject.id)]

                    val selection = selectTeacherForSlot(
                        section = section,
                        cls = cls,
                        classLevel = classLevel,
                        dayName = dayName,
                        periodNumber = period.periodNumber,
                        subject = subject,
                        lockedTeacherId = lockedTeacherId,
                        teachers = context.teachers,
                        teacherBusy = teacherBusy,
                        teacherDailyCount = teacherDailyCount,
                        teacherWeeklyCount = teacherWeeklyCount
                    )

                    if (selection.teacher != null) {
                        val tid = selection.teacher.teacher.id
                        teacherBusy.add(Triple(tid, dayName, period.periodNumber))
                        teacherDailyCount[tid to dayName] = (teacherDailyCount[tid to dayName] ?: 0) + 1
                        teacherWeeklyCount[tid] = (teacherWeeklyCount[tid] ?: 0) + 1
                        sectionDaySubjectTeacher[Triple(section.id, dayName, subject.id)] = tid

                        generatedEntries.add(
                            RoutineEntry(
                                classId = cls.id,
                                sectionId = section.id,
                                dayOfWeek = dayName,
                                periodNumber = period.periodNumber,
                                subjectId = subject.id,
                                teacherId = tid,
                                isFallbackAssignment = selection.isFallback,
                                fallbackReason = selection.reason,
                                isUnassigned = false,
                                isManual = false,
                                status = RoutineStatus.DRAFT
                            )
                        )
                    } else {
                        shortageNotes.add(
                            "${cls.className}-${section.sectionName} $dayName Period ${period.periodNumber} (${subject.name}): ${selection.reason ?: "No suitable teacher available"}"
                        )
                        generatedEntries.add(
                            RoutineEntry(
                                classId = cls.id,
                                sectionId = section.id,
                                dayOfWeek = dayName,
                                periodNumber = period.periodNumber,
                                subjectId = subject.id,
                                teacherId = null,
                                isUnassigned = true,
                                unassignedReason = selection.reason ?: "No suitable teacher available",
                                isManual = false,
                                status = RoutineStatus.DRAFT
                            )
                        )
                    }
                }
            }

            // Record Sports / Computer / Drawing status for Classes V–X
            if (classLevel != null && classLevel in 5..10) {
                val secEntries = generatedEntries.filter { it.sectionId == section.id && !it.isUnassigned && it.subjectId != null }
                val sportsCount = secEntries.count { subjectMap[it.subjectId]?.let { s -> DefaultSubjectsCatalog.isSportsSubject(s.name) } == true }
                val compCount = secEntries.count { subjectMap[it.subjectId]?.let { s -> DefaultSubjectsCatalog.isComputerSubject(s.name) } == true }
                val drawCount = secEntries.count { subjectMap[it.subjectId]?.let { s -> DefaultSubjectsCatalog.isDrawingSubject(s.name) } == true }

                specialStatuses.add(
                    SpecialSubjectStatus(
                        className = cls.className,
                        sectionName = section.sectionName,
                        subjectName = "Sports",
                        required = context.profile.requireSportsWeeklyForVToX,
                        assignedCount = sportsCount,
                        satisfied = !context.profile.requireSportsWeeklyForVToX || sportsCount >= 1,
                        note = if (sportsCount >= 1) "Scheduled ($sportsCount/week)" else if (context.profile.requireSportsWeeklyForVToX) "Missing required weekly Sports" else "Optional"
                    )
                )
                specialStatuses.add(
                    SpecialSubjectStatus(
                        className = cls.className,
                        sectionName = section.sectionName,
                        subjectName = "Computer",
                        required = context.profile.requireComputerWeeklyForVToX,
                        assignedCount = compCount,
                        satisfied = !context.profile.requireComputerWeeklyForVToX || compCount >= 1,
                        note = if (compCount >= 1) "Scheduled ($compCount/week)" else if (context.profile.requireComputerWeeklyForVToX) "Missing required weekly Computer" else "Optional"
                    )
                )
                specialStatuses.add(
                    SpecialSubjectStatus(
                        className = cls.className,
                        sectionName = section.sectionName,
                        subjectName = "Drawing",
                        required = context.profile.requireDrawingWeeklyForVToX,
                        assignedCount = drawCount,
                        satisfied = !context.profile.requireDrawingWeeklyForVToX || drawCount >= 1,
                        note = if (drawCount >= 1) "Scheduled ($drawCount/week)" else if (context.profile.requireDrawingWeeklyForVToX) "Missing required weekly Drawing" else "Optional"
                    )
                )
            }
        }

        // Run central RoutineValidator across all entries (including existing entries outside single target)
        val combinedEntries = existingEntriesOutsideTarget + generatedEntries
        val targetSectionSet = targetSections.map { it.id }.toSet()
        val validationResult = validator.validateRoutine(
            entries = combinedEntries,
            context = context,
            targetSectionIds = if (mode == RoutineMode.SINGLE_CLASS) targetSectionSet else null
        )

        val workloadStats = context.teachers.map { tp ->
            val tid = tp.teacher.id
            val perDay = workingDays.associate { d -> d.dayName to (teacherDailyCount[tid to d.dayName] ?: 0) }
            val counts = perDay.values
            TeacherWorkloadStat(
                teacherId = tid,
                teacherName = tp.teacher.name,
                roleType = tp.role?.roleType ?: TeacherRoleType.AT,
                totalWeeklyPeriods = teacherWeeklyCount[tid] ?: 0,
                periodsPerDay = perDay,
                maxDailyPeriods = counts.maxOrNull() ?: 0,
                minDailyPeriods = counts.minOrNull() ?: 0
            )
        }.sortedByDescending { it.totalWeeklyPeriods }

        val successfulCount = generatedEntries.count { !it.isUnassigned }
        val fallbackCount = generatedEntries.count { !it.isUnassigned && it.isFallbackAssignment }
        val unassignedCount = generatedEntries.count { it.isUnassigned }

        val targetDesc = if (mode == RoutineMode.ALL_CLASSES) {
            "All Classes & Sections (${targetSections.size} sections)"
        } else {
            val sec = targetSections.firstOrNull()
            val cls = sec?.let { classMap[it.classId] }
            "${cls?.className ?: "Class"}-${sec?.sectionName ?: ""}"
        }

        return GenerationReportSummary(
            mode = mode,
            targetDescription = targetDesc,
            totalSlots = generatedEntries.size,
            successfulAssignments = successfulCount,
            fallbackAssignments = fallbackCount,
            unassignedPeriods = unassignedCount,
            validationResult = validationResult,
            teacherWorkloads = workloadStats,
            specialSubjectStatuses = specialStatuses,
            shortageNotes = shortageNotes.distinct(),
            generatedEntries = generatedEntries,
            canPublishDirectly = validationResult.isValid && unassignedCount == 0
        )
    }

    /**
     * Distributes weekly subject quotas across working days with:
     * - No fixed identical daily period column across days (rotates & shuffles per day).
     * - Preference for Bengali, English, Mathematics before tiffin break.
     */
    private fun buildFlexibleWeeklySubjectPlan(
        workingDays: List<SchoolWorkingDay>,
        periods: List<SchoolPeriod>,
        tiffinAfter: Int,
        configuredSubjects: List<Pair<SectionSubject, SubjectEntity>>,
        rng: Random
    ): Map<String, List<Pair<SectionSubject, SubjectEntity>?>> {
        val dayCount = workingDays.size
        val periodsPerDay = periods.size
        val result = workingDays.associate { it.dayName to MutableList<Pair<SectionSubject, SubjectEntity>?>(periodsPerDay) { null } }

        // Create pool of subject occurrences based on periodsPerWeek
        val totalCapacity = dayCount * periodsPerDay
        val expanded = mutableListOf<Pair<SectionSubject, SubjectEntity>>()
        for (pair in configuredSubjects) {
            val count = pair.first.periodsPerWeek.coerceAtLeast(1)
            repeat(count) { expanded.add(pair) }
        }
        // If fewer than capacity and we have subjects, do NOT over-exceed or leave remaining as free;
        // if more than capacity, trim proportionally keeping at least 1 of each
        val finalPool = if (expanded.size <= totalCapacity) {
            expanded
        } else {
            val guaranteed = configuredSubjects.map { it }.take(totalCapacity).toMutableList()
            val extras = expanded.drop(configuredSubjects.size).take((totalCapacity - guaranteed.size).coerceAtLeast(0))
            (guaranteed + extras).toMutableList()
        }

        // Split into important-before-tiffin subjects vs regular subjects
        val important = finalPool.filter {
            it.first.preferBeforeTiffin || it.second.isImportantBeforeTiffin ||
                DefaultSubjectsCatalog.isImportantBeforeTiffinSubject(it.second.name)
        }.shuffled(rng).toMutableList()
        val regular = finalPool.filterNot {
            it.first.preferBeforeTiffin || it.second.isImportantBeforeTiffin ||
                DefaultSubjectsCatalog.isImportantBeforeTiffinSubject(it.second.name)
        }.shuffled(rng).toMutableList()

        // Track how many times each subject is already on a day so a subject spreads across days
        val subjectCountPerDay = workingDays.associate { it.dayName to mutableMapOf<Long, Int>() }

        val beforeTiffinIndices = periods.indices.filter { periods[it].periodNumber <= tiffinAfter }
        val afterTiffinIndices = periods.indices.filter { periods[it].periodNumber > tiffinAfter }

        // 1. Place important subjects preferentially in before-tiffin slots, varying period index across days
        var dayCursor = 0
        for (item in important) {
            val placed = placeSubjectInDayPool(
                item = item,
                workingDays = workingDays,
                preferredPeriodIndices = beforeTiffinIndices.shuffled(rng),
                fallbackPeriodIndices = afterTiffinIndices.shuffled(rng),
                result = result,
                subjectCountPerDay = subjectCountPerDay,
                startDayIndex = dayCursor,
                rng = rng
            )
            if (placed) dayCursor = (dayCursor + 1) % dayCount
        }

        // 2. Place remaining subjects across remaining open slots
        val allIndices = periods.indices.toList()
        for (item in regular) {
            val placed = placeSubjectInDayPool(
                item = item,
                workingDays = workingDays,
                preferredPeriodIndices = allIndices.shuffled(rng),
                fallbackPeriodIndices = emptyList(),
                result = result,
                subjectCountPerDay = subjectCountPerDay,
                startDayIndex = dayCursor,
                rng = rng
            )
            if (placed) dayCursor = (dayCursor + 1) % dayCount
        }

        // 3. Anti-lock check: ensure Monday and Tuesday don't end up with identical first-period subject if avoidable
        if (workingDays.size >= 2 && periodsPerDay >= 2) {
            val d0 = result[workingDays[0].dayName]!!
            val d1 = result[workingDays[1].dayName]!!
            if (d0[0] != null && d1[0] != null && d0[0]?.second?.id == d1[0]?.second?.id) {
                val swapIdx = (1 until periodsPerDay).firstOrNull { idx ->
                    d1[idx] != null && d1[idx]?.second?.id != d0[0]?.second?.id &&
                        ((idx in beforeTiffinIndices) == (0 in beforeTiffinIndices) ||
                            !DefaultSubjectsCatalog.isImportantBeforeTiffinSubject(d1[idx]!!.second.name))
                }
                if (swapIdx != null) {
                    val tmp = d1[0]
                    d1[0] = d1[swapIdx]
                    d1[swapIdx] = tmp
                }
            }
        }

        return result
    }

    private fun placeSubjectInDayPool(
        item: Pair<SectionSubject, SubjectEntity>,
        workingDays: List<SchoolWorkingDay>,
        preferredPeriodIndices: List<Int>,
        fallbackPeriodIndices: List<Int>,
        result: Map<String, MutableList<Pair<SectionSubject, SubjectEntity>?>>,
        subjectCountPerDay: Map<String, MutableMap<Long, Int>>,
        startDayIndex: Int,
        rng: Random
    ): Boolean {
        val subjId = item.second.id
        // Sort days by fewest occurrences of this subject, then fewest filled slots overall
        val orderedDays = workingDays.indices
            .map { (startDayIndex + it) % workingDays.size }
            .map { workingDays[it] }
            .sortedWith(
                compareBy<SchoolWorkingDay>(
                    { subjectCountPerDay[it.dayName]?.get(subjId) ?: 0 },
                    { result[it.dayName]?.count { slot -> slot != null } ?: 0 }
                )
            )

        for (day in orderedDays) {
            val slots = result[day.dayName] ?: continue
            val candidateIndices = (preferredPeriodIndices + fallbackPeriodIndices).distinct()
            val freeIdx = candidateIndices.firstOrNull { slots[it] == null }
            if (freeIdx != null) {
                slots[freeIdx] = item
                val map = subjectCountPerDay[day.dayName]!!
                map[subjId] = (map[subjId] ?: 0) + 1
                return true
            }
        }
        return false
    }

    private data class TeacherSelectionResult(
        val teacher: TeacherProfileFull?,
        val isFallback: Boolean,
        val reason: String?
    )

    private fun selectTeacherForSlot(
        section: SectionEntity,
        cls: ClassEntity,
        classLevel: Int?,
        dayName: String,
        periodNumber: Int,
        subject: SubjectEntity,
        lockedTeacherId: Long?,
        teachers: List<TeacherProfileFull>,
        teacherBusy: Set<Triple<Long, String, Int>>,
        teacherDailyCount: Map<Pair<Long, String>, Int>,
        teacherWeeklyCount: Map<Long, Int>
    ): TeacherSelectionResult {
        // Rule: Same Subject, Same Teacher Within One Day
        if (lockedTeacherId != null) {
            val locked = teachers.firstOrNull { it.teacher.id == lockedTeacherId }
            if (locked == null) {
                return TeacherSelectionResult(null, false, "Locked same-day teacher no longer exists.")
            }
            if (teacherBusy.contains(Triple(lockedTeacherId, dayName, periodNumber))) {
                return TeacherSelectionResult(
                    null,
                    false,
                    "${locked.teacher.name} (required for same-day ${subject.name} consistency in ${cls.className}-${section.sectionName}) is already teaching another class in Period $periodNumber."
                )
            }
            if (!isTeacherAvailableOnDayAndClass(locked, dayName, cls, teacherDailyCount[lockedTeacherId to dayName] ?: 0, teacherWeeklyCount[lockedTeacherId] ?: 0)) {
                return TeacherSelectionResult(
                    null,
                    false,
                    "${locked.teacher.name} cannot take additional Period $periodNumber on $dayName due to availability/limit rules."
                )
            }
            val isFallback = !locked.appointedSubjectIds.contains(subject.id) ||
                !RoutineValidator.isClassCompatibleWithAppointment(classLevel, locked.appointment?.appointmentGroup ?: AppointmentGroup.NORMAL_SECTION)
            return TeacherSelectionResult(
                locked,
                isFallback,
                if (isFallback) "Same-day consistency fallback with ${locked.teacher.name}" else null
            )
        }

        // Filter teachers who are free in (dayName, periodNumber) and permitted to teach this day & class
        val freeAvailableTeachers = teachers.filter { tp ->
            tp.teacher.isActive &&
                !teacherBusy.contains(Triple(tp.teacher.id, dayName, periodNumber)) &&
                isTeacherAvailableOnDayAndClass(
                    tp = tp,
                    dayName = dayName,
                    cls = cls,
                    currentDailyLoad = teacherDailyCount[tp.teacher.id to dayName] ?: 0,
                    currentWeeklyLoad = teacherWeeklyCount[tp.teacher.id] ?: 0
                )
        }

        if (freeAvailableTeachers.isEmpty()) {
            return TeacherSelectionResult(
                null,
                false,
                "All teachers are either busy in Period $periodNumber or unavailable on $dayName."
            )
        }

        val comparator = compareBy<TeacherProfileFull>(
            { teacherDailyCount[it.teacher.id to dayName] ?: 0 },
            { teacherWeeklyCount[it.teacher.id] ?: 0 },
            { if (it.classTeacherAssignment?.sectionId == section.id) 0 else 1 },
            { it.teacher.name }
        )

        // Tier 1: Exact Appointment Subject + Compatible Appointment Group
        val tier1 = freeAvailableTeachers.filter { tp ->
            tp.appointedSubjectIds.contains(subject.id) &&
                RoutineValidator.isClassCompatibleWithAppointment(classLevel, tp.appointment?.appointmentGroup ?: AppointmentGroup.NORMAL_SECTION)
        }.sortedWith(comparator)

        if (tier1.isNotEmpty()) {
            return TeacherSelectionResult(tier1.first(), false, null)
        }

        // Tier 2: Exact Appointment Subject (even if appointment group differs — fallback marked)
        val tier2 = freeAvailableTeachers.filter { tp ->
            tp.appointedSubjectIds.contains(subject.id)
        }.sortedWith(comparator)

        if (tier2.isNotEmpty()) {
            val chosen = tier2.first()
            return TeacherSelectionResult(
                chosen,
                true,
                "Fallback: ${chosen.teacher.name} teaches ${subject.name} (Appointment: ${chosen.appointment?.appointmentGroup?.label ?: "Normal Section"})."
            )
        }

        // Tier 3: Compatible Appointment Group + Matching Stream
        val requiredStream = expectedStreamForSubject(subject)
        val tier3 = freeAvailableTeachers.filter { tp ->
            RoutineValidator.isClassCompatibleWithAppointment(classLevel, tp.appointment?.appointmentGroup ?: AppointmentGroup.NORMAL_SECTION) &&
                (requiredStream == null || tp.teacher.stream == requiredStream)
        }.sortedWith(comparator)

        if (tier3.isNotEmpty()) {
            val chosen = tier3.first()
            return TeacherSelectionResult(
                chosen,
                true,
                "Fallback (shortage of ${subject.name} teachers): ${chosen.teacher.name} matches Appointment Group & Stream (${chosen.teacher.stream.label})."
            )
        }

        // Tier 4: Compatible Appointment Group (only for general/primary/activity subjects; never silently put Arts teacher into XI-XII Physics etc.)
        if (subject.category in listOf(
                SubjectCategory.GENERAL,
                SubjectCategory.PRIMARY,
                SubjectCategory.LANGUAGE,
                SubjectCategory.PHYSICAL_EDUCATION,
                SubjectCategory.DRAWING_ART
            ) || (classLevel != null && classLevel <= 8)
        ) {
            val tier4 = freeAvailableTeachers.filter { tp ->
                RoutineValidator.isClassCompatibleWithAppointment(classLevel, tp.appointment?.appointmentGroup ?: AppointmentGroup.NORMAL_SECTION)
            }.sortedWith(comparator)

            if (tier4.isNotEmpty()) {
                val chosen = tier4.first()
                return TeacherSelectionResult(
                    chosen,
                    true,
                    "Fallback (teacher shortage): ${chosen.teacher.name} assigned from compatible Appointment Group."
                )
            }
        }

        return TeacherSelectionResult(
            null,
            false,
            "Teacher shortage: No suitable teacher appointed or compatible for ${subject.name} in ${cls.className} on $dayName Period $periodNumber."
        )
    }

    private fun isTeacherAvailableOnDayAndClass(
        tp: TeacherProfileFull,
        dayName: String,
        cls: ClassEntity,
        currentDailyLoad: Int,
        currentWeeklyLoad: Int
    ): Boolean {
        val role = tp.role?.roleType ?: TeacherRoleType.AT
        val avail = tp.availability

        // Working day availability
        if (avail != null) {
            val days = avail.availableDaysCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
            if (days.isNotEmpty() && days.none { it.equals(dayName, ignoreCase = true) }) {
                return false
            }
        }

        // Part-timer fixed class check
        if (role == TeacherRoleType.PART_TIMER && avail != null && avail.attendsAllSchoolDays &&
            avail.partTimeScheduleMode == PartTimeScheduleMode.FIXED_CLASS_ASSIGNMENT &&
            avail.fixedClassId != null && avail.fixedClassId != cls.id
        ) {
            return false
        }

        // HT / TIC opt-in & limits
        if (role == TeacherRoleType.HT || role == TeacherRoleType.TIC) {
            if (avail == null || !avail.headWantsToTeach) return false
            val prefClasses = avail.headPreferredClassIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }
            if (prefClasses.isNotEmpty() && !prefClasses.contains(cls.id)) return false
            if (avail.headMaxPeriodsPerDay > 0 && currentDailyLoad >= avail.headMaxPeriodsPerDay) return false
            if (avail.headMaxPeriodsPerWeek > 0 && currentWeeklyLoad >= avail.headMaxPeriodsPerWeek) return false
        }

        return true
    }

    private fun expectedStreamForSubject(subject: SubjectEntity): TeacherStream? {
        return when (subject.category) {
            SubjectCategory.SCIENCE -> TeacherStream.SCIENCE
            SubjectCategory.COMMERCE -> TeacherStream.COMMERCE
            SubjectCategory.ARTS -> TeacherStream.ARTS
            else -> null
        }
    }
}
