package com.pbschool.routine.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pbschool.routine.backup.BackupManager
import com.pbschool.routine.database.*
import com.pbschool.routine.model.PdfReportType
import com.pbschool.routine.model.TeacherProfileFull
import com.pbschool.routine.pdf.PdfPrintAndSaveHelper
import com.pbschool.routine.pdf.RoutinePdfGenerator
import com.pbschool.routine.repository.*
import com.pbschool.routine.utils.TimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class PrintSaveUiState(
    val selectedType: PdfReportType = PdfReportType.FULL_SCHOOL,
    val classes: List<ClassEntity> = emptyList(),
    val sections: List<SectionEntity> = emptyList(),
    val teachers: List<TeacherProfileFull> = emptyList(),
    val workingDays: List<SchoolWorkingDay> = emptyList(),
    val selectedClassId: Long? = null,
    val selectedSectionId: Long? = null,
    val selectedTeacherId: Long? = null,
    val selectedDayName: String = TimeUtils.currentDayFullName(),
    val lastGeneratedPdf: File? = null,
    val isBusy: Boolean = false,
    val statusMessage: String? = null
)

class PrintSaveViewModel(
    private val schoolRepository: SchoolRepository,
    private val classSectionDao: ClassSectionDao,
    private val subjectRepository: SubjectRepository,
    private val teacherRepository: TeacherRepository,
    private val routineRepository: RoutineRepository,
    private val pdfGenerator: RoutinePdfGenerator
) : ViewModel() {

    private val _type = MutableStateFlow(PdfReportType.FULL_SCHOOL)
    private val _selClass = MutableStateFlow<Long?>(null)
    private val _selSection = MutableStateFlow<Long?>(null)
    private val _selTeacher = MutableStateFlow<Long?>(null)
    private val _selDay = MutableStateFlow(TimeUtils.currentDayFullName())
    private val _pdfFile = MutableStateFlow<File?>(null)
    private val _busy = MutableStateFlow(false)
    private val _status = MutableStateFlow<String?>(null)

    val uiState: StateFlow<PrintSaveUiState> = combine(
        classSectionDao.observeClasses(),
        classSectionDao.observeAllSections(),
        teacherRepository.observeAllTeacherProfiles(),
        schoolRepository.observeWorkingDays(),
        _type,
        _selClass,
        _selSection,
        _selTeacher,
        _selDay,
        _pdfFile,
        _busy,
        _status
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val classes = arr[0] as List<ClassEntity>
        @Suppress("UNCHECKED_CAST")
        val sections = arr[1] as List<SectionEntity>
        @Suppress("UNCHECKED_CAST")
        val teachers = arr[2] as List<TeacherProfileFull>
        @Suppress("UNCHECKED_CAST")
        val days = (arr[3] as List<SchoolWorkingDay>).filter { it.isWorkingDay }

        val cId = (arr[5] as Long?) ?: classes.firstOrNull()?.id
        val matchingSecs = sections.filter { it.classId == cId }
        val sId = (arr[6] as Long?)?.takeIf { id -> matchingSecs.any { it.id == id } } ?: matchingSecs.firstOrNull()?.id
        val tId = (arr[7] as Long?) ?: teachers.firstOrNull()?.teacher?.id

        PrintSaveUiState(
            selectedType = arr[4] as PdfReportType,
            classes = classes,
            sections = sections,
            teachers = teachers,
            workingDays = days,
            selectedClassId = cId,
            selectedSectionId = sId,
            selectedTeacherId = tId,
            selectedDayName = arr[8] as String,
            lastGeneratedPdf = arr[9] as File?,
            isBusy = arr[10] as Boolean,
            statusMessage = arr[11] as String?
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PrintSaveUiState())

    fun selectType(type: PdfReportType) { _type.value = type }
    fun selectClass(id: Long) { _selClass.value = id; _selSection.value = null }
    fun selectSection(id: Long) { _selSection.value = id }
    fun selectTeacher(id: Long) { _selTeacher.value = id }
    fun selectDay(day: String) { _selDay.value = day }

    fun generateAndDo(onGenerated: (File) -> Unit) {
        val state = uiState.value
        viewModelScope.launch {
            _busy.value = true
            val profile = schoolRepository.getProfile()
            if (profile == null) {
                _status.value = "Please save School Profile first."
                _busy.value = false
                return@launch
            }
            val data = RoutinePdfGenerator.PdfInputData(
                reportType = state.selectedType,
                profile = profile,
                workingDays = schoolRepository.getWorkingDays(),
                periods = schoolRepository.getPeriods(),
                schoolBreak = schoolRepository.getBreak(),
                classes = classSectionDao.getClasses(),
                sections = classSectionDao.getAllSections(),
                subjects = subjectRepository.getAllSubjects(),
                teachers = teacherRepository.getAllTeacherProfiles().map { it.teacher },
                entries = routineRepository.getAllEntries(),
                selectedClassId = state.selectedClassId,
                selectedSectionId = state.selectedSectionId,
                selectedTeacherId = state.selectedTeacherId,
                selectedDayName = state.selectedDayName
            )
            val file = withContext(Dispatchers.IO) {
                pdfGenerator.generatePdfToCache(data)
            }
            _pdfFile.value = file
            _busy.value = false
            onGenerated(file)
        }
    }

    fun saveLastPdfToUri(context: Context, uri: Uri) {
        val file = _pdfFile.value ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { PdfPrintAndSaveHelper.copyPdfToUri(context, file, uri) }
            _status.value = if (res.isSuccess) "PDF saved successfully to selected storage." else "Failed to save PDF: ${res.exceptionOrNull()?.message}"
        }
    }

    fun sharePdf(context: Context, file: File) {
        PdfPrintAndSaveHelper.sharePdf(context, file, uiState.value.selectedType.label)
        _status.value = "Opened Android Share for ${file.name}."
    }

    fun printPdf(context: Context, file: File) {
        PdfPrintAndSaveHelper.printPdf(context, file, "PB School Routine - ${uiState.value.selectedType.label}")
    }

    fun clearStatus() { _status.value = null }
}

data class BackupUiState(
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false
)

class BackupViewModel(private val backupManager: BackupManager) : ViewModel() {
    private val _state = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _state.asStateFlow()

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            _state.value = BackupUiState(isBusy = true)
            val res = backupManager.exportBackupToUri(uri)
            _state.value = BackupUiState(
                isBusy = false,
                statusMessage = res.getOrElse { it.message ?: "Backup export failed." },
                isError = res.isFailure
            )
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            _state.value = BackupUiState(isBusy = true)
            val res = backupManager.restoreBackupFromUri(uri)
            _state.value = BackupUiState(
                isBusy = false,
                statusMessage = res.getOrElse { it.message ?: "Backup restore failed." },
                isError = res.isFailure
            )
        }
    }

    fun clearStatus() {
        _state.update { it.copy(statusMessage = null) }
    }
}
