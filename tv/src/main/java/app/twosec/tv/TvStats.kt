package app.twosec.tv

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

/** Reads the TV's usage log and builds the daily stats. Nothing leaves the TV. */
object TvStats {
    const val FORMAT = 1
    const val DAYS = 7

    /** True once Usage access is allowed for this app (in Settings or with adb). */
    fun hasUsageAccess(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun homePackages(context: Context): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        @Suppress("DEPRECATION")
        return context.packageManager.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName }
            .toSet()
    }

    fun label(context: Context, pkg: String): String = try {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) {
        pkg
    }

    /** The last [DAYS] days, today last. Empty if usage access is off. */
    fun days(context: Context, zone: ZoneId = ZoneId.systemDefault()): List<UsageTally.Day> {
        if (!hasUsageAccess(context)) return emptyList()
        val now = System.currentTimeMillis()
        val start = LocalDate.now(zone).minusDays((DAYS - 1).toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
        // Read from a day earlier so an app or screen that was already on at the start is known.
        val from = start - 24L * 3600 * 1000
        val usm = context.getSystemService(UsageStatsManager::class.java)
        val events = ArrayList<UsageTally.Event>()
        val raw = usm.queryEvents(from, now)
        val e = UsageEvents.Event()
        while (raw.hasNextEvent()) {
            raw.getNextEvent(e)
            when (e.eventType) {
                UsageTally.FOREGROUND, UsageTally.BACKGROUND, UsageTally.SCREEN_ON,
                UsageTally.SCREEN_OFF, UsageTally.SHUTDOWN, UsageTally.STARTUP ->
                    events.add(UsageTally.Event(e.timeStamp, e.eventType, e.packageName ?: ""))
            }
        }
        val ignore = setOf(context.packageName, "com.android.systemui")
        return UsageTally.tally(
            events.filter { it.type !in setOf(UsageTally.FOREGROUND, UsageTally.BACKGROUND) || it.pkg !in ignore },
            start, now, zone, homePackages(context),
            hasScreenEvents = Build.VERSION.SDK_INT >= 28,
        )
    }

    private fun minutes(ms: Long) = ((ms + 30_000) / 60_000).toInt()

    /** Same shape as the phone's two-sec-stats.json, with TV fields. */
    fun json(context: Context, days: List<UsageTally.Day> = days(context)): JSONObject {
        val rows = JSONArray()
        for (d in days) {
            val apps = JSONArray()
            d.apps.values.sortedByDescending { it.ms }.filter { it.ms >= 30_000 || it.opens > 0 }.forEach {
                apps.put(
                    JSONObject()
                        .put("package", it.pkg)
                        .put("label", label(context, it.pkg))
                        .put("minutes", minutes(it.ms))
                        .put("opens", it.opens)
                )
            }
            rows.put(
                JSONObject()
                    .put("date", d.date.toString())
                    .put("watch_minutes", minutes(d.watchMs))
                    .put("home_screen_minutes", minutes(d.homeMs))
                    .put("screen_on_minutes", minutes(d.screenOnMs))
                    .put("apps", apps)
            )
        }
        return JSONObject()
            .put("app", "two-sec-tv")
            .put("format", FORMAT)
            .put("app_version", BuildConfig.VERSION_NAME)
            .put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
            .put("android", Build.VERSION.RELEASE)
            .put("updated_at", OffsetDateTime.now().withNano(0).toString())
            .put("time_zone", ZoneId.systemDefault().id)
            .put("usage_access", hasUsageAccess(context))
            .put("days", rows)
    }
}
