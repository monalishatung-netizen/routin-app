package com.pbschool.routine.database

import androidx.room.*
import com.pbschool.routine.model.*

@Entity(tableName = "admin_account")
data class AdminAccount(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val username: String,
    val passwordHash: String,
    val passwordSalt: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "school_profile")
data class SchoolProfile(
    @PrimaryKey val id: Long = 1L,
    val schoolName: String,
    val headDesignation: HeadDesignation,
    val headName: String,
    val totalClasses: Int,
    val totalTeachers: Int,
    val openTime: String,
    val closeTime: String,
    val periodsPerDay: Int,
    val requireSportsWeeklyForVToX: Boolean = true,
    val requireComputerWeeklyForVToX: Boolean = true,
    val requireDrawingWeeklyForVToX: Boolean = true,
    val isSetupComplete: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "school_working_days",
    indices = [Index(value = ["dayNumber"], unique = true)]
)
data class SchoolWorkingDay(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayNumber: Int,
    val dayName: String,
    val isWorkingDay: Boolean
)

@Entity(
    tableName = "school_periods",
    indices = [Index(value = ["periodNumber"], unique = true)]
)
data class SchoolPeriod(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val periodNumber: Int,
    val startTime: String,
    val endTime: String
)

@Entity(tableName = "school_breaks")
data class SchoolBreak(
    @PrimaryKey val id: Long = 1L,
    val breakName: String = "Tiffin Break",
    val startTime: String,
    val endTime: String,
    val afterPeriodNumber: Int
)

@Entity(
    tableName = "classes",
    indices = [Index(value = ["displayOrder"])]
)
data class ClassEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val className: String,
    val displayOrder: Int,
    val numericLevel: Int? = null
)

