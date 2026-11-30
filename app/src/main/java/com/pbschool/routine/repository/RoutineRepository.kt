package com.pbschool.routine.repository

import androidx.room.withTransaction
import com.google.gson.Gson
import com.pbschool.routine.database.*
import com.pbschool.routine.model.*
import com.pbschool.routine.routine.RoutineValidator
import kotlinx.coroutines.flow.Flow

class RoutineRepository(private val db: AppDatabase) {
    private val routineDao = db.routineDao()
    private val schoolDao = db.schoolProfileDao()
    private val classSectionDao = db.classSectionDao()
    private val subjectDao = db.subjectDao()
    private val teacherRepo = TeacherRepository(db)
    private val gson = Gson()

    fun observeAllEntries(): Flow<List<RoutineEntry>> = routineDao.observeAllEntries()
    fun observeEntriesBySection(sectionId: Long): Flow<List<RoutineEntry>> =
        routineDao.observeEntriesBySection(sectionId)
    fun observeGenerationReports(): Flow<List<RoutineGenerationReport>> =
        routineDao.observeGenerationReports()
    fun observeRoutineHistory(): Flow<List<RoutineHistory>> =
        routineDao.observeRoutineHistory()

    suspend fun getAllEntries(): List<RoutineEntry> = routineDao.getAllEntries()

    suspend fun buildValidationContext(): RoutineValidator.ValidationContext? {
        val profile = schoolDao.getProfile() ?: return null
        return RoutineValidator.ValidationContext(
            profile = profile,
            workingDays = schoolDao.getWorkingDays(),
            periods = schoolDao.getPeriods(),
            schoolBreak = schoolDao.getBreak(),
            classes = classSectionDao.getClasses(),
            sections = classSectionDao.getAllSections(),
            subjects = subjectDao.getSubjects(),
            sectionSubjects = subjectDao.getSectionSubjects(),
            teachers = teacherRepo.getAllTeacherProfiles()
        )
    }

    /**
     * Atomically saves a generated routine (either full school or single section) inside a Room transaction,
     * records a RoutineHistory snapshot, and stores the GenerationReport.
     */
    suspend fun publishGeneratedRoutine(report: GenerationReportSummary) {
        db.withTransaction {
            val previousEntries = routineDao.getAllEntries()
            if (previousEntries.isNotEmpty()) {
                routineDao.insertRoutineHistory(
                    RoutineHistory(
                        label = "Snapshot before ${report.targetDescription}",
                        totalEntries = previousEntries.size,
                        snapshotJson = gson.toJson(previousEntries)
                    )
                )
            }

            if (report.mode == RoutineMode.ALL_CLASSES) {
                routineDao.deleteAllEntries()
            } else {
                val targetSectionIds = report.generatedEntries.map { it.sectionId }.distinct()
                for (secId in targetSectionIds) {
                    routineDao.deleteEntriesBySection(secId)
                }
            }

            val published = report.generatedEntries.map {
                it.copy(id = 0L, status = RoutineStatus.PUBLISHED, updatedAt = System.currentTimeMillis())
            }
            routineDao.insertEntries(published)

            routineDao.insertGenerationReport(
                RoutineGenerationReport(
                    mode = report.mode,
                    targetDescription = report.targetDescription,
                    totalSlots = report.totalSlots,
                    successfulAssignments = report.successfulAssignments,
                    fallbackAssignments = report.fallbackAssignments,
                    unassignedPeriods = report.unassignedPeriods,
                    conflictCount = report.validationResult.errors.size,
                    isValid = report.validationResult.isValid,
                    reportJson = gson.toJson(report.shortageNotes + report.validationResult.issues.map { it.explanation })
                )
            )
        }
    }

    suspend fun saveOrUpdateManualEntry(entry: RoutineEntry) {
        db.withTransaction {
            routineDao.deleteEntryAtSlot(entry.sectionId, entry.dayOfWeek, entry.periodNumber)
            routineDao.upsertEntry(
                entry.copy(
                    id = 0L,
                    isManual = true,
                    isUnassigned = false,
                    status = RoutineStatus.PUBLISHED,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun deleteRoutineEntry(entryId: Long) {
        routineDao.deleteEntryById(entryId)
    }
}
