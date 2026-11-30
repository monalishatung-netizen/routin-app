package com.pbschool.routine.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pbschool.routine.database.*
import com.pbschool.routine.model.*
import com.pbschool.routine.repository.*
import com.pbschool.routine.routine.AutoRoutineGenerator
import com.pbschool.routine.routine.RoutineValidator
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AutoRoutineUiState(
    val mode: RoutineMode = RoutineMode.ALL_CLASSES,
    val classes: List<ClassEntity> = emptyList(),
    val sections: List<SectionEntity> = emptyList(),
    val subjects: List<SubjectEntity> = emptyList(),
    val teachers: List<TeacherProfileFull> = emptyList(),
    val workingDays: List<SchoolWorkingDay> = emptyList(),
    val periods: List<SchoolPeriod> = emptyList(),
    val selectedClassId: Long? = null,
    val selectedSectionId: Long? = null,
    val isGenerating: Boolean = false,
    val generationReport: GenerationReportSummary? = null,
    val editableDraftEntries: List<RoutineEntry> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class AutoRoutineViewModel(
    private val routineRepository: RoutineRepository,
    private val autoGenerator: AutoRoutineGenerator,
    private val schoolRepository: SchoolRepository,
    private val classSectionDao: ClassSectionDao,
    private val subjectRepository: SubjectRepository,
    private val teacherRepository: TeacherRepository
) : ViewModel() {

    private val _mode = MutableStateFlow(RoutineMode.ALL_CLASSES)
    private val _selClassId = MutableStateFlow<Long?>(null)
    private val _selSectionId = MutableStateFlow<Long?>(null)
    private val _isGenerating = MutableStateFlow(false)
    private val _report = MutableStateFlow<GenerationReportSummary?>(null)
    private val _draftEntries = MutableStateFlow<List<RoutineEntry>>(emptyList())
    private val _status = MutableStateFlow<String?>(null)
    private val _error = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AutoRoutineUiState> = combine(
        classSectionDao.observeClasses(),
        classSectionDao.observeAllSections(),
        subjectRepository.observeAllSubjects(),
        teacherRepository.observeAllTeacherProfiles(),
        schoolRepository.observeWorkingDays(),
        schoolRepository.observePeriods(),
        _mode,
        _selClassId,
        _selSectionId,
        _isGenerating,
        _report,
        _draftEntries,
        _status,
        _error
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val classes = arr[0] as List<ClassEntity>
        @Suppress("UNCHECKED_CAST")
        val sections = arr[1] as List<SectionEntity>
        @Suppress("UNCHECKED_CAST")
        val subjects = arr[2] as List<SubjectEntity>
        @Suppress("UNCHECKED_CAST")
        val teachers = arr[3] as List<TeacherProfileFull>
        @Suppress("UNCHECKED_CAST")
        val days = (arr[4] as List<SchoolWorkingDay>).filter { it.isWorkingDay }
        @Suppress("UNCHECKED_CAST")
        val periods = arr[5] as List<SchoolPeriod>
        val mode = arr[6] as RoutineMode
        val cId = (arr[7] as Long?) ?: classes.firstOrNull()?.id
        val matchingSecs = sections.filter { it.classId == cId }
        val sId = (arr[8] as Long?)?.takeIf { id -> matchingSecs.any { it.id == id } } ?: matchingSecs.firstOrNull()?.id

        @Suppress("UNCHECKED_CAST")
        AutoRoutineUiState(
            mode = mode,
            classes = classes,
            sections = sections,
            subjects = subjects,
            teachers = teachers,
            workingDays = days,
            periods = periods,
            selectedClassId = cId,
            selectedSectionId = sId,
            isGenerating = arr[9] as Boolean,
            generationReport = arr[10] as GenerationReportSummary?,
            editableDraftEntries = arr[11] as List<RoutineEntry>,
            statusMessage = arr[12] as String?,
            errorMessage = arr[13] as String?
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AutoRoutineUiState())

    fun setMode(mode: RoutineMode) {
        _mode.value = mode
        _error.value = null
    }

    fun selectClass(classId: Long) {
        _selClassId.value = classId
        _selSectionId.value = null
    }

    fun selectSection(sectionId: Long) {
        _selSectionId.value = sectionId
    }

    fun generateRoutine() {
        val state = uiState.value
        if (state.mode == RoutineMode.SINGLE_CLASS && state.selectedSectionId == null) {
            _error.value = "Select a Class and Section first."
            return
        }
        viewModelScope.launch {
            _isGenerating.value = true
            _error.value = null
            _status.value = null
            val context = routineRepository.buildValidationContext()
            if (context == null) {
                _error.value = "School Profile must be saved before generating routines."
                _isGenerating.value = false
                return@launch
            }
            val allExisting = routineRepository.getAllEntries()
            val outsideEntries = if (state.mode == RoutineMode.ALL_CLASSES) {
                emptyList()
            } else {
                allExisting.filter { it.sectionId != state.selectedSectionId }
            }
            val summary = autoGenerator.generate(
                mode = state.mode,
                targetSectionId = state.selectedSectionId,
                context = context,
                existingEntriesOutsideTarget = outsideEntries
            )
            _report.value = summary
            _draftEntries.value = summary.generatedEntries
            _isGenerating.value = false
        }
    }

    fun publishGeneratedRoutine(allowIncompletePublish: Boolean = false) {
        val report = _report.value ?: return
        if (!report.canPublishDirectly && !allowIncompletePublish) {
            _error.value = "Generated routine has ${report.validationResult.errors.size} error(s) or ${report.unassignedPeriods} unassigned period(s). Review and resolve them, or explicitly confirm saving as reviewed draft."
            return
        }
        viewModelScope.launch {
            routineRepository.publishGeneratedRoutine(report.copy(generatedEntries = _draftEntries.value))
            _status.value = "Routine saved and published for ${report.targetDescription}."
            _error.value = null
        }
    }

    fun updateDraftSlot(sectionId: Long, dayOfWeek: String, periodNumber: Int, newSubjectId: Long?, newTeacherId: Long?) {
        viewModelScope.launch {
            val updated = _draftEntries.value.map { entry ->
                if (entry.sectionId == sectionId && entry.dayOfWeek == dayOfWeek && entry.periodNumber == periodNumber) {
                    entry.copy(
                        subjectId = newSubjectId,
                        teacherId = newTeacherId,
                        isUnassigned = newSubjectId == null || newTeacherId == null,
                        unassignedReason = if (newSubjectId == null || newTeacherId == null) "Unassigned in review" else null,
                        isManual = true
                    )
                } else entry
            }
            _draftEntries.value = updated

            // Re-validate edited draft with central validator
            val context = routineRepository.buildValidationContext() ?: return@launch
            val currentReport = _report.value ?: return@launch
            val outside = if (currentReport.mode == RoutineMode.ALL_CLASSES) {
                emptyList()
            } else {
                routineRepository.getAllEntries().filter { it.sectionId != currentReport.generatedEntries.firstOrNull()?.sectionId }
            }
            val valRes = RoutineValidator().validateRoutine(
                entries = outside + updated,
                context = context,
                targetSectionIds = if (currentReport.mode == RoutineMode.SINGLE_CLASS) updated.map { it.sectionId }.toSet() else null
            )
            val unassigned = updated.count { it.isUnassigned }
            _report.value = currentReport.copy(
                generatedEntries = updated,
                successfulAssignments = updated.count { !it.isUnassigned },
                unassignedPeriods = unassigned,
                validationResult = valRes,
                canPublishDirectly = valRes.isValid && unassigned == 0
            )
        }
    }

    fun clearMessages() {
        _status.value = null
        _error.value = null
    }
}

data class ManualRoutineUiState(
    val workingDays: List<SchoolWorkingDay> = emptyList(),
    val classes: List<ClassEntity> = emptyList(),
    val sections: List<SectionEntity> = emptyList(),
    val periods: List<SchoolPeriod> = emptyList(),
    val allSubjects: List<SubjectEntity> = emptyList(),
    val sectionSubjects: List<SectionSubject> = emptyList(),
    val teachers: List<TeacherProfileFull> = emptyList(),
    val routineEntries: List<RoutineEntry> = emptyList(),
    val selectedDay: String = "Monday",
    val selectedClassId: Long? = null,
    val selectedSectionId: Long? = null,
    val selectedPeriodNumber: Int = 1,
    val selectedSubjectId: Long? = null,
    val selectedTeacherId: Long? = null,
    val acceptFallbackOverride: Boolean = false,
    val editingEntryId: Long? = null,
    val redErrors: List<ValidationIssue> = emptyList(),
    val warnings: List<ValidationIssue> = emptyList(),
    val statusMessage: String? = null
)

class ManualRoutineViewModel(
    private val routineRepository: RoutineRepository,
    private val validator: RoutineValidator,
    private val schoolRepository: SchoolRepository,
    private val classSectionDao: ClassSectionDao,
    private val subjectRepository: SubjectRepository,
    private val teacherRepository: TeacherRepository
) : ViewModel() {

    private val _selDay = MutableStateFlow<String?>(null)
    private val _selClassId = MutableStateFlow<Long?>(null)
    private val _selSectionId = MutableStateFlow<Long?>(null)
    private val _selPeriod = MutableStateFlow(1)
    private val _selSubjectId = MutableStateFlow<Long?>(null)
    private val _selTeacherId = MutableStateFlow<Long?>(null)
    private val _acceptFallback = MutableStateFlow(false)
    private val _editingEntryId = MutableStateFlow<Long?>(null)
    private val _validation = MutableStateFlow<ValidationResult?>(null)
    private val _status = MutableStateFlow<String?>(null)

    private val dataFlow = combine(
        schoolRepository.observeWorkingDays(),
        classSectionDao.observeClasses(),
        classSectionDao.observeAllSections(),
        schoolRepository.observePeriods(),
        subjectRepository.observeAllSubjects(),
        subjectRepository.observeSectionSubjects(),
        teacherRepository.observeAllTeacherProfiles(),
        routineRepository.observeAllEntries()
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        ManualDataBundle(
            days = (arr[0] as List<SchoolWorkingDay>).filter { it.isWorkingDay },
            classes = arr[1] as List<ClassEntity>,
            sections = arr[2] as List<SectionEntity>,
            periods = arr[3] as List<SchoolPeriod>,
            subjects = arr[4] as List<SubjectEntity>,
            sectionSubjects = arr[5] as List<SectionSubject>,
            teachers = arr[6] as List<TeacherProfileFull>,
            entries = arr[7] as List<RoutineEntry>
        )
    }

    private data class ManualDataBundle(
        val days: List<SchoolWorkingDay>,
        val classes: List<ClassEntity>,
        val sections: List<SectionEntity>,
        val periods: List<SchoolPeriod>,
        val subjects: List<SubjectEntity>,
        val sectionSubjects: List<SectionSubject>,
        val teachers: List<TeacherProfileFull>,
        val entries: List<RoutineEntry>
    )

    val uiState: StateFlow<ManualRoutineUiState> = combine(
        dataFlow,
        _selDay,
        _selClassId,
        _selSectionId,
        _selPeriod,
        _selSubjectId,
        _selTeacherId,
        _acceptFallback,
        _editingEntryId,
        _validation,
        _status
    ) { arr ->
        val data = arr[0] as ManualDataBundle
        val day = (arr[1] as String?) ?: data.days.firstOrNull()?.dayName ?: "Monday"
        val cId = (arr[2] as Long?) ?: data.classes.firstOrNull()?.id
        val matchingSecs = data.sections.filter { it.classId == cId }
        val sId = (arr[3] as Long?)?.takeIf { id -> matchingSecs.any { it.id == id } } ?: matchingSecs.firstOrNull()?.id
        val period = arr[4] as Int
        val subjId = arr[5] as Long?
        val tId = arr[6] as Long?
        val fallback = arr[7] as Boolean
        val editId = arr[8] as Long?
        val valRes = arr[9] as ValidationResult?
        val status = arr[10] as String?

        ManualRoutineUiState(
            workingDays = data.days,
            classes = data.classes,
            sections = data.sections,
            periods = data.periods,
            allSubjects = data.subjects,
            sectionSubjects = data.sectionSubjects,
            teachers = data.teachers,
            routineEntries = data.entries,
            selectedDay = day,
            selectedClassId = cId,
            selectedSectionId = sId,
            selectedPeriodNumber = period,
            selectedSubjectId = subjId,
            selectedTeacherId = tId,
            acceptFallbackOverride = fallback,
            editingEntryId = editId,
            redErrors = valRes?.errors ?: emptyList(),
            warnings = valRes?.warnings ?: emptyList(),
            statusMessage = status
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ManualRoutineUiState())

    fun selectDay(day: String) {
        _selDay.value = day
        runImmediateValidation()
    }

    fun selectClass(classId: Long) {
        _selClassId.value = classId
        _selSectionId.value = null
        _editingEntryId.value = null
        runImmediateValidation()
    }

    fun selectSection(sectionId: Long) {
        _selSectionId.value = sectionId
        _editingEntryId.value = null
        runImmediateValidation()
    }

    fun selectPeriod(periodNumber: Int) {
        _selPeriod.value = periodNumber
        val existing = uiState.value.routineEntries.firstOrNull {
            it.sectionId == uiState.value.selectedSectionId &&
                it.dayOfWeek == uiState.value.selectedDay &&
                it.periodNumber == periodNumber
        }
        if (existing != null) {
            _editingEntryId.value = existing.id
            _selSubjectId.value = existing.subjectId
            _selTeacherId.value = existing.teacherId
        } else {
            _editingEntryId.value = null
        }
        runImmediateValidation()
    }

    fun selectSubject(subjectId: Long) {
        _selSubjectId.value = subjectId
        runImmediateValidation()
    }

    fun selectTeacher(teacherId: Long) {
        _selTeacherId.value = teacherId
        runImmediateValidation()
    }

    fun setAcceptFallback(accept: Boolean) {
        _acceptFallback.value = accept
        runImmediateValidation()
    }

    fun loadEntryForEditing(entry: RoutineEntry) {
        _selDay.value = entry.dayOfWeek
        _selClassId.value = entry.classId
        _selSectionId.value = entry.sectionId
        _selPeriod.value = entry.periodNumber
        _selSubjectId.value = entry.subjectId
        _selTeacherId.value = entry.teacherId
        _editingEntryId.value = entry.id
        _acceptFallback.value = entry.isFallbackAssignment
        runImmediateValidation()
    }

    private fun runImmediateValidation() {
        val state = uiState.value
        val cId = state.selectedClassId ?: return
        val sId = state.selectedSectionId ?: return
        if (state.selectedSubjectId == null && state.selectedTeacherId == null) {
            _validation.value = null
            return
        }
        viewModelScope.launch {
            val ctx = routineRepository.buildValidationContext() ?: return@launch
            val candidate = RoutineEntry(
                id = state.editingEntryId ?: 0L,
                classId = cId,
                sectionId = sId,
                dayOfWeek = state.selectedDay,
                periodNumber = state.selectedPeriodNumber,
                subjectId = state.selectedSubjectId,
                teacherId = state.selectedTeacherId,
                isFallbackAssignment = state.acceptFallbackOverride,
                isManual = true
            )
            _validation.value = validator.validateManualEntry(
                candidate = candidate,
                existingEntries = state.routineEntries,
                context = ctx,
                editingEntryId = state.editingEntryId,
                allowFallbackWithExplicitAcceptance = state.acceptFallbackOverride
            )
        }
    }

    fun saveOrUpdateEntry() {
        val state = uiState.value
        val cId = state.selectedClassId ?: return
        val sId = state.selectedSectionId ?: return

        viewModelScope.launch {
            val ctx = routineRepository.buildValidationContext() ?: return@launch
            val candidate = RoutineEntry(
                id = state.editingEntryId ?: 0L,
                classId = cId,
                sectionId = sId,
                dayOfWeek = state.selectedDay,
                periodNumber = state.selectedPeriodNumber,
                subjectId = state.selectedSubjectId,
                teacherId = state.selectedTeacherId,
                isFallbackAssignment = state.acceptFallbackOverride,
                fallbackReason = if (state.acceptFallbackOverride) "Explicitly approved by School Admin" else null,
                isManual = true
            )
            val result = validator.validateManualEntry(
                candidate = candidate,
                existingEntries = state.routineEntries,
                context = ctx,
                editingEntryId = state.editingEntryId,
                allowFallbackWithExplicitAcceptance = state.acceptFallbackOverride
            )
            _validation.value = result
            if (!result.isValid) {
                _status.value = null
                return@launch
            }
            routineRepository.saveOrUpdateManualEntry(candidate)
            _editingEntryId.value = null
            _status.value = "Saved ${state.selectedDay} Period ${state.selectedPeriodNumber} successfully."
        }
    }

    fun deleteCurrentEntry() {
        val entryId = uiState.value.editingEntryId ?: return
        viewModelScope.launch {
            routineRepository.deleteRoutineEntry(entryId)
            _editingEntryId.value = null
            _selSubjectId.value = null
            _selTeacherId.value = null
            _validation.value = null
            _status.value = "Routine entry deleted."
        }
    }

    fun clearStatus() {
        _status.value = null
    }
}
