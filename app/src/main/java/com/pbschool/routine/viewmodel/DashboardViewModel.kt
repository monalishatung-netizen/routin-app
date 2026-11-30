package com.pbschool.routine.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pbschool.routine.database.*
import com.pbschool.routine.model.*
import com.pbschool.routine.notification.WhatsAppNotificationManager
import com.pbschool.routine.repository.*
import com.pbschool.routine.substitute.SubstituteRanker
import com.pbschool.routine.utils.TimeUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

data class PendingSubstituteWhatsApp(
    val slot: AffectedPeriodSlot,
    val substituteTeacherName: String,
    val messageBody: String,
    val groupName: String
)

data class DashboardUiState(
    val schoolProfile: SchoolProfile? = null,
    val currentDateText: String = TimeUtils.formatDateDisplay(),
    val currentTimeText: String = TimeUtils.formatCurrentClock(),
    val todayIso: String = TimeUtils.todayIso(),
    val todayDayName: String = TimeUtils.currentDayFullName(),
    val isWorkingDayToday: Boolean = true,
    val teacherItems: List<DashboardTeacherItem> = emptyList(),
    val affectedPeriods: List<AffectedPeriodSlot> = emptyList(),
    val selectedSlotForSubstitute: AffectedPeriodSlot? = null,
    val rankedSubstitutes: List<SubstituteCandidate> = emptyList(),
    val pendingSubstituteNotification: PendingSubstituteWhatsApp? = null,
    val dailyReportPayload: DailyReportPayload? = null,
    val showDailyReportDialog: Boolean = false,
    val whatsAppSettings: WhatsAppGroupSettings? = null,
    val notificationHistory: List<NotificationHistory> = emptyList(),
    val statusMessage: String? = null
)

