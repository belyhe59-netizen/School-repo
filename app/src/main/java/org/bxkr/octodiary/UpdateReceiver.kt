package org.bxkr.octodiary

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.bxkr.octodiary.work.DiarySyncWorker

/**
 * Legacy alarm receiver retained for backward compatibility after upgrades from v7.x.
 * Delegates immediately to [DiarySyncWorker] (WorkManager) so all background syncs run
 * with proper network constraints, token refresh coordination, and lifecycle safety.
 */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (context.isDemo) return
        if (context.notificationPrefs.get<Boolean>("enabled") == false) return
        DiarySyncWorker.enqueueImmediate(context)
    }
}
