package com.pbschool.routine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pbschool.routine.database.SchoolProfile
import com.pbschool.routine.navigation.MainRoute
import com.pbschool.routine.ui.theme.*

data class DrawerMenuItem(
    val route: MainRoute,
    val label: String,
    val icon: ImageVector
)

/**
 * Exact 9 menu items in exact required order:
 * 1. Dashboard
 * 2. Teacher Information
 * 3. Class & Section
 * 4. Subject Information
 * 5. Auto Routine Maker
 * 6. Manual Routine Maker
 * 7. Print & Save
 * 8. School Profile Update
 * 9. Logout
 */
val MainMenuItems = listOf(
    DrawerMenuItem(MainRoute.DASHBOARD, "Dashboard", Icons.Default.Dashboard),
    DrawerMenuItem(MainRoute.TEACHER_INFO, "Teacher Information", Icons.Default.People),
    DrawerMenuItem(MainRoute.CLASS_SECTION, "Class & Section", Icons.Default.Class),
    DrawerMenuItem(MainRoute.SUBJECT_INFO, "Subject Information", Icons.Default.MenuBook),
    DrawerMenuItem(MainRoute.AUTO_ROUTINE, "Auto Routine Maker", Icons.Default.AutoAwesome),
    DrawerMenuItem(MainRoute.MANUAL_ROUTINE, "Manual Routine Maker", Icons.Default.EditCalendar),
    DrawerMenuItem(MainRoute.PRINT_SAVE, "Print & Save", Icons.Default.Print),
    DrawerMenuItem(MainRoute.SCHOOL_PROFILE_UPDATE, "School Profile Update", Icons.Default.Settings),
    DrawerMenuItem(MainRoute.LOGOUT, "Logout", Icons.Default.Logout)
)

/**
 * School Header displaying:
 * - Large School Name
 * - HT or TIC designation and name
 * - Welcome message addressed to selected HT/TIC
 * - Three-line hamburger menu BELOW the welcome message
 */
@Composable
fun SchoolTopHeader(
    profile: SchoolProfile?,
    currentPageTitle: String,
    onOpenMenu: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(NavyPrimary)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = profile?.schoolName?.ifBlank { "PB School Routine v1.0" } ?: "PB School Routine v1.0",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        if (profile != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${profile.headDesignation.label}: ${profile.headName}",
                color = Color(0xFFD0DFF5),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Welcome, ${profile.headName} (${profile.headDesignation.label})",
                color = Color(0xFFAEC7EC),
                fontSize = 13.sp
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                color = NavySecondary,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenMenu)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Menu,
                        contentDescription = "Open Menu",
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Menu",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = currentPageTitle,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun AppDrawerSheetContent(
    profile: SchoolProfile?,
    currentRoute: MainRoute,
    onSelectMenuItem: (MainRoute) -> Unit
) {
    ModalDrawerSheet(
        drawerContainerColor = SurfaceWhite,
        modifier = Modifier.width(290.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(NavyPrimary)
                .padding(18.dp)
        ) {
            Text(
                text = profile?.schoolName ?: "PB School Routine v1.0",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            if (profile != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${profile.headDesignation.label}: ${profile.headName}",
                    color = Color(0xFFDCE6F5),
                    fontSize = 13.sp
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "School Admin Panel",
                color = Color(0xFF9FB7DA),
                fontSize = 12.sp
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        MainMenuItems.forEach { item ->
            val selected = item.route == currentRoute
            NavigationDrawerItem(
                label = {
                    Text(
                        text = item.label,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                icon = {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = if (item.route == MainRoute.LOGOUT) ErrorRed else if (selected) NavyPrimary else TextMuted
                    )
                },
                selected = selected,
                onClick = { onSelectMenuItem(item.route) },
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = NavyLightContainer,
                    selectedTextColor = NavyPrimary
                ),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
fun RedErrorBox(
    title: String,
    messages: List<String>,
    modifier: Modifier = Modifier
) {
    if (messages.isEmpty()) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ErrorRedBg)
            .border(1.5.dp, ErrorRed, RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Error, contentDescription = null, tint = ErrorRed)
            Spacer(modifier = Modifier.width(8.dp))
            Text(title, color = ErrorRed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(modifier = Modifier.height(6.dp))
        messages.forEach { msg ->
            Text(
                text = "• $msg",
                color = ErrorRed,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }
    }
}

@Composable
fun WarningBox(
    title: String,
    messages: List<String>,
    modifier: Modifier = Modifier
) {
    if (messages.isEmpty()) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(WarningAmberBg)
            .border(1.dp, WarningAmber, RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = WarningAmber)
            Spacer(modifier = Modifier.width(8.dp))
            Text(title, color = WarningAmber, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(modifier = Modifier.height(6.dp))
        messages.forEach { msg ->
            Text(
                text = "• $msg",
                color = WarningAmber,
                fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }
    }
}

@Composable
fun GreenSuccessBanner(message: String, onDismiss: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SuccessGreenBg)
            .border(1.dp, SuccessGreen, RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = message,
            color = SuccessGreen,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f)
        )
        if (onDismiss != null) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = SuccessGreen)
            }
        }
    }
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String = "Confirm",
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) ErrorRed else NavyPrimary
                )
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
