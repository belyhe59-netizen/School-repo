package org.bxkr.octodiary

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import org.bxkr.octodiary.screens.navsections.dashboard.DashboardScreen
import org.bxkr.octodiary.screens.navsections.daybook.ScheduleScreen
import org.bxkr.octodiary.screens.navsections.homeworks.HomeworksScreen
import org.bxkr.octodiary.screens.navsections.marks.MarksScreen
import org.bxkr.octodiary.screens.navsections.profile.ProfileScreen2

enum class Screen {
    Login,
    Callback,
    MainNav
}

enum class NavSection(
    val icon: ImageVector,
    @StringRes val title: Int,
    val route: String,
    val composable: @Composable () -> Unit
) {
    Daybook(Icons.AutoMirrored.Rounded.MenuBook, R.string.diary, "daybook", { ScheduleScreen() }),
    Homeworks(Icons.Rounded.HomeWork, R.string.homeworks, "homeworks", { HomeworksScreen() }),
    Dashboard(Icons.Rounded.Dashboard, R.string.dashboard, "dashboard", { DashboardScreen() }),
    Marks(Icons.AutoMirrored.Rounded.TrendingUp, R.string.marks, "marks", { MarksScreen() }),
    Profile(Icons.Rounded.Person, R.string.profile, "profile", { ProfileScreen2() })
}

/**
 * Deterministic navigation helper across main sections.
 * Never poisons saved backstack state, so tapping "Уроки" (Daybook) always lands on Daybook.
 */
fun navigateToNavSection(
    navController: NavHostController,
    section: NavSection,
) {
    val currentRoute = navController.currentDestination?.route
    if (currentRoute == section.route) return
    if (section == NavSection.Daybook) {
        val popped = navController.popBackStack(NavSection.Daybook.route, inclusive = false)
        if (!popped) {
            navController.navigate(NavSection.Daybook.route) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    } else {
        navController.navigate(section.route) {
            popUpTo(NavSection.Daybook.route) {
                inclusive = false
                saveState = false
            }
            launchSingleTop = true
            restoreState = false
        }
    }
}

/**
 * Maps pointer X coordinate inside a segmented bar (with symmetric horizontal [innerPaddingPx])
 * to a clamped slot index in `0 until itemCount`.
 */
fun computeBarSlotIndex(
    xPx: Float,
    totalWidthPx: Float,
    innerPaddingPx: Float,
    itemCount: Int,
): Int {
    if (itemCount <= 1) return 0
    val usable = (totalWidthPx - innerPaddingPx * 2f).coerceAtLeast(1f)
    val localX = (xPx - innerPaddingPx).coerceIn(0f, usable - 0.001f)
    return ((localX / usable) * itemCount).toInt().coerceIn(0, itemCount - 1)
}