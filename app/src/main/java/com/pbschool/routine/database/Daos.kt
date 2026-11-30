package com.pbschool.routine.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AdminAccountDao {
    @Query("SELECT * FROM admin_account LIMIT 1")
    fun observeAdmin(): Flow<AdminAccount?>

    @Query("SELECT * FROM admin_account LIMIT 1")
    suspend fun getAdmin(): AdminAccount?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: AdminAccount): Long

    @Update
    suspend fun update(account: AdminAccount)

    @Query("DELETE FROM admin_account")
    suspend fun deleteAll()
}

@Dao
interface SchoolProfileDao {
    @Query("SELECT * FROM school_profile WHERE id = 1")
    fun observeProfile(): Flow<SchoolProfile?>

    @Query("SELECT * FROM school_profile WHERE id = 1")
    suspend fun getProfile(): SchoolProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: SchoolProfile)

    @Query("SELECT * FROM school_working_days ORDER BY dayNumber ASC")
    fun observeWorkingDays(): Flow<List<SchoolWorkingDay>>

    @Query("SELECT * FROM school_working_days ORDER BY dayNumber ASC")
    suspend fun getWorkingDays(): List<SchoolWorkingDay>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkingDays(days: List<SchoolWorkingDay>)

    @Query("DELETE FROM school_working_days")
    suspend fun deleteWorkingDays()

    @Query("SELECT * FROM school_periods ORDER BY periodNumber ASC")
    fun observePeriods(): Flow<List<SchoolPeriod>>

    @Query("SELECT * FROM school_periods ORDER BY periodNumber ASC")
    suspend fun getPeriods(): List<SchoolPeriod>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPeriods(periods: List<SchoolPeriod>)

    @Query("DELETE FROM school_periods")
    suspend fun deletePeriods()

    @Query("SELECT * FROM school_breaks WHERE id = 1")
    fun observeBreak(): Flow<SchoolBreak?>

    @Query("SELECT * FROM school_breaks WHERE id = 1")
    suspend fun getBreak(): SchoolBreak?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBreak(schoolBreak: SchoolBreak)

    @Query("SELECT * FROM whatsapp_group_settings WHERE id = 1")
    fun observeWhatsAppSettings(): Flow<WhatsAppGroupSettings?>

    @Query("SELECT * FROM whatsapp_group_settings WHERE id = 1")
    suspend fun getWhatsAppSettings(): WhatsAppGroupSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWhatsAppSettings(settings: WhatsAppGroupSettings)
}

@Dao
interface ClassSectionDao {
    @Query("SELECT * FROM classes ORDER BY displayOrder ASC")
    fun observeClasses(): Flow<List<ClassEntity>>

    @Query("SELECT * FROM classes ORDER BY displayOrder ASC")
    suspend fun getClasses(): List<ClassEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClass(classEntity: ClassEntity): Long

    @Update
    suspend fun updateClass(classEntity: ClassEntity)

    @Delete
    suspend fun deleteClass(classEntity: ClassEntity)

    @Query("DELETE FROM classes")
    suspend fun deleteAllClasses()

    @Query("SELECT * FROM sections ORDER BY sectionName ASC")
    fun observeAllSections(): Flow<List<SectionEntity>>

    @Query("SELECT * FROM sections ORDER BY sectionName ASC")
    suspend fun getAllSections(): List<SectionEntity>

    @Query("SELECT * FROM sections WHERE classId = :classId ORDER BY sectionName ASC")
    fun observeSectionsByClass(classId: Long): Flow<List<SectionEntity>>

    @Query("SELECT * FROM sections WHERE classId = :classId ORDER BY sectionName ASC")
    suspend fun getSectionsByClass(classId: Long): List<SectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSection(section: SectionEntity): Long

    @Delete
    suspend fun deleteSection(section: SectionEntity)
}

@Dao
interface TeacherDao {
    @Query("SELECT * FROM teachers ORDER BY name ASC")
    fun observeTeachers(): Flow<List<TeacherEntity>>

    @Query("SELECT * FROM teachers ORDER BY name ASC")
    suspend fun getTeachers(): List<TeacherEntity>

    @Query("SELECT * FROM teachers WHERE id = :teacherId")
    suspend fun getTeacherById(teacherId: Long): TeacherEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeacher(teacher: TeacherEntity): Long

    @Update
    suspend fun updateTeacher(teacher: TeacherEntity)

    @Delete
    suspend fun deleteTeacher(teacher: TeacherEntity)

    @Query("DELETE FROM teachers")
    suspend fun deleteAllTeachers()

    @Query("SELECT * FROM teacher_roles")
    fun observeRoles(): Flow<List<TeacherRole>>

    @Query("SELECT * FROM teacher_roles")
    suspend fun getRoles(): List<TeacherRole>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRole(role: TeacherRole)

