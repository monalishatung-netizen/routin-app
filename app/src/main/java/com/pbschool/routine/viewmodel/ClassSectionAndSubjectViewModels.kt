package com.pbschool.routine.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pbschool.routine.database.*
import com.pbschool.routine.model.*
import com.pbschool.routine.repository.*
import com.pbschool.routine.utils.TimeUtils
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ClassSectionUiState(
    val classes: List<ClassWithSections> = emptyList(),
    val selectedClassId: Long? = null,
    val selectedSectionId: Long? = null,
    val sectionDetail: SectionDetailFull? = null,
    val workingDays: List<SchoolWorkingDay> = emptyList(),
    val periods: List<SchoolPeriod> = emptyList(),
    val schoolBreak: SchoolBreak? = null
)

class ClassSectionViewModel(
    private val classSectionDao: ClassSectionDao,
    private val teacherRepository: TeacherRepository,
    private val subjectRepository: SubjectRepository,
    private val routineRepository: RoutineRepository,
    private val schoolRepository: SchoolRepository
) : ViewModel() {

    private val _selectedClassId = MutableStateFlow<Long?>(null)
    private val _selectedSectionId = MutableStateFlow<Long?>(null)

    private val baseFlow = combine(
        classSectionDao.observeClasses(),
        classSectionDao.observeAllSections(),
        teacherRepository.observeAllTeacherProfiles(),
        subjectRepository.observeAllSubjects(),
        subjectRepository.observeSectionSubjects(),
        routineRepository.observeAllEntries(),
        schoolRepository.observeWorkingDays(),
        schoolRepository.observePeriods(),
        schoolRepository.observeBreak()
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        ClassDataBundle(
            classes = arr[0] as List<ClassEntity>,
            sections = arr[1] as List<SectionEntity>,
            teachers = arr[2] as List<TeacherProfileFull>,
            subjects = arr[3] as List<SubjectEntity>,
            sectionSubjects = arr[4] as List<SectionSubject>,
            routineEntries = arr[5] as List<RoutineEntry>,
            workingDays = (arr[6] as List<SchoolWorkingDay>).filter { it.isWorkingDay },
            periods = arr[7] as List<SchoolPeriod>,
            schoolBreak = arr[8] as SchoolBreak?
        )
    }

    private data class ClassDataBundle(
        val classes: List<ClassEntity>,
        val sections: List<SectionEntity>,
        val teachers: List<TeacherProfileFull>,
        val subjects: List<SubjectEntity>,
        val sectionSubjects: List<SectionSubject>,
        val routineEntries: List<RoutineEntry>,
        val workingDays: List<SchoolWorkingDay>,
        val periods: List<SchoolPeriod>,
        val schoolBreak: SchoolBreak?
    )

    val uiState: StateFlow<ClassSectionUiState> = combine(
        baseFlow,
        _selectedClassId,
        _selectedSectionId
    ) { bundle, selClassId, selSecId ->
        val classList = bundle.classes.map { cls ->
            ClassWithSections(
                classEntity = cls,
                sections = bundle.sections.filter { it.classId == cls.id }
            )
        }

        val activeSec = selSecId?.let { id -> bundle.sections.firstOrNull { it.id == id } }
        val activeCls = activeSec?.let { s -> bundle.classes.firstOrNull { it.id == s.classId } }

        val detail = if (activeSec != null && activeCls != null) {
            val classTeacher = bundle.teachers.firstOrNull { it.classTeacherAssignment?.sectionId == activeSec.id }
            val subjectMap = bundle.subjects.associateBy { it.id }
            val teacherMap = bundle.teachers.associateBy { it.teacher.id }
            val periodMap = bundle.periods.associateBy { it.periodNumber }

            val secSubjects = bundle.sectionSubjects
                .filter { it.sectionId == activeSec.id }
                .mapNotNull { ss ->
                    val subj = subjectMap[ss.subjectId] ?: return@mapNotNull null
                    SubjectWithWeeklyLoad(subj, ss.periodsPerWeek, ss.preferBeforeTiffin)
                }

            val secEntries = bundle.routineEntries
                .filter { it.sectionId == activeSec.id }
                .sortedWith(compareBy({ DayName.fromFullName(it.dayOfWeek).dayNumber }, { it.periodNumber }))
                .map { entry ->
                    val p = periodMap[entry.periodNumber]
                    RoutineEntryDisplay(
                        id = entry.id,
                        dayOfWeek = entry.dayOfWeek,
                        periodNumber = entry.periodNumber,
                        startTime = p?.startTime?.let { TimeUtils.format24To12(it) } ?: "",
                        endTime = p?.endTime?.let { TimeUtils.format24To12(it) } ?: "",
                        classId = activeCls.id,
                        className = activeCls.className,
                        sectionId = activeSec.id,
                        sectionName = activeSec.sectionName,
                        subjectId = entry.subjectId,
                        subjectName = entry.subjectId?.let { subjectMap[it]?.name } ?: "Unassigned",
                        teacherId = entry.teacherId,
                        teacherName = entry.teacherId?.let { teacherMap[it]?.teacher?.name } ?: "Unassigned",
                        isFallbackAssignment = entry.isFallbackAssignment,
                        fallbackReason = entry.fallbackReason,
                        isUnassigned = entry.isUnassigned,
                        unassignedReason = entry.unassignedReason,
                        isManual = entry.isManual,
                        status = entry.status
                    )
                }

            SectionDetailFull(
                classEntity = activeCls,
                section = activeSec,
                classTeacherName = classTeacher?.teacher?.name,
                classTeacherId = classTeacher?.teacher?.id,
                subjects = secSubjects,
                routineEntries = secEntries
            )
        } else null

        ClassSectionUiState(
            classes = classList,
            selectedClassId = selClassId,
            selectedSectionId = selSecId,
            sectionDetail = detail,
            workingDays = bundle.workingDays,
            periods = bundle.periods,
            schoolBreak = bundle.schoolBreak
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ClassSectionUiState())

    fun selectClass(classId: Long?) {
        _selectedClassId.value = classId
        _selectedSectionId.value = null
    }

    fun selectSection(sectionId: Long?) {
        _selectedSectionId.value = sectionId
    }
}

data class SubjectDeletionPrompt(
    val sectionId: Long?,
    val subject: SubjectEntity,
    val affectedCount: Int
)

data class SubjectInfoUiState(
    val classes: List<ClassEntity> = emptyList(),
    val sections: List<SectionEntity> = emptyList(),
    val selectedClassId: Long? = null,
    val selectedSectionId: Long? = null,
    val allSubjects: List<SubjectEntity> = emptyList(),
    val sectionSubjects: List<SectionSubject> = emptyList(),
    val pendingDeletionPrompt: SubjectDeletionPrompt? = null,
    val statusMessage: String? = null
)

class SubjectViewModel(
    private val subjectRepository: SubjectRepository,
    private val classSectionDao: ClassSectionDao
) : ViewModel() {

    private val _selectedClassId = MutableStateFlow<Long?>(null)
    private val _selectedSectionId = MutableStateFlow<Long?>(null)
    private val _pendingDelete = MutableStateFlow<SubjectDeletionPrompt?>(null)
    private val _statusMsg = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SubjectInfoUiState> = combine(
        classSectionDao.observeClasses(),
        classSectionDao.observeAllSections(),
        subjectRepository.observeAllSubjects(),
        subjectRepository.observeSectionSubjects(),
        _selectedClassId,
        _selectedSectionId,
        _pendingDelete,
        _statusMsg
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val classes = arr[0] as List<ClassEntity>
        @Suppress("UNCHECKED_CAST")
        val sections = arr[1] as List<SectionEntity>
        @Suppress("UNCHECKED_CAST")
        val subjects = arr[2] as List<SubjectEntity>
        @Suppress("UNCHECKED_CAST")
        val secSubjects = arr[3] as List<SectionSubject>
        val selClass = (arr[4] as Long?) ?: classes.firstOrNull()?.id
        val matchingSecs = sections.filter { it.classId == selClass }
        val selSec = (arr[5] as Long?)?.takeIf { id -> matchingSecs.any { it.id == id } } ?: matchingSecs.firstOrNull()?.id

        SubjectInfoUiState(
            classes = classes,
            sections = sections,
            selectedClassId = selClass,
            selectedSectionId = selSec,
            allSubjects = subjects,
            sectionSubjects = secSubjects.filter { it.sectionId == selSec },
            pendingDeletionPrompt = arr[6] as SubjectDeletionPrompt?,
            statusMessage = arr[7] as String?
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SubjectInfoUiState())

    fun selectClass(classId: Long) {
        _selectedClassId.value = classId
        _selectedSectionId.value = null
    }

    fun selectSection(sectionId: Long) {
        _selectedSectionId.value = sectionId
    }

    fun assignSubjectsToSelectedSection(subjectIds: Set<Long>, defaultPeriodsPerWeek: Int = 4) {
        val secId = uiState.value.selectedSectionId ?: return
        viewModelScope.launch {
            val existing = uiState.value.sectionSubjects.associateBy { it.subjectId }
            val allSubMap = uiState.value.allSubjects.associateBy { it.id }
            val items = subjectIds.map { sid ->
                existing[sid] ?: SectionSubject(
                    sectionId = secId,
                    subjectId = sid,
                    periodsPerWeek = defaultPeriodsPerWeek,
                    preferBeforeTiffin = allSubMap[sid]?.isImportantBeforeTiffin == true
                )
            }
            subjectRepository.assignSubjectsToSection(secId, items)
            _statusMsg.value = "Assigned ${items.size} subject(s) to section."
        }
    }

    fun updateSectionSubjectLoad(subjectId: Long, periodsPerWeek: Int, preferBeforeTiffin: Boolean) {
        val secId = uiState.value.selectedSectionId ?: return
        viewModelScope.launch {
            subjectRepository.upsertSectionSubject(
                SectionSubject(
                    sectionId = secId,
                    subjectId = subjectId,
                    periodsPerWeek = periodsPerWeek.coerceIn(1, 20),
                    preferBeforeTiffin = preferBeforeTiffin
                )
            )
        }
    }

    fun addCustomSubject(name: String, code: String, category: SubjectCategory, preferBeforeTiffin: Boolean) {
        if (name.isBlank()) return
        viewModelScope.launch {
            subjectRepository.addCustomSubject(name, code, category, preferBeforeTiffin)
            _statusMsg.value = "Added subject '$name'."
        }
    }

    fun updateMasterSubject(subject: SubjectEntity) {
        viewModelScope.launch {
            subjectRepository.updateSubject(subject)
            _statusMsg.value = "Updated '${subject.name}' across routines & sections."
        }
    }

    fun requestRemoveSubjectFromSection(subject: SubjectEntity) {
        val secId = uiState.value.selectedSectionId ?: return
        viewModelScope.launch {
            val usedCount = subjectRepository.countRoutineUsageForSectionSubject(secId, subject.id)
            if (usedCount > 0) {
                _pendingDelete.value = SubjectDeletionPrompt(secId, subject, usedCount)
            } else {
                subjectRepository.removeSubjectFromSection(secId, subject.id, clearAffectedRoutineEntries = false)
                _statusMsg.value = "Removed '${subject.name}' from section."
            }
        }
    }

    fun requestDeleteMasterSubject(subject: SubjectEntity) {
        viewModelScope.launch {
            val usedCount = subjectRepository.countRoutineUsageForSubject(subject.id)
            if (usedCount > 0) {
                _pendingDelete.value = SubjectDeletionPrompt(null, subject, usedCount)
            } else {
                subjectRepository.deleteMasterSubject(subject, clearAffectedRoutineEntries = false)
                _statusMsg.value = "Deleted '${subject.name}'."
            }
        }
    }

    fun confirmPendingDeletion() {
        val prompt = _pendingDelete.value ?: return
        viewModelScope.launch {
            if (prompt.sectionId != null) {
                subjectRepository.removeSubjectFromSection(prompt.sectionId, prompt.subject.id, clearAffectedRoutineEntries = true)
                _statusMsg.value = "Removed '${prompt.subject.name}' and marked ${prompt.affectedCount} routine slot(s) unassigned."
            } else {
                subjectRepository.deleteMasterSubject(prompt.subject, clearAffectedRoutineEntries = true)
                _statusMsg.value = "Deleted '${prompt.subject.name}' and marked ${prompt.affectedCount} routine slot(s) unassigned."
            }
            _pendingDelete.value = null
        }
    }

    fun dismissPendingDeletion() {
        _pendingDelete.value = null
    }

    fun clearStatusMessage() {
        _statusMsg.value = null
    }
}
