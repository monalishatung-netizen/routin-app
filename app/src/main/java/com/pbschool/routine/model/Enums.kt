package com.pbschool.routine.model

enum class HeadDesignation(val label: String) {
    HT("HT"),
    TIC("TIC")
}

enum class TeacherStream(val label: String) {
    ARTS("Arts"),
    SCIENCE("Science"),
    COMMERCE("Commerce")
}

/**
 * Exact 5 Teacher Role options required by specification:
 * 1. HT
 * 2. AT
 * 3. TIC
 * 4. PARA TEACHER
 * 5. PART TIMER
 */
enum class TeacherRoleType(val label: String) {
    HT("HT"),
    AT("AT"),
    TIC("TIC"),
    PARA_TEACHER("PARA TEACHER"),
    PART_TIMER("PART TIMER")
}

/**
 * Exact 5 Appointment dropdown options required by specification:
 * 1. Primary
 * 2. Class V–VIII
 * 3. Class IX–X
 * 4. Class XI–XII
 * 5. Normal Section
 */
enum class AppointmentGroup(val label: String) {
    PRIMARY("Primary"),
    CLASS_V_VIII("Class V–VIII"),
    CLASS_IX_X("Class IX–X"),
    CLASS_XI_XII("Class XI–XII"),
    NORMAL_SECTION("Normal Section")
}

enum class PartTimeScheduleMode(val label: String) {
    FIXED_CLASS_ASSIGNMENT("Fixed Class Assignment"),
    ANY_SUITABLE_CLASS("Any Suitable Available Class")
}

enum class SubjectCategory(val label: String) {
    PRIMARY("Primary"),
    ARTS("Arts"),
    SCIENCE("Science"),
    COMMERCE("Commerce"),
    GENERAL("General School Subjects"),
    LANGUAGE("Languages"),
    COMPUTER("Computer"),
    PHYSICAL_EDUCATION("Physical Education"),
    DRAWING_ART("Drawing and Art")
}

enum class ValidationSeverity {
    ERROR,
    WARNING,
    INFO
}

enum class RoutineMode {
    ALL_CLASSES,
    SINGLE_CLASS
}

enum class RoutineStatus {
    DRAFT,
    PUBLISHED,
    ARCHIVED
}

enum class NotificationType(val label: String) {
    SUBSTITUTE_ASSIGNMENT("Substitute Assignment"),
    DAILY_REPORT("Daily HT/TIC Report"),
    TEST_MESSAGE("Test Message")
}

enum class NotificationStatus(val label: String) {
    PENDING("Pending"),
    SENT_VIA_WHATSAPP_SHARE("Opened in WhatsApp Group Share"),
    SENT_VIA_CLOUD_API("Sent via WhatsApp Cloud API"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

enum class PdfReportType(val label: String) {
    CLASS_WISE("Class-wise Routine"),
    SECTION_WISE("Section-wise Routine"),
    TEACHER_WISE("Teacher-wise Routine"),
    FULL_SCHOOL("Full School Routine"),
    DAILY("Daily Routine"),
    WEEKLY("Weekly Routine")
}

enum class DayName(val dayNumber: Int, val fullName: String, val shortName: String) {
    MONDAY(1, "Monday", "Mon"),
    TUESDAY(2, "Tuesday", "Tue"),
    WEDNESDAY(3, "Wednesday", "Wed"),
    THURSDAY(4, "Thursday", "Thu"),
    FRIDAY(5, "Friday", "Fri"),
    SATURDAY(6, "Saturday", "Sat"),
    SUNDAY(7, "Sunday", "Sun");

    companion object {
        fun fromDayNumber(dayNumber: Int): DayName =
            entries.firstOrNull { it.dayNumber == dayNumber } ?: MONDAY

        fun fromFullName(name: String): DayName =
            entries.firstOrNull { it.fullName.equals(name, ignoreCase = true) } ?: MONDAY
    }
}
