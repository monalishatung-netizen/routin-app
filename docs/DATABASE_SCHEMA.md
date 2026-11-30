# Database Documentation — PB School Routine v1.0

The application stores 100% of academic, teacher, routine, attendance, and notification data locally on the device using **Room Database (`2.6.1`)** backed by **SQLite**. No cloud database is used.

## Database Configuration
- **Database File:** `pb_school_routine_v1.db`
- **Schema Version:** `1` (`exportSchema = true` to `app/schemas/`)
- **Migration Policy:** Explicit `Migration` objects (`MIGRATION_1_2` scaffold included). `fallbackToDestructiveMigration()` is intentionally **never** used so school data is preserved across upgrades.
- **Transactions:** Multi-table updates (School Profile Save, Teacher Profile Save, Routine Publishing, Substitute Assignment, Backup Restore) execute inside `db.withTransaction { ... }`.

## Entities (22 Tables)

1. **`admin_account` (`AdminAccount`)**: School Admin username, PBKDF2-HMAC-SHA256 `passwordHash`, `passwordSalt`, timestamps.
2. **`school_profile` (`SchoolProfile`)**: Singleton (`id = 1`) holding School Name, Head Designation (`HT`/`TIC`), Head Name, counts, open/close times, periods/day, Class V–X Sports/Computer/Drawing toggles, `isSetupComplete`.
3. **`school_working_days` (`SchoolWorkingDay`)**: Day 1–7 (`dayNumber` unique index), `dayName`, `isWorkingDay`.
4. **`school_periods` (`SchoolPeriod`)**: `periodNumber` (unique index), `startTime`, `endTime`.
5. **`school_breaks` (`SchoolBreak`)**: Singleton (`id = 1`) Tiffin break start/end time and `afterPeriodNumber`.
6. **`classes` (`ClassEntity`)**: Configured class names, `displayOrder`, `numericLevel` (e.g., 1..12).
7. **`sections` (`SectionEntity`)**: Foreign key `classId -> classes(id)` (`CASCADE`), unique `(classId, sectionName)`.
8. **`teachers` (`TeacherEntity`)**: Name, WhatsApp mobile number, `TeacherStream` (`Arts`, `Science`, `Commerce`), `cardColorIndex`.
9. **`teacher_roles` (`TeacherRole`)**: Foreign key `teacherId -> teachers(id)` (`CASCADE`), exact role (`HT`, `AT`, `TIC`, `PARA TEACHER`, `PART TIMER`).
10. **`teacher_appointments` (`TeacherAppointment`)**: Foreign key `teacherId -> teachers(id)` (`CASCADE`), exact group (`Primary`, `Class V–VIII`, `Class IX–X`, `Class XI–XII`, `Normal Section`).
11. **`teacher_availability` (`TeacherAvailability`)**: Foreign key `teacherId -> teachers(id)` (`CASCADE`), `availableDaysCsv`, part-time rules (`attendsAllSchoolDays`, `partTimeScheduleMode`, `fixedClassId`), HT/TIC rules (`headWantsToTeach`, `headPreferredClassIdsCsv`, `headMaxPeriodsPerDay`, `headMaxPeriodsPerWeek`).
12. **`subjects` (`SubjectEntity`)**: Master subject list seeded with Indian/West Bengal school subjects (`unique(name)`).
13. **`teacher_subjects` (`TeacherSubject`)**: Many-to-many join (`teacherId`, `subjectId`) with `CASCADE` foreign keys.
14. **`class_teacher_assignments` (`ClassTeacherAssignment`)**: Unique `teacherId` and unique `sectionId` with `CASCADE` foreign keys.
15. **`section_subjects` (`SectionSubject`)**: Join `(sectionId, subjectId)` storing `periodsPerWeek` and `preferBeforeTiffin`.
16. **`routine_entries` (`RoutineEntry`)**: Unique `(sectionId, dayOfWeek, periodNumber)`, indexed `(teacherId, dayOfWeek, periodNumber)`, `subjectId`, fallback flags, unassigned flags, `isManual`, `status`.
17. **`routine_generation_reports` (`RoutineGenerationReport`)**: Stored audit logs of auto-generation runs, counts, validity, and JSON shortage notes.
18. **`teacher_attendance` (`TeacherAttendance`)**: Unique `(dateIso, teacherId)` tracking daily absences (`isAbsent`).
19. **`substitute_assignments` (`SubstituteAssignment`)**: Unique `(dateIso, routineEntryId)` linking absent teacher, confirmed substitute teacher, suitability reason, and admin confirmation timestamp.
20. **`whatsapp_group_settings` (`WhatsAppGroupSettings`)**: Configured Teacher Group name, notes, optional Cloud API settings.
21. **`notification_history` (`NotificationHistory`)**: Audit log of every substitute/daily report share or API attempt and status.
22. **`routine_history` (`RoutineHistory`)**: JSON snapshots saved automatically before routine overwrites.
