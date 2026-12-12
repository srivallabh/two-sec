package app.twosec.tv

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Turns the TV's usage events into daily totals. Pure Kotlin, so it is unit tested on the JVM.
 *
 * Event types use Android's UsageEvents.Event constants:
 *   1 = app came to the foreground (ACTIVITY_RESUMED / MOVE_TO_FOREGROUND)
 *   2 = app left the foreground (ACTIVITY_PAUSED / MOVE_TO_BACKGROUND)
 *  15 = screen on (SCREEN_INTERACTIVE), 16 = screen off (SCREEN_NON_INTERACTIVE)
 *  26 = device shutdown, 27 = device startup
 */
object UsageTally {
    const val FOREGROUND = 1
    const val BACKGROUND = 2
    const val SCREEN_ON = 15
    const val SCREEN_OFF = 16
    const val SHUTDOWN = 26
    const val STARTUP = 27

    data class Event(val timeMs: Long, val type: Int, val pkg: String)

    class AppDay(val pkg: String) {
        var ms = 0L
        var opens = 0
    }

    class Day(val date: LocalDate) {
        /** Time the screen was on, from the system's screen events (includes screensavers). */
        var screenOnMs = 0L
        /** Time any app other than the home screen was in front: the "watching" time. */
        var watchMs = 0L
        var homeMs = 0L
        val apps = linkedMapOf<String, AppDay>()
        fun app(pkg: String) = apps.getOrPut(pkg) { AppDay(pkg) }
    }

    /**
     * @param events usage events in any order
     * @param startMs start of the window; anything earlier is ignored
     * @param endMs end of the window (usually now); anything still open is counted up to here
     * @param homePackages launcher apps, counted as home time rather than watching time
     * @param hasScreenEvents whether the system logs screen on/off (Android 9 and later)
     */
    fun tally(
        events: List<Event>,
        startMs: Long,
        endMs: Long,
        zone: ZoneId,
        homePackages: Set<String>,
        hasScreenEvents: Boolean = true,
    ): List<Day> {
        val days = sortedMapOf<LocalDate, Day>()
        fun day(d: LocalDate) = days.getOrPut(d) { Day(d) }

        // Make sure every day in the window shows, even with no use.
        var d = Instant.ofEpochMilli(startMs).atZone(zone).toLocalDate()
        val lastDay = Instant.ofEpochMilli(endMs).atZone(zone).toLocalDate()
        while (!d.isAfter(lastDay)) {
            day(d); d = d.plusDays(1)
        }

        /** Calls [add] once per local day that [from, to) touches, with that day's share. */
        fun split(from: Long, to: Long, add: (Day, Long) -> Unit) {
            var a = maxOf(from, startMs)
            val b = minOf(to, endMs)
            while (a < b) {
                val date = Instant.ofEpochMilli(a).atZone(zone).toLocalDate()
                val nextMidnight = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                val cut = minOf(b, nextMidnight)
                add(day(date), cut - a)
                a = cut
            }
        }

        var fgPkg: String? = null
        var fgSince = 0L
        var lastPkg: String? = null
        var screenSince: Long? = null

        fun closeApp(t: Long) {
            val pkg = fgPkg ?: return
            split(fgSince, t) { day, ms ->
                day.app(pkg).ms += ms
                if (pkg in homePackages) day.homeMs += ms else day.watchMs += ms
            }
            fgPkg = null
        }

        fun closeScreen(t: Long) {
            val since = screenSince ?: return
            split(since, t) { day, ms -> day.screenOnMs += ms }
            screenSince = null
        }

        for (e in events.sortedBy { it.timeMs }) {
            if (e.timeMs > endMs) break
            when (e.type) {
                FOREGROUND -> {
                    if (fgPkg == e.pkg) continue
                    closeApp(e.timeMs)
                    // A new open: a different app than last time, or the same app after the
                    // screen went off in between (lastPkg is cleared then).
                    if (e.pkg != lastPkg && e.timeMs >= startMs) {
                        day(Instant.ofEpochMilli(e.timeMs).atZone(zone).toLocalDate()).app(e.pkg).opens++
                    }
                    fgPkg = e.pkg
                    fgSince = e.timeMs
                    lastPkg = e.pkg
                    // An app in front means the screen is on, even if we missed the event.
                    if (hasScreenEvents && screenSince == null) screenSince = e.timeMs
                }
                BACKGROUND -> if (fgPkg == e.pkg) closeApp(e.timeMs)
                SCREEN_ON -> {
                    if (screenSince == null) screenSince = e.timeMs
                }
                SCREEN_OFF, SHUTDOWN -> {
                    closeApp(e.timeMs)
                    closeScreen(e.timeMs)
                    lastPkg = null
                }
                STARTUP -> {
                    closeApp(e.timeMs)
                    closeScreen(e.timeMs)
                    lastPkg = null
                }
            }
        }
        closeApp(endMs)
        closeScreen(endMs)

        // Older systems (before Android 9) have no screen events: fall back to app time.
        if (!hasScreenEvents) days.values.forEach { it.screenOnMs = it.watchMs + it.homeMs }

        return days.values.filter { !it.date.isBefore(Instant.ofEpochMilli(startMs).atZone(zone).toLocalDate()) }
    }
}