class DashboardViewModel(
    private val schoolRepository: SchoolRepository,
    private val teacherRepository: TeacherRepository,
    private val classSectionDao: ClassSectionDao,
    private val subjectRepository: SubjectRepository,
    private val routineRepository: RoutineRepository,
    private val attendanceSubRepository: AttendanceSubstituteRepository,
    private val substituteRanker: SubstituteRanker,
    private val whatsAppManager: WhatsAppNotificationManager
) : ViewModel() {

    private val _clockTick = MutableStateFlow(LocalTime.now())
    private val _selectedSlot = MutableStateFlow<AffectedPeriodSlot?>(null)
    private val _rankedSubstitutes = MutableStateFlow<List<SubstituteCandidate>>(emptyList())
    private val _pendingWaSub = MutableStateFlow<PendingSubstituteWhatsApp?>(null)
    private val _showDailyReport = MutableStateFlow(false)
    private val _statusMsg = MutableStateFlow<String?>(null)

    private val todayIso: String get() = TimeUtils.todayIso()
    private val todayDayName: String get() = TimeUtils.currentDayFullName()

    init {
        viewModelScope.launch {
            while (true) {
                _clockTick.value = LocalTime.now()
                delay(1000L)
            }
        }
    }

    private val coreDataFlow = combine(
        schoolRepository.observeProfile(),
        schoolRepository.observeWorkingDays(),
        schoolRepository.observePeriods(),
        schoolRepository.observeWhatsAppSettings(),
        teacherRepository.observeAllTeacherProfiles(),
        classSectionDao.observeClasses(),
        classSectionDao.observeAllSections(),
        subjectRepository.observeAllSubjects(),
        routineRepository.observeAllEntries(),
        attendanceSubRepository.observeAttendanceForDate(TimeUtils.todayIso()),
        attendanceSubRepository.observeSubstitutesForDate(TimeUtils.todayIso()),
        attendanceSubRepository.observeNotificationHistory()
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        CoreBundle(
            profile = arr[0] as SchoolProfile?,
            workingDays = arr[1] as List<SchoolWorkingDay>,
            periods = arr[2] as List<SchoolPeriod>,
            waSettings = arr[3] as WhatsAppGroupSettings?,
            teachers = arr[4] as List<TeacherProfileFull>,
            classes = arr[5] as List<ClassEntity>,
            sections = arr[6] as List<SectionEntity>,
            subjects = arr[7] as List<SubjectEntity>,
            entries = arr[8] as List<RoutineEntry>,
            attendance = arr[9] as List<TeacherAttendance>,
            substitutes = arr[10] as List<SubstituteAssignment>,
            history = arr[11] as List<NotificationHistory>
        )
    }

    private data class CoreBundle(
        val profile: SchoolProfile?,
        val workingDays: List<SchoolWorkingDay>,
        val periods: List<SchoolPeriod>,
        val waSettings: WhatsAppGroupSettings?,
        val teachers: List<TeacherProfileFull>,
        val classes: List<ClassEntity>,
        val sections: List<SectionEntity>,
        val subjects: List<SubjectEntity>,
        val entries: List<RoutineEntry>,
        val attendance: List<TeacherAttendance>,
        val substitutes: List<SubstituteAssignment>,
        val history: List<NotificationHistory>
    )

    val uiState: StateFlow<DashboardUiState> = combine(
        coreDataFlow,
        _clockTick,
        _selectedSlot,
        _rankedSubstitutes,
        _pendingWaSub,
        _showDailyReport,
        _statusMsg
    ) { arr ->
        val core = arr[0] as CoreBundle
        val time = arr[1] as LocalTime
        val selectedSlot = arr[2] as AffectedPeriodSlot?
        @Suppress("UNCHECKED_CAST")
        val ranked = arr[3] as List<SubstituteCandidate>
        val pendingWa = arr[4] as PendingSubstituteWhatsApp?
        val showReport = arr[5] as Boolean
        val statusMsg = arr[6] as String?

        val dayName = todayDayName
        val dateIso = todayIso
        val isWorking = core.workingDays.firstOrNull { it.dayName.equals(dayName, ignoreCase = true) }?.isWorkingDay ?: true

        val classMap = core.classes.associateBy { it.id }
        val sectionMap = core.sections.associateBy { it.id }
        val subjectMap = core.subjects.associateBy { it.id }
        val teacherMap = core.teachers.associateBy { it.teacher.id }
        val periodMap = core.periods.associateBy { it.periodNumber }
        val absentIds = core.attendance.filter { it.isAbsent }.map { it.teacherId }.toSet()
        val subByEntryId = core.substitutes.associateBy { it.routineEntryId }

        val todayEntries = core.entries.filter { it.dayOfWeek.equals(dayName, ignoreCase = true) }

        val affectedSlots = todayEntries
            .filter { it.teacherId != null && absentIds.contains(it.teacherId) && !it.isUnassigned }
            .sortedBy { it.periodNumber }
            .map { entry ->
                val p = periodMap[entry.periodNumber]
                val pTime = if (p != null) "${TimeUtils.format24To12(p.startTime)} - ${TimeUtils.format24To12(p.endTime)}" else "Period ${entry.periodNumber}"
                val sub = subByEntryId[entry.id]
                val subTeacherName = sub?.let { teacherMap[it.substituteTeacherId]?.teacher?.name }
                AffectedPeriodSlot(
                    routineEntryId = entry.id,
                    dateIso = dateIso,
                    dayOfWeek = dayName,
                    periodNumber = entry.periodNumber,
                    periodTiming = pTime,
                    classId = entry.classId,
                    className = classMap[entry.classId]?.className ?: "Class",
                    sectionId = entry.sectionId,
                    sectionName = sectionMap[entry.sectionId]?.sectionName ?: "",
                    subjectId = entry.subjectId,
                    subjectName = entry.subjectId?.let { subjectMap[it]?.name } ?: "Subject",
                    originalTeacherId = entry.teacherId!!,
                    originalTeacherName = teacherMap[entry.teacherId]?.teacher?.name ?: "Teacher",
                    substituteAssignment = sub,
                    substituteTeacherName = subTeacherName
                )
            }

        val teacherItems = core.teachers.mapIndexed { idx, tp ->
            val tid = tp.teacher.id
            val isAbsent = absentIds.contains(tid)
            val assignedToday = todayEntries.count { it.teacherId == tid && !it.isUnassigned }
            val myAffected = affectedSlots.filter { it.originalTeacherId == tid }
            DashboardTeacherItem(
                teacher = tp.teacher,
                roleType = tp.role?.roleType ?: TeacherRoleType.AT,
                appointmentGroup = tp.appointment?.appointmentGroup ?: AppointmentGroup.NORMAL_SECTION,
                cardColorIndex = if (tp.teacher.cardColorIndex >= 0) tp.teacher.cardColorIndex else idx,
                isAbsentToday = isAbsent,
                assignedPeriodCountToday = assignedToday,
                affectedSlots = myAffected
            )
        }

        val reportPayload = core.profile?.let { prof ->
            whatsAppManager.buildDailyReportPayload(
                profile = prof,
                dateIso = dateIso,
                dayOfWeek = dayName,
                periods = core.periods,
                classes = core.classes,
                sections = core.sections,
                subjects = core.subjects,
                teachers = core.teachers.map { it.teacher },
                dayEntries = todayEntries,
                absentTeacherIds = absentIds,
                substitutesToday = core.substitutes,
                groupName = core.waSettings?.groupName ?: "School Teachers Group"
            )
        }

        DashboardUiState(
            schoolProfile = core.profile,
            currentDateText = TimeUtils.formatDateDisplay(LocalDate.now()),
            currentTimeText = TimeUtils.formatCurrentClock(time),
            todayIso = dateIso,
            todayDayName = dayName,
            isWorkingDayToday = isWorking,
            teacherItems = teacherItems,
            affectedPeriods = affectedSlots,
            selectedSlotForSubstitute = selectedSlot,
            rankedSubstitutes = ranked,
            pendingSubstituteNotification = pendingWa,
            dailyReportPayload = reportPayload,
            showDailyReportDialog = showReport,
            whatsAppSettings = core.waSettings,
            notificationHistory = core.history,
            statusMessage = statusMsg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    fun toggleTeacherAbsent(teacherId: Long, markAbsent: Boolean) {
        viewModelScope.launch {
            attendanceSubRepository.toggleTeacherAbsent(todayIso, teacherId, markAbsent)
        }
    }

    fun openSubstitutePicker(slot: AffectedPeriodSlot) {
        viewModelScope.launch {
            val bundle = coreDataFlow.first()
            val absentIds = bundle.attendance.filter { it.isAbsent }.map { it.teacherId }.toSet()
            val targetClass = bundle.classes.firstOrNull { it.id == slot.classId }
            val targetSubject = slot.subjectId?.let { sid -> bundle.subjects.firstOrNull { it.id == sid } }
            val todayEntries = bundle.entries.filter { it.dayOfWeek.equals(slot.dayOfWeek, ignoreCase = true) }

            val ranked = substituteRanker.rankSubstitutesForSlot(
                affectedSlot = slot,
                targetClass = targetClass,
                targetSubject = targetSubject,
                allTeachers = bundle.teachers,
                absentTeacherIdsToday = absentIds,
                dayRoutineEntries = todayEntries,
                confirmedSubstitutesToday = bundle.substitutes,
                allWeekRoutineEntries = bundle.entries
            )
            _selectedSlot.value = slot
            _rankedSubstitutes.value = ranked
        }
    }

    fun dismissSubstitutePicker() {
        _selectedSlot.value = null
        _rankedSubstitutes.value = emptyList()
    }

    /**
     * Admin explicitly confirms the substitute assignment.
     * Never auto-confirmed! After saving, prepares the Teacher WhatsApp Group message for admin confirmation.
     */
    fun confirmSubstitute(candidate: SubstituteCandidate) {
        val slot = _selectedSlot.value ?: return
        viewModelScope.launch {
            attendanceSubRepository.confirmSubstituteAssignment(
                SubstituteAssignment(
                    dateIso = slot.dateIso,
                    dayOfWeek = slot.dayOfWeek,
                    periodNumber = slot.periodNumber,
                    routineEntryId = slot.routineEntryId,
                    classId = slot.classId,
                    sectionId = slot.sectionId,
                    subjectId = slot.subjectId,
                    originalTeacherId = slot.originalTeacherId,
                    substituteTeacherId = candidate.teacherId,
                    suitabilityReason = candidate.suitabilityReason
                )
            )
            _selectedSlot.value = null
            _rankedSubstitutes.value = emptyList()

            val state = uiState.value
            val schoolName = state.schoolProfile?.schoolName ?: "School"
            val groupName = state.whatsAppSettings?.groupName ?: "School Teachers Group"
            if (state.whatsAppSettings?.sendSubstituteAlertsToGroup != false) {
                val msg = whatsAppManager.formatSubstituteGroupMessage(
                    schoolName = schoolName,
                    groupName = groupName,
                    slot = slot,
                    substituteTeacherName = candidate.teacherName
                )
                _pendingWaSub.value = PendingSubstituteWhatsApp(
                    slot = slot,
                    substituteTeacherName = candidate.teacherName,
                    messageBody = msg,
                    groupName = groupName
                )
            } else {
                _statusMsg.value = "Substitute confirmed: ${candidate.teacherName} for ${slot.className}-${slot.sectionName} Period ${slot.periodNumber}."
            }
        }
    }

    fun sendPendingSubstituteWhatsApp(cloudApiToken: String = "") {
        val pending = _pendingWaSub.value ?: return
        val waSettings = uiState.value.whatsAppSettings
        viewModelScope.launch {
            val (status, detail) = if (waSettings?.enableCloudApiIntegration == true && cloudApiToken.isNotBlank()) {
                whatsAppManager.sendViaOfficialCloudApi(waSettings, cloudApiToken, pending.messageBody)
            } else {
                whatsAppManager.launchWhatsAppGroupShare(pending.messageBody)
            }
            attendanceSubRepository.logNotification(
                dateIso = pending.slot.dateIso,
                type = NotificationType.SUBSTITUTE_ASSIGNMENT,
                targetGroupName = pending.groupName,
                messageBody = pending.messageBody,
                status = status,
                detailNote = detail
            )
            _pendingWaSub.value = null
            _statusMsg.value = detail
        }
    }

    fun dismissPendingSubstituteWhatsApp() {
        val pending = _pendingWaSub.value
        _pendingWaSub.value = null
        if (pending != null) {
            viewModelScope.launch {
                attendanceSubRepository.logNotification(
                    dateIso = pending.slot.dateIso,
                    type = NotificationType.SUBSTITUTE_ASSIGNMENT,
                    targetGroupName = pending.groupName,
                    messageBody = pending.messageBody,
                    status = NotificationStatus.CANCELLED,
                    detailNote = "Substitute confirmed; group message deferred by Admin."
                )
            }
        }
    }

    fun openDailyReportDialog() {
        _showDailyReport.value = true
    }

    fun dismissDailyReportDialog() {
        _showDailyReport.value = false
    }

    fun sendDailyReportToWhatsAppGroup(cloudApiToken: String = "") {
        val payload = uiState.value.dailyReportPayload ?: return
        val waSettings = uiState.value.whatsAppSettings
        val groupName = waSettings?.groupName ?: "School Teachers Group"
        viewModelScope.launch {
            val (status, detail) = if (waSettings?.enableCloudApiIntegration == true && cloudApiToken.isNotBlank()) {
                whatsAppManager.sendViaOfficialCloudApi(waSettings, cloudApiToken, payload.formattedWhatsAppText)
            } else {
                whatsAppManager.launchWhatsAppGroupShare(payload.formattedWhatsAppText)
            }
            attendanceSubRepository.logNotification(
                dateIso = payload.dateIso,
                type = NotificationType.DAILY_REPORT,
                targetGroupName = groupName,
                messageBody = payload.formattedWhatsAppText,
                status = status,
                detailNote = detail
            )
            _showDailyReport.value = false
            _statusMsg.value = detail
        }
    }

    fun clearStatusMessage() {
        _statusMsg.value = null
    }
}
