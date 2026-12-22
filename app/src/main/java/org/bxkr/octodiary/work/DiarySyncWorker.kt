package org.bxkr.octodiary.work

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bxkr.octodiary.CustomizationPrefs
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.Diary
import org.bxkr.octodiary.DiaryCacheManager
import org.bxkr.octodiary.MainActivity
import org.bxkr.octodiary.R
import org.bxkr.octodiary.authPrefs
import org.bxkr.octodiary.cachePrefs
import org.bxkr.octodiary.formatToDay
import org.bxkr.octodiary.get
import org.bxkr.octodiary.getFromJson
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.mainPrefs
import org.bxkr.octodiary.models.profile.ProfileResponse
import org.bxkr.octodiary.network.NetworkService
import org.bxkr.octodiary.network.TokenRefreshCoordinator
import org.bxkr.octodiary.network.interfaces.MainSchoolAPI
import org.bxkr.octodiary.network.interfaces.SecondaryAPI
import org.bxkr.octodiary.notificationPrefs
import org.bxkr.octodiary.save
import org.bxkr.octodiary.security.SecureTokenStore
import org.bxkr.octodiary.widget.WidgetUpdater
import java.util.Calendar
import java.util.Date
import java.util.concurrent.TimeUnit

private const val TAG = "DiarySyncWorker"

class DiarySyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val ctx = applicationContext
        if (ctx.isDemo) return@withContext Result.success()
        if (ctx.notificationPrefs.get<Boolean>("enabled") == false) return@withContext Result.success()

        val subsystem = ctx.authPrefs.get<Int>("subsystem") ?: return@withContext Result.success()
        if (subsystem !in Diary.values().indices) return@withContext Result.success()
        var token = SecureTokenStore.getSecret(ctx, SecureTokenStore.KEY_ACCESS_TOKEN)
            ?.takeIf { it.isNotBlank() } ?: return@withContext Result.success()
        val studentId = ctx.notificationPrefs.get<Long>("student_id") ?: return@withContext Result.success()

        val diary = Diary.values()[subsystem]
        NetworkService.applyNetworkConfig(CustomizationPrefs.state(ctx).value.network)
        val api = NetworkService.mainSchoolApi(MainSchoolAPI.getBaseUrl(diary))
        val gson = Gson()

        try {
            var marksResp = api.subjectMarksShort(accessToken = token, studentId = studentId).execute()
            if (marksResp.code() == 401) {
                val refreshed = TokenRefreshCoordinator.refreshSuspend(ctx, force = true)
                if (!refreshed.isNullOrBlank() && refreshed != token) {
                    token = refreshed
                    marksResp = api.subjectMarksShort(accessToken = token, studentId = studentId).execute()
                }
            }

            var hasNewMarks = false
            if (marksResp.isSuccessful) {
                val currentMarks = marksResp.body()?.payload.orEmpty()
                val rawPastIds = ctx.notificationPrefs.get<String>("mark_ids")
                val pastMarkIds: MutableSet<Long> = if (!rawPastIds.isNullOrBlank()) {
                    runCatching {
                        gson.fromJson<List<Long>>(
                            rawPastIds,
                            object : TypeToken<List<Long>>() {}.type
                        )?.toMutableSet()
                    }.getOrNull() ?: mutableSetOf()
                } else {
                    mutableSetOf()
                }

                val activeIds = HashSet<Long>()
                currentMarks.forEach { subject ->
                    subject.marks?.forEach { mark ->
                        activeIds.add(mark.id)
                        if (mark.id !in pastMarkIds) {
                            hasNewMarks = true
                            ctx.sendMarkNotification(
                                value = mark.value,
                                weight = mark.weight,
                                subjectName = subject.subjectName,
                                controlFormName = mark.controlFormName
                            )
                            pastMarkIds.add(mark.id)
                        }
                    }
                }
                if (pastMarkIds.size > 2000) {
                    pastMarkIds.retainAll(activeIds)
                }
                ctx.notificationPrefs.save("mark_ids" to gson.toJson(pastMarkIds.toList()))
            }

            var updatedInMemory = false
            if (hasNewMarks) {
                val fromDate = Calendar.getInstance().apply { add(Calendar.WEEK_OF_YEAR, -4) }.time.formatToDay()
                val dateResp = runCatching {
                    api.markList(token, studentId, fromDate, Date().formatToDay()).execute()
                }.getOrNull()
                if (dateResp != null && dateResp.isSuccessful) {
                    val body = dateResp.body()
                    if (body != null) {
                        ctx.cachePrefs.save(
                            "marksDate" to gson.toJson(body),
                            DiaryCacheManager.KEY_AGE to System.currentTimeMillis(),
                            DiaryCacheManager.KEY_SCHEMA_VERSION to DiaryCacheManager.SCHEMA_VERSION
                        )
                        withContext(Dispatchers.Main) {
                            if (DataService.hasMarksDate) {
                                DataService.marksDate = body
                                updatedInMemory = true
                            }
                        }
                    }
                }

                val subjResp = runCatching {
                    api.subjectMarks(token, studentId).execute()
                }.getOrNull()
                if (subjResp != null && subjResp.isSuccessful) {
                    val payload = subjResp.body()?.payload
                    if (payload != null) {
                        ctx.cachePrefs.save(
                            "marksSubject" to gson.toJson(payload),
                            DiaryCacheManager.KEY_AGE to System.currentTimeMillis(),
                            DiaryCacheManager.KEY_SCHEMA_VERSION to DiaryCacheManager.SCHEMA_VERSION
                        )
                        withContext(Dispatchers.Main) {
                            if (DataService.hasMarksSubject) {
                                DataService.marksSubject = payload
                                updatedInMemory = true
                            }
                        }
                    }
                }
            }

            // Sync past 7 days + upcoming 14 days of homeworks so overdue & upcoming tasks stay current
            val hwFrom = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -7) }.time.formatToDay()
            val hwTo = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 14) }.time.formatToDay()
            val hwResp = runCatching {
                api.homeworks(token, studentId, hwFrom, hwTo).execute()
            }.getOrNull()
            if (hwResp != null && hwResp.isSuccessful && hwResp.body() != null) {
                val list = runCatching { hwResp.body()?.payload }.getOrNull().orEmpty()
                ctx.cachePrefs.save(
                    "homeworks" to gson.toJson(list),
                    DiaryCacheManager.KEY_AGE to System.currentTimeMillis(),
                    DiaryCacheManager.KEY_SCHEMA_VERSION to DiaryCacheManager.SCHEMA_VERSION
                )
                withContext(Dispatchers.Main) {
                    if (DataService.hasHomeworks) {
                        DataService.homeworks = list
                        updatedInMemory = true
                    }
                }
            }

            // Keep current + next week eventCalendar fresh for home-screen Schedule & Status widgets
            val cachedProfile = ctx.cachePrefs.getFromJson<ProfileResponse>("profile")
            val activeChild = cachedProfile?.children?.firstOrNull { it.studentId == studentId }
                ?: cachedProfile?.children?.firstOrNull()
            if (activeChild != null && activeChild.contingentGuid.isNotBlank()) {
                val weekStartsMonday = ctx.mainPrefs.get<Boolean>(
                    org.bxkr.octodiary.components.settings.CommonPrefs.weekStartsAlwaysMonday.prefKey
                ) ?: false
                val (startDate, endDate) = DataService.computeWeekBounds(
                    anchor = Date(),
                    weeksBefore = 0,
                    weeksAfter = 1,
                    weekStartsAlwaysMonday = weekStartsMonday
                )
                val roleHeader = if (cachedProfile?.profile?.type?.lowercase()?.let {
                        it.contains("parent") || it.contains("representative")
                    } == true
                ) NetworkService.MESRole.PARENT else NetworkService.MESRole.STUDENT
                val secondaryApi = NetworkService.secondaryApi(SecondaryAPI.getBaseUrl(diary))
                val evResp = runCatching {
                    secondaryApi.events(
                        authHeader = "Bearer $token",
                        personIds = activeChild.contingentGuid,
                        beginDate = startDate.formatToDay(),
                        endDate = endDate.formatToDay(),
                        expandFields = "homework,marks",
                        mesRole = roleHeader
                    ).execute()
                }.getOrNull()
                if (evResp != null && evResp.isSuccessful && evResp.body() != null) {
                    val freshEvents = evResp.body()?.response.orEmpty()
                    val freshRange = listOf(startDate.time, endDate.time)
                    ctx.cachePrefs.save(
                        "eventCalendar" to gson.toJson(freshEvents),
                        "eventsRange" to gson.toJson(freshRange),
                        DiaryCacheManager.KEY_AGE to System.currentTimeMillis(),
                        DiaryCacheManager.KEY_SCHEMA_VERSION to DiaryCacheManager.SCHEMA_VERSION
                    )
                    withContext(Dispatchers.Main) {
                        if (DataService.hasEventCalendar) {
                            DataService.eventCalendar = freshEvents
                            DataService.eventsRange = freshRange
                            updatedInMemory = true
                        }
                    }
                }
            }

            if (updatedInMemory) {
                withContext(Dispatchers.Main) {
                    DataService.notifyDataChanged()
                }
            }

            WidgetUpdater.updateAllWidgets(ctx)
            Result.success()
        } catch (t: Throwable) {
            Log.w(TAG, "Background sync failed: ${t.message}")
            Result.retry()
        }
    }

    private fun Context.sendMarkNotification(
        value: String,
        weight: Int,
        subjectName: String,
        controlFormName: String,
    ) {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val totalCount = notificationPrefs.get<Int>("total_count") ?: 0
        val suffix = if (weight != 1) "^$weight" else ""
        val notification: Notification = Notification.Builder(this, "data_update")
            .setContentTitle(getText(R.string.notification_new_mark_title))
            .setContentText(
                if (notificationPrefs.get<Boolean>("_hide_mark_value") == true) {
                    getString(
                        R.string.notification_new_mark_text_no_value,
                        subjectName,
                        controlFormName
                    )
                } else {
                    getString(
                        R.string.notification_new_mark_text,
                        value + suffix,
                        subjectName,
                        controlFormName
                    )
                }
            )
            .setAutoCancel(true)
            .setSmallIcon(R.drawable.ic_round_menu_book_24)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    1,
                    Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
            .setTicker(getText(R.string.school_out_of_date))
            .build()
        notificationPrefs.save("total_count" to totalCount + 1)
        NotificationManagerCompat.from(this).notify(totalCount + 1, notification)
    }

    companion object {
        const val UNIQUE_PERIODIC_WORK = "myschool_bg_sync"
        private const val UNIQUE_ONETIME_WORK = "myschool_bg_sync_once"

        fun schedule(context: Context, intervalMinutes: Int) {
            val safeMinutes = intervalMinutes.coerceIn(15, 360).toLong()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<DiarySyncWorker>(
                safeMinutes,
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.REPLACE,
                request
            )
        }

        fun enqueueImmediate(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<DiarySyncWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_ONETIME_WORK,
                ExistingWorkPolicy.KEEP,
                request
            )
        }

        fun cancel(context: Context) {
            runCatching {
                val wm = WorkManager.getInstance(context)
                wm.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
                wm.cancelUniqueWork(UNIQUE_ONETIME_WORK)
            }
        }
    }
}
