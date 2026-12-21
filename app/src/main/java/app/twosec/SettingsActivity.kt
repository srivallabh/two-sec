package app.twosec

import android.os.Bundle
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

        // Habit goal: minutes a day in a habit app that count as a day done.
        b.habitSeek.max = HABIT_STEPS.size - 1
        b.habitSeek.progress = HABIT_STEPS.indexOfFirst { it >= prefs.habitGoalMinutes }
            .let { if (it < 0) HABIT_STEPS.size - 1 else it }
        showHabit(prefs.habitGoalMinutes)
        b.habitSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                val mins = HABIT_STEPS[p]
                prefs.habitGoalMinutes = mins
                showHabit(mins)
            }
            override fun onStartTrackingTouch(s: SeekBar) = Unit
            override fun onStopTrackingTouch(s: SeekBar) = Unit
        })

        b.messageInput.setText(prefs.message)

        b.versionText.text = getString(R.string.about_version, BuildConfig.VERSION_NAME)
        b.privacyButton.setOnClickListener { DisclosureActivity.openPrivacyPolicy(this) }

        // Updates from GitHub releases (sideload build only; Play updates the Play build).
        UpdateHooks.onSettingsCreate(this, b)
    }

    override fun onResume() {
        super.onResume()
        UpdateHooks.onSettingsResume()
    }

    override fun onPause() {
        super.onPause()
        UpdateHooks.onScreenPause()
        prefs.message = b.messageInput.text?.toString().orEmpty()
    }

    private fun showPause(secs: Int) {
        b.pauseValue.text = resources.getQuantityString(R.plurals.seconds, secs, secs)
    }

    private fun showUnlock(mins: Int) {
        b.unlockValue.text = resources.getQuantityString(R.plurals.minutes, mins, mins)
    }

    private fun showHabit(mins: Int) {
        b.habitValue.text = resources.getQuantityString(R.plurals.minutes, mins, mins)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    companion object {
        private const val MIN_PAUSE = 2
        private const val MAX_PAUSE = 30
        private val UNLOCK_STEPS = intArrayOf(1, 2, 5, 10, 15, 30, 60)
        private val HABIT_STEPS = intArrayOf(1, 2, 3, 5, 10, 15, 20, 30, 45, 60)
    }
}
