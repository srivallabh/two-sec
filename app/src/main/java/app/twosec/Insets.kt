package app.twosec

import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.appbar.MaterialToolbar

/**
 * Android 15 draws every app edge to edge, so content would otherwise slide under the
 * status bar, the camera cutout and the navigation bar. This pads [root] by those bars,
 * including the keyboard when it is open.
 */
fun AppCompatActivity.fitSystemBars(root: View) {
    val start = root.paddingLeft
    val top = root.paddingTop
    val end = root.paddingRight
    val bottom = root.paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
        val bars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.displayCutout() or
                WindowInsetsCompat.Type.ime()
        )
        v.updatePadding(start + bars.left, top + bars.top, end + bars.right, bottom + bars.bottom)
        WindowInsetsCompat.CONSUMED
    }
}

/** Uses [toolbar] as the screen's title bar, with a back arrow when [showUp] is true. */
fun AppCompatActivity.useToolbar(toolbar: MaterialToolbar, showUp: Boolean) {
    setSupportActionBar(toolbar)
    supportActionBar?.setDisplayHomeAsUpEnabled(showUp)
}
