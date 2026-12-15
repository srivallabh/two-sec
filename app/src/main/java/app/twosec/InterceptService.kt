package app.twosec

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager

/**
 * Watches which app comes to the foreground. When a guarded app appears and it is not
 * inside its unlock window, the pause screen is shown on top of it.
 */
class InterceptService : AccessibilityService() {

    private lateinit var prefs: Prefs
    private var meditation: MeditationTracker? = null
    private var lastForeground: String? = null
    private var lastLaunchAt = 0L

    override fun onServiceConnected() {
        prefs = Prefs(this)
        meditation = MeditationTracker(this, prefs)
        UpdateHooks.onServiceConnected(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        // Overlays such as the notification shade or keyboard do not count as switching apps.
        if (pkg in transientPackages()) return

        // Meditation time is counted whether or not guarding is on a break.
        meditation?.onForeground(pkg)

        if (pkg == packageName) return  // our own pause screen

        val previous = lastForeground
        lastForeground = pkg
        if (pkg == previous) return  // moving around inside the same app

        if (prefs.paused) return
        if (pkg !in prefs.guardedApps) return
        if (prefs.isUnlocked(pkg)) return

        // Guard against a burst of events for one launch.
        val now = System.currentTimeMillis()
        if (now - lastLaunchAt < 800) return
        lastLaunchAt = now

        prefs.recordAttempt(pkg)
        StatsExport.requestSoon(this)
        startActivity(
            Intent(this, PauseActivity::class.java)
                .putExtra(PauseActivity.EXTRA_PACKAGE, pkg)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
        )
    }

    /** After the pause screen closes, forget the last app so the next open is checked again. */
    fun forgetForeground() {
        lastForeground = null
    }

    private fun transientPackages(): Set<String> {
        val set = mutableSetOf("com.android.systemui")
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.enabledInputMethodList.forEach { set += it.packageName }
        return set
    }

    override fun onInterrupt() = Unit

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onDestroy() {
        meditation?.end()
        meditation = null
        instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile var instance: InterceptService? = null

        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val me = "${context.packageName}/${InterceptService::class.java.name}"
            val meShort = "${context.packageName}/.${InterceptService::class.java.simpleName}"
            return enabled.split(':').any { it.equals(me, true) || it.equals(meShort, true) }
        }
    }
}
