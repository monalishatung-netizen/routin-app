package com.pbschool.routine.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pbschool.routine.database.*
import com.pbschool.routine.model.*
import com.pbschool.routine.repository.ClassSetupInput
import com.pbschool.routine.repository.SchoolRepository
import com.pbschool.routine.routine.RoutineValidator
import com.pbschool.routine.utils.TimeUtils
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class EditableClassConfig(
    val existingId: Long? = null,
    val className: String,
    val sectionCount: Int,
    val sectionNamesCsv: String
)

data class SchoolProfileFormState(
    val isUpdateMode: Boolean = false,
    val schoolName: String = "",
    val headDesignation: HeadDesignation = HeadDesignation.HT,
    val headName: String = "",
    val totalClassesText: String = "6",
    val classConfigs: List<EditableClassConfig> = defaultClassConfigs(6),
    val totalTeachersText: String = "10",
    val selectedWorkingDays: Set<DayName> = setOf(
        DayName.MONDAY, DayName.TUESDAY, DayName.WEDNESDAY,
        DayName.THURSDAY, DayName.FRIDAY, DayName.SATURDAY
    ),
    val openTime: String = "11:00",
    val closeTime: String = "16:00",
    val periodsPerDayText: String = "8",
    val periodSlots: List<PeriodSlotDraft> = TimeUtils.calculateAutomaticPeriods(
        openTime = "11:00",
        closeTime = "16:00",
        periodCount = 8,
        tiffinStartTime = "13:20",
        tiffinEndTime = "13:50",
        tiffinAfterPeriod = 4
    ),
    val tiffinStartTime: String = "13:20",
    val tiffinEndTime: String = "13:50",
    val tiffinAfterPeriodText: String = "4",
    val requireSportsWeeklyForVToX: Boolean = true,
    val requireComputerWeeklyForVToX: Boolean = true,
    val requireDrawingWeeklyForVToX: Boolean = true,
    val whatsappGroupName: String = "School Teachers Group",
    val whatsappGroupNote: String = "",
    val enableCloudApiIntegration: Boolean = false,
    val cloudApiPhoneNumberId: String = "",
    val cloudApiRecipientId: String = "",
    val validationErrors: List<String> = emptyList(),
    val impactWarning: ProfileUpdateImpactWarning? = null,
    val showImpactConfirmDialog: Boolean = false,
    val saveSuccessMessage: String? = null
)

private fun defaultClassConfigs(count: Int): List<EditableClassConfig> {
    val defaultNames = listOf("V", "VI", "VII", "VIII", "IX", "X", "XI", "XII", "I", "II", "III", "IV")
    return (0 until count.coerceIn(1, 16)).map { idx ->
        val name = defaultNames.getOrElse(idx) { "Class ${idx + 1}" }
        EditableClassConfig(
            className = "Class $name",
            sectionCount = 2,
            sectionNamesCsv = "A, B"
        )
    }
}