@Entity(
    tableName = "sections",
    foreignKeys = [
        ForeignKey(
            entity = ClassEntity::class,
            parentColumns = ["id"],
            childColumns = ["classId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["classId"]), Index(value = ["classId", "sectionName"], unique = true)]
)
data class SectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val classId: Long,
    val sectionName: String
)

@Entity(
    tableName = "teachers",
    indices = [Index(value = ["name"])]
)
data class TeacherEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val whatsappMobile: String,
    val stream: TeacherStream,
    val cardColorIndex: Int = 0,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "teacher_roles",
    foreignKeys = [
        ForeignKey(
            entity = TeacherEntity::class,
            parentColumns = ["id"],
            childColumns = ["teacherId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["teacherId"], unique = true)]
)
data class TeacherRole(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val teacherId: Long,
    val roleType: TeacherRoleType
)

@Entity(
    tableName = "teacher_availability",
    foreignKeys = [
        ForeignKey(
            entity = TeacherEntity::class,
            parentColumns = ["id"],
            childColumns = ["teacherId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["teacherId"], unique = true)]
)
data class TeacherAvailability(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val teacherId: Long,
    // Comma-separated DayNames e.g. "Monday,Tuesday,Wednesday,Thursday,Friday,Saturday"
    val availableDaysCsv: String,
    val attendsAllSchoolDays: Boolean = true,
    val partTimeScheduleMode: PartTimeScheduleMode = PartTimeScheduleMode.ANY_SUITABLE_CLASS,
    val fixedClassId: Long? = null,
    val fixedSectionId: Long? = null,
    // HT/TIC teaching preferences
    val headWantsToTeach: Boolean = false,
    val headPreferredClassIdsCsv: String = "",
    val headMaxPeriodsPerDay: Int = 2,
    val headMaxPeriodsPerWeek: Int = 10
)

@Entity(
    tableName = "teacher_appointments",
    foreignKeys = [
        ForeignKey(
            entity = TeacherEntity::class,
            parentColumns = ["id"],
            childColumns = ["teacherId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["teacherId"], unique = true)]
)
data class TeacherAppointment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val teacherId: Long,
    val appointmentGroup: AppointmentGroup
)

@Entity(
    tableName = "subjects",
    indices = [Index(value = ["name"], unique = true)]
)
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val code: String,
    val category: SubjectCategory,
    val isImportantBeforeTiffin: Boolean = false,
    val isDefaultCatalog: Boolean = false
)

@Entity(
    tableName = "teacher_subjects",
    primaryKeys = ["teacherId", "subjectId"],
    foreignKeys = [
        ForeignKey(
            entity = TeacherEntity::class,
            parentColumns = ["id"],
            childColumns = ["teacherId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["teacherId"]), Index(value = ["subjectId"])]
)
data class TeacherSubject(
    val teacherId: Long,
    val subjectId: Long
)

@Entity(
    tableName = "class_teacher_assignments",
    foreignKeys = [
        ForeignKey(
            entity = TeacherEntity::class,
            parentColumns = ["id"],
            childColumns = ["teacherId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ClassEntity::class,
            parentColumns = ["id"],
            childColumns = ["classId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sectionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["teacherId"], unique = true),
        Index(value = ["sectionId"], unique = true),
        Index(value = ["classId"])
    ]
)
data class ClassTeacherAssignment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val teacherId: Long,
    val classId: Long,
    val sectionId: Long
)

@Entity(
    tableName = "section_subjects",
    primaryKeys = ["sectionId", "subjectId"],
    foreignKeys = [
        ForeignKey(
            entity = SectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sectionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sectionId"]), Index(value = ["subjectId"])]
)
data class SectionSubject(
    val sectionId: Long,
    val subjectId: Long,
    val periodsPerWeek: Int = 4,
    val preferBeforeTiffin: Boolean = false
)

@Entity(
    tableName = "routine_entries",
    foreignKeys = [
        ForeignKey(
            entity = ClassEntity::class,
            parentColumns = ["id"],
            childColumns = ["classId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sectionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subjectId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = TeacherEntity::class,
            parentColumns = ["id"],
            childColumns = ["teacherId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["sectionId", "dayOfWeek", "periodNumber"], unique = true),
        Index(value = ["teacherId", "dayOfWeek", "periodNumber"]),
        Index(value = ["classId"]),
        Index(value = ["subjectId"])
    ]
)
data class RoutineEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val classId: Long,
    val sectionId: Long,
    val dayOfWeek: String,
    val periodNumber: Int,
    val subjectId: Long?,
    val teacherId: Long?,
    val isFallbackAssignment: Boolean = false,
    val fallbackReason: String? = null,
    val isUnassigned: Boolean = false,
    val unassignedReason: String? = null,
    val isManual: Boolean = false,
    val status: RoutineStatus = RoutineStatus.PUBLISHED,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "routine_generation_reports")
data class RoutineGenerationReport(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val mode: RoutineMode,
    val targetDescription: String,
    val totalSlots: Int,
    val successfulAssignments: Int,
    val fallbackAssignments: Int,
    val unassignedPeriods: Int,
    val conflictCount: Int,
    val isValid: Boolean,
    val reportJson: String
)

@Entity(
    tableName = "teacher_attendance",
    foreignKeys = [
        ForeignKey(
            entity = TeacherEntity::class,
            parentColumns = ["id"],
            childColumns = ["teacherId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["dateIso", "teacherId"], unique = true), Index(value = ["teacherId"])]
)
data class TeacherAttendance(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val teacherId: Long,
    val isAbsent: Boolean,
    val markedAt: Long = System.currentTimeMillis(),
    val note: String = ""
)

@Entity(
    tableName = "substitute_assignments",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntry::class,
            parentColumns = ["id"],
            childColumns = ["routineEntryId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TeacherEntity::class,
            parentColumns = ["id"],
            childColumns = ["originalTeacherId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TeacherEntity::class,
            parentColumns = ["id"],
            childColumns = ["substituteTeacherId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["dateIso", "routineEntryId"], unique = true),
        Index(value = ["routineEntryId"]),
        Index(value = ["originalTeacherId"]),
        Index(value = ["substituteTeacherId"])
    ]
)
data class SubstituteAssignment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val dayOfWeek: String,
    val periodNumber: Int,
    val routineEntryId: Long,
    val classId: Long,
    val sectionId: Long,
    val subjectId: Long?,
    val originalTeacherId: Long,
    val substituteTeacherId: Long,
    val suitabilityReason: String,
    val confirmedByAdmin: Boolean = true,
    val confirmedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "whatsapp_group_settings")
data class WhatsAppGroupSettings(
    @PrimaryKey val id: Long = 1L,
    val groupName: String = "School Teachers Group",
    val groupInviteOrIdNote: String = "",
    val enableCloudApiIntegration: Boolean = false,
    val cloudApiPhoneNumberId: String = "",
    val cloudApiRecipientId: String = "",
    val sendSubstituteAlertsToGroup: Boolean = true,
    val sendDailyReportToGroup: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notification_history")
data class NotificationHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val dateIso: String,
    val notificationType: NotificationType,
    val targetGroupName: String,
    val messageBody: String,
    val status: NotificationStatus,
    val detailNote: String = ""
)

@Entity(tableName = "routine_history")
data class RoutineHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val savedAt: Long = System.currentTimeMillis(),
    val label: String,
    val totalEntries: Int,
    val snapshotJson: String
)
