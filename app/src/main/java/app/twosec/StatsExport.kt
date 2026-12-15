package app.twosec

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.time.OffsetDateTime
import java.time.ZoneId

/**
 * Optional daily stats file. When the user picks a file (for example in Google Drive) in
 * Settings, two-sec keeps it up to date with its daily counts so they can be read elsewhere.
 *
 * two-sec itself never uses the network for this: it writes through Android's Storage Access
 * Framework, and the app that owns the chosen location (such as the Drive app) uploads it.
 * Writes are batched: an event schedules one write a short while later.
 */
object StatsExport {
    const val FILE_NAME = "two-sec-stats.json"
    const val MIME = "application/json"
    private const val FORMAT = 2
    private const val BATCH_DELAY_MS = 30_000L

    private val handler by lazy {
        Handler(HandlerThread("two-sec-stats").apply { start() }.looper)
    }
    private val lock = Any()
    private var pending = false

    fun isOn(context: Context) = Prefs(context).exportUri != null

    /** Call after the user picked a file. Returns false if Android won't let us keep access. */
    fun onFileChosen(context: Context, uri: Uri): Boolean {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        return try {
            context.contentResolver.takePersistableUriPermission(uri, flags)
            val prefs = Prefs(context)
            prefs.exportUri = uri.toString()
            prefs.exportError = null
            true
        } catch (e: SecurityException) {
            false
        }
    }

    fun stop(context: Context) {
        val prefs = Prefs(context)
        prefs.exportUri?.let { s ->
            try {
                context.contentResolver.releasePersistableUriPermission(
                    Uri.parse(s),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
        }
        prefs.exportUri = null
        prefs.exportError = null
        prefs.exportLastOk = 0L
    }

    /** Schedule one write soon, batching events that come close together. */
    fun requestSoon(context: Context, delayMs: Long = BATCH_DELAY_MS) {
        val app = context.applicationContext
        if (!isOn(app)) return
        synchronized(lock) {
            if (pending) return
            pending = true
        }
        handler.postDelayed({
            synchronized(lock) { pending = false }
            write(app)
        }, delayMs)
    }

    /** Write now on the background thread, then run [done] there with the result. */
    fun writeNow(context: Context, done: (Boolean) -> Unit = {}) {
        val app = context.applicationContext
        handler.post { done(write(app)) }
    }

    /** Writes the whole file. Runs on the background thread. */
    private fun write(context: Context): Boolean {
        val prefs = Prefs(context)
        val uri = prefs.exportUri?.let(Uri::parse) ?: return false
        val bytes = json(context, prefs).toString(2).toByteArray(Charsets.UTF_8)
        return try {
            // "wt" replaces the file. A few storage apps only accept "w"; the file only grows
            // from day to day, so leftover bytes are unlikely, but "wt" is tried first.
            val out = try {
                context.contentResolver.openOutputStream(uri, "wt")
            } catch (e: IllegalArgumentException) {
                context.contentResolver.openOutputStream(uri, "w")
            } catch (e: UnsupportedOperationException) {
                context.contentResolver.openOutputStream(uri, "w")
            } catch (e: java.io.FileNotFoundException) {
                context.contentResolver.openOutputStream(uri, "w")
            }
            (out ?: error("no output stream")).use { it.write(bytes) }
            prefs.exportLastOk = System.currentTimeMillis()
            prefs.exportError = null
            true
        } catch (e: Exception) {
            prefs.exportError = e.javaClass.simpleName
            false
        }
    }

    fun json(context: Context, prefs: Prefs = Prefs(context)): JSONObject {
        val labels = mutableMapOf<String, String>()
        fun label(pkg: String) = labels.getOrPut(pkg) {
            try {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            } catch (e: Exception) {
                pkg
            }
        }

        val counts = prefs.allDailyCounts()
        val meditation = prefs.allMeditationDays()
        val today = Prefs.today()
        val dates = (counts.keys + meditation.keys).toSortedSet()
        if (prefs.meditationTracking) dates += today
        val days = JSONArray()
        for (date in dates) {
            val apps = counts[date].orEmpty()
            val appRows = JSONArray()
            var paused = 0
            var skipped = 0
            for ((pkg, c) in apps.toSortedMap()) {
                paused += c[0]
                skipped += c[1]
                appRows.put(
                    JSONObject()
                        .put("package", pkg)
                        .put("label", label(pkg))
                        .put("paused", c[0])
                        .put("skipped", c[1])
                )
            }
            val day = JSONObject()
                .put("date", date)
                .put("paused", paused)
                .put("skipped", skipped)
                .put("apps", appRows)
            // Only days with meditation time, plus today while tracking is on, get an entry.
            val med = meditation[date]
            if (med != null || (prefs.meditationTracking && date == today)) {
                val total = med?.get(0) ?: 0L
                val longest = med?.get(1) ?: 0L
                day.put(
                    "meditation",
                    JSONObject()
                        .put("minutes", total / 60_000L)
                        .put("longest_session_minutes", longest / 60_000L)
                        .put("done", longest >= MeditationTracker.DONE_AFTER_MS)
                )
            }
            days.put(day)
        }

        val guarded = JSONArray()
        prefs.guardedApps.sorted().forEach {
            guarded.put(JSONObject().put("package", it).put("label", label(it)))
        }

        return JSONObject()
            .put("app", "two-sec")
            .put("format", FORMAT)
            .put("app_version", BuildConfig.VERSION_NAME)
            .put("updated_at", OffsetDateTime.now().withNano(0).toString())
            .put("time_zone", ZoneId.systemDefault().id)
            .put("guarding_on_break", prefs.paused)
            .put("pause_seconds", prefs.pauseSeconds)
            .put("unlock_minutes", prefs.unlockMinutes)
            .put("guarded_apps", guarded)
            .put(
                "meditation_tracking",
                JSONObject()
                    .put("on", prefs.meditationTracking)
                    .put(
                        "apps",
                        JSONArray(
                            MeditationTracker.MEDITATION_APPS.sorted().map {
                                JSONObject().put("package", it).put("label", label(it))
                            }
                        )
                    )
                    .put("done_after_minutes", MeditationTracker.DONE_AFTER_MS / 60_000L)
            )
            .put("days", days)
    }

    /** Where the chosen file lives, from the storage app that owns it. */
    enum class Place { DRIVE, PHONE, OTHER }

    fun place(context: Context): Place? {
        val authority = Prefs(context).exportUri?.let(Uri::parse)?.authority ?: return null
        return when {
            authority.startsWith("com.google.android.apps.docs") -> Place.DRIVE
            authority == "com.android.externalstorage.documents" ||
                authority == "com.android.providers.downloads.documents" ||
                authority == "com.android.providers.media.documents" -> Place.PHONE
            else -> Place.OTHER
        }
    }

    /** The chosen file's name as the storage app shows it, or null. */
    fun displayName(context: Context): String? {
        val uri = Prefs(context).exportUri?.let(Uri::parse) ?: return null
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        } catch (e: Exception) {
            null
        }
    }
}
