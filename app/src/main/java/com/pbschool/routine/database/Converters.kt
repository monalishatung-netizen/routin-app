package com.pbschool.routine.database

import androidx.room.TypeConverter
import com.pbschool.routine.model.*

class Converters {
    @TypeConverter fun fromHeadDesignation(v: HeadDesignation): String = v.name
    @TypeConverter fun toHeadDesignation(v: String): HeadDesignation = HeadDesignation.valueOf(v)

    @TypeConverter fun fromTeacherStream(v: TeacherStream): String = v.name
    @TypeConverter fun toTeacherStream(v: String): TeacherStream = TeacherStream.valueOf(v)

    @TypeConverter fun fromTeacherRoleType(v: TeacherRoleType): String = v.name
    @TypeConverter fun toTeacherRoleType(v: String): TeacherRoleType = TeacherRoleType.valueOf(v)

    @TypeConverter fun fromAppointmentGroup(v: AppointmentGroup): String = v.name
    @TypeConverter fun toAppointmentGroup(v: String): AppointmentGroup = AppointmentGroup.valueOf(v)

    @TypeConverter fun fromPartTimeMode(v: PartTimeScheduleMode): String = v.name
    @TypeConverter fun toPartTimeMode(v: String): PartTimeScheduleMode = PartTimeScheduleMode.valueOf(v)

    @TypeConverter fun fromSubjectCategory(v: SubjectCategory): String = v.name
    @TypeConverter fun toSubjectCategory(v: String): SubjectCategory = SubjectCategory.valueOf(v)

    @TypeConverter fun fromRoutineMode(v: RoutineMode): String = v.name
    @TypeConverter fun toRoutineMode(v: String): RoutineMode = RoutineMode.valueOf(v)

    @TypeConverter fun fromRoutineStatus(v: RoutineStatus): String = v.name
    @TypeConverter fun toRoutineStatus(v: String): RoutineStatus = RoutineStatus.valueOf(v)

    @TypeConverter fun fromNotificationType(v: NotificationType): String = v.name
    @TypeConverter fun toNotificationType(v: String): NotificationType = NotificationType.valueOf(v)

    @TypeConverter fun fromNotificationStatus(v: NotificationStatus): String = v.name
    @TypeConverter fun toNotificationStatus(v: String): NotificationStatus = NotificationStatus.valueOf(v)
}
