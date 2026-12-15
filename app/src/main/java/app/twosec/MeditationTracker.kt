package app.twosec

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock

/**
 * Optional, off until turned on in Settings: counts time spent in a meditation app (Headspace)
 * so a day can be marked as meditated in the daily stats file.
 *
 * It uses the same "which app is in front" events as the pause screen; it needs no other
 * permission and works while guarding is on a break.
 *
 * - A session starts when the meditation app comes to the front and ends when any other app
 *   (or the home screen) does.
 * - Time is counted a minute at a time while the screen is on, or while the screen is off and
 *   audio is playing (a guided meditation with the phone locked). A locked, silent phone adds
 *   nothing, so leaving the app open overnight doesn't count as hours of meditation.
 * - Each minute is saved as it is counted, so a restart of the service loses at most a minute.
 *   A session's time goes to the day it started.
 * - A day counts as meditated once one session has reached [DONE_AFTER_MS].
 */
class MeditationTracker(private val context: Context, private val prefs: Prefs) {

    private val handler = Handler(Looper.getMainLooper())
    private val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var activePkg: String? = null
    private var day = ""
    private var sessionMs = 0L
    private var lastTickAt = 0L

    private val tick = object : Runnable {
        override fun run() {
            if (activePkg == null) return
            if (!prefs.meditationTracking) {
                end()
                return
            }
            credit()
            handler.postDelayed(this, TICK_MS)
        }
    }

    /** Called with each app that comes to the front (not overlays such as the notification shade). */
    fun onForeground(pkg: String) {
        if (pkg == activePkg) return
        if (activePkg != null) end()
        if (prefs.meditationTracking && pkg in MEDITATION_APPS) start(pkg)
    }

    private fun start(pkg: String) {
        activePkg = pkg
        day = Prefs.today()
        sessionMs = 0L
        lastTickAt = SystemClock.elapsedRealtime()
        handler.postDelayed(tick, TICK_MS)
    }

    /** Ends the current session, if any, counting the last part-minute when it qualifies. */
    fun end() {
        if (activePkg == null) return
        credit()
        handler.removeCallbacks(tick)
        activePkg = null
        StatsExport.requestSoon(context)
    }

    private fun credit() {
        val now = SystemClock.elapsedRealtime()
        val gap = now - lastTickAt
        lastTickAt = now
        // A long gap means the phone was asleep: no ticks ran, so that time isn't counted.
        if (gap <= 0 || gap > MAX_GAP_MS) return
        if (!power.isInteractive && !audio.isMusicActive) return

        val wasDone = sessionMs >= DONE_AFTER_MS
        sessionMs += gap
        prefs.addMeditation(day, gap, sessionMs)
        if (!wasDone && sessionMs >= DONE_AFTER_MS) StatsExport.requestSoon(context)
    }

    companion object {
        /** Headspace on Google Play. */
        val MEDITATION_APPS = setOf("com.getsomeheadspace.android")

        const val DONE_AFTER_MS = 10 * 60_000L
        private const val TICK_MS = 60_000L
        private const val MAX_GAP_MS = 2 * TICK_MS
    }
}
