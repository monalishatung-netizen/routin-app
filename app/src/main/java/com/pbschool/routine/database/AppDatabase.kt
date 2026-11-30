package com.pbschool.routine.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pbschool.routine.data.DefaultSubjectsCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        AdminAccount::class,
        SchoolProfile::class,
        SchoolWorkingDay::class,
        SchoolPeriod::class,
        SchoolBreak::class,
        ClassEntity::class,
        SectionEntity::class,
        TeacherEntity::class,
        TeacherRole::class,
        TeacherAvailability::class,
        TeacherAppointment::class,
        TeacherSubject::class,
        ClassTeacherAssignment::class,
        SubjectEntity::class,
        SectionSubject::class,
        RoutineEntry::class,
        RoutineGenerationReport::class,
        TeacherAttendance::class,
        SubstituteAssignment::class,
        WhatsAppGroupSettings::class,
        NotificationHistory::class,
        RoutineHistory::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun adminAccountDao(): AdminAccountDao
    abstract fun schoolProfileDao(): SchoolProfileDao
    abstract fun classSectionDao(): ClassSectionDao
    abstract fun teacherDao(): TeacherDao
    abstract fun subjectDao(): SubjectDao
    abstract fun routineDao(): RoutineDao
    abstract fun attendanceSubstituteDao(): AttendanceSubstituteDao

    companion object {
        private const val DATABASE_NAME = "pb_school_routine_v1.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Example non-destructive migration scaffold for future v1 -> v2 schema upgrades.
         * Never uses fallbackToDestructiveMigration() so school data is never silently lost.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Reserved for future v2 columns without dropping existing tables.
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                getInstance(context).subjectDao()
                                    .insertSubjects(DefaultSubjectsCatalog.getInitialSubjects())
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
