package org.bxkr.octodiary

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FeatureConfig(
    val gyroscopeEnabled: Boolean = true,
    val rubberPhysicsEnabled: Boolean = true,
    val interactiveEffectsEnabled: Boolean = true,
    val showTabHomeworks: Boolean = true,
    val showTabDashboard: Boolean = true,
    val showTabMarks: Boolean = true,
    val showModuleVisits: Boolean = true,
    val showModuleMeals: Boolean = true,
    val showModuleRating: Boolean = true,
    val showModuleExams: Boolean = true,
    val showModuleHolidays: Boolean = true,
    val showModuleOrbCard: Boolean = true,
) {
    fun visibleNavSections(): List<NavSection> = buildList {
        add(NavSection.Daybook)
        if (showTabHomeworks) add(NavSection.Homeworks)
        if (showTabDashboard) add(NavSection.Dashboard)
        if (showTabMarks) add(NavSection.Marks)
        add(NavSection.Profile)
    }
}

object FeaturePrefs {
    private const val KEY_GYRO = "feat_gyroscope"
    private const val KEY_RUBBER = "feat_rubber_physics"
    private const val KEY_EFFECTS = "feat_interactive_effects"
    private const val KEY_TAB_HW = "feat_tab_homeworks"
    private const val KEY_TAB_DASH = "feat_tab_dashboard"
    private const val KEY_TAB_MARKS = "feat_tab_marks"
    private const val KEY_MOD_VISITS = "feat_mod_visits"
    private const val KEY_MOD_MEALS = "feat_mod_meals"
    private const val KEY_MOD_RATING = "feat_mod_rating"
    private const val KEY_MOD_EXAMS = "feat_mod_exams"
    private const val KEY_MOD_HOLIDAYS = "feat_mod_holidays"
    private const val KEY_MOD_ORB = "feat_mod_orb"

    @Volatile
    private var flow: MutableStateFlow<FeatureConfig>? = null

    private fun getOrCreateFlow(context: Context): MutableStateFlow<FeatureConfig> {
        flow?.let { return it }
        return synchronized(this) {
            flow ?: MutableStateFlow(load(context.applicationContext)).also { flow = it }
        }
    }

    fun state(context: Context): StateFlow<FeatureConfig> =
        getOrCreateFlow(context).asStateFlow()

    fun update(context: Context, transform: (FeatureConfig) -> FeatureConfig) {
        val appCtx = context.applicationContext
        val target = getOrCreateFlow(appCtx)
        val updated = transform(target.value)
        appCtx.mainPrefs.save(
            KEY_GYRO to updated.gyroscopeEnabled,
            KEY_RUBBER to updated.rubberPhysicsEnabled,
            KEY_EFFECTS to updated.interactiveEffectsEnabled,
            KEY_TAB_HW to updated.showTabHomeworks,
            KEY_TAB_DASH to updated.showTabDashboard,
            KEY_TAB_MARKS to updated.showTabMarks,
            KEY_MOD_VISITS to updated.showModuleVisits,
            KEY_MOD_MEALS to updated.showModuleMeals,
            KEY_MOD_RATING to updated.showModuleRating,
            KEY_MOD_EXAMS to updated.showModuleExams,
            KEY_MOD_HOLIDAYS to updated.showModuleHolidays,
            KEY_MOD_ORB to updated.showModuleOrbCard,
        )
        target.value = updated
    }

    private fun load(context: Context): FeatureConfig {
        val prefs = context.mainPrefs
        return FeatureConfig(
            gyroscopeEnabled = prefs.get<Boolean>(KEY_GYRO) ?: true,
            rubberPhysicsEnabled = prefs.get<Boolean>(KEY_RUBBER) ?: true,
            interactiveEffectsEnabled = prefs.get<Boolean>(KEY_EFFECTS) ?: true,
            showTabHomeworks = prefs.get<Boolean>(KEY_TAB_HW) ?: true,
            showTabDashboard = prefs.get<Boolean>(KEY_TAB_DASH) ?: true,
            showTabMarks = prefs.get<Boolean>(KEY_TAB_MARKS) ?: true,
            showModuleVisits = prefs.get<Boolean>(KEY_MOD_VISITS) ?: true,
            showModuleMeals = prefs.get<Boolean>(KEY_MOD_MEALS) ?: true,
            showModuleRating = prefs.get<Boolean>(KEY_MOD_RATING) ?: true,
            showModuleExams = prefs.get<Boolean>(KEY_MOD_EXAMS) ?: true,
            showModuleHolidays = prefs.get<Boolean>(KEY_MOD_HOLIDAYS) ?: true,
            showModuleOrbCard = prefs.get<Boolean>(KEY_MOD_ORB) ?: true,
        )
    }
}
