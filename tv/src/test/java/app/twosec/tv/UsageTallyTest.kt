package app.twosec.tv

import app.twosec.tv.UsageTally.BACKGROUND
import app.twosec.tv.UsageTally.Event
import app.twosec.tv.UsageTally.FOREGROUND
import app.twosec.tv.UsageTally.SCREEN_OFF
import app.twosec.tv.UsageTally.SCREEN_ON
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class UsageTallyTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val home = setOf("launcher")
    private fun t(day: Int, h: Int, m: Int = 0) =
        LocalDateTime.of(2026, 12, day, h, m).atZone(zone).toInstant().toEpochMilli()
    private val min = 60_000L

    @Test
    fun countsWatchingHomeAndScreenTime() {
        val ev = listOf(
            Event(t(10, 20), SCREEN_ON, ""),
            Event(t(10, 20), FOREGROUND, "launcher"),
            Event(t(10, 20, 2), BACKGROUND, "launcher"),
            Event(t(10, 20, 2), FOREGROUND, "youtube"),
            Event(t(10, 21, 2), BACKGROUND, "youtube"),
            Event(t(10, 21, 2), FOREGROUND, "launcher"),
            Event(t(10, 21, 5), SCREEN_OFF, ""),
        )
        val days = UsageTally.tally(ev, t(10, 0), t(11, 0), zone, home)
        val d = days.first { it.date == LocalDate.of(2026, 12, 10) }
        assertEquals(60 * min, d.watchMs)
        assertEquals(5 * min, d.homeMs)
        assertEquals(65 * min, d.screenOnMs)
        assertEquals(1, d.apps["youtube"]!!.opens)
    }

    @Test
    fun splitsAcrossMidnight() {
        val ev = listOf(
            Event(t(10, 23, 30), SCREEN_ON, ""),
            Event(t(10, 23, 30), FOREGROUND, "netflix"),
            Event(t(11, 0, 45), BACKGROUND, "netflix"),
            Event(t(11, 0, 45), SCREEN_OFF, ""),
        )
        val days = UsageTally.tally(ev, t(10, 0), t(11, 12), zone, home)
        assertEquals(30 * min, days.first { it.date.dayOfMonth == 10 }.watchMs)
        assertEquals(45 * min, days.first { it.date.dayOfMonth == 11 }.watchMs)
        assertEquals(45 * min, days.first { it.date.dayOfMonth == 11 }.screenOnMs)
    }

    @Test
    fun countsAnAppStillOpenUpToNow() {
        val ev = listOf(
            Event(t(12, 19), SCREEN_ON, ""),
            Event(t(12, 19), FOREGROUND, "tv.input"),
        )
        val d = UsageTally.tally(ev, t(12, 0), t(12, 19, 40), zone, home).last()
        assertEquals(40 * min, d.watchMs)
        assertEquals(40 * min, d.screenOnMs)
    }

    @Test
    fun ignoresTimeBeforeTheWindowButKnowsWhatWasOpen() {
        val ev = listOf(
            Event(t(9, 22), SCREEN_ON, ""),
            Event(t(9, 22), FOREGROUND, "youtube"),
            Event(t(10, 0, 30), BACKGROUND, "youtube"),
            Event(t(10, 0, 30), SCREEN_OFF, ""),
        )
        val days = UsageTally.tally(ev, t(10, 0), t(10, 12), zone, home)
        assertEquals(LocalDate.of(2026, 12, 10), days.first().date)
        assertEquals(30 * min, days.first().watchMs)
        assertEquals(30 * min, days.first().screenOnMs)
        // Opened before the window, so no open is counted today.
        assertEquals(0, days.first().apps["youtube"]!!.opens)
    }

    @Test
    fun sameAppAfterScreenOffIsANewOpen() {
        val ev = listOf(
            Event(t(10, 18), SCREEN_ON, ""),
            Event(t(10, 18), FOREGROUND, "youtube"),
            Event(t(10, 18, 10), SCREEN_OFF, ""),
            Event(t(10, 19), SCREEN_ON, ""),
            Event(t(10, 19), FOREGROUND, "youtube"),
            Event(t(10, 19, 10), SCREEN_OFF, ""),
        )
        val d = UsageTally.tally(ev, t(10, 0), t(11, 0), zone, home).first()
        assertEquals(2, d.apps["youtube"]!!.opens)
        assertEquals(20 * min, d.watchMs)
    }

    @Test
    fun withoutScreenEventsScreenTimeIsAppTime() {
        val ev = listOf(
            Event(t(10, 18), FOREGROUND, "youtube"),
            Event(t(10, 18, 30), BACKGROUND, "youtube"),
            Event(t(10, 18, 30), FOREGROUND, "launcher"),
            Event(t(10, 18, 40), BACKGROUND, "launcher"),
        )
        val d = UsageTally.tally(ev, t(10, 0), t(11, 0), zone, home, hasScreenEvents = false).first()
        assertEquals(30 * min, d.watchMs)
        assertEquals(40 * min, d.screenOnMs)
    }
}
