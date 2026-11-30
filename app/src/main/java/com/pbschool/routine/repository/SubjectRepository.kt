package com.pbschool.routine.repository

import androidx.room.withTransaction
import com.pbschool.routine.data.DefaultSubjectsCatalog
import com.pbschool.routine.database.*
import com.pbschool.routine.model.SubjectCategory
import kotlinx.coroutines.flow.Flow

class SubjectRepository(private val db: AppDatabase) {
    private val subjectDao = db.subjectDao()
    private val routineDao = db.routineDao()

    fun observeAllSubjects(): Flow<List<SubjectEntity>> = subjectDao.observeSubjects()
    fun observeSectionSubjects(): Flow<List<SectionSubject>> = subjectDao.observeSectionSubjects()
    fun observeSectionSubjectsForSection(sectionId: Long): Flow<List<SectionSubject>> =
        subjectDao.observeSectionSubjectsForSection(sectionId)

    suspend fun getAllSubjects(): List<SubjectEntity> = subjectDao.getSubjects()
    suspend fun getSectionSubjects(): List<SectionSubject> = subjectDao.getSectionSubjects()

    suspend fun ensureDefaultSubjectsSeeded() {
        if (subjectDao.getSubjects().isEmpty()) {
            subjectDao.insertSubjects(DefaultSubjectsCatalog.getInitialSubjects())
        }
    }

    suspend fun addCustomSubject(
        name: String,
        code: String,
        category: SubjectCategory,
        isImportantBeforeTiffin: Boolean
    ): Long {
        return subjectDao.insertSubjectIgnore(
            SubjectEntity(
                name = name.trim(),
                code = code.trim().uppercase().ifEmpty { name.trim().take(4).uppercase() },
                category = category,
                isImportantBeforeTiffin = isImportantBeforeTiffin,
                isDefaultCatalog = false
            )
        )
    }

    suspend fun updateSubject(subject: SubjectEntity) {
        subjectDao.updateSubject(subject)
    }

    suspend fun countRoutineUsageForSubject(subjectId: Long): Int =
        subjectDao.countRoutineEntriesUsingSubject(subjectId)

    suspend fun countRoutineUsageForSectionSubject(sectionId: Long, subjectId: Long): Int =
        subjectDao.countRoutineEntriesUsingSectionSubject(sectionId, subjectId)

    suspend fun assignSubjectsToSection(
        sectionId: Long,
        items: List<SectionSubject>
    ) {
        subjectDao.upsertSectionSubjects(items.map { it.copy(sectionId = sectionId) })
    }

    suspend fun upsertSectionSubject(item: SectionSubject) {
        subjectDao.upsertSectionSubject(item)
    }

    /**
     * Removes a subject from a section.
     * If [clearAffectedRoutineEntries] is true, marks affected routine entries as unassigned instead of silently leaving stale IDs.
     */
    suspend fun removeSubjectFromSection(
        sectionId: Long,
        subjectId: Long,
        clearAffectedRoutineEntries: Boolean
    ): Boolean {
        val usageCount = subjectDao.countRoutineEntriesUsingSectionSubject(sectionId, subjectId)
        if (usageCount > 0 && !clearAffectedRoutineEntries) {
            return false
        }
        db.withTransaction {
            if (usageCount > 0) {
                routineDao.clearSectionSubjectFromRoutine(sectionId, subjectId)
            }
            subjectDao.deleteSectionSubject(sectionId, subjectId)
        }
        return true
    }

    suspend fun deleteMasterSubject(
        subject: SubjectEntity,
        clearAffectedRoutineEntries: Boolean
    ): Boolean {
        val usageCount = subjectDao.countRoutineEntriesUsingSubject(subject.id)
        if (usageCount > 0 && !clearAffectedRoutineEntries) {
            return false
        }
        db.withTransaction {
            if (usageCount > 0) {
                routineDao.clearSubjectFromRoutine(subject.id)
            }
            subjectDao.deleteSubject(subject)
        }
        return true
    }
}
