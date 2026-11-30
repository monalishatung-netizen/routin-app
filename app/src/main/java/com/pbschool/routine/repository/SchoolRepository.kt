package com.pbschool.routine.repository

import androidx.room.withTransaction
import com.pbschool.routine.database.*
import com.pbschool.routine.model.DayName
import com.pbschool.routine.model.PeriodSlotDraft
import com.pbschool.routine.model.ProfileUpdateImpactWarning
import com.pbschool.routine.utils.TimeUtils
import kotlinx.coroutines.flow.Flow

data class ClassSetupInput(
    val existingId: Long? = null,
    val className: String,
    val sections: List<String>
)

class SchoolRepository(private val db: AppDatabase) {
    private val profileDao = db.schoolProfileDao()
    private val classSectionDao = db.classSectionDao()
    private val routineDao = db.routineDao()

    fun observeProfile(): Flow<SchoolProfile?> = profileDao.observeProfile()
    fun observeWorkingDays(): Flow<List<SchoolWorkingDay>> = profileDao.observeWorkingDays()
    fun observePeriods(): Flow<List<SchoolPeriod>> = profileDao.observePeriods()
    fun observeBreak(): Flow<SchoolBreak?> = profileDao.observeBreak()
    fun observeWhatsAppSettings(): Flow<WhatsAppGroupSettings?> = profileDao.observeWhatsAppSettings()

    suspend fun getProfile(): SchoolProfile? = profileDao.getProfile()
    suspend fun getWorkingDays(): List<SchoolWorkingDay> = profileDao.getWorkingDays()
    suspend fun getPeriods(): List<SchoolPeriod> = profileDao.getPeriods()
    suspend fun getBreak(): SchoolBreak? = profileDao.getBreak()
    suspend fun getWhatsAppSettings(): WhatsAppGroupSettings? = profileDao.getWhatsAppSettings()

    /**
     * Checks if profile changes affect already saved routines without deleting any existing academic data.
     */
    suspend fun analyzeProfileUpdateImpact(
        newWorkingDays: Set<DayName>,
        newPeriodCount: Int,
        newClasses: List<ClassSetupInput>
    ): ProfileUpdateImpactWarning {
        val existingEntries = routineDao.getAllEntries()
        if (existingEntries.isEmpty()) {
            return ProfileUpdateImpactWarning(false, emptyList(), emptyList())
        }

        val warnings = mutableListOf<String>()
        val existingDays = profileDao.getWorkingDays().filter { it.isWorkingDay }.map { it.dayName }.toSet()
        val newDayNames = newWorkingDays.map { it.fullName }.toSet()
        val removedDays = existingDays - newDayNames
        if (removedDays.isNotEmpty()) {
            warnings.add("Removed working days (${removedDays.joinToString()}) have existing routine entries that may require routine regeneration.")
        }
        val addedDays = newDayNames - existingDays
        if (addedDays.isNotEmpty()) {
            warnings.add("Added working days (${addedDays.joinToString()}) do not have generated periods yet.")
        }

        val oldProfile = profileDao.getProfile()
        if (oldProfile != null && oldProfile.periodsPerDay != newPeriodCount) {
            warnings.add("Periods per day changed from ${oldProfile.periodsPerDay} to $newPeriodCount. Existing routines should be regenerated.")
        }

        val existingClasses = classSectionDao.getClasses()
        val existingSections = classSectionDao.getAllSections()
        val affectedSections = mutableListOf<String>()
        for (sec in existingSections) {
            val cls = existingClasses.firstOrNull { it.id == sec.classId } ?: continue
            val matchingNew = newClasses.firstOrNull {
                (it.existingId != null && it.existingId == cls.id) ||
                    it.className.equals(cls.className, ignoreCase = true)
            }
            if (matchingNew == null || matchingNew.sections.none { it.equals(sec.sectionName, ignoreCase = true) }) {
                if (existingEntries.any { it.sectionId == sec.id }) {
                    affectedSections.add("${cls.className}-${sec.sectionName}")
                }
            }
        }
        if (affectedSections.isNotEmpty()) {
            warnings.add("Existing routine entries exist for removed/renamed class sections: ${affectedSections.joinToString()}. Existing academic data will be preserved unless you confirm removal.")
        }

        return ProfileUpdateImpactWarning(
            hasImpact = warnings.isNotEmpty(),
            warningMessages = warnings,
            affectedClassSections = affectedSections
        )
    }

