package app.twosec

import android.content.Context
import android.content.SharedPreferences
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class AppUsage(val packageName: String, val paused: Int, val opened: Int, val skipped: Int)

data class DayUsage(val date: LocalDate, val paused: Int, val opened: Int, val skipped: Int)

/** All app state lives in one SharedPreferences file, on the device only. */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("two_sec", Context.MODE_PRIVATE)

    var guardedApps: Set<String>
        get() = sp.getStringSet(KEY_APPS, emptySet())!!.toSet()
        set(value) = sp.edit().putStringSet(KEY_APPS, value).apply()

    /** How long the pause lasts before "Open" becomes available, in seconds. */
    var pauseSeconds: Int
        get() = sp.getInt(KEY_PAUSE, DEFAULT_PAUSE_SECONDS)
        set(value) = sp.edit().putInt(KEY_PAUSE, value).apply()

    /** After choosing "Open", the app can be used this long without another pause. */
    var unlockMinutes: Int
        get() = sp.getInt(KEY_UNLOCK, DEFAULT_UNLOCK_MINUTES)
        set(value) = sp.edit().putInt(KEY_UNLOCK, value).apply()

    /** Apps you want to use more, like a meditation app. Time on screen in them is counted. */
    var habitApps: Set<String>
        get() = sp.getStringSet(KEY_HABIT_APPS, emptySet())!!.toSet()
        set(value) = sp.edit().putStringSet(KEY_HABIT_APPS, value).apply()

    /** Minutes a day in a habit app that count as a day done. */
    var habitGoalMinutes: Int
        get() = sp.getInt(KEY_HABIT_GOAL, DEFAULT_HABIT_GOAL_MINUTES)
        set(value) = sp.edit().putInt(KEY_HABIT_GOAL, value).apply()

    var message: String
        get() = sp.getString(KEY_MESSAGE, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_MESSAGE
        set(value) = sp.edit().putString(KEY_MESSAGE, value).apply()

    var paused: Boolean
        get() = sp.getBoolean(KEY_PAUSED_ALL, false)
        set(value) = sp.edit().putBoolean(KEY_PAUSED_ALL, value).apply()

    /** Which version of the accessibility disclosure the user agreed to; 0 if none yet. */
    var a11yConsentVersion: Int
        get() = sp.getInt(KEY_A11Y_CONSENT, 0)
        set(value) = sp.edit().putInt(KEY_A11Y_CONSENT, value).apply()

    // --- Updates (GitHub build only) ----------------------------------------------------------------------------

    /** Install new versions from GitHub without asking first, where Android allows it. */
    var autoUpdate: Boolean
        get() = sp.getBoolean(KEY_AUTO_UPDATE, true)
        set(value) = sp.edit().putBoolean(KEY_AUTO_UPDATE, value).apply()

    var lastUpdateCheck: Long
        get() = sp.getLong(KEY_LAST_CHECK, 0L)
        set(value) = sp.edit().putLong(KEY_LAST_CHECK, value).apply()

    /** Tag of a newer release found by the last check, or null. */
    var availableTag: String?
        get() = sp.getString(KEY_AVAILABLE, null)
        set(value) = sp.edit().putString(KEY_AVAILABLE, value).apply()

    var notifiedTag: String?
        get() = sp.getString(KEY_NOTIFIED, null)
        set(value) = sp.edit().putString(KEY_NOTIFIED, value).apply()

    var autoTriedTag: String?
        get() = sp.getString(KEY_AUTO_TRIED, null)
        set(value) = sp.edit().putString(KEY_AUTO_TRIED, value).apply()

    var askedNotifications: Boolean
        get() = sp.getBoolean(KEY_ASKED_NOTIF, false)
        set(value) = sp.edit().putBoolean(KEY_ASKED_NOTIF, value).apply()

    fun unlock(pkg: String) {
        val until = System.currentTimeMillis() + unlockMinutes * 60_000L
        sp.edit().putLong(KEY_UNLOCK_UNTIL + pkg, until).apply()
    }

    fun isUnlocked(pkg: String): Boolean =
        System.currentTimeMillis() < sp.getLong(KEY_UNLOCK_UNTIL + pkg, 0L)

    // --- Daily counters -------------------------------------------------------------------
    //
    // Each event bumps a counter keyed "<kind>:<yyyy-MM-dd>:<package>". Days older than
    // HISTORY_DAYS are folded into per-app all-time totals ("total_<kind>:<package>") so the
    // file doesn't grow forever. Nothing here leaves the phone.

    private fun today() = LocalDate.now().toString()

    /** A pause was shown in front of [pkg]. */
    fun recordAttempt(pkg: String): Int = bump(dayKey(KIND_ATTEMPT, LocalDate.now(), pkg))

    /** The user chose "I'll skip it" (or Back) on the pause screen. */
    fun recordGaveUp(pkg: String): Int = bump(dayKey(KIND_GAVE_UP, LocalDate.now(), pkg))

    /** The user waited out the pause and chose "Open". */
    fun recordOpened(pkg: String): Int = bump(dayKey(KIND_OPENED, LocalDate.now(), pkg))

    fun attemptsToday(pkg: String) = sp.getInt("$KIND_ATTEMPT:${today()}:$pkg", 0)
    fun gaveUpToday(pkg: String) = sp.getInt("$KIND_GAVE_UP:${today()}:$pkg", 0)

    fun totalAttemptsToday() = guardedApps.sumOf { attemptsToday(it) }
    fun totalGaveUpToday() = guardedApps.sumOf { gaveUpToday(it) }

    private fun bump(key: String): Int {
        val next = sp.getInt(key, 0) + 1
        sp.edit().putInt(key, next).apply()
        compactIfDue()
        return next
    }

    // --- Habit time ----------------------------------------------------------------------
    //
    // Seconds on screen per day in each habit app, keyed "fg:<yyyy-MM-dd>:<package>". Kept for
    // HABIT_HISTORY_DAYS so streaks can reach back; the KINDS counters above never see these.

    /** Adds the time [pkg] was on screen from [startMs] to [endMs], split at midnight. */
    fun addHabitTime(pkg: String, startMs: Long, endMs: Long) {
        if (endMs <= startMs) return
        val zone = ZoneId.systemDefault()
        val edit = sp.edit()
        var from = startMs
        while (from < endMs) {
            val day = Instant.ofEpochMilli(from).atZone(zone).toLocalDate()
            val nextMidnight = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val until = minOf(endMs, nextMidnight)
            val key = "$KIND_HABIT:$day:$pkg"
            val secs = ((until - from) / 1000).toInt()
            if (secs > 0) edit.putInt(key, sp.getInt(key, 0) + secs)
            from = until
        }
        edit.apply()
    }

    fun habitSeconds(pkg: String, day: LocalDate): Int = sp.getInt("$KIND_HABIT:$day:$pkg", 0)

    fun habitMet(pkg: String, day: LocalDate) = habitSeconds(pkg, day) >= habitGoalMinutes * 60

    /** Days in a row the goal was met, ending today, or yesterday if today isn't done yet. */
    fun habitStreak(pkg: String): Int {
        var day = LocalDate.now()
        if (!habitMet(pkg, day)) day = day.minusDays(1)
        var streak = 0
        while (streak < HABIT_HISTORY_DAYS && habitMet(pkg, day)) {
            streak++
            day = day.minusDays(1)
        }
        return streak
    }

    /** First day "Open" was counted; earlier days only know pauses and skips. */
    val openedCountedSince: LocalDate
        get() {
            sp.getString(KEY_OPENED_SINCE, null)?.let { return LocalDate.parse(it) }
            val now = LocalDate.now()
            sp.edit().putString(KEY_OPENED_SINCE, now.toString()).apply()
            return now
        }

    /**
     * Per-app counts for the last [days] days including today, or for all time when [days]
     * is null. Includes apps that are no longer guarded but still have history.
     */
    fun usage(days: Int?): List<AppUsage> {
        compactIfDue()
        val from = days?.let { LocalDate.now().minusDays(it - 1L).toString() }
        val byApp = HashMap<String, IntArray>()
        for ((key, value) in sp.all) {
            if (value !is Int) continue
            val parts = key.split(':', limit = 3)
            val kind: String
            val pkg: String
            when {
                parts.size == 3 && parts[0] in KINDS -> {
                    if (from != null && parts[1] < from) continue
                    kind = parts[0]; pkg = parts[2]
                }
                parts.size == 2 && from == null && parts[0].startsWith(TOTAL_PREFIX) -> {
                    kind = parts[0].removePrefix(TOTAL_PREFIX); pkg = parts[1]
                    if (kind !in KINDS) continue
                }
                else -> continue
            }
            byApp.getOrPut(pkg) { IntArray(3) }[KINDS.indexOf(kind)] += value
        }
        return byApp.map { (pkg, c) -> AppUsage(pkg, paused = c[0], opened = c[1], skipped = c[2]) }
            .filter { it.paused + it.opened + it.skipped > 0 }
            .sortedByDescending { it.paused }
    }

    /** Totals across all apps for each of the last [days] days, oldest first. */
    fun dailyTotals(days: Int): List<DayUsage> {
        val today = LocalDate.now()
        val dates = (days - 1 downTo 0).map { today.minusDays(it.toLong()) }
        val index = dates.withIndex().associate { (i, d) -> d.toString() to i }
        val counts = Array(days) { IntArray(3) }
        for ((key, value) in sp.all) {
            if (value !is Int) continue
            val parts = key.split(':', limit = 3)
            if (parts.size != 3 || parts[0] !in KINDS) continue
            val i = index[parts[1]] ?: continue
            counts[i][KINDS.indexOf(parts[0])] += value
        }
        return dates.mapIndexed { i, d -> DayUsage(d, counts[i][0], counts[i][1], counts[i][2]) }
    }

    /** Folds daily counters older than [HISTORY_DAYS] into all-time totals, at most once a day. */
    private fun compactIfDue() {
        val today = today()
        if (sp.getString(KEY_COMPACTED, null) == today) return
        val cutoff = LocalDate.now().minusDays(HISTORY_DAYS - 1L).toString()
        val edit = sp.edit()
        val totals = HashMap<String, Int>()
        for ((key, value) in sp.all) {
            if (value !is Int) continue
            val parts = key.split(':', limit = 3)
            if (parts.size != 3 || parts[0] !in KINDS || parts[1] >= cutoff) continue
            val totalKey = "$TOTAL_PREFIX${parts[0]}:${parts[2]}"
            totals[totalKey] = (totals[totalKey] ?: sp.getInt(totalKey, 0)) + value
            edit.remove(key)
        }
        totals.forEach { (k, v) -> edit.putInt(k, v) }
        val habitCutoff = LocalDate.now().minusDays(HABIT_HISTORY_DAYS.toLong()).toString()
        for (key in sp.all.keys) {
            val parts = key.split(':', limit = 3)
            if (parts.size == 3 && parts[0] == KIND_HABIT && parts[1] < habitCutoff) edit.remove(key)
        }
        edit.putString(KEY_COMPACTED, today).apply()
        openedCountedSince  // starts the "Open" count on the first run of a version that has it
    }

    /** True if there are pauses recorded before [day] (daily or folded into all-time totals). */
    fun hasPausesBefore(day: LocalDate): Boolean {
        val d = day.toString()
        return sp.all.any { (key, value) ->
            val parts = key.split(':', limit = 3)
            value is Int && value > 0 && when {
                parts.size == 3 && parts[0] == KIND_ATTEMPT -> parts[1] < d
                parts.size == 2 && parts[0] == TOTAL_PREFIX + KIND_ATTEMPT -> true
                else -> false
            }
        }
    }

    /** Deletes every counter, daily and all-time, and habit time. Settings and guarded apps are kept. */
    fun clearHistory() {
        val edit = sp.edit()
        for (key in sp.all.keys) {
            val head = key.substringBefore(':')
            if (head in KINDS || head.removePrefix(TOTAL_PREFIX) in KINDS || head == KIND_HABIT) {
                edit.remove(key)
            }
        }
        edit.putString(KEY_OPENED_SINCE, today()).apply()
    }

    private fun dayKey(kind: String, day: LocalDate, pkg: String) = "$kind:$day:$pkg"

    companion object {
        const val DEFAULT_PAUSE_SECONDS = 6
        const val DEFAULT_UNLOCK_MINUTES = 5
        const val DEFAULT_MESSAGE = "Slow down. Breathe in, breathe out."

        /** Days of per-day history kept before folding into all-time totals. */
        const val HISTORY_DAYS = 30

        private const val KIND_ATTEMPT = "attempt"
        private const val KIND_OPENED = "opened"
        private const val KIND_GAVE_UP = "gaveup"
        // Order matches AppUsage / DayUsage fields: paused, opened, skipped.
        private val KINDS = listOf(KIND_ATTEMPT, KIND_OPENED, KIND_GAVE_UP)
        private const val TOTAL_PREFIX = "total_"
        private const val KIND_HABIT = "fg"
        const val DEFAULT_HABIT_GOAL_MINUTES = 5
        /** Days of habit time kept, so a streak can be up to a year long. */
        const val HABIT_HISTORY_DAYS = 366
        private const val KEY_HABIT_APPS = "habit_apps"
        private const val KEY_HABIT_GOAL = "habit_goal_minutes"
        private const val KEY_COMPACTED = "history_compacted_on"
        private const val KEY_OPENED_SINCE = "opened_counted_since"

        private const val KEY_APPS = "guarded_apps"
        private const val KEY_PAUSE = "pause_seconds"
        private const val KEY_UNLOCK = "unlock_minutes"
        private const val KEY_MESSAGE = "message"
        private const val KEY_PAUSED_ALL = "paused_all"
        private const val KEY_UNLOCK_UNTIL = "unlock_until:"
        private const val KEY_AUTO_UPDATE = "auto_update"
        private const val KEY_LAST_CHECK = "last_update_check"
        private const val KEY_AVAILABLE = "available_tag"
        private const val KEY_NOTIFIED = "notified_tag"
        private const val KEY_AUTO_TRIED = "auto_tried_tag"
        private const val KEY_ASKED_NOTIF = "asked_notifications"
        private const val KEY_A11Y_CONSENT = "a11y_consent_version"
    }
}
