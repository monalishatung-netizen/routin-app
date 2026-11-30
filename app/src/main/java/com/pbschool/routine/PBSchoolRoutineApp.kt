package com.pbschool.routine

import android.app.Application
import com.pbschool.routine.backup.BackupManager
import com.pbschool.routine.database.AppDatabase
import com.pbschool.routine.notification.DailyReminderWorker
import com.pbschool.routine.notification.WhatsAppNotificationManager
import com.pbschool.routine.pdf.RoutinePdfGenerator
import com.pbschool.routine.repository.*
import com.pbschool.routine.routine.AutoRoutineGenerator
import com.pbschool.routine.routine.RoutineValidator
import com.pbschool.routine.security.AdminSessionManager
import com.pbschool.routine.substitute.SubstituteRanker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PBSchoolRoutineApp : Application() {

    lateinit var database: AppDatabase
        private set
    lateinit var sessionManager: AdminSessionManager
        private set
    lateinit var authRepository: AuthRepository
        private set
    lateinit var schoolRepository: SchoolRepository
        private set
    lateinit var teacherRepository: TeacherRepository
        private set
    lateinit var subjectRepository: SubjectRepository
        private set
    lateinit var routineRepository: RoutineRepository
        private set
    lateinit var attendanceSubstituteRepository: AttendanceSubstituteRepository
        private set

    lateinit var routineValidator: RoutineValidator
        private set
    lateinit var autoRoutineGenerator: AutoRoutineGenerator
        private set
    lateinit var substituteRanker: SubstituteRanker
        private set
    lateinit var whatsAppNotificationManager: WhatsAppNotificationManager
        private set
    lateinit var pdfGenerator: RoutinePdfGenerator
        private set
    lateinit var backupManager: BackupManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        sessionManager = AdminSessionManager(this)
        authRepository = AuthRepository(database.adminAccountDao(), sessionManager)
        schoolRepository = SchoolRepository(database)
        teacherRepository = TeacherRepository(database)
        subjectRepository = SubjectRepository(database)
        routineRepository = RoutineRepository(database)
        attendanceSubstituteRepository = AttendanceSubstituteRepository(database)

        routineValidator = RoutineValidator()
        autoRoutineGenerator = AutoRoutineGenerator(routineValidator)
        substituteRanker = SubstituteRanker()
        whatsAppNotificationManager = WhatsAppNotificationManager(this)
        pdfGenerator = RoutinePdfGenerator(this)
        backupManager = BackupManager(this, database)

        CoroutineScope(Dispatchers.IO).launch {
            subjectRepository.ensureDefaultSubjectsSeeded()
        }
        DailyReminderWorker.scheduleDailyReminder(this)
    }
}
