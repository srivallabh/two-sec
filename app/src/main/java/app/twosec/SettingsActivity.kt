package app.twosec

import android.os.Bundle
import android.view.View
import android.widget.SeekBar
import androidx.appcompat.app.AppCompatActivity
import app.twosec.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    private lateinit var b: ActivitySettingsBinding
    private lateinit var prefs: Prefs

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

        // Updates from GitHub releases.
        b.versionText.text = getString(R.string.update_version, Updater.currentVersion)
        b.autoUpdateSwitch.isChecked = prefs.autoUpdate
        b.autoUpdateSwitch.setOnCheckedChangeListener { _, checked -> prefs.autoUpdate = checked }
        b.checkUpdateButton.setOnClickListener { checkForUpdate() }
    }

    private fun checkForUpdate() {
        showUpdateStatus(getString(R.string.update_checking))
        b.checkUpdateButton.isEnabled = false
        Updater.checkFromUi(this) { release, error ->
            b.checkUpdateButton.isEnabled = true
            when {
                error != null -> showUpdateStatus(getString(R.string.update_check_failed))
                release == null -> showUpdateStatus(getString(R.string.update_latest, Updater.currentVersion))
                else -> {
                    showUpdateStatus(getString(R.string.update_available, release.version))
                    Updater.installFromUi(this) { text, _ -> showUpdateStatus(text) }
                }
            }
        }
    }

    private fun showUpdateStatus(text: String) {
        b.updateStatus.visibility = View.VISIBLE
        b.updateStatus.text = text
    }

    override fun onResume() {
        super.onResume()
        Updater.uiVisible = true
    }

    override fun onPause() {
        super.onPause()
        Updater.uiVisible = false
        prefs.message = b.messageInput.text?.toString().orEmpty()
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