class SchoolProfileViewModel(
    private val schoolRepository: SchoolRepository,
    private val classSectionDao: ClassSectionDao,
    private val validator: RoutineValidator
) : ViewModel() {

    private val _state = MutableStateFlow(SchoolProfileFormState())
    val state: StateFlow<SchoolProfileFormState> = _state.asStateFlow()

    init {
        loadExistingIfAny()
    }

    fun loadExistingIfAny() {
        viewModelScope.launch {
            val profile = schoolRepository.getProfile() ?: return@launch
            val days = schoolRepository.getWorkingDays().filter { it.isWorkingDay }
                .map { DayName.fromDayNumber(it.dayNumber) }.toSet()
            val periods = schoolRepository.getPeriods()
            val brk = schoolRepository.getBreak()
            val classes = classSectionDao.getClasses()
            val sections = classSectionDao.getAllSections()
            val wa = schoolRepository.getWhatsAppSettings()

            val configs = classes.map { cls ->
                val secs = sections.filter { it.classId == cls.id }.map { it.sectionName }
                EditableClassConfig(
                    existingId = cls.id,
                    className = cls.className,
                    sectionCount = secs.size.coerceAtLeast(1),
                    sectionNamesCsv = if (secs.isEmpty()) "A" else secs.joinToString(", ")
                )
            }

            _state.update {
                it.copy(
                    isUpdateMode = profile.isSetupComplete,
                    schoolName = profile.schoolName,
                    headDesignation = profile.headDesignation,
                    headName = profile.headName,
                    totalClassesText = profile.totalClasses.toString(),
                    classConfigs = if (configs.isNotEmpty()) configs else it.classConfigs,
                    totalTeachersText = profile.totalTeachers.toString(),
                    selectedWorkingDays = if (days.isNotEmpty()) days else it.selectedWorkingDays,
                    openTime = profile.openTime,
                    closeTime = profile.closeTime,
                    periodsPerDayText = profile.periodsPerDay.toString(),
                    periodSlots = if (periods.isNotEmpty()) periods.map { p -> PeriodSlotDraft(p.periodNumber, p.startTime, p.endTime) } else it.periodSlots,
                    tiffinStartTime = brk?.startTime ?: it.tiffinStartTime,
                    tiffinEndTime = brk?.endTime ?: it.tiffinEndTime,
                    tiffinAfterPeriodText = (brk?.afterPeriodNumber ?: 4).toString(),
                    requireSportsWeeklyForVToX = profile.requireSportsWeeklyForVToX,
                    requireComputerWeeklyForVToX = profile.requireComputerWeeklyForVToX,
                    requireDrawingWeeklyForVToX = profile.requireDrawingWeeklyForVToX,
                    whatsappGroupName = wa?.groupName ?: it.whatsappGroupName,
                    whatsappGroupNote = wa?.groupInviteOrIdNote ?: "",
                    enableCloudApiIntegration = wa?.enableCloudApiIntegration ?: false,
                    cloudApiPhoneNumberId = wa?.cloudApiPhoneNumberId ?: "",
                    cloudApiRecipientId = wa?.cloudApiRecipientId ?: ""
                )
            }
        }
    }

    fun updateField(transform: (SchoolProfileFormState) -> SchoolProfileFormState) {
        _state.update { transform(it).copy(saveSuccessMessage = null, validationErrors = emptyList()) }
    }

    fun applyTotalClasses(countText: String) {
        val count = countText.toIntOrNull()?.coerceIn(1, 20)
        _state.update { cur ->
            val updatedList = if (count != null) {
                val existing = cur.classConfigs
                if (count <= existing.size) existing.take(count)
                else existing + (existing.size until count).map { idx ->
                    EditableClassConfig(className = "Class ${idx + 1}", sectionCount = 1, sectionNamesCsv = "A")
                }
            } else cur.classConfigs
            cur.copy(totalClassesText = countText, classConfigs = updatedList)
        }
    }

    fun updateClassConfig(index: Int, updated: EditableClassConfig) {
        _state.update { cur ->
            val list = cur.classConfigs.toMutableList()
            if (index in list.indices) {
                // Auto-sync section names when sectionCount changes if user hasn't typed custom names
                val old = list[index]
                val finalItem = if (updated.sectionCount != old.sectionCount && updated.sectionNamesCsv == old.sectionNamesCsv) {
                    val letters = (0 until updated.sectionCount.coerceIn(1, 10)).map { ('A' + it).toString() }
                    updated.copy(sectionNamesCsv = letters.joinToString(", "))
                } else {
                    updated
                }
                list[index] = finalItem
            }
            cur.copy(classConfigs = list)
        }
    }

    fun recalculatePeriodTimingsAutomatically() {
        val cur = _state.value
        val count = cur.periodsPerDayText.toIntOrNull()?.coerceIn(1, 14) ?: 8
        val tiffinAfter = cur.tiffinAfterPeriodText.toIntOrNull()?.coerceIn(1, count) ?: (count / 2)
        val (autoTiffinStart, autoTiffinEnd) = TimeUtils.calculateAutomaticTiffinTimes(
            openTime = cur.openTime,
            closeTime = cur.closeTime,
            periodCount = count,
            tiffinAfterPeriod = tiffinAfter
        )
        val slots = TimeUtils.calculateAutomaticPeriods(
            openTime = cur.openTime,
            closeTime = cur.closeTime,
            periodCount = count,
            tiffinStartTime = cur.tiffinStartTime.ifBlank { autoTiffinStart },
            tiffinEndTime = cur.tiffinEndTime.ifBlank { autoTiffinEnd },
            tiffinAfterPeriod = tiffinAfter
        )
        _state.update {
            it.copy(
                periodSlots = slots,
                validationErrors = emptyList()
            )
        }
    }

    fun updateSinglePeriodTime(periodNumber: Int, startTime: String, endTime: String) {
        _state.update { cur ->
            cur.copy(
                periodSlots = cur.periodSlots.map {
                    if (it.periodNumber == periodNumber) it.copy(startTime = startTime, endTime = endTime) else it
                }
            )
        }
    }

    fun saveProfile(onSaved: () -> Unit = {}) {
        val cur = _state.value
        val errors = validateForm(cur)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(validationErrors = errors) }
            return
        }

        val classInputs = buildClassInputs(cur)
        val periodCount = cur.periodsPerDayText.toIntOrNull() ?: cur.periodSlots.size

        viewModelScope.launch {
            if (cur.isUpdateMode) {
                val impact = schoolRepository.analyzeProfileUpdateImpact(
                    newWorkingDays = cur.selectedWorkingDays,
                    newPeriodCount = periodCount,
                    newClasses = classInputs
                )
                if (impact.hasImpact && !cur.showImpactConfirmDialog) {
                    _state.update { it.copy(impactWarning = impact, showImpactConfirmDialog = true) }
                    return@launch
                }
            }
            commitSave(cur, classInputs, onSaved)
        }
    }

    fun confirmSaveWithImpact(onSaved: () -> Unit = {}) {
        val cur = _state.value
        val classInputs = buildClassInputs(cur)
        viewModelScope.launch {
            commitSave(cur, classInputs, onSaved)
        }
    }

    fun dismissImpactDialog() {
        _state.update { it.copy(showImpactConfirmDialog = false) }
    }

    private suspend fun commitSave(
        cur: SchoolProfileFormState,
        classInputs: List<ClassSetupInput>,
        onSaved: () -> Unit
    ) {
        val periodCount = cur.periodsPerDayText.toIntOrNull() ?: cur.periodSlots.size
        val tiffinAfter = cur.tiffinAfterPeriodText.toIntOrNull()?.coerceIn(1, periodCount) ?: (periodCount / 2)
        val profile = SchoolProfile(
            id = 1L,
            schoolName = cur.schoolName.trim(),
            headDesignation = cur.headDesignation,
            headName = cur.headName.trim(),
            totalClasses = classInputs.size,
            totalTeachers = cur.totalTeachersText.toIntOrNull() ?: 0,
            openTime = cur.openTime.trim(),
            closeTime = cur.closeTime.trim(),
            periodsPerDay = periodCount,
            requireSportsWeeklyForVToX = cur.requireSportsWeeklyForVToX,
            requireComputerWeeklyForVToX = cur.requireComputerWeeklyForVToX,
            requireDrawingWeeklyForVToX = cur.requireDrawingWeeklyForVToX,
            isSetupComplete = true
        )
        val schoolBreak = SchoolBreak(
            id = 1L,
            breakName = "Tiffin Break",
            startTime = cur.tiffinStartTime.trim(),
            endTime = cur.tiffinEndTime.trim(),
            afterPeriodNumber = tiffinAfter
        )
        val wa = WhatsAppGroupSettings(
            id = 1L,
            groupName = cur.whatsappGroupName.trim().ifEmpty { "School Teachers Group" },
            groupInviteOrIdNote = cur.whatsappGroupNote.trim(),
            enableCloudApiIntegration = cur.enableCloudApiIntegration,
            cloudApiPhoneNumberId = cur.cloudApiPhoneNumberId.trim(),
            cloudApiRecipientId = cur.cloudApiRecipientId.trim()
        )
        schoolRepository.saveSchoolProfile(
            profile = profile,
            selectedDays = cur.selectedWorkingDays,
            periods = cur.periodSlots,
            schoolBreak = schoolBreak,
            classInputs = classInputs,
            whatsAppSettings = wa
        )
        _state.update {
            it.copy(
                isUpdateMode = true,
                showImpactConfirmDialog = false,
                impactWarning = null,
                validationErrors = emptyList(),
                saveSuccessMessage = "School Profile saved successfully."
            )
        }
        onSaved()
    }

    private fun buildClassInputs(cur: SchoolProfileFormState): List<ClassSetupInput> {
        return cur.classConfigs.map { cfg ->
            val secs = cfg.sectionNamesCsv.split(",")
                .map { it.trim().uppercase() }
                .filter { it.isNotEmpty() }
                .ifEmpty { listOf("A") }
            ClassSetupInput(
                existingId = cfg.existingId,
                className = cfg.className.trim(),
                sections = secs
            )
        }
    }

    private fun validateForm(cur: SchoolProfileFormState): List<String> {
        val errors = mutableListOf<String>()
        if (cur.schoolName.isBlank()) errors.add("School Name is required.")
        if (cur.headName.isBlank()) errors.add("Name of ${cur.headDesignation.label} is required.")
        if (cur.selectedWorkingDays.isEmpty()) errors.add("Select at least one working school day.")
        if (cur.classConfigs.isEmpty() || cur.classConfigs.any { it.className.isBlank() }) {
            errors.add("All configured classes must have a valid class name.")
        }
        val periodCount = cur.periodsPerDayText.toIntOrNull()
        if (periodCount == null || periodCount !in 1..14) {
            errors.add("Number of periods per day must be between 1 and 14.")
        } else if (cur.periodSlots.size != periodCount) {
            errors.add("Tap 'Auto-Calculate Periods' to match $periodCount periods.")
        }
        val tiffinAfter = cur.tiffinAfterPeriodText.toIntOrNull() ?: 0
        val timingValidation = validator.validateSchoolTimingAndPeriods(
            openTime = cur.openTime,
            closeTime = cur.closeTime,
            periods = cur.periodSlots.map { SchoolPeriod(periodNumber = it.periodNumber, startTime = it.startTime, endTime = it.endTime) },
            schoolBreak = SchoolBreak(startTime = cur.tiffinStartTime, endTime = cur.tiffinEndTime, afterPeriodNumber = tiffinAfter)
        )
        errors.addAll(timingValidation.errors.map { it.explanation })
        return errors
    }
}
