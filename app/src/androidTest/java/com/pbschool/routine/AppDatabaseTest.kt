package com.pbschool.routine

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pbschool.routine.database.*
import com.pbschool.routine.model.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseTest {

    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun insertAndQuerySchoolProfileClassTeacherAndRoutine() = runBlocking {
        val profile = SchoolProfile(
            id = 1L,
            schoolName = "Vidyasagar High School",
            headDesignation = HeadDesignation.HT,
            headName = "P. Banerjee",
            totalClasses = 1,
            totalTeachers = 1,
            openTime = "11:00",
            closeTime = "16:00",
            periodsPerDay = 8
        )
        db.schoolProfileDao().upsertProfile(profile)

        val classId = db.classSectionDao().insertClass(ClassEntity(className = "Class VI", displayOrder = 1, numericLevel = 6))
        val sectionId = db.classSectionDao().insertSection(SectionEntity(classId = classId, sectionName = "A"))
        val subjectId = db.subjectDao().insertSubjectIgnore(SubjectEntity(name = "Bengali", code = "BNG", category = SubjectCategory.LANGUAGE, isImportantBeforeTiffin = true))
        val teacherId = db.teacherDao().insertTeacher(TeacherEntity(name = "S. Das", whatsappMobile = "9876543210", stream = TeacherStream.ARTS))

        db.routineDao().upsertEntry(
            RoutineEntry(
                classId = classId,
                sectionId = sectionId,
                dayOfWeek = "Monday",
                periodNumber = 1,
                subjectId = subjectId,
                teacherId = teacherId
            )
        )

        val savedProfile = db.schoolProfileDao().getProfile()
        assertEquals("Vidyasagar High School", savedProfile?.schoolName)
        val entries = db.routineDao().getEntriesBySection(sectionId)
        assertEquals(1, entries.size)
        assertEquals(teacherId, entries.first().teacherId)
    }
}
