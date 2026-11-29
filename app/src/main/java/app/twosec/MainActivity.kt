package app.twosec

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import app.twosec.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        fitSystemBars(b.root)
        useToolbar(b.toolbar, showUp = false)
        prefs = Prefs(this)

        b.enableButton.setOnClickListener { explainAndOpenAccessibility() }
        b.chooseAppsButton.setOnClickListener { startActivity(Intent(this, AppPickerActivity::class.java)) }
        b.settingsButton.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        b.pauseAllSwitch.setOnCheckedChangeListener { _, checked -> prefs.paused = checked }
        b.updateButton.setOnClickListener { startUpdate() }

        Updater.ensureChannel(this)
        UpdateWorker.schedule(this)
        askForNotifications()
        if (intent.getBooleanExtra(Updater.EXTRA_INSTALL, false)) startUpdate()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(Updater.EXTRA_INSTALL, false)) startUpdate()
    }

    override fun onResume() {
        super.onResume()
        Updater.uiVisible = true
        render()
        renderUpdate()
        // Look for a new release when the app is opened, at most every 15 minutes.
        if (System.currentTimeMillis() - prefs.lastUpdateCheck > 15 * 60_000L) {
            Updater.checkFromUi(this) { _, _ -> renderUpdate() }
        }
    }

    override fun onPause() {
        super.onPause()
        Updater.uiVisible = false
    }

    private fun renderUpdate() {
        val tag = Updater.knownAvailable(this)
        b.updateCard.visibility = if (tag != null) View.VISIBLE else View.GONE
        if (tag != null) {
            b.updateText.text = getString(R.string.update_available, tag.removePrefix("v"))
            b.updateButton.isEnabled = true
        }
    }

    private fun startUpdate() {
        Updater.clearNotification(this)
        b.updateCard.visibility = View.VISIBLE
        val started = Updater.installFromUi(this) { status, done ->
            b.updateText.text = status
            b.updateButton.isEnabled = done
        }
        if (!started) b.updateButton.isEnabled = true
    }

    /** Android 13+ needs permission before two-sec can tell you an update is ready. */
    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || prefs.askedNotifications) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        prefs.askedNotifications = true
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    private fun render() {
        val enabled = InterceptService.isEnabled(this)
        b.statusTitle.setText(if (enabled) R.string.status_on else R.string.status_off)
        b.statusBody.setText(if (enabled) R.string.status_on_body else R.string.status_off_body)
        b.enableButton.visibility = if (enabled) View.GONE else View.VISIBLE
        b.pauseAllSwitch.isChecked = prefs.paused

        b.statsText.text = getString(
            R.string.stats_today, prefs.totalAttemptsToday(), prefs.totalGaveUpToday()
        )

        b.appList.removeAllViews()
        val apps = prefs.guardedApps.mapNotNull { Apps.info(this, it) }.sortedBy { it.label.lowercase() }
        b.emptyApps.visibility = if (apps.isEmpty()) View.VISIBLE else View.GONE
        val inflater = LayoutInflater.from(this)
        apps.forEach { app ->
            val row = inflater.inflate(R.layout.row_guarded_app, b.appList, false)
            row.findViewById<ImageView>(R.id.icon).setImageDrawable(app.icon)
            row.findViewById<TextView>(R.id.label).text = app.label
            row.findViewById<TextView>(R.id.detail).text = getString(
                R.string.row_detail, prefs.attemptsToday(app.packageName), prefs.gaveUpToday(app.packageName)
            )
            b.appList.addView(row)
        }
    }

    private fun explainAndOpenAccessibility() {
        AlertDialog.Builder(this)
            .setTitle(R.string.a11y_dialog_title)
            .setMessage(R.string.a11y_dialog_body)
            .setPositiveButton(R.string.a11y_dialog_go) { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
