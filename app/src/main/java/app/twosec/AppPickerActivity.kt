package app.twosec

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.twosec.databinding.ActivityPickerBinding
import java.util.concurrent.Executors

/**
 * Lets you tick the apps to guard (or, with [EXTRA_HABITS], the habit apps to time).
 * Nothing is saved until you tap Confirm; Cancel (or Back) leaves the list as it was.
 */
class AppPickerActivity : AppCompatActivity() {

    private lateinit var b: ActivityPickerBinding
    private lateinit var prefs: Prefs
    private lateinit var original: Set<String>
    private val selected = mutableSetOf<String>()
    private var all: List<AppInfo> = emptyList()
    private val adapter = Adapter()
    private val habits by lazy { intent.getBooleanExtra(EXTRA_HABITS, false) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityPickerBinding.inflate(layoutInflater)
        setContentView(b.root)
        fitSystemBars(b.root)
        useToolbar(b.toolbar, showUp = true)
        prefs = Prefs(this)
        if (habits) b.toolbar.setTitle(R.string.pick_habit_apps_title)
        original = if (habits) prefs.habitApps else prefs.guardedApps
        selected += savedInstanceState?.getStringArrayList(STATE_SELECTED) ?: original

        b.list.layoutManager = LinearLayoutManager(this)
        b.list.adapter = adapter
        b.search.doAfterTextChanged { filter(it?.toString().orEmpty()) }
        b.confirmButton.setOnClickListener { confirm() }
        b.cancelButton.setOnClickListener { cancel() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = cancel()
        })
        updateConfirm()

        // Loading icons for every app can take a moment, so do it off the main thread.
        val executor = Executors.newSingleThreadExecutor()
        executor.execute {
            val apps = Apps.launchable(this)
            runOnUiThread {
                all = apps
                b.progress.visibility = View.GONE
                filter(b.search.text?.toString().orEmpty())
            }
            executor.shutdown()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(STATE_SELECTED, ArrayList(selected))
    }

    private fun filter(q: String) {
        val query = q.trim().lowercase()
        // Apps that were already guarded come first, then everything else alphabetically.
        adapter.items = all
            .filter { query.isEmpty() || it.label.lowercase().contains(query) }
            .sortedWith(compareByDescending<AppInfo> { it.packageName in original }.thenBy { it.label.lowercase() })
        adapter.notifyDataSetChanged()
        b.noResults.visibility =
            if (all.isNotEmpty() && adapter.items.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun updateConfirm() {
        b.confirmButton.text = if (selected.isEmpty()) getString(R.string.picker_confirm)
        else getString(R.string.picker_confirm_count, selected.size)
    }

    private fun confirm() {
        if (habits) prefs.habitApps = selected.toSet() else prefs.guardedApps = selected.toSet()
        finish()
    }

    private fun cancel() {
        if (selected == original) {
            finish()
            return
        }
        AlertDialog.Builder(this)
            .setMessage(R.string.picker_discard)
            .setPositiveButton(R.string.picker_discard_yes) { _, _ -> finish() }
            .setNegativeButton(R.string.picker_keep_editing, null)
            .show()
    }

    override fun onSupportNavigateUp(): Boolean {
        cancel()
        return true
    }

    private inner class Adapter : RecyclerView.Adapter<Holder>() {
        var items: List<AppInfo> = emptyList()
        override fun getItemCount() = items.size
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(LayoutInflater.from(parent.context).inflate(R.layout.row_pick_app, parent, false))

        override fun onBindViewHolder(h: Holder, position: Int) {
            val app = items[position]
            h.icon.setImageDrawable(app.icon)
            h.label.text = app.label
            h.check.setOnCheckedChangeListener(null)
            h.check.isChecked = app.packageName in selected
            h.check.setOnCheckedChangeListener { _, on ->
                if (on) selected += app.packageName else selected -= app.packageName
                updateConfirm()
            }
            h.itemView.setOnClickListener { h.check.toggle() }
        }
    }

    private class Holder(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.icon)
        val label: TextView = v.findViewById(R.id.label)
        val check: CheckBox = v.findViewById(R.id.check)
    }

    companion object {
        private const val STATE_SELECTED = "selected"
        const val EXTRA_HABITS = "habits"
    }
}
