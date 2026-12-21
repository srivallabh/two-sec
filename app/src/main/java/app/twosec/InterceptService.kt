package app.twosec

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat

/**
 * Watches which app comes to the foreground. When a guarded app appears and it is not
 * inside its unlock window, the pause screen is shown on top of it.
 *
 * It also times how long habit apps (see [Prefs.habitApps]) stay on screen: the clock runs
 * while a habit app is in front and the screen is on and unlocked.
 */
class InterceptService : AccessibilityService() {

    private lateinit var prefs: Prefs
    private var lastForeground: String? = null
    private var lastLaunchAt = 0L

    /** Habit app whose on-screen time is being counted, and since when. */
    private var habitPkg: String? = null
    private var habitSince = 0L
    private var screenReceiver: BroadcastReceiver? = null

    override fun onServiceConnected() {
        prefs = Prefs(this)
        UpdateHooks.onServiceConnected(this)

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> stopHabitClock()
                    Intent.ACTION_USER_PRESENT -> resumeHabitClock()
                    Intent.ACTION_SCREEN_ON -> {
                        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
                        if (!keyguard.isKeyguardLocked) resumeHabitClock()
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        screenReceiver = receiver
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        // Overlays such as the notification shade or keyboard do not count as switching apps.
        if (pkg in transientPackages()) return
        if (pkg == packageName) {  // our own pause screen or app
            stopHabitClock()
            return
        }

        val previous = lastForeground
        lastForeground = pkg
        if (pkg != habitPkg) {
            stopHabitClock()
            if (pkg in prefs.habitApps) startHabitClock(pkg)
        }
        if (pkg == previous) return  // moving around inside the same app

        if (prefs.paused) return
        if (pkg !in prefs.guardedApps) return
        if (prefs.isUnlocked(pkg)) return

        // Guard against a burst of events for one launch.
        val now = System.currentTimeMillis()
        if (now - lastLaunchAt < 800) return
        lastLaunchAt = now

        prefs.recordAttempt(pkg)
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

    private fun startHabitClock(pkg: String) {
        habitPkg = pkg
        habitSince = System.currentTimeMillis()
    }

    /** Saves the time counted so far, if any, and stops the clock. */
    private fun stopHabitClock() {
        val pkg = habitPkg ?: return
        prefs.addHabitTime(pkg, habitSince, System.currentTimeMillis())
        habitPkg = null
    }

    /** After unlocking, carry on timing if a habit app is still the one in front. */
    private fun resumeHabitClock() {
        val pkg = lastForeground ?: return
        if (habitPkg == null && pkg in prefs.habitApps) startHabitClock(pkg)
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
        if (::prefs.isInitialized) stopHabitClock()
        screenReceiver?.let { unregisterReceiver(it) }
        screenReceiver = null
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
