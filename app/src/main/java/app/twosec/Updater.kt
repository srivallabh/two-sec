package app.twosec

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.concurrent.thread

/** A published GitHub release that carries an APK. */
data class Release(
    val tag: String,
    val version: String,
    val apkUrl: String,
    val apkSize: Long,
    val sha256: String?,
)

/**
 * Keeps two-sec up to date from the GitHub Releases page.
 *
 * Android has no way for GitHub to push to a sideloaded app, so two-sec asks GitHub for the
 * latest release (hourly in the background, and whenever you open the app). When a newer
 * version is out it downloads the APK and hands it to Android's package installer. On
 * Android 12 and newer an app may update itself without a confirmation screen once you have
 * allowed it to install apps; otherwise Android shows one "Update" prompt.
 */
object Updater {
    private const val API = "https://api.github.com/repos/srivallabh/two-sec/releases/latest"
    private const val USER_AGENT = "two-sec-updater"
    const val CHANNEL = "updates"
    private const val NOTIFY_ID = 1001
    const val EXTRA_INSTALL = "app.twosec.INSTALL_UPDATE"

    /** True while one of our screens is in front, so the install prompt can open directly. */
    @Volatile var uiVisible = false

    val currentVersion: String get() = BuildConfig.VERSION_NAME

    // --- Checking ---------------------------------------------------------------------------

    /**
     * Asks GitHub for the latest release and returns it if it is newer than this build.
     * Throws on network errors. Remembers the result so the home screen can show it.
     */
    fun fetchNewer(context: Context): Release? {
        val prefs = Prefs(context)
        val latest = fetchLatest()
        prefs.lastUpdateCheck = System.currentTimeMillis()
        val newer = latest?.takeIf { isNewer(it.version, currentVersion) }
        prefs.availableTag = newer?.tag
        return newer
    }

    /** The newer version found by the last check, if any. */
    fun knownAvailable(context: Context): String? =
        Prefs(context).availableTag?.takeIf { isNewer(it, currentVersion) }

    fun isNewer(candidate: String, current: String): Boolean {
        val a = versionParts(candidate)
        val b = versionParts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun versionParts(v: String): List<Int> =
        v.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }

    private fun fetchLatest(): Release? {
        val conn = (URL(API).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val code = conn.responseCode
            if (code == 404) return null  // no releases published yet
            if (code != 200) throw IOException("GitHub answered $code")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val tag = json.getString("tag_name")
            val assets = json.getJSONArray("assets")
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (!asset.getString("name").endsWith(".apk")) continue
                val digest = asset.optString("digest")
                return Release(
                    tag = tag,
                    version = tag.removePrefix("v"),
                    apkUrl = asset.getString("browser_download_url"),
                    apkSize = asset.optLong("size", -1L),
                    sha256 = if (digest.startsWith("sha256:")) digest.removePrefix("sha256:") else null,
                )
            }
            return null  // a release without an APK is not something we can install
        } finally {
            conn.disconnect()
        }
    }

    // --- Downloading and installing ---------------------------------------------------------

    /** Whether the user has allowed two-sec to install apps (Settings › Install unknown apps). */
    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Downloads the release's APK into the cache and checks its size and checksum. */
    fun download(context: Context, release: Release): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "two-sec-${release.tag}.apk")
        val conn = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val code = conn.responseCode
            if (code != 200) throw IOException("download failed ($code)")
            val sha = MessageDigest.getInstance("SHA-256")
            conn.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        sha.update(buf, 0, n)
                    }
                }
            }
            if (release.apkSize > 0 && file.length() != release.apkSize) {
                throw IOException("download was incomplete")
            }
            val hex = sha.digest().joinToString("") { "%02x".format(it) }
            if (release.sha256 != null && !hex.equals(release.sha256, ignoreCase = true)) {
                throw IOException("downloaded file is damaged")
            }
            return file
        } catch (e: Exception) {
            file.delete()
            throw e
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Hands [apk] to Android's package installer. Android only accepts it if it is signed with
     * the same key as the installed app. The result arrives in [InstallResultReceiver].
     */
    fun install(context: Context, apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        params.setInstallReason(PackageManager.INSTALL_REASON_USER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            var flags = PendingIntent.FLAG_UPDATE_CURRENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags = flags or PendingIntent.FLAG_MUTABLE
            val callback = PendingIntent.getBroadcast(
                context, sessionId, Intent(context, InstallResultReceiver::class.java), flags
            )
            session.commit(callback.intentSender)
        }
    }

    // --- From a screen ----------------------------------------------------------------------

    /** Checks in the background and reports back on the main thread. */
    fun checkFromUi(activity: AppCompatActivity, onResult: (Release?, Exception?) -> Unit) {
        thread(name = "update-check") {
            val result = try {
                fetchNewer(activity) to null
            } catch (e: Exception) {
                null to e
            }
            activity.runOnUiThread {
                if (!activity.isDestroyed) onResult(result.first, result.second)
            }
        }
    }

    /**
     * Downloads and installs the newest release, asking for the "install unknown apps"
     * permission first if needed. [onStatus] gets short progress text for the screen, and
     * `done` is true on the last call. Returns false if it only asked for the permission.
     */
    fun installFromUi(activity: AppCompatActivity, onStatus: (text: String, done: Boolean) -> Unit): Boolean {
        if (!canInstall(activity)) {
            AlertDialog.Builder(activity)
                .setTitle(R.string.update_permission_title)
                .setMessage(R.string.update_permission_body)
                .setPositiveButton(R.string.a11y_dialog_go) { _, _ ->
                    activity.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${activity.packageName}")
                        )
                    )
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
            return false
        }
        onStatus(activity.getString(R.string.update_downloading), false)
        thread(name = "update-install") {
            val message = try {
                val release = fetchNewer(activity)
                if (release == null) {
                    activity.getString(R.string.update_latest, currentVersion)
                } else {
                    install(activity, download(activity, release))
                    activity.getString(R.string.update_installing, release.version)
                }
            } catch (e: Exception) {
                activity.getString(R.string.update_failed, e.message ?: e.javaClass.simpleName)
            }
            activity.runOnUiThread { if (!activity.isDestroyed) onStatus(message, true) }
        }
        return true
    }

    // --- Notifications ----------------------------------------------------------------------

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL, context.getString(R.string.update_channel), NotificationManager.IMPORTANCE_DEFAULT
            )
        )
    }

    /** "two-sec 0.4.0 is ready" – tapping it opens the app and starts the update. */
    fun notifyAvailable(context: Context, release: Release) {
        val open = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_INSTALL, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(
            context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        post(
            context,
            context.getString(R.string.update_notify_title, release.version),
            context.getString(R.string.update_notify_body),
            pi
        )
    }

    /** Android wants one tap to confirm the update; [confirm] opens its prompt. */
    fun notifyNeedsConfirm(context: Context, confirm: Intent) {
        val pi = PendingIntent.getActivity(
            context, 1, confirm, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        post(
            context,
            context.getString(R.string.update_confirm_title),
            context.getString(R.string.update_confirm_body),
            pi
        )
    }

    fun notifyUpdated(context: Context) {
        val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(context, 2, open, PendingIntent.FLAG_IMMUTABLE)
        post(context, context.getString(R.string.update_done_title, currentVersion), null, pi)
    }

    @SuppressLint("MissingPermission")
    private fun post(context: Context, title: String, body: String?, tap: PendingIntent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(context)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_update)
            .setContentTitle(title)
            .apply { if (body != null) setContentText(body) }
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFY_ID, n)
    }

    fun clearNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFY_ID)
    }
}
