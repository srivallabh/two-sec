package app.twosec

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import app.twosec.databinding.ActivityStatsBinding
import com.google.android.material.progressindicator.LinearProgressIndicator
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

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
        b.habitChooseButton.setOnClickListener {
            startActivity(
                Intent(this, AppPickerActivity::class.java).putExtra(AppPickerActivity.EXTRA_HABITS, true)
            )
        }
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
        renderHabits()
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

    /** Apps you want to use more: today's minutes, the last 7 days, and the streak. */
    private fun renderHabits() {
        val goal = prefs.habitGoalMinutes
        b.habitTitle.text = resources.getQuantityString(R.plurals.habit_title, goal, goal)
        val apps = prefs.habitApps.map { pkg -> pkg to Apps.info(this, pkg) }
            .sortedBy { (pkg, app) -> (app?.label ?: pkg).lowercase() }
        b.habitEmpty.visibility = if (apps.isEmpty()) View.VISIBLE else View.GONE
        b.habitEmpty.text = resources.getQuantityString(R.plurals.habit_empty, goal, goal)
        b.habitChooseButton.setText(if (apps.isEmpty()) R.string.habit_choose else R.string.habit_change)

        b.habitList.removeAllViews()
        val inflater = LayoutInflater.from(this)
        val today = LocalDate.now()
        apps.forEach { (pkg, app) ->
            val row = inflater.inflate(R.layout.row_habit, b.habitList, false)
            row.findViewById<ImageView>(R.id.icon).setImageDrawable(app?.icon)
            row.findViewById<TextView>(R.id.label).text = app?.label ?: pkg

            val mins = prefs.habitSeconds(pkg, today) / 60
            row.findViewById<TextView>(R.id.today).text =
                if (prefs.habitMet(pkg, today)) getString(R.string.habit_today_done, mins)
                else getString(R.string.habit_today_progress, mins, goal)
            row.findViewById<LinearProgressIndicator>(R.id.todayBar).apply {
                max = goal * 60
                progress = prefs.habitSeconds(pkg, today).coerceAtMost(goal * 60)
            }

            val week = row.findViewById<LinearLayout>(R.id.week)
            var met = 0
            for (ago in 6 downTo 0) {
                val day = today.minusDays(ago.toLong())
                val done = prefs.habitMet(pkg, day)
                if (done) met++
                week.addView(dayDot(day, done))
            }
            val streak = prefs.habitStreak(pkg)
            row.findViewById<TextView>(R.id.streak).text = getString(
                R.string.habit_week_streak,
                resources.getQuantityString(R.plurals.habit_days_of_week, met, met),
                resources.getQuantityString(R.plurals.habit_streak, streak, streak),
            )
            b.habitList.addView(row)
        }
    }

    private fun dayDot(day: LocalDate, done: Boolean): View {
        val d = resources.displayMetrics.density
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams((28 * d).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
            contentDescription = getString(
                if (done) R.string.habit_day_done else R.string.habit_day_missed,
                day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()),
            )
        }
        column.addView(View(this).apply {
            setBackgroundResource(if (done) R.drawable.habit_day_done else R.drawable.habit_day_missed)
            layoutParams = LinearLayout.LayoutParams((14 * d).toInt(), (14 * d).toInt())
        })
        column.addView(TextView(this).apply {
            text = day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault())
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelSmall)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        })
        return column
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
