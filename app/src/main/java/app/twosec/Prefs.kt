package app.twosec

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate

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

    // --- Optional stats file (see StatsExport) ---------------------------------------------

    /** Document the user chose for the daily stats file, or null when it's off. */
    var exportUri: String?
        get() = sp.getString(KEY_EXPORT_URI, null)
        set(value) = sp.edit().putString(KEY_EXPORT_URI, value).apply()

    var exportLastOk: Long
        get() = sp.getLong(KEY_EXPORT_LAST_OK, 0L)
        set(value) = sp.edit().putLong(KEY_EXPORT_LAST_OK, value).apply()

    /** Short reason the last write failed, or null if it worked. */
    var exportError: String?
        get() = sp.getString(KEY_EXPORT_ERROR, null)
        set(value) = sp.edit().putString(KEY_EXPORT_ERROR, value).apply()

    // --- Optional meditation tracking (see MeditationTracker) -------------------------------

    /** Count time in Headspace and mark days as meditated. Off until turned on in Settings. */
    var meditationTracking: Boolean
        get() = sp.getBoolean(KEY_MEDITATION_ON, false)
        set(value) = sp.edit().putBoolean(KEY_MEDITATION_ON, value).apply()

    /** Adds [deltaMs] to [date]'s meditation time; [sessionMs] is the session's total so far. */
    fun addMeditation(date: String, deltaMs: Long, sessionMs: Long) {
        val total = sp.getLong(KEY_MED_MS + date, 0L) + deltaMs
        val longest = maxOf(sp.getLong(KEY_MED_LONGEST + date, 0L), sessionMs)
        sp.edit().putLong(KEY_MED_MS + date, total).putLong(KEY_MED_LONGEST + date, longest).apply()
    }

    fun meditationMsToday() = sp.getLong(KEY_MED_MS + today(), 0L)
    fun meditationLongestMsToday() = sp.getLong(KEY_MED_LONGEST + today(), 0L)

    /** Every day with meditation time: date -> [total ms, longest session ms]. Dates sorted. */
    fun allMeditationDays(): Map<String, LongArray> {
        val out = sortedMapOf<String, LongArray>()
        for ((key, value) in sp.all) {
            if (value !is Long) continue
            val index = when {
                key.startsWith(KEY_MED_MS) -> 0
                key.startsWith(KEY_MED_LONGEST) -> 1
                else -> continue
            }
            val date = key.substringAfter(':')
            out.getOrPut(date) { LongArray(2) }[index] = value
        }
        return out
    }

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

    private fun today() = Companion.today()

    fun recordAttempt(pkg: String): Int = bump("attempt:${today()}:$pkg")
    fun recordGaveUp(pkg: String): Int = bump("gaveup:${today()}:$pkg")
    fun attemptsToday(pkg: String) = sp.getInt("attempt:${today()}:$pkg", 0)
    fun gaveUpToday(pkg: String) = sp.getInt("gaveup:${today()}:$pkg", 0)

    fun totalAttemptsToday() = guardedApps.sumOf { attemptsToday(it) }
    fun totalGaveUpToday() = guardedApps.sumOf { gaveUpToday(it) }

    /** Every daily counter kept so far: date -> package -> [paused, skipped]. Dates sorted. */
    fun allDailyCounts(): Map<String, Map<String, IntArray>> {
        val out = sortedMapOf<String, MutableMap<String, IntArray>>()
        for ((key, value) in sp.all) {
            if (value !is Int) continue
            val parts = key.split(':', limit = 3)
            if (parts.size != 3) continue
            val index = when (parts[0]) {
                "attempt" -> 0
                "gaveup" -> 1
                else -> continue
            }
            out.getOrPut(parts[1]) { mutableMapOf() }.getOrPut(parts[2]) { IntArray(2) }[index] = value
        }
        return out
    }

    private fun bump(key: String): Int {
        val next = sp.getInt(key, 0) + 1
        sp.edit().putInt(key, next).apply()
        return next
    }

    companion object {
        fun today(): String = LocalDate.now().toString()

        const val DEFAULT_PAUSE_SECONDS = 6
        const val DEFAULT_UNLOCK_MINUTES = 5
        const val DEFAULT_MESSAGE = "Slow down. Breathe in, breathe out."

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
        private const val KEY_EXPORT_URI = "export_uri"
        private const val KEY_EXPORT_LAST_OK = "export_last_ok"
        private const val KEY_EXPORT_ERROR = "export_error"
        private const val KEY_MEDITATION_ON = "meditation_tracking"
        private const val KEY_MED_MS = "meditation_ms:"
        private const val KEY_MED_LONGEST = "meditation_longest_ms:"
    }
}
