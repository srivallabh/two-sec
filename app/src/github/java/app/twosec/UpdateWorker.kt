package app.twosec

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * Runs about once an hour while the phone is online. If GitHub has a newer release, it
 * installs it straight away (when allowed), or else posts a notification.
 */
class UpdateWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val ctx = applicationContext
        val release = try {
            Updater.fetchNewer(ctx)
        } catch (e: Exception) {
            Log.w(TAG, "update check failed", e)
            return Result.retry()
        } ?: return Result.success()

        val prefs = Prefs(ctx)
        // Try a hands-off install once per version. If Android then wants a tap, the
        // installer result posts a notification for it.
        if (prefs.autoUpdate && Updater.canInstall(ctx) && prefs.autoTriedTag != release.tag) {
            prefs.autoTriedTag = release.tag
            try {
                Updater.install(ctx, Updater.download(ctx, release))
                return Result.success()
            } catch (e: Exception) {
                Log.w(TAG, "automatic update failed", e)
            }
        }
        if (prefs.notifiedTag != release.tag) {
            prefs.notifiedTag = release.tag
            Updater.notifyAvailable(ctx, release)
        }
        return Result.success()
    }

    companion object {
        private const val TAG = "two-sec-update"
        private const val WORK_NAME = "update-check"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
