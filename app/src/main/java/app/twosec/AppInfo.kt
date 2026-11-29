package app.twosec

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable

data class AppInfo(val packageName: String, val label: String, val icon: Drawable)

object Apps {
    /** Every app with a launcher icon, except two-sec itself, sorted by name. */
    fun launchable(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .map { AppInfo(it.packageName, pm.getApplicationLabel(it).toString(), pm.getApplicationIcon(it)) }
            .sortedBy { it.label.lowercase() }
    }

    fun info(context: Context, pkg: String): AppInfo? = try {
        val pm = context.packageManager
        val ai = pm.getApplicationInfo(pkg, 0)
        AppInfo(pkg, pm.getApplicationLabel(ai).toString(), pm.getApplicationIcon(ai))
    } catch (e: Exception) {
        null
    }
}
