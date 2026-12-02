package app.twosec

import android.content.Context
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import app.twosec.databinding.ActivityMainBinding
import app.twosec.databinding.ActivitySettingsBinding

/**
 * Play build: Google Play installs updates, so two-sec never checks for, downloads or
 * installs new versions itself (Play's Device and Network Abuse policy). The update card and
 * the Updates section in Settings stay hidden.
 */
@Suppress("UNUSED_PARAMETER")
object UpdateHooks {
    fun onServiceConnected(context: Context) = Unit
    fun onHomeCreate(activity: AppCompatActivity, b: ActivityMainBinding) = Unit
    fun onHomeNewIntent(activity: AppCompatActivity, b: ActivityMainBinding, intent: Intent) = Unit
    fun onHomeResume(activity: AppCompatActivity, b: ActivityMainBinding) = Unit
    fun onScreenPause() = Unit
    fun onSettingsCreate(activity: AppCompatActivity, b: ActivitySettingsBinding) = Unit
    fun onSettingsResume() = Unit
}
