package com.pbschool.routine

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.pbschool.routine.ui.screens.LoginScreen
import com.pbschool.routine.ui.theme.PBSchoolRoutineTheme
import com.pbschool.routine.viewmodel.AuthUiState
import org.junit.Rule
import org.junit.Test

class NavigationAndDashboardUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loginScreenDisplaysCreateAdminFormWhenNoAdminExists() {
        composeRule.setContent {
            PBSchoolRoutineTheme {
                LoginScreen(
                    uiState = AuthUiState(hasAdminAccount = false, isLoading = false),
                    onCreateFirstAdmin = { _, _, _ -> },
                    onLogin = { _, _ -> },
                    onRestoreBackupRequested = {}
                )
            }
        }

        composeRule.onNodeWithText("PB School Routine v1.0").assertIsDisplayed()
        composeRule.onNodeWithText("Create School Admin Account").assertIsDisplayed()
        composeRule.onNodeWithText("Create Admin & Continue").assertIsDisplayed()
    }
}
