package com.pbschool.routine.repository

import androidx.room.withTransaction
import com.pbschool.routine.database.*
import com.pbschool.routine.model.TeacherProfileFull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class TeacherRepository(private val db: AppDatabase) {
    private val teacherDao = db.teacherDao()
    private val subjectDao = db.subjectDao()

    fun observeAllTeacherProfiles(): Flow<List<TeacherProfileFull>> {
        return combine(
            teacherDao.observeTeachers(),
            teacherDao.observeRoles(),
            teacherDao.observeAppointments(),
            teacherDao.observeAvailabilities(),
            teacherDao.observeTeacherSubjects(),
            subjectDao.observeSubjects(),
            teacherDao.observeClassTeacherAssignments()
        ) { flows ->
            @Suppress("UNCHECKED_CAST")
            val teachers = flows[0] as List<TeacherEntity>
            @Suppress("UNCHECKED_CAST")
            val roles = (flows[1] as List<TeacherRole>).associateBy { it.teacherId }
            @Suppress("UNCHECKED_CAST")
            val appts = (flows[2] as List<TeacherAppointment>).associateBy { it.teacherId }
            @Suppress("UNCHECKED_CAST")
            val avails = (flows[3] as List<TeacherAvailability>).associateBy { it.teacherId }
            @Suppress("UNCHECKED_CAST")
            val tSubjects = (flows[4] as List<TeacherSubject>).groupBy { it.teacherId }
            @Suppress("UNCHECKED_CAST")
            val subjectMap = (flows[5] as List<SubjectEntity>).associateBy { it.id }
            @Suppress("UNCHECKED_CAST")
            val classTeachers = (flows[6] as List<ClassTeacherAssignment>).associateBy { it.teacherId }

            teachers.map { teacher ->
                val subjIds = tSubjects[teacher.id]?.map { it.subjectId } ?: emptyList()
                val subjNames = subjIds.mapNotNull { subjectMap[it]?.name }
                TeacherProfileFull(
                    teacher = teacher,
                    role = roles[teacher.id],
                    appointment = appts[teacher.id],
                    availability = avails[teacher.id],
                    appointedSubjectIds = subjIds,
                    appointedSubjectNames = subjNames,
                    classTeacherAssignment = classTeachers[teacher.id]
                )
            }
        }
    }

    suspend fun getAllTeacherProfiles(): List<TeacherProfileFull> {
        val teachers = teacherDao.getTeachers()
        val roles = teacherDao.getRoles().associateBy { it.teacherId }
        val appts = teacherDao.getAppointments().associateBy { it.teacherId }
        val avails = teacherDao.getAvailabilities().associateBy { it.teacherId }
        val tSubjects = teacherDao.getTeacherSubjects().groupBy { it.teacherId }
        val subjectMap = subjectDao.getSubjects().associateBy { it.id }
        val classTeachers = teacherDao.getClassTeacherAssignments().associateBy { it.teacherId }

        return teachers.map { teacher ->
            val subjIds = tSubjects[teacher.id]?.map { it.subjectId } ?: emptyList()
            val subjNames = subjIds.mapNotNull { subjectMap[it]?.name }
            TeacherProfileFull(
                teacher = teacher,
                role = roles[teacher.id],
                appointment = appts[teacher.id],
                availability = avails[teacher.id],
                appointedSubjectIds = subjIds,
                appointedSubjectNames = subjNames,
                classTeacherAssignment = classTeachers[teacher.id]
            )
        }
    }

    suspend fun saveTeacherProfile(
        teacher: TeacherEntity,
        roleType: com.pbschool.routine.model.TeacherRoleType,
        appointmentGroup: com.pbschool.routine.model.AppointmentGroup,
        availability: TeacherAvailability,
        appointedSubjectIds: List<Long>,
        classTeacherClassId: Long?,
        classTeacherSectionId: Long?
    ): Long {
        return db.withTransaction {
            val teacherId = if (teacher.id == 0L) {
                teacherDao.insertTeacher(teacher)
            } else {
                teacherDao.updateTeacher(teacher)
                teacher.id
            }

            val existingRole = teacherDao.getRoles().firstOrNull { it.teacherId == teacherId }
            teacherDao.upsertRole(
                TeacherRole(
                    id = existingRole?.id ?: 0L,
                    teacherId = teacherId,
                    roleType = roleType
                )
            )

            val existingAppt = teacherDao.getAppointments().firstOrNull { it.teacherId == teacherId }
            teacherDao.upsertAppointment(
                TeacherAppointment(
                    id = existingAppt?.id ?: 0L,
                    teacherId = teacherId,
                    appointmentGroup = appointmentGroup
                )
            )

            val existingAvail = teacherDao.getAvailabilities().firstOrNull { it.teacherId == teacherId }
            teacherDao.upsertAvailability(
                availability.copy(
                    id = existingAvail?.id ?: 0L,
                    teacherId = teacherId
                )
            )

            teacherDao.deleteSubjectsForTeacher(teacherId)
            if (appointedSubjectIds.isNotEmpty()) {
                teacherDao.insertTeacherSubjects(
                    appointedSubjectIds.distinct().map { TeacherSubject(teacherId, it) }
                )
            }

            // Update Class Teacher assignment (leave blank if null)
            teacherDao.deleteClassTeacherByTeacher(teacherId)
            if (classTeacherClassId != null && classTeacherSectionId != null) {
                teacherDao.deleteClassTeacherBySection(classTeacherSectionId)
                teacherDao.upsertClassTeacherAssignment(
                    ClassTeacherAssignment(
                        teacherId = teacherId,
                        classId = classTeacherClassId,
                        sectionId = classTeacherSectionId
                    )
                )
            }

            teacherId
        }
    }

    suspend fun deleteTeacher(teacher: TeacherEntity) {
        teacherDao.deleteTeacher(teacher)
    }
}
