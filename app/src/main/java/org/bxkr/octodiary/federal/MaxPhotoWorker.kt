package org.bxkr.octodiary.federal

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class MaxPhotoWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            MaxPhotoSchedule.run(applicationContext)
            Result.success()
        } catch (e: Exception) {
            Result.success()
        }
    }

    companion object {
        private const val PERIODIC = "max_photo_schedule_periodic"
        private const val ONCE = "max_photo_schedule_once"

        fun schedule(context: Context) {
            try {
                val req = PeriodicWorkRequestBuilder<MaxPhotoWorker>(60, TimeUnit.MINUTES)
                    .setConstraints(Constraints.NONE)
                    .build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    PERIODIC,
                    ExistingPeriodicWorkPolicy.KEEP,
                    req,
                )
            } catch (e: Exception) {
            }
        }

        fun runNow(context: Context) {
            try {
                val req = OneTimeWorkRequestBuilder<MaxPhotoWorker>().build()
                WorkManager.getInstance(context).enqueueUniqueWork(
                    ONCE,
                    ExistingWorkPolicy.REPLACE,
                    req,
                )
            } catch (e: Exception) {
            }
        }
    }
}
