package com.pbschool.routine

import com.pbschool.routine.database.*
import com.pbschool.routine.model.*
import com.pbschool.routine.routine.RoutineValidator
import com.pbschool.routine.utils.TimeUtils
import org.junit.Assert.*
import org.junit.Test

class RoutineValidatorTest {

    private fun sampleContext(): RoutineValidator.ValidationContext {
        val profile = SchoolProfile(
            id = 1L,
            schoolName = "Demo School",
            headDesignation = HeadDesignation.TIC,
            headName = "B. Roy",
            totalClasses = 2,
            totalTeachers = 2,
            openTime = "11:00",
            closeTime = "16:00",
            periodsPerDay = 6
        )
        val days = listOf(
            SchoolWorkingDay(1L, 1, "Monday", true),
            SchoolWorkingDay(2L, 2, "Tuesday", true),
            SchoolWorkingDay(3L, 3, "Wednesday", true)
        )
        val periods = TimeUtils.calculateAutomaticPeriods("11:00", "16:00", 6, "13:10", "13:40", 3)
            .map { SchoolPeriod(it.periodNumber.toLong(), it.periodNumber, it.startTime, it.endTime) }
        val classes = listOf(
            ClassEntity(1L, "Class VI", 1, 6),
            ClassEntity(2L, "Class VII", 2, 7)
        )
        val sections = listOf(
            SectionEntity(1L, 1L, "A"),
            SectionEntity(2L, 2L, "B")
        )
        val subjects = listOf(
            SubjectEntity(1L, "Bengali", "BNG", SubjectCategory.LANGUAGE, true),
            SubjectEntity(2L, "Mathematics", "MATH", SubjectCategory.GENERAL, true)
        )
        val teachers = listOf(
            TeacherProfileFull(
                teacher = TeacherEntity(1L, "Teacher A", "9000000001", TeacherStream.ARTS),
                role = TeacherRole(1L, 1L, TeacherRoleType.AT),
                appointment = TeacherAppointment(1L, 1L, AppointmentGroup.CLASS_V_VIII),
                availability = TeacherAvailability(1L, 1L, "Monday,Tuesday"), // unavailable Wednesday
                appointedSubjectIds = listOf(1L),
                appointedSubjectNames = listOf("Bengali"),
                classTeacherAssignment = null
            ),
            TeacherProfileFull(
                teacher = TeacherEntity(2L, "Teacher B", "9000000002", TeacherStream.SCIENCE),
                role = TeacherRole(2L, 2L, TeacherRoleType.AT),
                appointment = TeacherAppointment(2L, 2L, AppointmentGroup.CLASS_V_VIII),
                availability = TeacherAvailability(2L, 2L, "Monday,Tuesday,Wednesday"),
                appointedSubjectIds = listOf(1L, 2L),
                appointedSubjectNames = listOf("Bengali", "Mathematics"),
                classTeacherAssignment = null
            )
        )
        return RoutineValidator.ValidationContext(
            profile = profile,
            workingDays = days,
            periods = periods,
            schoolBreak = SchoolBreak(1L, "Tiffin", "13:10", "13:40", 3),
            classes = classes,
            sections = sections,
            subjects = subjects,
            sectionSubjects = emptyList(),
            teachers = teachers
        )
    }

    @Test
    fun `detects teacher double booking with exact explanation`() {
        val validator = RoutineValidator()
        val ctx = sampleContext()
        val existing = listOf(
            RoutineEntry(1L, 1L, 1L, "Monday", 2, 1L, 1L)
        )
        val candidate = RoutineEntry(0L, 2L, 2L, "Monday", 2, 1L, 1L)
        val result = validator.validateManualEntry(candidate, existing, ctx)

        assertFalse(result.isValid)
        val err = result.errors.first { it.errorCode == "TEACHER_DOUBLE_BOOKING" }
        assertTrue(err.explanation.contains("Teacher A"))
        assertTrue(err.explanation.contains("Period 2"))
    }

    @Test
    fun `detects class section period duplication`() {
        val validator = RoutineValidator()
        val ctx = sampleContext()
        val existing = listOf(
            RoutineEntry(1L, 2L, 2L, "Monday", 1, 1L, 1L)
        )
        val candidate = RoutineEntry(0L, 2L, 2L, "Monday", 1, 2L, 2L)
        val result = validator.validateManualEntry(candidate, existing, ctx)

        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.errorCode == "CLASS_PERIOD_DUPLICATION" })
    }

    @Test
    fun `detects same subject different teacher on same day`() {
        val validator = RoutineValidator()
        val ctx = sampleContext()
        val existing = listOf(
            RoutineEntry(1L, 1L, 1L, "Monday", 1, 1L, 1L) // Teacher A teaches Bengali in VI-A P1
        )
        val candidate = RoutineEntry(0L, 1L, 1L, "Monday", 4, 1L, 2L) // Teacher B teaches Bengali in VI-A P4
        val result = validator.validateManualEntry(candidate, existing, ctx)

        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.errorCode == "SAME_SUBJECT_DIFFERENT_TEACHER_SAME_DAY" })
    }

    @Test
    fun `detects teacher unavailable day and unappointed subject`() {
        val validator = RoutineValidator()
        val ctx = sampleContext()
        val candidate = RoutineEntry(0L, 1L, 1L, "Wednesday", 1, 2L, 1L) // Teacher A unavailable Wed + not appointed Math
        val result = validator.validateManualEntry(candidate, emptyList(), ctx)

        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.errorCode == "TEACHER_NOT_AVAILABLE_ON_DAY" })
        assertTrue(result.errors.any { it.errorCode == "APPOINTMENT_SUBJECT_MISMATCH" })
    }

    @Test
    fun `detects period overlapping tiffin break`() {
        val validator = RoutineValidator()
        val periods = listOf(
            SchoolPeriod(1L, 1, "11:00", "11:45"),
            SchoolPeriod(2L, 2, "11:45", "13:30") // overlaps tiffin 13:10-13:40
        )
        val res = validator.validateSchoolTimingAndPeriods(
            openTime = "11:00",
            closeTime = "16:00",
            periods = periods,
            schoolBreak = SchoolBreak(1L, "Tiffin", "13:10", "13:40", 1)
        )
        assertFalse(res.isValid)
        assertTrue(res.errors.any { it.errorCode == "TIFFIN_OVERLAP" })
    }
}
