package org.bxkr.octodiary.components.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.bxkr.octodiary.CustomizationPrefs
import org.bxkr.octodiary.LocalActivity
import org.bxkr.octodiary.R
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.components.SwitchPreference
import org.bxkr.octodiary.get
import org.bxkr.octodiary.notificationPrefs
import org.bxkr.octodiary.requestNotificationPermissionLive
import org.bxkr.octodiary.save
import org.bxkr.octodiary.screens.registerNotifier
import org.bxkr.octodiary.ui.cosmic.LiquidGlassButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.ui.theme.amoled.LocalAmoledGlow

@Composable
fun Notifications() {
    val activity = LocalActivity.current
    val enabled = remember {
        mutableStateOf(activity.notificationPrefs.get<Boolean>("enabled") ?: true)
    }
    val notifyWithValue = remember {
        mutableStateOf(
            !(activity.notificationPrefs.get<Boolean>("_hide_mark_value") ?: false)
        )
    }
    val customState by CustomizationPrefs.state(activity).collectAsState()
    val intervalMinutes = customState.network.bgSyncIntervalMinutes

    var hasPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                activity.checkCallingOrSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    activity.checkCallingOrSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                } else {
                    true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val glow = LocalAmoledGlow.current
    Column(Modifier.fillMaxWidth()) {
        if (!hasPermission) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                accentGlow = MaterialTheme.colorScheme.error
            ) {
                Text(
                    stringResource(R.string.notification_permission_missing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
                LiquidGlassButton(
                    text = stringResource(R.string.grant_permission),
                    modifier = Modifier.padding(top = 10.dp),
                    onClick = { requestNotificationPermissionLive.value?.invoke() }
                )
            }
        }

        SwitchPreference(
            title = stringResource(R.string.enable_mark_notifications),
            description = stringResource(R.string.enable_mark_notifications_desc),
            listenState = enabled
        ) {
            enabled.value = it
            activity.notificationPrefs.save("enabled" to it)
            activity.registerNotifier()
        }

        SwitchPreference(
            title = stringResource(R.string.show_mark_value_in_notification),
            listenState = notifyWithValue,
            enabled = enabled.value
        ) {
            notifyWithValue.value = it
            activity.notificationPrefs.save("_hide_mark_value" to !it)
        }

        if (enabled.value) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                accentGlow = glow.waterSurface
            ) {
                Text(
                    stringResource(R.string.notification_check_interval),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(15, 30, 60, 120).forEach { mins ->
                        LiquidGlassPill(
                            selected = intervalMinutes == mins,
                            sound = CosmicSound.WaterDrop,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                            onClick = {
                                CustomizationPrefs.update(activity) { cur ->
                                    cur.copy(network = cur.network.copy(bgSyncIntervalMinutes = mins))
                                }
                                activity.notificationPrefs.save("interval_minutes" to mins)
                                activity.registerNotifier()
                            }
                        ) {
                            Text(stringResource(R.string.minutes_short, mins))
                        }
                    }
                }
            }
        }
    }
}
