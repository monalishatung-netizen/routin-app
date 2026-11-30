package com.pbschool.routine.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pbschool.routine.database.*
import com.pbschool.routine.model.*
import com.pbschool.routine.repository.SchoolRepository
import com.pbschool.routine.repository.SubjectRepository
import com.pbschool.routine.repository.TeacherRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class TeacherEditorState(
    val editingTeacherId: Long? = null,
    val name: String = "",
    val whatsappMobile: String = "",
    val stream: TeacherStream = TeacherStream.ARTS,
    val roleType: TeacherRoleType = TeacherRoleType.AT,
    val appointmentGroup: AppointmentGroup = AppointmentGroup.NORMAL_SECTION,
    val classTeacherClassId: Long? = null,
    val classTeacherSectionId: Long? = null,
    val selectedSubjectIds: Set<Long> = emptySet(),
    // Part-timer rules
    val attendsAllSchoolDays: Boolean = true,
    val availableDays: Set<String> = emptySet(),
    val partTimeScheduleMode: PartTimeScheduleMode = PartTimeScheduleMode.ANY_SUITABLE_CLASS,
    val fixedClassId: Long? = null,
    val fixedSectionId: Long? = null,
    // HT/TIC rules
    val headWantsToTeach: Boolean = false,
    val headPreferredClassIds: Set<Long> = emptySet(),
    val headMaxPeriodsPerDayText: String = "2",
    val headMaxPeriodsPerWeekText: String = "10",
    val cardColorIndex: Int = 0,
    val errorMessage: String? = null
)

data class TeacherInfoUiState(
    val teachers: List<TeacherProfileFull> = emptyList(),
    val classes: List<ClassEntity> = emptyList(),
    val sections: List<SectionEntity> = emptyList(),
    val subjects: List<SubjectEntity> = emptyList(),
    val schoolWorkingDays: List<SchoolWorkingDay> = emptyList(),
    val isEditorOpen: Boolean = false,
    val editor: TeacherEditorState = TeacherEditorState()
)

