package com.pbschool.routine

import com.pbschool.routine.database.*
import com.pbschool.routine.model.*
import com.pbschool.routine.routine.AutoRoutineGenerator
import com.pbschool.routine.routine.RoutineValidator
import com.pbschool.routine.utils.TimeUtils
import org.junit.Assert.*
import org.junit.Test

class AutoRoutineGeneratorTest {

    private fun buildTestContext(
        includePartTimerUnavailableWed: Boolean = false,
        headWantsToTeach: Boolean = false,
        requireSpecialSubjects: Boolean = true
    ): RoutineValidator.ValidationContext {
        val profile = SchoolProfile(
            id = 1L,
            schoolName = "Model High School",
            headDesignation = HeadDesignation.HT,
            headName = "A. Sen",
            totalClasses = 2,
            totalTeachers = 6,
            openTime = "11:00",
            closeTime = "16:00",
            periodsPerDay = 6,
            requireSportsWeeklyForVToX = requireSpecialSubjects,
            requireComputerWeeklyForVToX = requireSpecialSubjects,
            requireDrawingWeeklyForVToX = requireSpecialSubjects
        )
        val days = listOf(
            SchoolWorkingDay(1L, 1, "Monday", true),
            SchoolWorkingDay(2L, 2, "Tuesday", true),
            SchoolWorkingDay(3L, 3, "Wednesday", true),
            SchoolWorkingDay(4L, 4, "Thursday", true),
            SchoolWorkingDay(5L, 5, "Friday", true)
        )
        val periods = TimeUtils.calculateAutomaticPeriods("11:00", "16:00", 6, "13:10", "13:40", 3)
            .map { SchoolPeriod(it.periodNumber.toLong(), it.periodNumber, it.startTime, it.endTime) }
        val brk = SchoolBreak(1L, "Tiffin Break", "13:10", "13:40", 3)

        val classes = listOf(
            ClassEntity(1L, "Class V", 1, 5),
            ClassEntity(2L, "Class VI", 2, 6)
        )
        val sections = listOf(
            SectionEntity(1L, 1L, "A"),
            SectionEntity(2L, 2L, "A")
        )
        val subjects = listOf(
            SubjectEntity(1L, "Bengali", "BNG", SubjectCategory.LANGUAGE, isImportantBeforeTiffin = true),
            SubjectEntity(2L, "English", "ENG", SubjectCategory.LANGUAGE, isImportantBeforeTiffin = true),
            SubjectEntity(3L, "Mathematics", "MATH", SubjectCategory.GENERAL, isImportantBeforeTiffin = true),
            SubjectEntity(4L, "General Science", "GSCI", SubjectCategory.SCIENCE),
            SubjectEntity(5L, "History", "HIST", SubjectCategory.ARTS),
            SubjectEntity(6L, "Sports", "SPRT", SubjectCategory.PHYSICAL_EDUCATION),
            SubjectEntity(7L, "Computer", "COMP", SubjectCategory.COMPUTER),
            SubjectEntity(8L, "Drawing", "DRAW", SubjectCategory.DRAWING_ART)
        )
        val sectionSubjects = listOf(
            SectionSubject(1L, 1L, 5, true),
            SectionSubject(1L, 2L, 5, true),
            SectionSubject(1L, 3L, 5, true),
            SectionSubject(1L, 4L, 5, false),
            SectionSubject(1L, 5L, 5, false),
            SectionSubject(1L, 6L, 2, false),
            SectionSubject(1L, 7L, 2, false),
            SectionSubject(1L, 8L, 1, false),

            SectionSubject(2L, 1L, 5, true),
            SectionSubject(2L, 2L, 5, true),
            SectionSubject(2L, 3L, 5, true),
            SectionSubject(2L, 4L, 5, false),
            SectionSubject(2L, 5L, 5, false),
            SectionSubject(2L, 6L, 2, false),
            SectionSubject(2L, 7L, 2, false),
            SectionSubject(2L, 8L, 1, false)
        )

        val allDaysCsv = "Monday,Tuesday,Wednesday,Thursday,Friday"
        val teachers = mutableListOf(
            TeacherProfileFull(
                teacher = TeacherEntity(1L, "T. Bengali", "9000000001", TeacherStream.ARTS),
                role = TeacherRole(1L, 1L, TeacherRoleType.AT),
                appointment = TeacherAppointment(1L, 1L, AppointmentGroup.CLASS_V_VIII),
                availability = TeacherAvailability(1L, 1L, allDaysCsv),
                appointedSubjectIds = listOf(1L, 5L),
                appointedSubjectNames = listOf("Bengali", "History"),
                classTeacherAssignment = ClassTeacherAssignment(1L, 1L, 1L, 1L)
            ),
            TeacherProfileFull(
                teacher = TeacherEntity(2L, "T. English", "9000000002", TeacherStream.ARTS),
                role = TeacherRole(2L, 2L, TeacherRoleType.AT),
                appointment = TeacherAppointment(2L, 2L, AppointmentGroup.CLASS_V_VIII),
                availability = TeacherAvailability(2L, 2L, allDaysCsv),
                appointedSubjectIds = listOf(2L, 8L),
                appointedSubjectNames = listOf("English", "Drawing"),
                classTeacherAssignment = null
            ),
            TeacherProfileFull(
                teacher = TeacherEntity(3L, "T. Math", "9000000003", TeacherStream.SCIENCE),
                role = TeacherRole(3L, 3L, TeacherRoleType.AT),
                appointment = TeacherAppointment(3L, 3L, AppointmentGroup.CLASS_V_VIII),
                availability = TeacherAvailability(3L, 3L, allDaysCsv),
                appointedSubjectIds = listOf(3L, 7L),
                appointedSubjectNames = listOf("Mathematics", "Computer"),
                classTeacherAssignment = null
            ),
            TeacherProfileFull(
                teacher = TeacherEntity(4L, "T. Science", "9000000004", TeacherStream.SCIENCE),
                role = TeacherRole(4L, 4L, TeacherRoleType.AT),
                appointment = TeacherAppointment(4L, 4L, AppointmentGroup.CLASS_V_VIII),
                availability = TeacherAvailability(4L, 4L, allDaysCsv),
                appointedSubjectIds = listOf(4L, 6L),
                appointedSubjectNames = listOf("General Science", "Sports"),
                classTeacherAssignment = null
            ),
            TeacherProfileFull(
                teacher = TeacherEntity(5L, "T. PartTimer", "9000000005", TeacherStream.ARTS),
                role = TeacherRole(5L, 5L, TeacherRoleType.PART_TIMER),
                appointment = TeacherAppointment(5L, 5L, AppointmentGroup.CLASS_V_VIII),
                availability = TeacherAvailability(
                    id = 5L,
                    teacherId = 5L,
                    availableDaysCsv = if (includePartTimerUnavailableWed) "Monday,Tuesday,Thursday,Friday" else allDaysCsv,
                    attendsAllSchoolDays = !includePartTimerUnavailableWed
                ),
                appointedSubjectIds = listOf(1L, 2L, 5L),
                appointedSubjectNames = listOf("Bengali", "English", "History"),
                classTeacherAssignment = null
            ),
            TeacherProfileFull(
                teacher = TeacherEntity(6L, "Headmaster Sen", "9000000006", TeacherStream.SCIENCE),
                role = TeacherRole(6L, 6L, TeacherRoleType.HT),
                appointment = TeacherAppointment(6L, 6L, AppointmentGroup.NORMAL_SECTION),
                availability = TeacherAvailability(
                    id = 6L,
                    teacherId = 6L,
                    availableDaysCsv = allDaysCsv,
                    headWantsToTeach = headWantsToTeach,
                    headMaxPeriodsPerDay = 2,
                    headMaxPeriodsPerWeek = 6
                ),
                appointedSubjectIds = listOf(3L, 4L),
                appointedSubjectNames = listOf("Mathematics", "General Science"),
                classTeacherAssignment = null
            )
        )

        return RoutineValidator.ValidationContext(
            profile = profile,
            workingDays = days,
            periods = periods,
            schoolBreak = brk,
            classes = classes,
            sections = sections,
            subjects = subjects,
            sectionSubjects = sectionSubjects,
            teachers = teachers
        )
    }

