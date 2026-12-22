package org.bxkr.octodiary.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.bxkr.octodiary.BuildConfig
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.LocalAppCustomization
import org.bxkr.octodiary.LocalNotesStore
import org.bxkr.octodiary.domain.GdzBookOption
import org.bxkr.octodiary.domain.GdzDirectNavigator
import org.bxkr.octodiary.domain.GdzResolver
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPill

private tailrec fun Context.findActivityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
}

/**
 * Opens [url] immediately in the phone's external browser (works even when triggered inside
 * a Compose Dialog or ModalBottomSheet).
 */
fun openExternalBrowser(context: Context, url: String) {
    val clean = url.trim()
    if (!clean.startsWith("https://", ignoreCase = true) && !clean.startsWith("http://", ignoreCase = true)) {
        return
    }
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
    }
    val activity = context.findActivityOrNull()
    val launched = if (activity != null) {
        runCatching {
            activity.startActivity(intent)
            true
        }.getOrDefault(false)
    } else {
        false
    }
    if (!launched) {
        runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.applicationContext.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Не удалось открыть браузер", Toast.LENGTH_SHORT).show()
        }
    }
}

/**
 * Compact inline GDZ pills for homework cards and lesson homework blocks.
 * Prefetches real `gdz.ru` textbook task links in the background and opens `gdz.ru`
 * immediately in the phone's browser on tap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GdzQuickPillsRow(
    subjectName: String?,
    homeworkText: String,
    description: String = "",
    maxInlineTasks: Int = 3,
    showCatalogWhenNoNumbers: Boolean = false
) {
    val metrics = LocalAdaptiveMetrics.current
    val custom = LocalAppCustomization.current
    if (metrics.isWatch || BuildConfig.IS_WATCH_BUILD || !custom.showGdzHelper) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gdzVersion by LocalNotesStore.gdzVersion.collectAsState()
    val child = DataService.currentChildOrNull()
    val grade = remember(child?.classLevelId, child?.className, custom.gdzGradeOverride) {
        GdzResolver.resolveStudentGrade(child, custom.gdzGradeOverride)
    }

    val match = remember(subjectName, homeworkText, description, grade, gdzVersion) {
        val mapped = GdzResolver.mapSubjectToGdz(subjectName) ?: return@remember null
        val canonical = mapped.first
        GdzResolver.resolveHomework(
            subjectName = subjectName,
            text = homeworkText,
            description = description,
            grade = grade,
            savedAuthor = LocalNotesStore.getGdzAuthor(context, canonical),
            savedBookPath = LocalNotesStore.getGdzBookPath(context, canonical, grade),
            savedBookTitle = LocalNotesStore.getGdzBookTitle(context, canonical, grade)
        )
    } ?: return

    if (match.tasks.isEmpty() && !showCatalogWhenNoNumbers) return

    var loadingTaskKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(match.canonicalSubject, match.grade, match.savedBookPath, match.savedAuthor) {
        GdzDirectNavigator.prefetchForMatch(match)
    }

    Spacer(Modifier.height(6.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (match.tasks.isNotEmpty()) {
            match.tasks.take(maxInlineTasks).forEach { task ->
                val taskKey = "${task.kind.name}:${task.number}"
                val isOpening = loadingTaskKey == taskKey
                LiquidGlassPill(
                    selected = isOpening,
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                    onClick = {
                        if (loadingTaskKey != null) return@LiquidGlassPill
                        loadingTaskKey = taskKey
                        scope.launch {
                            val targetUrl = try {
                                GdzDirectNavigator.resolveDirectGdzUrl(context, match, task)
                            } finally {
                                loadingTaskKey = null
                            }
                            openExternalBrowser(context, targetUrl)
                        }
                    }
                ) {
                    if (isOpening) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(11.dp),
                            strokeWidth = 1.5.dp,
                            color = Color.Black
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = task.pillLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
                    )
                }
            }
            if (match.tasks.size > maxInlineTasks) {
                Text(
                    text = "+${match.tasks.size - maxInlineTasks}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }
        } else {
            LiquidGlassPill(
                selected = false,
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                onClick = {
                    val direct = match.savedBookPath?.let { GdzResolver.buildBookUrl(it) } ?: match.catalogUrl
                    openExternalBrowser(context, direct)
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "GDZ.ru${match.grade?.let { " · $it кл." }.orEmpty()}",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

/**
 * Full Auto-GDZ card inside Homework Detail modal with live `gdz.ru` textbook selector
 * and immediate direct `https://gdz.ru/...` external browser opening.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GdzHomeworkDetailCard(
    subjectName: String?,
    homeworkText: String,
    description: String = ""
) {
    val metrics = LocalAdaptiveMetrics.current
    val custom = LocalAppCustomization.current
    if (metrics.isWatch || BuildConfig.IS_WATCH_BUILD || !custom.showGdzHelper) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gdzVersion by LocalNotesStore.gdzVersion.collectAsState()
    val child = DataService.currentChildOrNull()
    val grade = remember(child?.classLevelId, child?.className, custom.gdzGradeOverride) {
        GdzResolver.resolveStudentGrade(child, custom.gdzGradeOverride)
    }

    val match = remember(subjectName, homeworkText, description, grade, gdzVersion) {
        val mapped = GdzResolver.mapSubjectToGdz(subjectName) ?: return@remember null
        val canonical = mapped.first
        GdzResolver.resolveHomework(
            subjectName = subjectName,
            text = homeworkText,
            description = description,
            grade = grade,
            savedAuthor = LocalNotesStore.getGdzAuthor(context, canonical),
            savedBookPath = LocalNotesStore.getGdzBookPath(context, canonical, grade),
            savedBookTitle = LocalNotesStore.getGdzBookTitle(context, canonical, grade)
        )
    } ?: return

    val fallbackAuthors = remember(match.canonicalSubject) {
        GdzResolver.popularAuthorsForSubject(match.canonicalSubject)
    }
    var liveBooks by remember(match.canonicalSubject, match.grade) { mutableStateOf<List<GdzBookOption>>(emptyList()) }
    var showBookPicker by remember(match.canonicalSubject) { mutableStateOf(false) }
    var openingKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(match.canonicalSubject, match.grade, match.savedBookPath, match.savedAuthor) {
        val g = match.grade
        if (g != null) {
            liveBooks = GdzDirectNavigator.fetchBooks(g, match.gdzSubjectSlug)
        }
        GdzDirectNavigator.prefetchForMatch(match)
    }

    val activeBookLabel = remember(match.savedBookTitle, match.savedAuthor, liveBooks, match.savedBookPath) {
        when {
            !match.savedBookTitle.isNullOrBlank() -> match.savedBookTitle
            !match.savedAuthor.isNullOrBlank() -> match.savedAuthor
            liveBooks.isNotEmpty() -> GdzResolver.pickPreferredBook(liveBooks, match.savedBookPath, match.savedAuthor)?.title
            else -> null
        }
    }

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GDZ.ru · ${match.canonicalSubject}${match.grade?.let { " · $it кл." }.orEmpty()}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        text = activeBookLabel?.let { "Учебник: $it" }
                            ?: "Откроется напрямую на GDZ.ru в браузере",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.62f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                LiquidGlassPill(
                    selected = showBookPicker,
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                    onClick = { showBookPicker = !showBookPicker }
                ) {
                    Text(
                        text = "Учебник",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            if (showBookPicker) {
                if (liveBooks.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Выберите ваш учебник на GDZ.ru:",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LiquidGlassPill(
                                selected = match.savedBookPath == null && match.savedAuthor == null,
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp),
                                onClick = {
                                    LocalNotesStore.setGdzBook(context, match.canonicalSubject, match.grade, null, null)
                                    LocalNotesStore.setGdzAuthor(context, match.canonicalSubject, null)
                                }
                            ) {
                                Text("Авто", style = MaterialTheme.typography.labelSmall)
                            }
                            liveBooks.take(12).forEach { book ->
                                val isSel = match.savedBookPath.equals(book.path, ignoreCase = true)
                                LiquidGlassPill(
                                    selected = isSel,
                                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp),
                                    onClick = {
                                        LocalNotesStore.setGdzBook(context, match.canonicalSubject, match.grade, book.path, book.title)
                                        LocalNotesStore.setGdzAuthor(context, match.canonicalSubject, null)
                                        Toast.makeText(context, "Учебник выбран", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Text(
                                        text = book.title.take(36),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else if (fallbackAuthors.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LiquidGlassPill(
                            selected = match.savedAuthor.isNullOrBlank(),
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                            onClick = { LocalNotesStore.setGdzAuthor(context, match.canonicalSubject, null) }
                        ) {
                            Text("Авто", style = MaterialTheme.typography.labelSmall)
                        }
                        fallbackAuthors.forEach { author ->
                            LiquidGlassPill(
                                selected = match.savedAuthor.equals(author, ignoreCase = true),
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                                onClick = {
                                    LocalNotesStore.setGdzAuthor(context, match.canonicalSubject, author)
                                    LocalNotesStore.setGdzBook(context, match.canonicalSubject, match.grade, null, null)
                                    Toast.makeText(context, "Автор: $author", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Text(author, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                match.tasks.forEach { task ->
                    val taskKey = "${task.kind.name}:${task.number}"
                    val isOpening = openingKey == taskKey
                    LiquidGlassPill(
                        selected = true,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        onClick = {
                            if (openingKey != null) return@LiquidGlassPill
                            openingKey = taskKey
                            scope.launch {
                                val targetUrl = try {
                                    GdzDirectNavigator.resolveDirectGdzUrl(context, match, task)
                                } finally {
                                    openingKey = null
                                }
                                openExternalBrowser(context, targetUrl)
                            }
                        }
                    ) {
                        if (isOpening) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.5.dp,
                                color = Color.Black
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = task.pillLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace)
                        )
                    }
                }
                LiquidGlassPill(
                    selected = match.tasks.isEmpty(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    onClick = {
                        val direct = match.savedBookPath?.let { GdzResolver.buildBookUrl(it) } ?: match.catalogUrl
                        openExternalBrowser(context, direct)
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (match.savedBookPath != null) "Открыть учебник" else "Каталог GDZ.ru",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
