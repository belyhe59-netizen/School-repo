package org.bxkr.octodiary.domain

import android.content.Context
import androidx.annotation.Keep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.bxkr.octodiary.LocalNotesStore
import org.bxkr.octodiary.models.profile.Children
import org.bxkr.octodiary.network.NetworkService
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@Keep
enum class GdzSearchProvider(val labelRu: String) {
    YANDEX_GDZ("GDZ.ru напрямую"),
    GOOGLE_GDZ("GDZ.ru напрямую"),
    GDZ_CATALOG("Каталог GDZ.ru");

    companion object {
        fun fromId(id: String?): GdzSearchProvider {
            if (id.isNullOrBlank()) return GDZ_CATALOG
            return values().firstOrNull { it.name.equals(id.trim(), ignoreCase = true) } ?: GDZ_CATALOG
        }
    }
}

enum class GdzTaskKind(val prefixRu: String) {
    EXERCISE("№"),
    PAGE("стр."),
    PARAGRAPH("§")
}

data class GdzTaskRef(
    val kind: GdzTaskKind,
    val number: String,
    val queryTermRu: String,
    val pillLabel: String
)

@Keep
data class GdzBookOption(
    val path: String,
    val title: String,
    val isSupplemental: Boolean
)

data class GdzHomeworkMatch(
    val canonicalSubject: String,
    val gdzSubjectSlug: String,
    val grade: Int?,
    val savedAuthor: String?,
    val savedBookPath: String?,
    val savedBookTitle: String?,
    val tasks: List<GdzTaskRef>,
    val catalogUrl: String
)

object GdzResolver {

    private val GRADE_PREFIX_REGEX = Regex("""^\s*(\d{1,2})""")
    private val GRADE_ANY_REGEX = Regex("""(?iu)\b(1[01]|[1-9])\s*(?:класс|кл\.?|[а-яА-Яa-zA-Z])\b""")

    private val EXCLUDED_SUBJECT_TOKENS = listOf(
        "физкультур",
        "физическая культ",
        "музык",
        "изобразительн",
        "технолог",
        "разговоры о важном",
        "орксэ",
        "основы религиоз",
        "обж",
        "основы безопасности",
        "хореограф",
        "ритмик",
        "проектная деятельн"
    )

    private val SUPPLEMENTAL_BOOK_TOKENS = listOf(
        "рабочая тетрадь",
        "тетрадь",
        "контрольные",
        "самостоятельные",
        "дидактические",
        "проверочные",
        "тесты",
        "тренажер",
        "тренажёр",
        "контурные карты",
        "атлас",
        "методическое пособие"
    )

    private val EXERCISE_PREFIX_REGEX = Regex(
        """(?iu)(?:№+|номер(?:а|ов)?|упр(?:ажнени[еяй])?\.?|зад(?:ач[аи]|ани[еяй])?\.?|ex\.?|task)\s*([0-9]{1,4}(?:\s*[-–—]\s*[0-9]{1,4}|\s*[,;]\s*[0-9]{1,4})*)"""
    )
    private val PAGE_PREFIX_REGEX = Regex(
        """(?iu)(?:стр(?:аниц[аы])?\.?|(?:^|[\s,(])с\.|(?:^|[\s,(])p\.)\s*([0-9]{1,4}(?:\s*[-–—]\s*[0-9]{1,4})?)"""
    )
    private val PARAGRAPH_PREFIX_REGEX = Regex(
        """(?iu)(?:§+|пар(?:аграф)?\.?|(?:^|[\s,(])п\.)\s*([0-9]{1,3}(?:\s*[-–—]\s*[0-9]{1,3})?)"""
    )
    private val STANDALONE_NUMBER_REGEX = Regex("""\b(\d{1,4})\b""")
    private val COUNT_UNIT_FOLLOW_REGEX = Regex(
        """(?iu)^\s*(?:слов|слово|предложен|задач|задани|уравнен|пример|строк|минут|мин\.|час|част|вариант|глав|раз|балл|класс|кл\.|тест|вопрос|абзац|страниц|лет|год|г\.)"""
    )
    private val DATE_NEIGHBOR_REGEX = Regex("""^\s*[./]\s*\d{1,2}""")