    @Test
    fun `auto generator produces valid conflict-free routine with weekly Sports Computer Drawing`() {
        val ctx = buildTestContext()
        val generator = AutoRoutineGenerator()
        val report = generator.generate(
            mode = RoutineMode.ALL_CLASSES,
            targetSectionId = null,
            context = ctx,
            existingEntriesOutsideTarget = emptyList(),
            seed = 42L
        )

        assertTrue("Expected valid routine, got errors: ${report.validationResult.errors}", report.validationResult.isValid)
        assertEquals(0, report.unassignedPeriods)
        assertEquals(60, report.totalSlots) // 2 sections * 5 days * 6 periods

        // Verify no teacher double booking
        val byTeacherSlot = report.generatedEntries
            .filter { !it.isUnassigned && it.teacherId != null }
            .groupBy { Triple(it.teacherId!!, it.dayOfWeek, it.periodNumber) }
        assertTrue(byTeacherSlot.values.all { it.size == 1 })

        // Verify no class/section period duplication
        val bySectionSlot = report.generatedEntries.groupBy { Triple(it.sectionId, it.dayOfWeek, it.periodNumber) }
        assertTrue(bySectionSlot.values.all { it.size == 1 })

        // Verify same-subject same-day teacher consistency
        val bySecDaySubj = report.generatedEntries
            .filter { it.subjectId != null && it.teacherId != null }
            .groupBy { Triple(it.sectionId, it.dayOfWeek, it.subjectId!!) }
        assertTrue(bySecDaySubj.values.all { entries -> entries.map { it.teacherId }.distinct().size == 1 })

        // Verify Sports, Computer, Drawing satisfied for Classes V-VI
        assertTrue(report.specialSubjectStatuses.all { it.satisfied })
    }

