package com.pbschool.routine.repository

import androidx.room.withTransaction
import com.pbschool.routine.database.*
import com.pbschool.routine.model.NotificationStatus
import com.pbschool.routine.model.NotificationType
import kotlinx.coroutines.flow.Flow

class AttendanceSubstituteRepository(private val db: AppDatabase) {
    private val dao = db.attendanceSubstituteDao()

    fun observeAttendanceForDate(dateIso: String): Flow<List<TeacherAttendance>> =
        dao.observeAttendanceForDate(dateIso)

    fun observeSubstitutesForDate(dateIso: String): Flow<List<SubstituteAssignment>> =
        dao.observeSubstitutesForDate(dateIso)

    fun observeNotificationHistory(): Flow<List<NotificationHistory>> =
        dao.observeNotificationHistory()

    suspend fun toggleTeacherAbsent(dateIso: String, teacherId: Long, markAbsent: Boolean) {
        db.withTransaction {
            dao.upsertAttendance(
                TeacherAttendance(
                    dateIso = dateIso,
                    teacherId = teacherId,
                    isAbsent = markAbsent,
                    markedAt = System.currentTimeMillis()
                )
            )
            if (!markAbsent) {
                // If teacher is marked Present again, clear today's substitute assignments for that teacher
                dao.deleteSubstitutesForAbsentTeacher(dateIso, teacherId)
            }
        }
    }

    suspend fun confirmSubstituteAssignment(assignment: SubstituteAssignment) {
        db.withTransaction {
            dao.deleteSubstituteForSlot(assignment.dateIso, assignment.routineEntryId)
            dao.upsertSubstitute(
                assignment.copy(
                    id = 0L,
                    confirmedByAdmin = true,
                    confirmedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun removeSubstituteAssignment(dateIso: String, routineEntryId: Long) {
        dao.deleteSubstituteForSlot(dateIso, routineEntryId)
    }

    suspend fun logNotification(
        dateIso: String,
        type: NotificationType,
        targetGroupName: String,
        messageBody: String,
        status: NotificationStatus,
        detailNote: String = ""
    ) {
        dao.insertNotificationHistory(
            NotificationHistory(
                dateIso = dateIso,
                notificationType = type,
                targetGroupName = targetGroupName,
                messageBody = messageBody,
                status = status,
                detailNote = detailNote
            )
        )
    }
}
