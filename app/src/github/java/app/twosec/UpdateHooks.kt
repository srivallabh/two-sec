package app.twosec

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import app.twosec.databinding.ActivityMainBinding
import app.twosec.databinding.ActivitySettingsBinding

/**
 * Sideload (GitHub) build: two-sec updates itself from GitHub Releases.
 *
 * The Play build has its own UpdateHooks that does nothing, because Play policy only allows
 * Google Play to update an app it distributes. Screens call these hooks and never [Updater]
 * directly, so none of the update code or permissions end up in the Play build.
 */
object UpdateHooks {

    fun onServiceConnected(context: Context) {
        // Keeps update checks scheduled even if the app screen is never opened again.
        UpdateWorker.schedule(context)
    }

    // --- Home screen ------------------------------------------------------------------------

    fun onHomeCreate(activity: AppCompatActivity, b: ActivityMainBinding) {
        b.updateButton.setOnClickListener { startUpdate(activity, b) }
        Updater.ensureChannel(activity)
        UpdateWorker.schedule(activity)
        askForNotifications(activity)
        if (activity.intent.getBooleanExtra(Updater.EXTRA_INSTALL, false)) startUpdate(activity, b)
    }

    fun onHomeNewIntent(activity: AppCompatActivity, b: ActivityMainBinding, intent: Intent) {
        if (intent.getBooleanExtra(Updater.EXTRA_INSTALL, false)) startUpdate(activity, b)
    }

    fun onHomeResume(activity: AppCompatActivity, b: ActivityMainBinding) {
        Updater.uiVisible = true
        renderUpdate(activity, b)
        // Look for a new release when the app is opened, at most every 15 minutes.
        if (System.currentTimeMillis() - Prefs(activity).lastUpdateCheck > 15 * 60_000L) {
            Updater.checkFromUi(activity) { _, _ -> renderUpdate(activity, b) }
        }
    }

    fun onScreenPause() {
        Updater.uiVisible = false
    }

    private fun renderUpdate(activity: AppCompatActivity, b: ActivityMainBinding) {
        val tag = Updater.knownAvailable(activity)
        b.updateCard.visibility = if (tag != null) View.VISIBLE else View.GONE
        if (tag != null) {
            b.updateText.text = activity.getString(R.string.update_available, tag.removePrefix("v"))
            b.updateButton.isEnabled = true
        }
    }

    private fun startUpdate(activity: AppCompatActivity, b: ActivityMainBinding) {
        Updater.clearNotification(activity)
        b.updateCard.visibility = View.VISIBLE
        val started = Updater.installFromUi(activity) { status, done ->
            b.updateText.text = status
            b.updateButton.isEnabled = done
        }
        if (!started) b.updateButton.isEnabled = true
    }

    /** Android 13+ needs permission before two-sec can tell you an update is ready. */
    private fun askForNotifications(activity: AppCompatActivity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val prefs = Prefs(activity)
        if (prefs.askedNotifications) return
        if (activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        prefs.askedNotifications = true
        activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    // --- Settings ---------------------------------------------------------------------------

    fun onSettingsCreate(activity: AppCompatActivity, b: ActivitySettingsBinding) {
        val prefs = Prefs(activity)
        b.updatesSection.visibility = View.VISIBLE
        b.autoUpdateSwitch.isChecked = prefs.autoUpdate
        b.autoUpdateSwitch.setOnCheckedChangeListener { _, checked -> prefs.autoUpdate = checked }
        b.checkUpdateButton.setOnClickListener { checkForUpdate(activity, b) }
    }

    fun onSettingsResume() {
        Updater.uiVisible = true
    }

    private fun checkForUpdate(activity: AppCompatActivity, b: ActivitySettingsBinding) {
        fun show(text: String) {
            b.updateStatus.visibility = View.VISIBLE
            b.updateStatus.text = text
        }
        show(activity.getString(R.string.update_checking))
        b.checkUpdateButton.isEnabled = false
        Updater.checkFromUi(activity) { release, error ->
            b.checkUpdateButton.isEnabled = true
            when {
                error != null -> show(activity.getString(R.string.update_check_failed))
                release == null -> show(activity.getString(R.string.update_latest, Updater.currentVersion))
                else -> {
                    show(activity.getString(R.string.update_available, release.version))
                    Updater.installFromUi(activity) { text, _ -> show(text) }
                }
            }
        }
    }
}
