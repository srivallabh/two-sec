package app.twosec

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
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
        b.statsButton.setOnClickListener { startActivity(Intent(this, StatsActivity::class.java)) }
        b.settingsButton.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        b.pauseAllSwitch.setOnCheckedChangeListener { _, checked -> prefs.paused = checked }

        UpdateHooks.onHomeCreate(this, b)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        UpdateHooks.onHomeNewIntent(this, b, intent)
    }

    override fun onResume() {
        super.onResume()
        render()
        UpdateHooks.onHomeResume(this, b)
    }

    override fun onPause() {
        super.onPause()
        UpdateHooks.onScreenPause()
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

    /** Google Play requires the in-app disclosure, and a yes, before the settings screen. */
    private fun explainAndOpenAccessibility() {
        if (DisclosureActivity.hasConsent(this)) {
            showAccessibilitySteps()
        } else {
            disclosure.launch(Intent(this, DisclosureActivity::class.java))
        }
    }

    private val disclosure =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) showAccessibilitySteps()
        }

    private fun showAccessibilitySteps() {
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
