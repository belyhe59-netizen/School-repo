package org.bxkr.octodiary.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.bxkr.octodiary.LocalActivity
import org.bxkr.octodiary.R
import org.bxkr.octodiary.audio.CosmicSound
import org.bxkr.octodiary.components.settings.About
import org.bxkr.octodiary.components.settings.AudioAndMotion
import org.bxkr.octodiary.components.settings.Common
import org.bxkr.octodiary.components.settings.ConfigsSettings
import org.bxkr.octodiary.components.settings.EffectsTogglesSettings
import org.bxkr.octodiary.components.settings.ElementEditorSettings
import org.bxkr.octodiary.components.settings.NetworkAndSyncSettings
import org.bxkr.octodiary.components.settings.Notifications
import org.bxkr.octodiary.components.settings.ScreenViewsSettings
import org.bxkr.octodiary.components.settings.Security
import org.bxkr.octodiary.components.settings.WeatherSettings
import org.bxkr.octodiary.logOut
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.CosmicWaterBackdrop
import org.bxkr.octodiary.ui.cosmic.KineticLetterText
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassIconButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill
import org.bxkr.octodiary.ui.cosmic.OrganicAppear
import org.bxkr.octodiary.watch.watchRotaryScroll

private data class SettingsModule(
    val section: String,
    val icon: ImageVector,
    val title: String,
    val desc: String,
    val keywords: String,
    val content: @Composable () -> Unit,
)