    /**
     * Saves or updates School Profile non-destructively.
     * Preserves existing classes/sections/teachers/routines whenever IDs or names still match.
     */
    suspend fun saveSchoolProfile(
        profile: SchoolProfile,
        selectedDays: Set<DayName>,
        periods: List<PeriodSlotDraft>,
        schoolBreak: SchoolBreak,
        classInputs: List<ClassSetupInput>,
        whatsAppSettings: WhatsAppGroupSettings
    ) {
        db.withTransaction {
            profileDao.upsertProfile(profile.copy(id = 1L, isSetupComplete = true, updatedAt = System.currentTimeMillis()))

            profileDao.deleteWorkingDays()
            val dayEntities = DayName.entries.map { day ->
                SchoolWorkingDay(
                    dayNumber = day.dayNumber,
                    dayName = day.fullName,
                    isWorkingDay = selectedDays.contains(day)
                )
            }
            profileDao.insertWorkingDays(dayEntities)

            profileDao.deletePeriods()
            profileDao.insertPeriods(
                periods.sortedBy { it.periodNumber }.map {
                    SchoolPeriod(
                        periodNumber = it.periodNumber,
                        startTime = it.startTime,
                        endTime = it.endTime
                    )
                }
            )

            profileDao.upsertBreak(schoolBreak.copy(id = 1L))
            profileDao.upsertWhatsAppSettings(whatsAppSettings.copy(id = 1L, updatedAt = System.currentTimeMillis()))

            // Non-destructive sync of classes & sections
            val existingClasses = classSectionDao.getClasses()
            val existingSections = classSectionDao.getAllSections()
            val keptClassIds = mutableSetOf<Long>()

            classInputs.forEachIndexed { index, input ->
                val cleanName = input.className.trim()
                if (cleanName.isEmpty()) return@forEachIndexed
                val existingCls = existingClasses.firstOrNull {
                    (input.existingId != null && it.id == input.existingId) ||
                        it.className.equals(cleanName, ignoreCase = true)
                }
                val classId = if (existingCls != null) {
                    val updated = existingCls.copy(
                        className = cleanName,
                        displayOrder = index + 1,
                        numericLevel = TimeUtils.parseClassNumericLevel(cleanName)
                    )
                    classSectionDao.updateClass(updated)
                    updated.id
                } else {
                    classSectionDao.insertClass(
                        ClassEntity(
                            className = cleanName,
                            displayOrder = index + 1,
                            numericLevel = TimeUtils.parseClassNumericLevel(cleanName)
                        )
                    )
                }
                keptClassIds.add(classId)

                val currentSections = existingSections.filter { it.classId == classId }
                val targetSectionNames = input.sections.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct()
                for (secName in targetSectionNames) {
                    if (currentSections.none { it.sectionName.equals(secName, ignoreCase = true) }) {
                        classSectionDao.insertSection(
                            SectionEntity(classId = classId, sectionName = secName)
                        )
                    }
                }
                // Only remove sections that were explicitly unchecked/removed AND have no routine entries,
                // OR if admin explicitly confirmed profile update. We preserve existing sections that still exist.
                for (oldSec in currentSections) {
                    if (targetSectionNames.none { it.equals(oldSec.sectionName, ignoreCase = true) }) {
                        val hasEntries = routineDao.getEntriesBySection(oldSec.id).isNotEmpty()
                        if (!hasEntries) {
                            classSectionDao.deleteSection(oldSec)
                        }
                    }
                }
            }
        }
    }
}