    @Test
    fun `part-time teacher is never scheduled on unavailable Wednesday`() {
        val ctx = buildTestContext(includePartTimerUnavailableWed = true)
        val generator = AutoRoutineGenerator()
        val report = generator.generate(
            mode = RoutineMode.ALL_CLASSES,
            targetSectionId = null,
            context = ctx,
            existingEntriesOutsideTarget = emptyList(),
            seed = 99L
        )

        val wedEntriesForPartTimer = report.generatedEntries.filter {
            it.teacherId == 5L && it.dayOfWeek == "Wednesday"
        }
        assertTrue("Part-timer must never be scheduled on unavailable Wednesday", wedEntriesForPartTimer.isEmpty())
    }

    @Test
    fun `HT who opts out of teaching receives zero normal periods, and HT who opts in receives classes`() {
        val ctxOptOut = buildTestContext(headWantsToTeach = false)
        val gen = AutoRoutineGenerator()
        val reportOut = gen.generate(RoutineMode.ALL_CLASSES, null, ctxOptOut, emptyList(), seed = 10L)
        assertEquals(0, reportOut.generatedEntries.count { it.teacherId == 6L })

        val ctxOptIn = buildTestContext(headWantsToTeach = true)
        val reportIn = gen.generate(RoutineMode.ALL_CLASSES, null, ctxOptIn, emptyList(), seed = 10L)
        val htPeriods = reportIn.generatedEntries.count { it.teacherId == 6L }
        assertTrue("HT who opted in should receive teaching periods within limits", htPeriods in 1..6)
    }

    @Test
    fun `workload balance distributes periods fairly across active teachers`() {
        val ctx = buildTestContext(headWantsToTeach = false)
        val gen = AutoRoutineGenerator()
        val report = gen.generate(RoutineMode.ALL_CLASSES, null, ctx, emptyList(), seed = 7L)

        val activeFullTimers = report.teacherWorkloads.filter { it.roleType == TeacherRoleType.AT }
        val maxLoad = activeFullTimers.maxOf { it.totalWeeklyPeriods }
        val minLoad = activeFullTimers.minOf { it.totalWeeklyPeriods }
        assertTrue("Expected balanced weekly loads, got min=$minLoad max=$maxLoad", maxLoad - minLoad <= 8)
    }
}
