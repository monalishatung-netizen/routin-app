package com.pbschool.routine.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.pbschool.routine.PBSchoolRoutineApp

class AppViewModelFactory(private val app: PBSchoolRoutineApp) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(AuthViewModel::class.java) ->
                AuthViewModel(app.authRepository, app.schoolRepository) as T
            modelClass.isAssignableFrom(SchoolProfileViewModel::class.java) ->
                SchoolProfileViewModel(app.schoolRepository, app.database.classSectionDao(), app.routineValidator) as T
            modelClass.isAssignableFrom(DashboardViewModel::class.java) ->
                DashboardViewModel(
                    app.schoolRepository,
                    app.teacherRepository,
                    app.database.classSectionDao(),
                    app.subjectRepository,
                    app.routineRepository,
                    app.attendanceSubstituteRepository,
                    app.substituteRanker,
                    app.whatsAppNotificationManager
                ) as T
            modelClass.isAssignableFrom(TeacherViewModel::class.java) ->
                TeacherViewModel(
                    app.teacherRepository,
                    app.database.classSectionDao(),
                    app.subjectRepository,
                    app.schoolRepository
                ) as T
            modelClass.isAssignableFrom(ClassSectionViewModel::class.java) ->
                ClassSectionViewModel(
                    app.database.classSectionDao(),
                    app.teacherRepository,
                    app.subjectRepository,
                    app.routineRepository,
                    app.schoolRepository
                ) as T
            modelClass.isAssignableFrom(SubjectViewModel::class.java) ->
                SubjectViewModel(
                    app.subjectRepository,
                    app.database.classSectionDao()
                ) as T
            modelClass.isAssignableFrom(AutoRoutineViewModel::class.java) ->
                AutoRoutineViewModel(
                    app.routineRepository,
                    app.autoRoutineGenerator,
                    app.schoolRepository,
                    app.database.classSectionDao(),
                    app.subjectRepository,
                    app.teacherRepository
                ) as T
            modelClass.isAssignableFrom(ManualRoutineViewModel::class.java) ->
                ManualRoutineViewModel(
                    app.routineRepository,
                    app.routineValidator,
                    app.schoolRepository,
                    app.database.classSectionDao(),
                    app.subjectRepository,
                    app.teacherRepository
                ) as T
            modelClass.isAssignableFrom(PrintSaveViewModel::class.java) ->
                PrintSaveViewModel(
                    app.schoolRepository,
                    app.database.classSectionDao(),
                    app.subjectRepository,
                    app.teacherRepository,
                    app.routineRepository,
                    app.pdfGenerator
                ) as T
            modelClass.isAssignableFrom(BackupViewModel::class.java) ->
                BackupViewModel(app.backupManager) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
