package app.twosec

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import app.twosec.databinding.ActivityDisclosureBinding

/**
 * Explains, in the app and before Android's Accessibility settings, what two-sec's
 * accessibility service sees and why. Google Play requires this "prominent disclosure" and an
 * explicit yes from the user. Finishes with RESULT_OK only when the user taps
 * "Agree and continue"; that choice is remembered in [Prefs.a11yConsentVersion].
 */
class DisclosureActivity : AppCompatActivity() {

    private lateinit var b: ActivityDisclosureBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityDisclosureBinding.inflate(layoutInflater)
        setContentView(b.root)
        fitSystemBars(b.root)
        useToolbar(b.toolbar, showUp = true)

        b.agreeButton.setOnClickListener {
            Prefs(this).a11yConsentVersion = CONSENT_VERSION
            setResult(Activity.RESULT_OK)
            finish()
        }
        b.declineButton.setOnClickListener {
            setResult(Activity.RESULT_CANCELED)
            finish()
        }
        b.privacyButton.setOnClickListener { openPrivacyPolicy(this) }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    companion object {
        /** Bump when the disclosure text changes in a way users should agree to again. */
        const val CONSENT_VERSION = 1

        fun hasConsent(context: Context) = Prefs(context).a11yConsentVersion >= CONSENT_VERSION

        fun openPrivacyPolicy(context: Context) {
            val url = context.getString(R.string.privacy_policy_url)
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(context, url, Toast.LENGTH_LONG).show()
            }
        }
    }
}
