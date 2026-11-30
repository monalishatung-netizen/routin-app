package com.pbschool.routine

import com.pbschool.routine.database.*
import com.pbschool.routine.model.*
import com.pbschool.routine.substitute.SubstituteRanker
import org.junit.Assert.*
import org.junit.Test

class SubstituteRankerTest {

    @Test
    fun `ranks appointed subject free teacher first and excludes multiple absent teachers`() {
        val ranker = SubstituteRanker()
        val targetClass = ClassEntity(1L, "Class VIII", 1, 8)
        val targetSubject = SubjectEntity(1L, "Mathematics", "MATH", SubjectCategory.GENERAL)

        val slot = AffectedPeriodSlot(
            routineEntryId = 10L,
            dateIso = "2026-11-30",
            dayOfWeek = "Monday",
            periodNumber = 2,
            periodTiming = "11:40 AM - 12:20 PM",
            classId = 1L,
            className = "Class VIII",
            sectionId = 1L,
            sectionName = "A",
            subjectId = 1L,
            subjectName = "Mathematics",
            originalTeacherId = 1L,
            originalTeacherName = "Absent Math Teacher"
        )

        val teachers = listOf(
            // 1: Absent original teacher
            TeacherProfileFull(
                TeacherEntity(1L, "Absent Math Teacher", "9001", TeacherStream.SCIENCE),
                TeacherRole(1L, 1L, TeacherRoleType.AT),
                TeacherAppointment(1L, 1L, AppointmentGroup.CLASS_V_VIII),
                TeacherAvailability(1L, 1L, "Monday"),
                listOf(1L), listOf("Mathematics"), null
            ),
            // 2: Also absent simultaneously today
            TeacherProfileFull(
                TeacherEntity(2L, "Second Absent Teacher", "9002", TeacherStream.SCIENCE),
                TeacherRole(2L, 2L, TeacherRoleType.AT),
                TeacherAppointment(2L, 2L, AppointmentGroup.CLASS_V_VIII),
                TeacherAvailability(2L, 2L, "Monday"),
                listOf(1L), listOf("Mathematics"), null
            ),
            // 3: Busy in Period 2 teaching another class
            TeacherProfileFull(
                TeacherEntity(3L, "Busy Teacher", "9003", TeacherStream.SCIENCE),
                TeacherRole(3L, 3L, TeacherRoleType.AT),
                TeacherAppointment(3L, 3L, AppointmentGroup.CLASS_V_VIII),
                TeacherAvailability(3L, 3L, "Monday"),
                listOf(1L), listOf("Mathematics"), null
            ),
            // 4: Free Arts teacher (not appointed Math)
            TeacherProfileFull(
                TeacherEntity(4L, "Free Arts Teacher", "9004", TeacherStream.ARTS),
                TeacherRole(4L, 4L, TeacherRoleType.AT),
                TeacherAppointment(4L, 4L, AppointmentGroup.CLASS_V_VIII),
                TeacherAvailability(4L, 4L, "Monday"),
                emptyList(), emptyList(), null
            ),
            // 5: Free HT who opted to teach and IS appointed Mathematics
            TeacherProfileFull(
                TeacherEntity(5L, "HT Math Specialist", "9005", TeacherStream.SCIENCE),
                TeacherRole(5L, 5L, TeacherRoleType.HT),
                TeacherAppointment(5L, 5L, AppointmentGroup.NORMAL_SECTION),
                TeacherAvailability(5L, 5L, "Monday", headWantsToTeach = true),
                listOf(1L), listOf("Mathematics"), null
            )
        )

        val dayEntries = listOf(
            RoutineEntry(10L, 1L, 1L, "Monday", 2, 1L, 1L),
            RoutineEntry(11L, 2L, 2L, "Monday", 2, 2L, 3L) // Teacher 3 busy in Period 2
        )

        val ranked = ranker.rankSubstitutesForSlot(
            affectedSlot = slot,
            targetClass = targetClass,
            targetSubject = targetSubject,
            allTeachers = teachers,
            absentTeacherIdsToday = setOf(1L, 2L),
            dayRoutineEntries = dayEntries,
            confirmedSubstitutesToday = emptyList(),
            allWeekRoutineEntries = dayEntries
        )

        assertEquals(2, ranked.size)
        assertEquals("HT Math Specialist", ranked.first().teacherName)
        assertTrue(ranked.first().teachesAppointedSubject)
        assertTrue(ranked.none { it.teacherId == 1L || it.teacherId == 2L || it.teacherId == 3L })
    }
}