class TeacherViewModel(
    private val teacherRepository: TeacherRepository,
    private val classSectionDao: ClassSectionDao,
    private val subjectRepository: SubjectRepository,
    private val schoolRepository: SchoolRepository
) : ViewModel() {

    private val _isEditorOpen = MutableStateFlow(false)
    private val _editor = MutableStateFlow(TeacherEditorState())

    val uiState: StateFlow<TeacherInfoUiState> = combine(
        teacherRepository.observeAllTeacherProfiles(),
        classSectionDao.observeClasses(),
        classSectionDao.observeAllSections(),
        subjectRepository.observeAllSubjects(),
        schoolRepository.observeWorkingDays(),
        _isEditorOpen,
        _editor
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        TeacherInfoUiState(
            teachers = arr[0] as List<TeacherProfileFull>,
            classes = arr[1] as List<ClassEntity>,
            sections = arr[2] as List<SectionEntity>,
            subjects = arr[3] as List<SubjectEntity>,
            schoolWorkingDays = (arr[4] as List<SchoolWorkingDay>).filter { it.isWorkingDay },
            isEditorOpen = arr[5] as Boolean,
            editor = arr[6] as TeacherEditorState
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TeacherInfoUiState())

    fun openAddTeacher() {
        val workingDayNames = uiState.value.schoolWorkingDays.map { it.dayName }.toSet()
        val nextColor = uiState.value.teachers.size % 8
        _editor.value = TeacherEditorState(
            availableDays = workingDayNames,
            cardColorIndex = nextColor
        )
        _isEditorOpen.value = true
    }

    fun openEditTeacher(profile: TeacherProfileFull) {
        val workingDayNames = uiState.value.schoolWorkingDays.map { it.dayName }.toSet()
        val avail = profile.availability
        val availDays = avail?.availableDaysCsv?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.toSet()
            ?: workingDayNames
        val prefClasses = avail?.headPreferredClassIdsCsv?.split(",")?.mapNotNull { it.trim().toLongOrNull() }?.toSet()
            ?: emptySet()

        _editor.value = TeacherEditorState(
            editingTeacherId = profile.teacher.id,
            name = profile.teacher.name,
            whatsappMobile = profile.teacher.whatsappMobile,
            stream = profile.teacher.stream,
            roleType = profile.role?.roleType ?: TeacherRoleType.AT,
            appointmentGroup = profile.appointment?.appointmentGroup ?: AppointmentGroup.NORMAL_SECTION,
            classTeacherClassId = profile.classTeacherAssignment?.classId,
            classTeacherSectionId = profile.classTeacherAssignment?.sectionId,
            selectedSubjectIds = profile.appointedSubjectIds.toSet(),
            attendsAllSchoolDays = avail?.attendsAllSchoolDays ?: true,
            availableDays = availDays,
            partTimeScheduleMode = avail?.partTimeScheduleMode ?: PartTimeScheduleMode.ANY_SUITABLE_CLASS,
            fixedClassId = avail?.fixedClassId,
            fixedSectionId = avail?.fixedSectionId,
            headWantsToTeach = avail?.headWantsToTeach ?: false,
            headPreferredClassIds = prefClasses,
            headMaxPeriodsPerDayText = (avail?.headMaxPeriodsPerDay ?: 2).toString(),
            headMaxPeriodsPerWeekText = (avail?.headMaxPeriodsPerWeek ?: 10).toString(),
            cardColorIndex = profile.teacher.cardColorIndex
        )
        _isEditorOpen.value = true
    }

    fun closeEditor() {
        _isEditorOpen.value = false
    }

    fun updateEditor(transform: (TeacherEditorState) -> TeacherEditorState) {
        _editor.update { transform(it).copy(errorMessage = null) }
    }

    fun saveTeacher() {
        val ed = _editor.value
        if (ed.name.isBlank()) {
            _editor.update { it.copy(errorMessage = "Teacher Name is required.") }
            return
        }
        val cleanPhone = ed.whatsappMobile.trim()
        if (cleanPhone.isBlank()) {
            _editor.update { it.copy(errorMessage = "WhatsApp Mobile Number is required.") }
            return
        }
        val requiresSubjects = when (ed.roleType) {
            TeacherRoleType.HT, TeacherRoleType.TIC -> ed.headWantsToTeach
            else -> true
        }
        if (requiresSubjects && ed.selectedSubjectIds.isEmpty()) {
            _editor.update { it.copy(errorMessage = "Select at least one Appointment Subject for this teacher.") }
            return
        }
        val workingDays = uiState.value.schoolWorkingDays.map { it.dayName }.toSet()
        val effectiveDays = if (ed.roleType == TeacherRoleType.PART_TIMER && !ed.attendsAllSchoolDays) {
            ed.availableDays.ifEmpty {
                _editor.update { it.copy(errorMessage = "Select at least one available school day for the part-time teacher.") }
                return
            }
        } else if (ed.roleType == TeacherRoleType.HT || ed.roleType == TeacherRoleType.TIC) {
            ed.availableDays.ifEmpty { workingDays }
        } else {
            workingDays
        }

        viewModelScope.launch {
            teacherRepository.saveTeacherProfile(
                teacher = TeacherEntity(
                    id = ed.editingTeacherId ?: 0L,
                    name = ed.name.trim(),
                    whatsappMobile = cleanPhone,
                    stream = ed.stream,
                    cardColorIndex = ed.cardColorIndex,
                    isActive = true
                ),
                roleType = ed.roleType,
                appointmentGroup = ed.appointmentGroup,
                availability = TeacherAvailability(
                    teacherId = ed.editingTeacherId ?: 0L,
                    availableDaysCsv = effectiveDays.joinToString(","),
                    attendsAllSchoolDays = ed.attendsAllSchoolDays,
                    partTimeScheduleMode = ed.partTimeScheduleMode,
                    fixedClassId = if (ed.partTimeScheduleMode == PartTimeScheduleMode.FIXED_CLASS_ASSIGNMENT) ed.fixedClassId else null,
                    fixedSectionId = if (ed.partTimeScheduleMode == PartTimeScheduleMode.FIXED_CLASS_ASSIGNMENT) ed.fixedSectionId else null,
                    headWantsToTeach = ed.headWantsToTeach,
                    headPreferredClassIdsCsv = ed.headPreferredClassIds.joinToString(","),
                    headMaxPeriodsPerDay = ed.headMaxPeriodsPerDayText.toIntOrNull()?.coerceIn(1, 10) ?: 2,
                    headMaxPeriodsPerWeek = ed.headMaxPeriodsPerWeekText.toIntOrNull()?.coerceIn(1, 50) ?: 10
                ),
                appointedSubjectIds = ed.selectedSubjectIds.toList(),
                classTeacherClassId = ed.classTeacherClassId,
                classTeacherSectionId = ed.classTeacherSectionId
            )
            _isEditorOpen.value = false
        }
    }

    fun deleteTeacher(teacher: TeacherEntity) {
        viewModelScope.launch {
            teacherRepository.deleteTeacher(teacher)
        }
    }
}