    @Query("SELECT * FROM teacher_appointments")
    fun observeAppointments(): Flow<List<TeacherAppointment>>

    @Query("SELECT * FROM teacher_appointments")
    suspend fun getAppointments(): List<TeacherAppointment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppointment(appointment: TeacherAppointment)

    @Query("SELECT * FROM teacher_availability")
    fun observeAvailabilities(): Flow<List<TeacherAvailability>>

    @Query("SELECT * FROM teacher_availability")
    suspend fun getAvailabilities(): List<TeacherAvailability>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAvailability(availability: TeacherAvailability)

    @Query("SELECT * FROM teacher_subjects")
    fun observeTeacherSubjects(): Flow<List<TeacherSubject>>

    @Query("SELECT * FROM teacher_subjects")
    suspend fun getTeacherSubjects(): List<TeacherSubject>

    @Query("SELECT * FROM teacher_subjects WHERE teacherId = :teacherId")
    suspend fun getSubjectsForTeacher(teacherId: Long): List<TeacherSubject>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTeacherSubjects(items: List<TeacherSubject>)

    @Query("DELETE FROM teacher_subjects WHERE teacherId = :teacherId")
    suspend fun deleteSubjectsForTeacher(teacherId: Long)

    @Query("SELECT * FROM class_teacher_assignments")
    fun observeClassTeacherAssignments(): Flow<List<ClassTeacherAssignment>>

    @Query("SELECT * FROM class_teacher_assignments")
    suspend fun getClassTeacherAssignments(): List<ClassTeacherAssignment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClassTeacherAssignment(assignment: ClassTeacherAssignment)

    @Query("DELETE FROM class_teacher_assignments WHERE teacherId = :teacherId")
    suspend fun deleteClassTeacherByTeacher(teacherId: Long)

    @Query("DELETE FROM class_teacher_assignments WHERE sectionId = :sectionId")
    suspend fun deleteClassTeacherBySection(sectionId: Long)
}

@Dao
interface SubjectDao {
    @Query("SELECT * FROM subjects ORDER BY category ASC, name ASC")
    fun observeSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects ORDER BY category ASC, name ASC")
    suspend fun getSubjects(): List<SubjectEntity>

