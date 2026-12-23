package org.bxkr.octodiary.federal

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.os.Build
import android.os.Environment
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.googlecode.tesseract.android.ResultIterator
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class ChatLesson(
    val num: Int,
    val subject: String,
    val room: String,
)

data class ChatDay(
    val date: String,
    val weekday: String,
    val lessons: List<ChatLesson>,
    val source: String,
    val parsed: Boolean,
    val raw: String,
)

data class MaxPhotoStatus(
    val ok: Boolean,
    val message: String,
    val photos: Int = 0,
    val recognized: Int = 0,
)

private data class OcrWord(
    val text: String,
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
    val conf: Float,
) {
    val cx: Int get() = x + w / 2
    val cy: Int get() = y + h / 2
}

/**
 * Расписания из фото: папка MAX (Pictures/MAX), чистка старше 24 часов,
 * OCR (Tesseract, русский), разбор печатной таблицы расписания.
 *
 * Формат фото (проверено на реальных снимках от 22-23.12.2026):
 *  - печатная таблица A4, заголовок "День недели dd.MM.yyyy", снято повёрнутым на 90 град.
 *  - колонки - классы 5а, 5б, 6а, 6б, 7а, 7б, 8а, 8б, 9а, 9б, 10, 11
 *  - строки - номера уроков 1..8, номера напечатаны слева
 *  - в ячейке: предмет, затем кабинет (число) или метка (Ф, ст, х, тема)
 *  - встречаются подгруппы: "Труд" и "Иностр. языки" в одной ячейке
 */
object MaxPhotoSchedule {

    const val PREFS = "max_photo_schedule"
    private const val KEY_DAYS = "days_json"
    private const val KEY_DONE = "processed_md5"
    private const val KEY_LAST_RAW = "last_ocr_raw"
    private const val KEY_CLASS = "class_letter"
    private const val KEY_ENABLED = "enabled"

    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val WORK_WIDTH = 3456
    private const val REF_WIDTH = 3456f

    private val CLASSES = listOf("5а", "5б", "6а", "6б", "7а", "7б", "8а", "8б", "9а", "9б", "10", "11")
    private val WEEKDAY_RE = listOf(
        "понедельник", "вторник", "среда", "четверг", "пятница", "суббота", "воскресенье",
    )
    private val DATE_RE = Regex("(\\d{1,2})\\s*[.,]\\s*(\\d{1,2})\\s*[.,]\\s*(\\d{4})")
    private val KEYWORDS = listOf(
        "русский", "литература", "история", "биология", "геометрия", "алгебра", "физика",
        "химия", "музыка", "труд", "информатика", "обществознание", "география", "англ",
        "иностр", "физическая", "культура", "изобразительное", "искусство", "старт",
        "практическая", "вероятность", "статистика", "основы", "безопасности", "защиты",
        "родины", "спортивные", "подвижные", "игры", "индивидуальный", "проект", "решение",
        "задач", "сложности", "медицинская", "математика", "окружающий", "мир", "техно",
        "труд", "тема",
    )
    private val SUBJECT_DICT = listOf(
        "Русский язык", "Литература", "Родной язык", "Родная литература", "История",
        "Обществознание", "География", "Биология", "Физика", "Химия", "Геометрия", "Алгебра",
        "Математика", "Вероятность и статистика", "Информатика", "Музыка", "Труд",
        "Технология", "Изобразительное искусство", "Физическая культура", "ОБЖ",
        "Основы безопасности и защиты Родины", "Англ. язык", "Иностр. языки",
        "Спортивные подвижные игры", "Старт в химию", "Практическая химия",
        "Медицинская химия", "Индивидуальный проект", "Обществознание",
    )

