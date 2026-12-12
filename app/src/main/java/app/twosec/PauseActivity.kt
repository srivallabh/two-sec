package app.twosec

import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import app.twosec.databinding.ActivityPauseBinding

/** The breathing pause shown in front of a guarded app. */
class PauseActivity : AppCompatActivity() {

    private lateinit var b: ActivityPauseBinding
    private lateinit var prefs: Prefs
    private lateinit var pkg: String
    private var timer: CountDownTimer? = null
    private var breath: ValueAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityPauseBinding.inflate(layoutInflater)
        setContentView(b.root)
        fitSystemBars(b.root)
        prefs = Prefs(this)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goBack()
        })
        bind(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        bind(intent)
    }

    private fun bind(intent: Intent) {
        pkg = intent.getStringExtra(EXTRA_PACKAGE) ?: run { finish(); return }
        val app = Apps.info(this, pkg)
        val label = app?.label ?: pkg

        b.appIcon.setImageDrawable(app?.icon)
        b.title.text = getString(R.string.pause_opening, label)
        b.message.text = prefs.message
        b.attempts.text = attemptsText(prefs.attemptsToday(pkg), label)
        b.openButton.text = getString(R.string.pause_open, label)
        b.openButton.visibility = View.INVISIBLE
        b.backButton.setOnClickListener { goBack() }
        b.openButton.setOnClickListener { openApp() }

        startBreathing()
        startCountdown(prefs.pauseSeconds)
    }

    private fun attemptsText(count: Int, label: String): String = when (count) {
        0, 1 -> getString(R.string.pause_first_today, label)
        else -> resources.getQuantityString(R.plurals.pause_attempts_today, count, count, label)
    }

    private fun startCountdown(seconds: Int) {
        timer?.cancel()
        b.countdown.text = seconds.toString()
        timer = object : CountDownTimer(seconds * 1000L, 250L) {
            override fun onTick(msLeft: Long) {
                b.countdown.text = ((msLeft + 999) / 1000).toString()
            }

            override fun onFinish() {
                b.countdown.text = ""
                b.prompt.setText(R.string.pause_still_want)
                b.openButton.visibility = View.VISIBLE
                b.openButton.alpha = 0f
                b.openButton.animate().alpha(1f).setDuration(300).start()
            }
        }.start()
    }

    /** The circle grows while breathing in and shrinks while breathing out. */
    private fun startBreathing() {
        breath?.cancel()
        b.prompt.setText(R.string.pause_breathe_in)
        breath = ValueAnimator.ofFloat(0.55f, 1f).apply {
            duration = BREATH_HALF_MS
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                val s = it.animatedValue as Float
                b.breathCircle.scaleX = s
                b.breathCircle.scaleY = s
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                var inhale = true
                override fun onAnimationRepeat(animation: android.animation.Animator) {
                    inhale = !inhale
                    if (b.openButton.visibility != View.VISIBLE) {
                        b.prompt.setText(if (inhale) R.string.pause_breathe_in else R.string.pause_breathe_out)
                    }
                }
            })
            start()
        }
    }

    private fun goBack() {
        prefs.recordGaveUp(pkg)
        StatsExport.requestSoon(this)
        InterceptService.instance?.forgetForeground()
        startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }

    private fun openApp() {
        prefs.unlock(pkg)
        packageManager.getLaunchIntentForPackage(pkg)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(it)
        }
        finish()
    }

    override fun onDestroy() {
        timer?.cancel()
        breath?.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_PACKAGE = "pkg"
        private const val BREATH_HALF_MS = 3000L
    }
}
