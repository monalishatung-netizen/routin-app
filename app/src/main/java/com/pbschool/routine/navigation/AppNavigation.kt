package com.pbschool.routine.navigation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pbschool.routine.PBSchoolRoutineApp
import com.pbschool.routine.ui.components.AppDrawerSheetContent
import com.pbschool.routine.ui.components.ConfirmActionDialog
import com.pbschool.routine.ui.components.SchoolTopHeader
import com.pbschool.routine.ui.screens.*
import com.pbschool.routine.viewmodel.*
import kotlinx.coroutines.launch

enum class MainRoute(val route: String, val title: String) {
    DASHBOARD("dashboard", "Dashboard"),
    TEACHER_INFO("teacher_info", "Teacher Information"),
    CLASS_SECTION("class_section", "Class & Section"),
    SUBJECT_INFO("subject_info", "Subject Information"),
    AUTO_ROUTINE("auto_routine", "Auto Routine Maker"),
    MANUAL_ROUTINE("manual_routine", "Manual Routine Maker"),
    PRINT_SAVE("print_save", "Print & Save"),
    SCHOOL_PROFILE_UPDATE("school_profile_update", "School Profile Update"),
    LOGOUT("logout", "Logout")
}

@Composable
fun PBSchoolRoutineRoot(app: PBSchoolRoutineApp) {
    val factory = remember(app) { AppViewModelFactory(app) }
    val authViewModel: AuthViewModel = viewModel(factory = factory)
    val backupViewModel: BackupViewModel = viewModel(factory = factory)

    val authState by authViewModel.uiState.collectAsState()
    val backupState by backupViewModel.uiState.collectAsState()
    val context = LocalContext.current

    // SAF Backup Export & Restore launchers
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) backupViewModel.exportBackup(uri)
    }

    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) pendingRestoreUri = uri
    }

    if (pendingRestoreUri != null) {
        ConfirmActionDialog(
            title = "Restore Backup?",
            message = "Restoring this backup will replace current local school profile, teachers, classes, subjects, and routines with the backup file contents.",
            confirmLabel = "Restore Now",
            isDestructive = true,
            onConfirm = {
                backupViewModel.restoreBackup(pendingRestoreUri!!)
                pendingRestoreUri = null
            },
            onDismiss = { pendingRestoreUri = null }
        )
    }

    if (authState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    // 1. Authentication Gate
    if (!authState.isLoggedIn) {
        LoginScreen(
            uiState = authState,
            onCreateFirstAdmin = { user, pass, confirm ->
                authViewModel.registerFirstAdmin(user, pass, confirm)
            },
            onLogin = { user, pass ->
                authViewModel.login(user, pass)
            },
            onRestoreBackupRequested = {
                restoreBackupLauncher.launch(arrayOf("application/json"))
            }
        )
        return
    }

    // 2. First-Time School Profile Setup Gate (Dashboard inaccessible until saved)
    if (!authState.isSchoolSetupComplete) {
        val profileVm: SchoolProfileViewModel = viewModel(factory = factory)
        SchoolProfileScreen(
            viewModel = profileVm,
            backupState = backupState,
            isFirstTimeSetup = true,
            onExportBackup = {
                exportBackupLauncher.launch("pb_school_routine_backup.json")
            },
            onRestoreBackup = {
                restoreBackupLauncher.launch(arrayOf("application/json"))
            },
            onProfileSaved = { /* AuthState observes Room SchoolProfile and automatically unlocks Dashboard */ }
        )
        return
    }

    // 3. Authenticated & Profile-Configured Main App with Navigation Drawer
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val schoolProfile by app.schoolRepository.observeProfile().collectAsState(initial = null)
    var showLogoutDialog by remember { mutableStateOf(false) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRouteStr = backStackEntry?.destination?.route ?: MainRoute.DASHBOARD.route
    val currentMenuRoute = MainRoute.entries.firstOrNull { it.route == currentRouteStr } ?: MainRoute.DASHBOARD

    val printSaveVm: PrintSaveViewModel = viewModel(factory = factory)
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) printSaveVm.saveLastPdfToUri(context, uri)
    }

    if (showLogoutDialog) {
        ConfirmActionDialog(
            title = "Logout",
            message = "Sign out of School Admin session?",
            confirmLabel = "Logout",
            isDestructive = true,
            onConfirm = {
                showLogoutDialog = false
                authViewModel.logout()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawerSheetContent(
                profile = schoolProfile,
                currentRoute = currentMenuRoute,
                onSelectMenuItem = { target ->
                    scope.launch { drawerState.close() }
                    if (target == MainRoute.LOGOUT) {
                        showLogoutDialog = true
                    } else {
                        navController.navigate(target.route) {
                            popUpTo(MainRoute.DASHBOARD.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            )
        }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SchoolTopHeader(
                profile = schoolProfile,
                currentPageTitle = currentMenuRoute.title,
                onOpenMenu = { scope.launch { drawerState.open() } }
            )

            NavHost(
                navController = navController,
                startDestination = MainRoute.DASHBOARD.route,
                modifier = Modifier.weight(1f)
            ) {
                composable(MainRoute.DASHBOARD.route) {
                    val vm: DashboardViewModel = viewModel(factory = factory)
                    DashboardScreen(
                        viewModel = vm,
                        onNavigateToTeachers = { navController.navigate(MainRoute.TEACHER_INFO.route) },
                        onNavigateToAutoRoutine = { navController.navigate(MainRoute.AUTO_ROUTINE.route) }
                    )
                }
                composable(MainRoute.TEACHER_INFO.route) {
                    val vm: TeacherViewModel = viewModel(factory = factory)
                    TeacherInfoScreen(viewModel = vm)
                }
                composable(MainRoute.CLASS_SECTION.route) {
                    val vm: ClassSectionViewModel = viewModel(factory = factory)
                    ClassSectionScreen(viewModel = vm)
                }
                composable(MainRoute.SUBJECT_INFO.route) {
                    val vm: SubjectViewModel = viewModel(factory = factory)
                    SubjectInfoScreen(viewModel = vm)
                }
                composable(MainRoute.AUTO_ROUTINE.route) {
                    val vm: AutoRoutineViewModel = viewModel(factory = factory)
                    AutoRoutineScreen(viewModel = vm)
                }
                composable(MainRoute.MANUAL_ROUTINE.route) {
                    val vm: ManualRoutineViewModel = viewModel(factory = factory)
                    ManualRoutineScreen(viewModel = vm)
                }
                composable(MainRoute.PRINT_SAVE.route) {
                    PrintSaveScreen(
                        viewModel = printSaveVm,
                        onRequestSavePdfDocument = { suggestedName ->
                            savePdfLauncher.launch(suggestedName)
                        }
                    )
                }
                composable(MainRoute.SCHOOL_PROFILE_UPDATE.route) {
                    val vm: SchoolProfileViewModel = viewModel(factory = factory)
                    LaunchedEffect(Unit) { vm.loadExistingIfAny() }
                    SchoolProfileScreen(
                        viewModel = vm,
                        backupState = backupState,
                        isFirstTimeSetup = false,
                        onExportBackup = {
                            exportBackupLauncher.launch("pb_school_routine_backup.json")
                        },
                        onRestoreBackup = {
                            restoreBackupLauncher.launch(arrayOf("application/json"))
                        },
                        onProfileSaved = {}
                    )
                }
            }
        }
    }
}