    private val gson = Gson()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, on).apply()
    }

    fun hasAllFilesAccess(): Boolean =
        Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager()

    fun photosDir(): File = File(Environment.getExternalStorageDirectory(), "Pictures/MAX")

    fun classLetter(context: Context): String =
        prefs(context).getString(KEY_CLASS, "7а") ?: "7а"

    fun setClassLetter(context: Context, letter: String) {
        val norm = normalizeClass(letter)
        if (norm != null && norm in CLASSES) {
            prefs(context).edit().putString(KEY_CLASS, norm).apply()
        }
    }

    /** Вытащить класс из lesson_id федерального API вида "...-2026/2027-7А". */
    fun detectClassFromLessonId(lessonId: String): String? {
        val m = Regex("-\\s*(\\d{1,2})\\s*([А-Яа-яЁё])").find(lessonId) ?: return null
        return normalizeClass(m.groupValues[1] + m.groupValues[2].lowercase())
    }

    fun days(context: Context): List<ChatDay> {
        val json = prefs(context).getString(KEY_DAYS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<ChatDay>>() {}.type
            gson.fromJson<List<ChatDay>>(json, type) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun dayFor(context: Context, date: LocalDate): ChatDay? {
        val key = date.toString()
        return days(context).firstOrNull { it.date == key && it.parsed && it.lessons.isNotEmpty() }
    }

    fun lastRaw(context: Context): String =
        prefs(context).getString(KEY_LAST_RAW, "") ?: ""

    fun clearDays(context: Context) {
        prefs(context).edit().remove(KEY_DAYS).remove(KEY_LAST_RAW).remove(KEY_DONE).apply()
    }

    private fun saveDays(context: Context, items: List<ChatDay>) {
        val json = gson.toJson(items)
        prefs(context).edit().putString(KEY_DAYS, json).apply()
    }

    private fun markProcessed(context: Context, add: Collection<String>) {
        val p = prefs(context)
        val cur = p.getStringSet(KEY_DONE, emptySet())?.toMutableSet() ?: mutableSetOf()
        cur.addAll(add)
        val trimmed = cur.toList().takeLast(300).toSet()
        p.edit().putStringSet(KEY_DONE, trimmed).apply()
    }

    private fun processed(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_DONE, emptySet()) ?: emptySet()

    private fun isImage(f: File): Boolean {
        val n = f.name.lowercase()
        return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".webp")
    }

    private fun listImages(): List<File> {
        val dir = photosDir()
        val files = dir.listFiles() ?: return emptyList()
        return files.filter { it.isFile && isImage(it) }.sortedBy { it.lastModified() }
    }

    private fun md5(f: File): String {
        val md = MessageDigest.getInstance("MD5")
        f.inputStream().use { ins ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = ins.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun ensureTrainedData(context: Context): String {
        val base = File(context.filesDir, "tessdata")
        val target = File(base, "rus.traineddata")
        try {
            val asset = context.assets.open("tessdata/rus.traineddata")
            if (!target.exists() || target.length() == 0L) {
                base.mkdirs()
                asset.use { ins -> target.outputStream().use { outs -> ins.copyTo(outs) } }
            } else {
                asset.close()
            }
        } catch (e: Exception) {
        }
        return context.filesDir.absolutePath
    }

    private fun normalizeClass(raw: String): String? {
        val t = raw.trim().replace("Т", "7").replace("T", "7").replace("O", "0")
        if (t == "10" || t == "11") return t
        if (t.length == 2) {
            val a = t[0]
            val b = t[1]
            if (a in "56789" && (b == 'а' || b == 'б' || b == '6' || b == 'a')) {
                val bb = when (b) {
                    '6' -> 'б'
                    'a' -> 'а'
                    else -> b
                }
                return "$a$bb"
            }
        }
        return null
    }

    private fun scaleBitmap(src: Bitmap, width: Int): Bitmap {
        val h = max(1, (src.height.toFloat() * width / src.width).toInt())
        return Bitmap.createScaledBitmap(src, width, h, true)
    }

    private fun rotateBitmap(src: Bitmap, deg: Float): Bitmap {
        if (abs(deg) < 0.01f) return src
        val m = Matrix()
        m.postRotate(deg)
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    private fun loadBitmap(file: File): Bitmap? {
        return try {
            val opts = BitmapFactory.Options()
            opts.inJustDecodeBounds = true
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var sample = 1
            val maxDim = max(opts.outWidth, opts.outHeight)
            while (maxDim / (sample * 2) >= 2400) sample *= 2
            val opts2 = BitmapFactory.Options()
            opts2.inSampleSize = sample
            opts2.inPreferredConfig = Bitmap.Config.ARGB_8888
            BitmapFactory.decodeFile(file.absolutePath, opts2)
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }
    }

    private fun ocrWords(api: TessBaseAPI, bmp: Bitmap, psm: Int, minConf: Float): List<OcrWord> {
        api.setPageSegMode(psm)
        api.setImage(bmp)
        val out = ArrayList<OcrWord>()
        var it: ResultIterator? = null
        try {
            it = api.resultIterator
            it.begin()
            while (true) {
                val t = it.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_WORD)?.trim().orEmpty()
                val box = it.getBoundingBox(TessBaseAPI.PageIteratorLevel.RIL_WORD)
                val conf = it.confidence(TessBaseAPI.PageIteratorLevel.RIL_WORD)
                if (t.isNotEmpty() && box != null && box.size == 4 && conf >= minConf) {
                    val left = min(box[0], box[2])
                    val top = min(box[1], box[3])
                    val right = max(box[0], box[2])
                    val bottom = max(box[1], box[3])
                    out.add(OcrWord(t, left, top, right - left, bottom - top, conf))
                }
                if (!it.next(TessBaseAPI.PageIteratorLevel.RIL_WORD)) break
            }
        } catch (e: Exception) {
            // пустой результат
        } finally {
            try {
                it?.delete()
            } catch (e: Exception) {
            }
        }
        return out
    }

    private fun ocrText(api: TessBaseAPI, bmp: Bitmap, psm: Int): String {
        api.setPageSegMode(psm)
        api.setImage(bmp)
        return api.getUTF8Text() ?: ""
    }

    private fun scoreText(text: String): Int {
        val low = text.lowercase()
        var score = 0
        for (k in KEYWORDS) if (low.contains(k)) score += 1
        if (DATE_RE.containsMatchIn(low)) score += 3
        for (w in WEEKDAY_RE) if (low.contains(w)) score += 2
        return score
    }

    private fun detectOrientation(api: TessBaseAPI, bmp: Bitmap): Pair<Bitmap, Int> {
        val small = scaleBitmap(bmp, 720)
        var best = 0
        var bestScore = -1
        var bestText = ""
        val angles = intArrayOf(0, 90, 180, 270)
        for (a in angles) {
            val r = if (a == 0) small else rotateBitmap(small, a.toFloat())
            val txt = ocrText(api, r, TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT)
            val sc = scoreText(txt)
            if (sc > bestScore) {
                bestScore = sc
                best = a
                bestText = txt
            }
            if (r !== small) r.recycle()
        }
        small.recycle()
        val upright = if (best == 0) bmp else rotateBitmap(bmp, best.toFloat())
        return upright to bestScore
    }

    private fun estimateSkew(bmp: Bitmap): Float {
        val smallW = 420
        val small = scaleBitmap(bmp, smallW)
        var best = 0f
        var bestScore = -1.0
        var ang = -60 // -6.0 deg, шаг 0.5
        while (ang <= 60) {
            val r = rotateBitmap(small, ang / 10f)
            val w = r.width
            val h = r.height
            val px = IntArray(w * h)
            r.getPixels(px, 0, w, 0, 0, w, h)
            val prof = DoubleArray(h)
            for (y in 0 until h) {
                var dark = 0
                val off = y * w
                for (x in 0 until w) {
                    val v = px[off + x]
                    val lum = (Color.red(v) + Color.green(v) + Color.blue(v)) / 3
                    if (lum < 150) dark += 1
                }
                prof[y] = dark.toDouble()
            }
            var mean = 0.0
            for (v in prof) mean += v
            mean /= h
            var varSum = 0.0
            for (v in prof) varSum += (v - mean) * (v - mean)
            if (varSum > bestScore) {
                bestScore = varSum
                best = ang / 10f
            }
            if (r !== small) r.recycle()
            ang += 5
        }
        small.recycle()
        return best
    }

    private fun parseDate(raw: String): LocalDate? {
        val m = DATE_RE.find(raw) ?: return null
        return try {
            val d = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val y = m.groupValues[3].toInt()
            LocalDate.of(y, mo, d)
        } catch (e: Exception) {
            null
        }
    }

    private fun parseWeekday(raw: String): String {
        val low = raw.lowercase()
        for (w in WEEKDAY_RE) if (low.contains(w)) return w.replaceFirstChar { it.uppercase() }
        return ""
    }

    private fun median(values: List<Int>): Int {
        if (values.isEmpty()) return 0
        val s = values.sorted()
        return s[s.size / 2]
    }

    private fun levenshtein(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        if (m == 0) return n
        if (n == 0) return m
        var prev = IntArray(n + 1) { it }
        var cur = IntArray(n + 1)
        for (i in 1..m) {
            cur[0] = i
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            val t = prev
            prev = cur
            cur = t
        }
        return prev[n]
    }

    private fun normalizeSubject(raw: String): String {
        val cleaned = raw
            .replace(Regex("[^А-Яа-яЁёA-Za-z .-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.', '-', ' ')
        if (cleaned.isEmpty()) return ""
        val compact = cleaned.lowercase().replace(" ", "")
        var best = ""
        var bestDist = Int.MAX_VALUE
        for (d in SUBJECT_DICT) {
            val dc = d.lowercase().replace(" ", "")
            val dist = levenshtein(compact, dc)
            val allowed = if (dc.length >= 14) 3 else 2
            if (dist <= allowed && dist < bestDist) {
                bestDist = dist
                best = d
            }
        }
        if (best.isNotEmpty()) return best
        return cleaned.replaceFirstChar { it.uppercase() }
    }

    private fun parseCellText(raw: String): List<ChatLesson> {
        val lines = raw.split('\n')
            .map { it.replace(Regex("[|/_\\\\-—–=.,:;'\"`]+"), " ").replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()
        val text = lines.joinToString(" ")
        val tokens = text.split(' ').filter { it.isNotEmpty() }.toMutableList()
        if (tokens.isEmpty()) return emptyList()
        var room = ""
        val roomRe = Regex("^(\\d{1,3}|ф|ст|х|тема)$", RegexOption.IGNORE_CASE)
        while (tokens.isNotEmpty()) {
            val last = tokens.last().trim('.', ',', ' ')
            if (room.isEmpty() && roomRe.matches(last) && tokens.size > 1) {
                room = last
                tokens.removeAt(tokens.size - 1)
            } else if (last.isEmpty()) {
                tokens.removeAt(tokens.size - 1)
            } else {
                break
            }
        }
        val subjectRaw = tokens.joinToString(" ")
        if (subjectRaw.isBlank()) return emptyList()
        val low = subjectRaw.lowercase()
        if (Regex("\\bтруд\\b", RegexOption.IGNORE_CASE).containsMatchIn(subjectRaw) && low.contains("иностр")) {
            return listOf(
                ChatLesson(0, "Труд", room),
                ChatLesson(0, "Иностр. языки", room),
            )
        }
        val subject = normalizeSubject(subjectRaw)
        if (subject.isEmpty()) return emptyList()
        return listOf(ChatLesson(0, subject, room))
    }

    private fun cleanupAndScan(context: Context): MaxPhotoStatus {
        if (!hasAllFilesAccess()) {
            return MaxPhotoStatus(false, "Нет доступа к файлам (нужно разрешение «Все файлы»)")
        }
        val dir = photosDir()
        if (!dir.exists()) {
            return MaxPhotoStatus(
                true,
                "Папка Pictures/MAX не найдена. Включи автосохранение медиа в MAX",
            )
        }
        val now = System.currentTimeMillis()
        val files = listImages()
        val removed = ArrayList<File>()
        for (f in files) {
            if (now - f.lastModified() > DAY_MS) {
                if (f.delete()) removed.add(f)
            }
        }
        val alive = files.filter { !removed.contains(it) }
        val done = processed(context).toMutableSet()
        val newFiles = alive.filter { md5(it) !in done }
        if (newFiles.isEmpty()) {
            return MaxPhotoStatus(true, "Новых фото нет", alive.size, 0)
        }
        val datapath = ensureTrainedData(context)
        val api = TessBaseAPI()
        if (!api.init(datapath, "rus")) {
            return MaxPhotoStatus(false, "OCR не инициализировался")
        }
        var recognized = 0
        val store = days(context).toMutableList()
        try {
            for (f in newFiles) {
                var bmp: Bitmap? = null
                try {
                    bmp = loadBitmap(f) ?: continue
                    val hash = md5(f)
                    val (upright, score) = detectOrientation(api, bmp)
                    if (score < 4) {
                        done.add(hash)
                        continue
                    }
                    val skew = estimateSkew(upright)
                    val deskewed = rotateBitmap(upright, skew)
                    val work = if (deskewed.width >= 1800) {
                        scaleBitmap(deskewed, WORK_WIDTH)
                    } else {
                        scaleBitmap(deskewed, deskewed.width * 2)
                    }
                    val day = parsePhoto(context, api, work, f)
                    if (day != null) {
                        store.removeAll { it.date == day.date }
                        store.add(day)
                        recognized += 1
                    }
                    done.add(hash)
                } catch (e: Exception) {
                    // фото пропускаем, остальные обрабатываем
                } finally {
                    try {
                        bmp?.recycle()
                    } catch (e: Exception) {
                    }
                }
            }
        } finally {
            try {
                api.end()
            } catch (e: Exception) {
            }
        }
        val keepDates = LocalDate.now().minusDays(14).toString()
        val trimmed = store.filter { it.date >= keepDates }.sortedBy { it.date }
        saveDays(context, trimmed)
        markProcessed(context, done)
        return MaxPhotoStatus(true, "Обработано фото: " + newFiles.size, alive.size, recognized)
    }

    private fun parsePhoto(context: Context, api: TessBaseAPI, work: Bitmap, file: File): ChatDay? {
        val fullText = ocrText(api, work, TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK)
        val cleanRaw = fullText.replace(Regex("[ \\t]+"), " ").trim()
        prefs(context).edit().putString(KEY_LAST_RAW, cleanRaw).apply()
        val parsedDate = parseDate(cleanRaw)
        val weekday = parseWeekday(cleanRaw)
        val scale = work.width / REF_WIDTH

        val words = ocrWords(api, work, TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK, 25f)
        if (words.isEmpty()) return null

        // заголовки классов
        val classTokens = ArrayList<Pair<String, OcrWord>>()
        for (w in words) {
            val c = normalizeClass(w.text)
            if (c != null && c in CLASSES) classTokens.add(c to w)
        }
        classTokens.sortBy { it.second.cx }
        val merged = ArrayList<Pair<String, OcrWord>>()
        for (p in classTokens) {
            if (merged.isNotEmpty() && abs(p.second.cx - merged.last().second.cx) < (80 * scale).toInt()) continue
            merged.add(p)
        }
        val five = merged.firstOrNull { it.first == "5а" }?.second
        if (five == null) {
            return null
        }
        val diffs = ArrayList<Int>()
        for (i in 1 until merged.size) {
            val d = abs(merged[i].second.cx - merged[i - 1].second.cx)
            if (d > 140 * scale && d < 300 * scale) diffs.add(d)
        }
        var pitch = median(diffs).toFloat()
        if (pitch <= 0f) pitch = 205f * scale
        val cols = HashMap<Int, Int>()
        for (p in merged) {
            val idx = Math.round((p.second.cx - five.cx) / pitch)
            if (idx in 0..11 && !cols.containsKey(idx)) cols[idx] = p.second.cx
        }
        val cls = classLetter(context)
        val idx = CLASSES.indexOf(cls).let { if (it < 0) 4 else it }
        val cx = cols[idx]?.toFloat() ?: (five.cx + idx * pitch)
        val leftX = (cols[idx - 1]?.let { (it + cx) / 2f } ?: (cx - pitch / 2f)).toInt()
        val rightX = (cols[idx + 1]?.let { (it + cx) / 2f } ?: (cx + pitch / 2f)).toInt()

        // номера уроков в левом поле
        val stripLeft = max(0, (five.cx - 1.45f * pitch).toInt())
        val stripRight = max(stripLeft + 1, (five.cx - 0.55f * pitch).toInt())
        val stripTop = (work.height * 0.15f).toInt()
        val stripBottom = min(work.height - 1, (work.height * 0.97f).toInt())
        val strip = Bitmap.createBitmap(work, stripLeft, stripTop, stripRight - stripLeft, stripBottom - stripTop)
        val strip2 = scaleBitmap(strip, strip.width * 2)
        api.setVariable(TessBaseAPI.VAR_CHAR_WHITELIST, "12345678")
        val numWords = ocrWords(api, strip2, TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK, 60f)
        api.setVariable(TessBaseAPI.VAR_CHAR_WHITELIST, "")
        strip.recycle()
        strip2.recycle()
        val nums = ArrayList<Pair<Int, Float>>()
        for (w in numWords) {
            if (w.text.length == 1 && w.text[0] in '1'..'8') {
                val n = w.text[0] - '0'
                val y = stripTop + w.cy / 2f
                nums.add(n to y)
            }
        }
        nums.sortBy { it.first }
        if (nums.size < 2) return null
        // линейная подгонка y = a + b*(n-1)
        val nMean = nums.map { it.first.toFloat() }.average().toFloat()
        val yMean = nums.map { it.second }.average().toFloat()
        var num = 0.0
        var den = 0.0
        for ((n, y) in nums) {
            num += (n - nMean) * (y - yMean)
            den += (n - nMean) * (n - nMean)
        }
        if (den == 0.0) return null
        val b = (num / den).toFloat()
        val a = yMean - b * (nMean - 1f)
        if (b <= 0f) return null

        val lessons = ArrayList<ChatLesson>()
        val rowHalf = b * 0.47f
        val cellLeft = leftX + 6
        val cellRight = rightX - 6
        for (n in 1..8) {
            val yc = a + b * (n - 1)
            val top = max(0, (yc - rowHalf).toInt())
            val bottom = min(work.height, (yc + rowHalf).toInt())
            if (bottom - top < 8 || cellRight - cellLeft < 8) continue
            val cell = Bitmap.createBitmap(work, cellLeft, top, cellRight - cellLeft, bottom - top)
            val cellTxt = ocrText(api, cell, TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK)
            cell.recycle()
            val parts = parseCellText(cellTxt)
            for (p in parts) {
                lessons.add(ChatLesson(n, p.subject, p.room))
            }
        }

        val date = parsedDate ?: java.time.Instant.ofEpochMilli(file.lastModified())
            .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val parsedOk = parsedDate != null && (weekday.isNotBlank() || lessons.isNotEmpty()) && lessons.size >= 2
        return ChatDay(
            date = date.toString(),
            weekday = weekday,
            lessons = lessons,
            source = file.name,
            parsed = parsedOk,
            raw = cleanRaw,
        )
    }

    fun run(context: Context): MaxPhotoStatus {
        if (!isEnabled(context)) {
            return MaxPhotoStatus(true, "Авторазбор фото MAX выключен")
        }
        return cleanupAndScan(context)
    }
}