    private val ANCHOR_TAG_REGEX = Regex("""<a\b[^>]*>""", RegexOption.IGNORE_CASE)
    private val HREF_ATTR_REGEX = Regex("""href\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
    private val TITLE_ATTR_REGEX = Regex("""title\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
    private val CLASS_ATTR_REGEX = Regex("""class\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
    private val BOOK_PATH_VALID_REGEX = Regex("""^/class-(?:1[01]|[1-9])/[a-z0-9_-]+/[a-z0-9_-]+/$""", RegexOption.IGNORE_CASE)
    private val CHAPTER_EXERCISE_REGEX = Regex(
        """^\d+-(?:chapter|par|p|part|glava|section)-(\d+)$""",
        RegexOption.IGNORE_CASE
    )
    private val PAGE_COMPOSITE_REGEX = Regex("""^\d+-page-(\d+)$""", RegexOption.IGNORE_CASE)

    fun resolveStudentGrade(child: Children?, overrideGrade: Int = 0): Int? {
        if (overrideGrade in 1..11) return overrideGrade
        if (child == null) return null
        val level = child.classLevelId.toInt()
        if (level in 1..11) return level
        return parseGradeFromClassName(child.className)
    }

    fun parseGradeFromClassName(className: String?): Int? {
        val raw = className?.trim().orEmpty()
        if (raw.isBlank()) return null
        val prefix = GRADE_PREFIX_REGEX.find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (prefix != null && prefix in 1..11) return prefix
        val any = GRADE_ANY_REGEX.find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
        return any?.takeIf { it in 1..11 }
    }

    /**
     * Maps Russian school subjects to exact verified `gdz.ru` URL slugs.
     */
    fun mapSubjectToGdz(rawSubject: String?): Pair<String, String>? {
        val raw = rawSubject?.trim().orEmpty()
        if (raw.isBlank()) return null
        val lower = raw.lowercase()
        if (lower == "изо" || lower == "труд" || EXCLUDED_SUBJECT_TOKENS.any { it in lower }) {
            return null
        }

        return when {
            "алгебр" in lower -> "Алгебра" to "algebra"
            "геометр" in lower -> "Геометрия" to "geometria"
            "вероятност" in lower && "статист" in lower -> "Вероятность и статистика" to "matematika"
            "математ" in lower -> "Математика" to "matematika"
            "русск" in lower && ("язык" in lower || "родн" in lower || lower == "русский") ->
                "Русский язык" to "russkii_yazik"
            "литератур" in lower -> "Литература" to "literatura"
            "англ" in lower -> "Английский язык" to "english"
            "немец" in lower -> "Немецкий язык" to "nemeckiy_yazik"
            "француз" in lower -> "Французский язык" to "francuzskiy_yazik"
            "испанск" in lower -> "Испанский язык" to "spanish"
            "физик" in lower -> "Физика" to "fizika"
            "хими" in lower -> "Химия" to "himiya"
            "биолог" in lower -> "Биология" to "biologiya"
            "географ" in lower -> "География" to "geografiya"
            "истори" in lower -> "История" to "istoriya"
            "обществозн" in lower -> "Обществознание" to "obshhestvoznanie"
            "информат" in lower -> "Информатика" to "informatika"
            "окружающ" in lower -> "Окружающий мир" to "okruzhajushhij_mir"
            "черчен" in lower -> "Черчение" to "cherchenie"
            else -> null
        }
    }

    private fun expandNumberGroup(rawGroup: String): List<String> {
        val out = mutableListOf<String>()
        val parts = rawGroup.split(Regex("[,;]"))
        for (part in parts) {
            val clean = part.trim()
            if (clean.isEmpty()) continue
            val rangeParts = clean.split(Regex("[-–—]"))
            if (rangeParts.size == 2) {
                val start = rangeParts[0].trim().toIntOrNull()
                val end = rangeParts[1].trim().toIntOrNull()
                if (start != null && end != null && start > 0 && end >= start) {
                    if (end - start in 1..5) {
                        for (n in start..end) out.add(n.toString())
                    } else {
                        out.add(start.toString())
                        if (end != start) out.add(end.toString())
                    }
                    continue
                }
            }
            val single = clean.toIntOrNull()
            if (single != null && single > 0) {
                out.add(single.toString())
            }
        }
        return out
    }

    fun extractHomeworkTasks(text: String, description: String = ""): List<GdzTaskRef> {
        val combined = listOf(text, description)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
        if (combined.isBlank()) return emptyList()

        val exercises = LinkedHashMap<String, GdzTaskRef>()
        val pages = LinkedHashMap<String, GdzTaskRef>()
        val paragraphs = LinkedHashMap<String, GdzTaskRef>()
        val consumedRanges = mutableListOf<IntRange>()

        for (match in EXERCISE_PREFIX_REGEX.findAll(combined)) {
            consumedRanges.add(match.range)
            val prefixLower = match.value.trim().lowercase()
            val isUpr = prefixLower.startsWith("упр")
            val nums = expandNumberGroup(match.groupValues[1])
            for (n in nums) {
                if (n.toIntOrNull() in 1900..2100) continue
                val qTerm = if (isUpr) "упражнение $n" else "номер $n"
                val label = if (isUpr) "ГДЗ упр. $n" else "ГДЗ № $n"
                exercises.putIfAbsent(n, GdzTaskRef(GdzTaskKind.EXERCISE, n, qTerm, label))
            }
        }

        for (match in PAGE_PREFIX_REGEX.findAll(combined)) {
            consumedRanges.add(match.range)
            val nums = expandNumberGroup(match.groupValues[1])
            for (n in nums) {
                if (n.toIntOrNull() in 1900..2100) continue
                pages.putIfAbsent(n, GdzTaskRef(GdzTaskKind.PAGE, n, "стр $n", "ГДЗ стр. $n"))
            }
        }

        for (match in PARAGRAPH_PREFIX_REGEX.findAll(combined)) {
            consumedRanges.add(match.range)
            val nums = expandNumberGroup(match.groupValues[1])
            for (n in nums) {
                if (n.toIntOrNull() in 1900..2100) continue
                paragraphs.putIfAbsent(n, GdzTaskRef(GdzTaskKind.PARAGRAPH, n, "параграф $n", "ГДЗ § $n"))
            }
        }

        if (exercises.isEmpty() && pages.isEmpty() && paragraphs.isEmpty()) {
            for (match in STANDALONE_NUMBER_REGEX.findAll(combined)) {
                val range = match.range
                if (consumedRanges.any { range.first in it || range.last in it }) continue
                val nStr = match.groupValues[1]
                val nInt = nStr.toIntOrNull() ?: continue
                if (nInt <= 0 || nInt in 1900..2100) continue
                val after = combined.substring((range.last + 1).coerceAtMost(combined.length))
                if (COUNT_UNIT_FOLLOW_REGEX.containsMatchIn(after)) continue
                if (DATE_NEIGHBOR_REGEX.containsMatchIn(after)) continue
                val beforeChar = combined.getOrNull(range.first - 1)
                if (beforeChar == '.' || beforeChar == '/') continue
                exercises.putIfAbsent(nStr, GdzTaskRef(GdzTaskKind.EXERCISE, nStr, "номер $nStr", "ГДЗ № $nStr"))
            }
        }

        return (exercises.values + pages.values + paragraphs.values).take(8)
    }

    fun popularAuthorsForSubject(canonicalSubject: String): List<String> = when (canonicalSubject) {
        "Алгебра" -> listOf("Макарычев", "Мерзляк", "Мордкович", "Алимов", "Колягин", "Никольский", "Дорофеев")
        "Геометрия" -> listOf("Атанасян", "Мерзляк", "Погорелов", "Бутузов")
        "Математика" -> listOf("Виленкин", "Мерзляк", "Никольский", "Дорофеев", "Петерсон", "Моро")
        "Русский язык" -> listOf("Бархударов", "Ладыженская", "Тростенцова", "Разумовская", "Рыбченкова")
        "Физика" -> listOf("Перышкин", "Лукашик", "Генденштейн", "Мякишев", "Марон")
        "Химия" -> listOf("Габриелян", "Рудзитис", "Еремин", "Кузнецова")
        "Английский язык" -> listOf("Ваулина", "Spotlight", "Афанасьева", "Starlight", "Кузовлев")
        "Информатика" -> listOf("Босова", "Поляков", "Семакин")
        "Биология" -> listOf("Пасечник", "Пономарева", "Сивоглазов")
        "География" -> listOf("Алексеев", "Климанова", "Домогацких")
        "История" -> listOf("Мединский", "Торкунов", "Арсентьев", "Вигасин")
        "Обществознание" -> listOf("Боголюбов", "Котова")
        "Литература" -> listOf("Коровина", "Меркин")
        "Вероятность и статистика" -> listOf("Высоцкий", "Тюрин", "Бунимович")
        else -> emptyList()
    }

    fun normalizeBookPath(raw: String?): String? {
        val clean = raw?.trim().orEmpty()
            .removePrefix("https://gdz.ru")
            .removePrefix("https://www.gdz.ru")
            .substringBefore('?')
            .substringBefore('#')
        if (clean.isBlank()) return null
        val normalized = "/" + clean.trim('/') + "/"
        return normalized.takeIf { BOOK_PATH_VALID_REGEX.matches(it) }
    }

    fun buildCatalogUrl(slug: String, grade: Int?): String =
        if (grade != null && grade in 1..11) {
            "https://gdz.ru/class-$grade/$slug/"
        } else {
            "https://gdz.ru/"
        }

    fun buildBookUrl(bookPath: String): String =
        "https://gdz.ru" + (normalizeBookPath(bookPath) ?: "/")

    /**
     * Parses real `<a class="book__link" href="/class-.../..." title="...">` textbook entries
     * from a `https://gdz.ru/class-{grade}/{slug}/` HTML page.
     */
    fun parseBooksFromCatalogHtml(html: String, subjectSlug: String): List<GdzBookOption> {
        if (html.isBlank()) return emptyList()
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<GdzBookOption>()
        val slugNeedle = "/${subjectSlug.lowercase()}/"

        for (tagMatch in ANCHOR_TAG_REGEX.findAll(html)) {
            val tag = tagMatch.value
            val cls = CLASS_ATTR_REGEX.find(tag)?.groupValues?.getOrNull(1).orEmpty()
            if (!cls.contains("book__link", ignoreCase = true)) continue
            val hrefRaw = HREF_ATTR_REGEX.find(tag)?.groupValues?.getOrNull(1) ?: continue
            val path = normalizeBookPath(hrefRaw) ?: continue
            if (!path.lowercase().contains(slugNeedle)) continue
            if (!seen.add(path)) continue

            val rawTitle = TITLE_ATTR_REGEX.find(tag)?.groupValues?.getOrNull(1).orEmpty()
                .replace(Regex("""^ГДЗ\s+""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\s+"""), " ")
                .trim()
            val title = rawTitle.ifBlank { path.trim('/').substringAfterLast('/') }
            val lower = (title + " " + path).lowercase()
            val isSupplemental = SUPPLEMENTAL_BOOK_TOKENS.any { it in lower }
            result.add(GdzBookOption(path = path, title = title, isSupplemental = isSupplemental))
        }
        return result
    }

    private fun normalizeCyrillicForMatch(text: String): String =
        text.lowercase().replace('ё', 'е').trim()

    fun pickPreferredBook(
        books: List<GdzBookOption>,
        savedBookPath: String?,
        savedAuthor: String?
    ): GdzBookOption? {
        if (books.isEmpty()) return null
        val normSavedPath = normalizeBookPath(savedBookPath)
        if (normSavedPath != null) {
            books.firstOrNull { it.path.equals(normSavedPath, ignoreCase = true) }?.let { return it }
        }
        val cleanAuthor = savedAuthor?.trim()?.takeIf { it.isNotBlank() }
        if (cleanAuthor != null) {
            val tokens = normalizeCyrillicForMatch(cleanAuthor)
                .split(Regex("""\s+"""))
                .filter { it.length >= 3 }
            if (tokens.isNotEmpty()) {
                val matchedPrimary = books.firstOrNull { book ->
                    !book.isSupplemental && tokens.any { tok ->
                        normalizeCyrillicForMatch(book.title).contains(tok) ||
                            book.path.lowercase().contains(tok)
                    }
                }
                if (matchedPrimary != null) return matchedPrimary
                val matchedAny = books.firstOrNull { book ->
                    tokens.any { tok ->
                        normalizeCyrillicForMatch(book.title).contains(tok) ||
                            book.path.lowercase().contains(tok)
                    }
                }
                if (matchedAny != null) return matchedAny
            }
        }
        return books.firstOrNull { !it.isSupplemental } ?: books.first()
    }

    /**
     * Scans a real `gdz.ru` textbook HTML page for the exact task link matching [task].
     * Supports `task-412`, `88-nom`, `11-chapter-1025`, `42-str`, `1-19-1`, and fallback forms.
     */
    fun findBestTaskUrlInBookHtml(
        bookPath: String,
        bookHtml: String,
        task: GdzTaskRef
    ): String? {
        val cleanBookPath = normalizeBookPath(bookPath) ?: return null
        if (bookHtml.isBlank()) return null
        val n = task.number.trim()
        if (n.isBlank()) return null

        val prefixLower = cleanBookPath.lowercase()
        val tails = LinkedHashSet<String>()
        for (hrefMatch in HREF_ATTR_REGEX.findAll(bookHtml)) {
            val rawHref = hrefMatch.groupValues[1].substringBefore('?').substringBefore('#')
            if (!rawHref.lowercase().startsWith(prefixLower)) continue
            val rest = rawHref.substring(cleanBookPath.length).trim('/')
            if (rest.isEmpty() || rest.contains('/')) continue
            tails.add(rest)
        }
        if (tails.isEmpty()) return null

        var bestTail: String? = null
        var bestScore = Int.MAX_VALUE

        for (tail in tails) {
            val lower = tail.lowercase()
            val score: Int? = when (task.kind) {
                GdzTaskKind.EXERCISE -> {
                    val chapterMatch = CHAPTER_EXERCISE_REGEX.matchEntire(lower)
                    when {
                        lower == "task-$n" || lower == "$n-nom" || lower == n -> 1
                        lower == "$n-task" || lower == "$n-item" || lower == "item-$n" ||
                            lower == "upr-$n" || lower == "$n-upr" || lower == "nom-$n" ||
                            lower == "z-$n" || lower == "$n-z" -> 2
                        chapterMatch != null && chapterMatch.groupValues[1] == n -> 3
                        chapterMatch == null && lower.endsWith("-$n") && !lower.contains("-str") && !lower.contains("-page") -> 5
                        chapterMatch == null && lower.startsWith("$n-") && !lower.contains("-chapter-") && !lower.contains("-str") && !lower.contains("-par") && !lower.contains("-page") -> 6
                        else -> null
                    }
                }
                GdzTaskKind.PAGE -> {
                    val pageComp = PAGE_COMPOSITE_REGEX.matchEntire(lower)
                    when {
                        lower == "$n-str" || lower == "str-$n" || lower == "page-$n" ||
                            lower == "$n-page" || lower == "s-$n" || lower == "$n-s" -> 1
                        pageComp != null && pageComp.groupValues[1] == n -> 2
                        lower.contains("str-$n") || lower.contains("page-$n") || lower.contains("$n-str") -> 4
                        else -> null
                    }
                }
                GdzTaskKind.PARAGRAPH -> {
                    when {
                        lower == "$n-par" || lower == "par-$n" || lower == "p-$n" ||
                            lower == "$n-p" || lower == "paragraph-$n" -> 1
                        Regex("""^\d+-$n-1$""").matches(lower) -> 2
                        Regex("""^$n-1$""").matches(lower) -> 3
                        else -> null
                    }
                }
            }
            if (score != null && score < bestScore) {
                bestScore = score
                bestTail = tail
                if (bestScore == 1) break
            }
        }

        return bestTail?.let { "https://gdz.ru$cleanBookPath$it/" }
    }

    fun resolveHomework(
        subjectName: String?,
        text: String,
        description: String = "",
        grade: Int?,
        savedAuthor: String? = null,
        savedBookPath: String? = null,
        savedBookTitle: String? = null
    ): GdzHomeworkMatch? {
        val mapped = mapSubjectToGdz(subjectName) ?: return null
        val (canonical, slug) = mapped
        val tasks = extractHomeworkTasks(text, description)
        return GdzHomeworkMatch(
            canonicalSubject = canonical,
            gdzSubjectSlug = slug,
            grade = grade?.takeIf { it in 1..11 },
            savedAuthor = savedAuthor?.trim()?.takeIf { it.isNotBlank() },
            savedBookPath = normalizeBookPath(savedBookPath),
            savedBookTitle = savedBookTitle?.trim()?.takeIf { it.isNotBlank() },
            tasks = tasks,
            catalogUrl = buildCatalogUrl(slug, grade)
        )
    }
}

/**
 * Fetches & caches real `gdz.ru` textbook catalogs and exercise links so tapping any
 * homework task opens the exact `https://gdz.ru/...` page directly in the system browser.
 */
object GdzDirectNavigator {
    private const val BROWSER_UA =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val catalogCache = ConcurrentHashMap<String, List<GdzBookOption>>()
    private val bookHtmlCache = ConcurrentHashMap<String, String>()

    private fun fetchGdzHtmlSync(url: String): String? {
        if (!url.startsWith("https://gdz.ru/")) return null
        val client = NetworkService.activeClient()
            .newBuilder()
            .connectTimeout(2500, TimeUnit.MILLISECONDS)
            .readTimeout(2500, TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .build()
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .header("Accept", "text/html,application/xhtml+xml")
            .header("Accept-Language", "ru-RU,ru;q=0.9")
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body()?.string()
            }
        }.getOrNull()
    }

    suspend fun fetchBooks(grade: Int, slug: String): List<GdzBookOption> {
        if (grade !in 1..11 || slug.isBlank()) return emptyList()
        val key = "$grade::$slug"
        catalogCache[key]?.let { return it }
        val url = GdzResolver.buildCatalogUrl(slug, grade)
        val html = withTimeoutOrNull(2600L) {
            withContext(Dispatchers.IO) { fetchGdzHtmlSync(url) }
        } ?: return emptyList()
        val parsed = GdzResolver.parseBooksFromCatalogHtml(html, slug)
        if (parsed.isNotEmpty()) {
            catalogCache[key] = parsed
        }
        return parsed
    }

    private suspend fun fetchBookHtml(bookPath: String): String? {
        val norm = GdzResolver.normalizeBookPath(bookPath) ?: return null
        bookHtmlCache[norm]?.let { return it }
        val html = withTimeoutOrNull(2600L) {
            withContext(Dispatchers.IO) { fetchGdzHtmlSync("https://gdz.ru$norm") }
        } ?: return null
        if (html.isNotBlank()) {
            bookHtmlCache[norm] = html
        }
        return html
    }

    suspend fun prefetchForMatch(match: GdzHomeworkMatch) {
        val grade = match.grade ?: return
        val savedPath = match.savedBookPath
        if (savedPath != null) {
            fetchBookHtml(savedPath)
            return
        }
        val books = fetchBooks(grade, match.gdzSubjectSlug)
        val preferred = GdzResolver.pickPreferredBook(books, null, match.savedAuthor) ?: return
        fetchBookHtml(preferred.path)
    }

    /**
     * Resolves a direct `https://gdz.ru/...` URL for [task] in [match].
     * Never returns a search engine (`yandex.ru` / `google.com`) or `site:` query.
     */
    suspend fun resolveDirectGdzUrl(
        context: Context,
        match: GdzHomeworkMatch,
        task: GdzTaskRef?
    ): String {
        val grade = match.grade ?: return match.catalogUrl
        val savedBookPath = match.savedBookPath
            ?: LocalNotesStore.getGdzBookPath(context, match.canonicalSubject, grade)

        val chosenPath = if (savedBookPath != null) {
            savedBookPath
        } else {
            val books = fetchBooks(grade, match.gdzSubjectSlug)
            GdzResolver.pickPreferredBook(books, null, match.savedAuthor)?.path
        }

        if (chosenPath == null) {
            return match.catalogUrl
        }
        if (task == null) {
            return GdzResolver.buildBookUrl(chosenPath)
        }

        val bookHtml = fetchBookHtml(chosenPath)
        if (!bookHtml.isNullOrBlank()) {
            val exact = GdzResolver.findBestTaskUrlInBookHtml(chosenPath, bookHtml, task)
            if (!exact.isNullOrBlank()) {
                return exact
            }
        }
        return GdzResolver.buildBookUrl(chosenPath)
    }
}
