package app.twosec

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.twosec.databinding.ActivityPickerBinding
import java.util.concurrent.Executors

class AppPickerActivity : AppCompatActivity() {

    private lateinit var b: ActivityPickerBinding
    private lateinit var prefs: Prefs
    private val selected = mutableSetOf<String>()
    private var all: List<AppInfo> = emptyList()
    private val adapter = Adapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityPickerBinding.inflate(layoutInflater)
        setContentView(b.root)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        prefs = Prefs(this)
        selected += prefs.guardedApps

        b.list.layoutManager = LinearLayoutManager(this)
        b.list.adapter = adapter
        b.search.doAfterTextChanged { filter(it?.toString().orEmpty()) }

        // Loading icons for every app can take a moment, so do it off the main thread.
        Executors.newSingleThreadExecutor().execute {
            val apps = Apps.launchable(this)
            runOnUiThread {
                all = apps
                b.progress.visibility = View.GONE
                filter(b.search.text?.toString().orEmpty())
            }
        }
    }

    private fun filter(q: String) {
        val query = q.trim().lowercase()
        // Chosen apps first, then everything else alphabetically.
        adapter.items = all
            .filter { query.isEmpty() || it.label.lowercase().contains(query) }
            .sortedWith(compareByDescending<AppInfo> { it.packageName in selected }.thenBy { it.label.lowercase() })
        adapter.notifyDataSetChanged()
    }

    override fun onPause() {
        super.onPause()
        prefs.guardedApps = selected.toSet()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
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
            }
            h.itemView.setOnClickListener { h.check.toggle() }
        }
    }

    private class Holder(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.icon)
        val label: TextView = v.findViewById(R.id.label)
        val check: CheckBox = v.findViewById(R.id.check)
    }
}
