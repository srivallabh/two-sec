package app.twosec.tv

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * One screen, driven by the remote: whether usage access is on, today's TV time, top apps,
 * and the last seven days.
 */
class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var today: TextView
    private lateinit var week: TextView
    private lateinit var allow: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        status = findViewById(R.id.status)
        today = findViewById(R.id.today)
        week = findViewById(R.id.week)
        allow = findViewById(R.id.allow)
        allow.setOnClickListener { openUsageAccess() }
        findViewById<Button>(R.id.refresh).setOnClickListener { render() }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun openUsageAccess() {
        val intents = listOf(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (i in intents) {
            try {
                startActivity(i); return
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        status.text = getString(R.string.no_settings_page, packageName)
    }

    private fun hm(ms: Long): String {
        val m = (ms + 30_000) / 60_000
        return if (m >= 60) String.format(Locale.getDefault(), "%dh %02dm", m / 60, m % 60) else "${m}m"
    }

    private fun render() {
        if (!TvStats.hasUsageAccess(this)) {
            status.text = getString(R.string.need_access, packageName)
            allow.visibility = View.VISIBLE
            allow.requestFocus()
            today.text = ""
            week.text = ""
            return
        }
        allow.visibility = View.GONE
        val days = TvStats.days(this)
        val d = days.lastOrNull()
        status.text = getString(R.string.access_on)
        if (d == null) {
            today.text = ""; week.text = ""; return
        }
        val top = d.apps.values
            .filter { it.pkg !in TvStats.homePackages(this) }
            .sortedByDescending { it.ms }
            .take(6)
            .joinToString("\n") { "  ${TvStats.label(this, it.pkg)}: ${hm(it.ms)}, opened ${it.opens}x" }
        today.text = buildString {
            append(getString(R.string.today_line, hm(d.watchMs), hm(d.screenOnMs)))
            if (top.isNotEmpty()) append("\n").append(top)
        }
        val fmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
        week.text = days.reversed().joinToString("\n") {
            "${it.date.format(fmt)}:  watching ${hm(it.watchMs)}  (screen on ${hm(it.screenOnMs)})"
        }
    }
}
