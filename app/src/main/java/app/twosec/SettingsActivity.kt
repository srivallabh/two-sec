package app.twosec

import android.os.Bundle
import android.text.format.DateUtils
import android.view.View
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import app.twosec.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    private lateinit var b: ActivitySettingsBinding
    private lateinit var prefs: Prefs

    private val chooseExportFile =
        registerForActivityResult(ActivityResultContracts.CreateDocument(StatsExport.MIME)) { uri ->
            if (uri == null) return@registerForActivityResult
            if (StatsExport.onFileChosen(this, uri)) {
                StatsExport.writeNow(this) { runOnUiThread { showExport() } }
            } else {
                Toast.makeText(this, R.string.export_no_access, Toast.LENGTH_LONG).show()
            }
            showExport()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(b.root)
        fitSystemBars(b.root)
        useToolbar(b.toolbar, showUp = true)
        prefs = Prefs(this)

        // Pause length: 2 to 30 seconds.
        b.pauseSeek.max = MAX_PAUSE - MIN_PAUSE
        b.pauseSeek.progress = prefs.pauseSeconds - MIN_PAUSE
        showPause(prefs.pauseSeconds)
        b.pauseSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                val secs = p + MIN_PAUSE
                prefs.pauseSeconds = secs
                showPause(secs)
            }
            override fun onStartTrackingTouch(s: SeekBar) = Unit
            override fun onStopTrackingTouch(s: SeekBar) = Unit
        })

        // Unlock window: how long an app stays open after you choose to continue.
        b.unlockSeek.max = UNLOCK_STEPS.size - 1
        b.unlockSeek.progress = UNLOCK_STEPS.indexOfFirst { it >= prefs.unlockMinutes }.coerceAtLeast(0)
        showUnlock(prefs.unlockMinutes)
        b.unlockSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                val mins = UNLOCK_STEPS[p]
                prefs.unlockMinutes = mins
                showUnlock(mins)
            }
            override fun onStartTrackingTouch(s: SeekBar) = Unit
            override fun onStopTrackingTouch(s: SeekBar) = Unit
        })

        b.messageInput.setText(prefs.message)

        // Optional daily stats file, for example in Google Drive.
        b.exportChooseButton.setOnClickListener { chooseExportFile.launch(StatsExport.FILE_NAME) }
        b.exportSaveNowButton.setOnClickListener {
            StatsExport.writeNow(this) { ok ->
                runOnUiThread {
                    showExport()
                    if (ok) Toast.makeText(this, R.string.export_saved, Toast.LENGTH_SHORT).show()
                }
            }
        }
        b.exportStopButton.setOnClickListener {
            StatsExport.stop(this)
            showExport()
        }

        // Optional meditation counting (Headspace), off by default.
        b.meditationSwitch.isChecked = prefs.meditationTracking
        b.meditationSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.meditationTracking = checked
            showMeditation()
            StatsExport.requestSoon(this, delayMs = 2_000L)
        }

        b.versionText.text = getString(R.string.about_version, BuildConfig.VERSION_NAME)
        b.privacyButton.setOnClickListener { DisclosureActivity.openPrivacyPolicy(this) }

        // Updates from GitHub releases (sideload build only; Play updates the Play build).
        UpdateHooks.onSettingsCreate(this, b)
    }

    override fun onResume() {
        super.onResume()
        showExport()
        showMeditation()
        UpdateHooks.onSettingsResume()
    }

    override fun onPause() {
        super.onPause()
        UpdateHooks.onScreenPause()
        prefs.message = b.messageInput.text?.toString().orEmpty()
    }

    private fun showExport() {
        val on = StatsExport.isOn(this)
        b.exportChooseButton.setText(if (on) R.string.export_change else R.string.export_choose)
        b.exportSaveNowButton.visibility = if (on) View.VISIBLE else View.GONE
        b.exportStopButton.visibility = if (on) View.VISIBLE else View.GONE
        if (!on) {
            b.exportStatus.setText(R.string.export_off)
            return
        }
        val name = StatsExport.displayName(this) ?: getString(R.string.export_this_file)
        val last = prefs.exportLastOk
        val where = when (StatsExport.place(this)) {
            StatsExport.Place.DRIVE -> getString(R.string.export_where_drive)
            StatsExport.Place.PHONE -> getString(R.string.export_where_phone)
            else -> getString(R.string.export_where_other)
        }
        b.exportStatus.text = where + "\n" + when {
            prefs.exportError != null -> getString(R.string.export_failed, name)
            last == 0L -> getString(R.string.export_on_never, name)
            else -> getString(
                R.string.export_on, name,
                DateUtils.getRelativeTimeSpanString(last, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
            )
        }
    }

    private fun showMeditation() {
        if (!prefs.meditationTracking) {
            b.meditationStatus.visibility = View.GONE
            return
        }
        b.meditationStatus.visibility = View.VISIBLE
        val installed = MeditationTracker.MEDITATION_APPS.any {
            try {
                packageManager.getApplicationInfo(it, 0)
                true
            } catch (e: Exception) {
                false
            }
        }
        val minutes = (prefs.meditationMsToday() / 60_000L).toInt()
        b.meditationStatus.text = when {
            !installed -> getString(R.string.meditation_not_installed)
            prefs.meditationLongestMsToday() >= MeditationTracker.DONE_AFTER_MS ->
                getString(R.string.meditation_today_done, minutes)
            else -> getString(R.string.meditation_today_not_yet, minutes)
        }
    }

    private fun showPause(secs: Int) {
        b.pauseValue.text = resources.getQuantityString(R.plurals.seconds, secs, secs)
    }

    private fun showUnlock(mins: Int) {
        b.unlockValue.text = resources.getQuantityString(R.plurals.minutes, mins, mins)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    companion object {
        private const val MIN_PAUSE = 2
        private const val MAX_PAUSE = 30
        private val UNLOCK_STEPS = intArrayOf(1, 2, 5, 10, 15, 30, 60)
    }
}
