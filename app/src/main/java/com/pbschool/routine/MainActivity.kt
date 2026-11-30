package com.pbschool.routine

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.pbschool.routine.navigation.PBSchoolRoutineRoot
import com.pbschool.routine.ui.theme.PBSchoolRoutineTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as PBSchoolRoutineApp
        setContent {
            PBSchoolRoutineTheme {
                PBSchoolRoutineRoot(app = app)
            }
        }
    }
}