    @Query("SELECT * FROM subjects WHERE id = :id")
    suspend fun getSubjectById(id: Long): SubjectEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSubjectIgnore(subject: SubjectEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubjects(subjects: List<SubjectEntity>)

    @Update
    suspend fun updateSubject(subject: SubjectEntity)

    @Delete
    suspend fun deleteSubject(subject: SubjectEntity)

    @Query("DELETE FROM subjects")
    suspend fun deleteAllSubjects()

    @Query("SELECT * FROM section_subjects")
    fun observeSectionSubjects(): Flow<List<SectionSubject>>

    @Query("SELECT * FROM section_subjects")
    suspend fun getSectionSubjects(): List<SectionSubject>

    @Query("SELECT * FROM section_subjects WHERE sectionId = :sectionId")
    fun observeSectionSubjectsForSection(sectionId: Long): Flow<List<SectionSubject>>

    @Query("SELECT * FROM section_subjects WHERE sectionId = :sectionId")
    suspend fun getSectionSubjectsForSection(sectionId: Long): List<SectionSubject>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSectionSubject(item: SectionSubject)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSectionSubjects(items: List<SectionSubject>)

    @Query("DELETE FROM section_subjects WHERE sectionId = :sectionId AND subjectId = :subjectId")
    suspend fun deleteSectionSubject(sectionId: Long, subjectId: Long)

    @Query("SELECT COUNT(*) FROM routine_entries WHERE subjectId = :subjectId")
    suspend fun countRoutineEntriesUsingSubject(subjectId: Long): Int

    @Query("SELECT COUNT(*) FROM routine_entries WHERE sectionId = :sectionId AND subjectId = :subjectId")
    suspend fun countRoutineEntriesUsingSectionSubject(sectionId: Long, subjectId: Long): Int
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routine_entries ORDER BY classId ASC, sectionId ASC, dayOfWeek ASC, periodNumber ASC")
    fun observeAllEntries(): Flow<List<RoutineEntry>>

    @Query("SELECT * FROM routine_entries ORDER BY classId ASC, sectionId ASC, dayOfWeek ASC, periodNumber ASC")
    suspend fun getAllEntries(): List<RoutineEntry>

    @Query("SELECT * FROM routine_entries WHERE sectionId = :sectionId ORDER BY periodNumber ASC")
    fun observeEntriesBySection(sectionId: Long): Flow<List<RoutineEntry>>

    @Query("SELECT * FROM routine_entries WHERE sectionId = :sectionId")
    suspend fun getEntriesBySection(sectionId: Long): List<RoutineEntry>

    @Query("SELECT * FROM routine_entries WHERE dayOfWeek = :dayOfWeek ORDER BY classId ASC, sectionId ASC, periodNumber ASC")
    fun observeEntriesByDay(dayOfWeek: String): Flow<List<RoutineEntry>>

    @Query("SELECT * FROM routine_entries WHERE dayOfWeek = :dayOfWeek")
    suspend fun getEntriesByDay(dayOfWeek: String): List<RoutineEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(entries: List<RoutineEntry>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: RoutineEntry): Long

    @Query("DELETE FROM routine_entries WHERE sectionId = :sectionId AND dayOfWeek = :dayOfWeek AND periodNumber = :periodNumber")
    suspend fun deleteEntryAtSlot(sectionId: Long, dayOfWeek: String, periodNumber: Int)

    @Query("DELETE FROM routine_entries WHERE id = :id")
    suspend fun deleteEntryById(id: Long)

    @Query("DELETE FROM routine_entries WHERE sectionId = :sectionId")
    suspend fun deleteEntriesBySection(sectionId: Long)

    @Query("DELETE FROM routine_entries")
    suspend fun deleteAllEntries()

    @Query("UPDATE routine_entries SET subjectId = NULL, isUnassigned = 1, unassignedReason = 'Subject removed by admin' WHERE subjectId = :subjectId")
    suspend fun clearSubjectFromRoutine(subjectId: Long)

    @Query("UPDATE routine_entries SET subjectId = NULL, isUnassigned = 1, unassignedReason = 'Subject removed from section' WHERE sectionId = :sectionId AND subjectId = :subjectId")
    suspend fun clearSectionSubjectFromRoutine(sectionId: Long, subjectId: Long)

    @Query("SELECT * FROM routine_generation_reports ORDER BY createdAt DESC")
    fun observeGenerationReports(): Flow<List<RoutineGenerationReport>>

    @Query("SELECT * FROM routine_generation_reports ORDER BY createdAt DESC")
    suspend fun getGenerationReports(): List<RoutineGenerationReport>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGenerationReport(report: RoutineGenerationReport): Long

    @Query("DELETE FROM routine_generation_reports")
    suspend fun deleteAllGenerationReports()

    @Query("SELECT * FROM routine_history ORDER BY savedAt DESC")
    fun observeRoutineHistory(): Flow<List<RoutineHistory>>

    @Query("SELECT * FROM routine_history ORDER BY savedAt DESC")
    suspend fun getRoutineHistory(): List<RoutineHistory>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutineHistory(history: RoutineHistory): Long

    @Query("DELETE FROM routine_history")
    suspend fun deleteAllRoutineHistory()
}

@Dao
interface AttendanceSubstituteDao {
    @Query("SELECT * FROM teacher_attendance WHERE dateIso = :dateIso")
    fun observeAttendanceForDate(dateIso: String): Flow<List<TeacherAttendance>>

    @Query("SELECT * FROM teacher_attendance WHERE dateIso = :dateIso")
    suspend fun getAttendanceForDate(dateIso: String): List<TeacherAttendance>

    @Query("SELECT * FROM teacher_attendance")
    suspend fun getAllAttendance(): List<TeacherAttendance>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(attendance: TeacherAttendance): Long

    @Query("DELETE FROM teacher_attendance")
    suspend fun deleteAllAttendance()

    @Query("SELECT * FROM substitute_assignments WHERE dateIso = :dateIso ORDER BY periodNumber ASC")
    fun observeSubstitutesForDate(dateIso: String): Flow<List<SubstituteAssignment>>

    @Query("SELECT * FROM substitute_assignments WHERE dateIso = :dateIso ORDER BY periodNumber ASC")
    suspend fun getSubstitutesForDate(dateIso: String): List<SubstituteAssignment>

    @Query("SELECT * FROM substitute_assignments")
    suspend fun getAllSubstitutes(): List<SubstituteAssignment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubstitute(assignment: SubstituteAssignment): Long

    @Query("DELETE FROM substitute_assignments WHERE dateIso = :dateIso AND originalTeacherId = :teacherId")
    suspend fun deleteSubstitutesForAbsentTeacher(dateIso: String, teacherId: Long)

    @Query("DELETE FROM substitute_assignments WHERE dateIso = :dateIso AND routineEntryId = :routineEntryId")
    suspend fun deleteSubstituteForSlot(dateIso: String, routineEntryId: Long)

    @Query("DELETE FROM substitute_assignments")
    suspend fun deleteAllSubstitutes()

    @Query("SELECT * FROM notification_history ORDER BY timestamp DESC")
    fun observeNotificationHistory(): Flow<List<NotificationHistory>>

    @Query("SELECT * FROM notification_history ORDER BY timestamp DESC")
    suspend fun getNotificationHistory(): List<NotificationHistory>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotificationHistory(history: NotificationHistory): Long

    @Query("DELETE FROM notification_history")
    suspend fun deleteAllNotificationHistory()
}
