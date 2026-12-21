package app.twosec

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import app.twosec.databinding.ActivityStatsBinding
import com.google.android.material.progressindicator.LinearProgressIndicator
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** How often each guarded app was paused, and how often you went in or skipped it. */
class StatsActivity : AppCompatActivity() {

    private lateinit var b: ActivityStatsBinding
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityStatsBinding.inflate(layoutInflater)
        setContentView(b.root)
        fitSystemBars(b.root)
        useToolbar(b.toolbar, showUp = true)
        prefs = Prefs(this)

        b.rangeGroup.check(savedInstanceState?.getInt(STATE_RANGE, R.id.rangeWeek) ?: R.id.rangeWeek)
        b.rangeGroup.addOnButtonCheckedListener { _, _, isChecked -> if (isChecked) render() }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_RANGE, b.rangeGroup.checkedButtonId)
    }

    /** Days in the selected range, or null for all time. */
    private fun selectedDays(): Int? = when (b.rangeGroup.checkedButtonId) {
        R.id.rangeToday -> 1
        R.id.rangeAll -> null
        else -> 7
    }

    private fun render() {
        val days = selectedDays()
        val usage = prefs.usage(days)
        val paused = usage.sumOf { it.paused }
        val opened = usage.sumOf { it.opened }
        val skipped = usage.sumOf { it.skipped }

        b.pausedCount.text = paused.toString()
        b.openedCount.text = opened.toString()
        b.skippedCount.text = skipped.toString()
        b.summaryText.text = when {
            paused == 0 -> getString(R.string.stats_summary_none)
            else -> getString(R.string.stats_summary, percent(skipped, paused))
        }

        b.chartCard.visibility = if (days == 7) View.VISIBLE else View.GONE
        if (days == 7) b.chart.setDays(prefs.dailyTotals(7))

        // "Open" wasn't counted before this screen existed; say so when the range reaches back.
        val since = prefs.openedCountedSince
        val rangeStart = days?.let { LocalDate.now().minusDays(it - 1L) }
        val showNote = (rangeStart == null || rangeStart < since) && prefs.hasPausesBefore(since)
        b.sinceNote.visibility = if (showNote) View.VISIBLE else View.GONE
        if (showNote) {
            b.sinceNote.text = getString(
                R.string.stats_opened_since,
                since.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
            )
        }

        b.emptyText.visibility = if (usage.isEmpty()) View.VISIBLE else View.GONE
        b.appsTitle.visibility = if (usage.isEmpty()) View.GONE else View.VISIBLE
        b.appList.removeAllViews()
        val inflater = LayoutInflater.from(this)
        usage.forEach { u ->
            val app = Apps.info(this, u.packageName)
            val row = inflater.inflate(R.layout.row_app_stats, b.appList, false)
            row.findViewById<ImageView>(R.id.icon).setImageDrawable(app?.icon)
            row.findViewById<TextView>(R.id.label).text = app?.label ?: u.packageName
            row.findViewById<TextView>(R.id.detail).text = getString(
                R.string.stats_row_detail,
                resources.getQuantityString(R.plurals.stats_pauses, u.paused, u.paused),
                u.opened, u.skipped,
            )
            row.findViewById<LinearProgressIndicator>(R.id.skipBar).apply {
                max = u.paused.coerceAtLeast(1)
                progress = u.skipped.coerceAtMost(max)
            }
            b.appList.addView(row)
        }
    }

    private fun percent(part: Int, whole: Int) = if (whole == 0) 0 else Math.round(part * 100f / whole)

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(0, MENU_CLEAR, 0, R.string.stats_clear)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId != MENU_CLEAR) return super.onOptionsItemSelected(item)
        AlertDialog.Builder(this)
            .setTitle(R.string.stats_clear_title)
            .setMessage(R.string.stats_clear_body)
            .setPositiveButton(R.string.stats_clear_yes) { _, _ ->
                prefs.clearHistory()
                render()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
        return true
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    companion object {
        private const val STATE_RANGE = "range"
        private const val MENU_CLEAR = 1
    }
}
