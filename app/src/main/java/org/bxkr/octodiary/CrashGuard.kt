package org.bxkr.octodiary

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.bxkr.octodiary.ui.cosmic.LiquidGlassButton
import org.bxkr.octodiary.ui.cosmic.LiquidGlassPrimaryButton
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashGuard {
    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_LOG_CHARS = 12_000
    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appCtx = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(Date())
                val header = "MySchool Clean v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) @ $timestamp\nThread: ${thread.name}\n\n"
                val trace = throwable.stackTraceToString()
                File(appCtx.filesDir, FILE_NAME).writeText((header + trace).take(MAX_LOG_CHARS))
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun readLastCrash(context: Context): String? = runCatching {
        val f = File(context.applicationContext.filesDir, FILE_NAME)
        if (f.exists()) f.readText().takeIf { it.isNotBlank() } else null
    }.getOrNull()

    fun clearLastCrash(context: Context) {
        runCatching { File(context.applicationContext.filesDir, FILE_NAME).delete() }
    }
}

@Composable
fun CrashRecoveryScreen(
    crashLog: String,
    onRetry: () -> Unit,
    onClearCacheAndRetry: () -> Unit,
    onLogOut: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Обнаружен сбой при прошлом запуске",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = "Приложение перехватило ошибку, чтобы не вылетать по кругу. Можно скопировать лог и отправить разработчику или сбросить кэш.",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.72f)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .heightIn(min = 160.dp, max = 360.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF0B0B0B))
                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                .verticalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            Text(
                text = crashLog,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                ),
                color = Color.White.copy(alpha = 0.88f)
            )
        }
        Spacer(Modifier.height(4.dp))
        LiquidGlassPrimaryButton(
            text = "Скопировать ошибку",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                clipboard.setText(AnnotatedString(crashLog))
                Toast.makeText(context, "Лог ошибки скопирован", Toast.LENGTH_SHORT).show()
            }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiquidGlassButton(
                text = "Повторить",
                modifier = Modifier.weight(1f),
                onClick = onRetry
            )
            LiquidGlassButton(
                text = "Сбросить кэш",
                modifier = Modifier.weight(1f),
                onClick = onClearCacheAndRetry
            )
        }
        LiquidGlassButton(
            text = "Выйти из аккаунта",
            modifier = Modifier.fillMaxWidth(),
            onClick = onLogOut
        )
    }
}