@Composable
fun SettingsDialog(onDismissRequest: () -> Unit) {
    Dialog(
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismissRequest
    ) {
        val defaultTitle = stringResource(R.string.settings)
        var selectScreen by remember { mutableStateOf(true) }
        var selectedIdx by remember { mutableStateOf(0) }
        var searchQuery by remember { mutableStateOf("") }
        val activity = LocalActivity.current
        val metrics = LocalAdaptiveMetrics.current

        val sectionStudy = "Учёба и расписание"
        val sectionUi = "Интерфейс и модули"
        val sectionSystem = "Синхронизация и защита"
        val sectionAbout = "О приложении"

        val modules = listOf(
            SettingsModule(
                section = sectionStudy,
                icon = Icons.Rounded.CalendarMonth,
                title = "Учёба и звонки",
                desc = "Звонки, пороги оценок, перемены, экспорт .ics",
                keywords = "общие звонки неделя порог оценки ics календарь рейтинг перемены",
                content = { Common() }
            ),
            SettingsModule(
                section = sectionUi,
                icon = Icons.Rounded.Brush,
                title = "Экраны и вид",
                desc = "Режимы разделов, шрифт, загрузка, маскот",
                keywords = "уроки оценки задания главная шрифт загрузка маскот люм",
                content = { ScreenViewsSettings() }
            ),
            SettingsModule(
                section = sectionUi,
                icon = Icons.Rounded.Widgets,
                title = "Модули и отклик",
                desc = "Вкладки, карточки дашборда и виброотклик",
                keywords = "модули вкладки радар контрольные посещаемость вибрация хаптик отклик",
                content = { AudioAndMotion() }
            ),
            SettingsModule(
                section = sectionUi,
                icon = Icons.Rounded.Tune,
                title = "Редактор экрана",
                desc = "Перемещение, форма уроков и кнопки",
                keywords = "редактор форма урока кнопки панель навигация",
                content = { ElementEditorSettings() }
            ),
            SettingsModule(
                section = sectionUi,
                icon = Icons.Rounded.AutoAwesome,
                title = "Эффекты и физика",
                desc = "Анимации, стекло, гироскоп и режим эко",
                keywords = "жидкое стекло анимации гироскоп тряска производительность эко гид",
                content = { EffectsTogglesSettings() }
            ),
            SettingsModule(
                section = sectionUi,
                icon = Icons.Rounded.Cloud,
                title = "Погода",
                desc = "Снег, дождь, листья, сакура, бабочки",
                keywords = "погода снег дождь сакура бабочки ветер",
                content = { WeatherSettings() }
            ),
            SettingsModule(
                section = sectionUi,
                icon = Icons.Rounded.Layers,
                title = "Конфиги",
                desc = "Пресеты, сохранение и JSON-экспорт",
                keywords = "конфиг пресет json экспорт импорт бэкап",
                content = { ConfigsSettings() }
            ),
            SettingsModule(
                section = sectionSystem,
                icon = Icons.Rounded.Sync,
                title = "Сеть и фон",
                desc = "Синхронизация, офлайн-кэш, VPN и прокси",
                keywords = "сеть прокси vpn фон синхронизация кэш интервал",
                content = { NetworkAndSyncSettings() }
            ),
            SettingsModule(
                section = sectionSystem,
                icon = Icons.Rounded.Notifications,
                title = stringResource(R.string.notifications),
                desc = stringResource(R.string.notifications_desc),
                keywords = "уведомления фон оценки пуш",
                content = { Notifications() }
            ),
            SettingsModule(
                section = sectionSystem,
                icon = Icons.Rounded.Lock,
                title = stringResource(R.string.security),
                desc = stringResource(R.string.security_desc),
                keywords = "пин код пароль отпечаток биометрия",
                content = { Security() }
            ),
            SettingsModule(
                section = sectionAbout,
                icon = Icons.Rounded.Info,
                title = stringResource(R.string.about),
                desc = stringResource(R.string.about_desc),
                keywords = "версия о приложении часы обновления",
                content = { About() }
            ),
        )

        val filteredModules = remember(searchQuery, modules.size) {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) modules else modules.filter {
                it.title.lowercase().contains(q) ||
                    it.desc.lowercase().contains(q) ||
                    it.section.lowercase().contains(q) ||
                    it.keywords.contains(q)
            }
        }
        val groupedModules = remember(filteredModules) {
            filteredModules.groupBy { it.section }.toList()
        }
        val activeModule = modules.getOrElse(selectedIdx) { modules.first() }
        val currentTitle = if (selectScreen && !metrics.twoPane) defaultTitle else activeModule.title

        CosmicWaterBackdrop {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (metrics.isWatch) 24.dp else metrics.horizontalPadding,
                            vertical = if (metrics.isWatch) 8.dp else 12.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (metrics.isWatch) Arrangement.Center else Arrangement.Start
                ) {
                    LiquidGlassIconButton(
                        size = if (metrics.isWatch) 28.dp else 40.dp,
                        sound = CosmicSound.SoftTap,
                        onClick = {
                            if (selectScreen || metrics.twoPane) onDismissRequest() else selectScreen = true
                        }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            stringResource(R.string.back),
                            modifier = Modifier.size(if (metrics.isWatch) 16.dp else 20.dp)
                        )
                    }
                    Spacer(Modifier.width(if (metrics.isWatch) 8.dp else 14.dp))
                    KineticLetterText(
                        text = currentTitle,
                        style = if (metrics.isWatch) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        triggerKey = currentTitle
                    )
                }

                if (metrics.twoPane) {
                    Row(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .width(280.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Поиск по настройкам") },
                                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(0xFF888888)) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.White,
                                    unfocusedBorderColor = Color(0xFF262626),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            groupedModules.forEach { (sectionName, sectionItems) ->
                                Text(
                                    text = sectionName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.50f),
                                    modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp)
                                )
                                sectionItems.forEach { mod ->
                                    val realIdx = modules.indexOf(mod)
                                    val isSel = realIdx == selectedIdx
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isSel) Color(0xFF1A1A1A) else Color(0xFF0A0A0A))
                                            .clickable { selectedIdx = realIdx }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(mod.icon, null, tint = if (isSel) Color.White else Color(0xFF888888), modifier = Modifier.size(18.dp))
                                        Text(
                                            text = mod.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSel) Color.White else Color(0xFFA3A3A3),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            LiquidGlassPill(
                                selected = false,
                                sound = CosmicSound.SoftTap,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    onDismissRequest()
                                    activity.logOut("User initiated log out from settings")
                                }
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(text = stringResource(R.string.log_out), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 28.dp)
                        ) {
                            activeModule.content()
                        }
                    }
                } else {
                    Box(Modifier.fillMaxSize()) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !selectScreen,
                            enter = slideInHorizontally(tween(260)) { it },
                            exit = slideOutHorizontally(tween(220)) { it }
                        ) {
                            val detailScroll = rememberScrollState()
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .then(if (metrics.isWatch) Modifier.watchRotaryScroll(detailScroll) else Modifier)
                                    .verticalScroll(detailScroll)
                                    .padding(bottom = if (metrics.isWatch) metrics.roundBottomPadding + 8.dp else 28.dp)
                            ) {
                                activeModule.content()
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = selectScreen,
                            enter = slideInHorizontally(tween(260)) { -it },
                            exit = slideOutHorizontally(tween(220)) { -it }
                        ) {
                            val listScroll = rememberScrollState()
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (metrics.isWatch) Modifier.watchRotaryScroll(listScroll) else Modifier)
                                    .verticalScroll(listScroll)
                                    .padding(
                                        start = if (metrics.isWatch) 12.dp else metrics.horizontalPadding,
                                        end = if (metrics.isWatch) 12.dp else metrics.horizontalPadding,
                                        top = 6.dp,
                                        bottom = if (metrics.isWatch) metrics.roundBottomPadding + 10.dp else 24.dp
                                    ),
                                verticalArrangement = Arrangement.spacedBy(if (metrics.isWatch) 7.dp else 10.dp)
                            ) {
                                if (!metrics.isWatch) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        placeholder = { Text("Поиск по настройкам") },
                                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(0xFF888888)) },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Color.White,
                                            unfocusedBorderColor = Color(0xFF262626),
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (metrics.isWatch) {
                                    // Clean 1-column Watch list without cramped 2-column grid
                                    modules.forEachIndexed { idx, mod ->
                                        LiquidGlassCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(16.dp),
                                            sound = CosmicSound.WaterDrop,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                            onClick = {
                                                selectedIdx = idx
                                                selectScreen = false
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White.copy(alpha = 0.08f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        mod.icon,
                                                        contentDescription = mod.title,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                Text(
                                                    text = mod.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    var animIndex = 0
                                    groupedModules.forEach { (sectionName, sectionItems) ->
                                        Text(
                                            text = sectionName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White.copy(alpha = 0.56f),
                                            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                                        )
                                        sectionItems.chunked(2).forEach { pair ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                pair.forEach { mod ->
                                                    val realIdx = modules.indexOf(mod)
                                                    val curAnim = animIndex++
                                                    OrganicAppear(
                                                        visible = true,
                                                        index = curAnim,
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        LiquidGlassCard(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(124.dp),
                                                            shape = RoundedCornerShape(18.dp),
                                                            sound = CosmicSound.WaterDrop,
                                                            contentPadding = PaddingValues(14.dp),
                                                            onClick = {
                                                                selectedIdx = realIdx
                                                                selectScreen = false
                                                            }
                                                        ) {
                                                            Column(
                                                                modifier = Modifier.fillMaxSize(),
                                                                verticalArrangement = Arrangement.SpaceBetween
                                                            ) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .size(34.dp)
                                                                        .clip(CircleShape)
                                                                        .background(Color.White.copy(alpha = 0.08f)),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Icon(
                                                                        mod.icon,
                                                                        contentDescription = mod.title,
                                                                        tint = Color.White,
                                                                        modifier = Modifier.size(18.dp)
                                                                    )
                                                                }
                                                                Column {
                                                                    Text(
                                                                        text = mod.title,
                                                                        style = MaterialTheme.typography.titleSmall,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        color = Color.White,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                    Text(
                                                                        text = mod.desc,
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = Color(0xFF888888),
                                                                        maxLines = 2,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                if (pair.size == 1) {
                                                    Spacer(Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(6.dp))
                                OrganicAppear(visible = true, index = 7) {
                                    LiquidGlassPill(
                                        selected = false,
                                        sound = CosmicSound.SoftTap,
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = {
                                            onDismissRequest()
                                            activity.logOut("User initiated log out from settings")
                                        }
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Logout,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.log_out),
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
