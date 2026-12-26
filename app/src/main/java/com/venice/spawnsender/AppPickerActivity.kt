package com.venice.spawnsender

import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class AppPickerActivity : AppCompatActivity() {

    private data class Entry(val pkg: String, val label: String, val icon: Drawable?)

    private val all = mutableListOf<Entry>()
    private lateinit var list: LinearLayout
    private lateinit var search: EditText
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_app_picker)

        list = findViewById(R.id.list)
        search = findViewById(R.id.search)

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = render(s?.toString().orEmpty())
        })

        loadApps()
    }

    private fun loadApps() {
        Thread {
            val pm = packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val seen = mutableSetOf<String>()
            val found = mutableListOf<Entry>()

            @Suppress("DEPRECATION")
            val resolved = pm.queryIntentActivities(intent, 0)
            for (info in resolved) {
                val pkg = info.activityInfo.packageName
                if (pkg == packageName) continue
                if (!seen.add(pkg)) continue
                found.add(
                    Entry(
                        pkg = pkg,
                        label = info.loadLabel(pm).toString(),
                        icon = runCatching { info.loadIcon(pm) }.getOrNull()
                    )
                )
            }
            found.sortBy { it.label.lowercase() }

            main.post {
                all.clear()
                all.addAll(found)
                render("")
            }
        }.start()
    }

    private fun render(query: String) {
        list.removeAllViews()
        val q = query.trim().lowercase()
        val filtered = if (q.isEmpty()) all else all.filter { it.label.lowercase().contains(q) || it.pkg.contains(q) }

        if (filtered.isEmpty()) {
            val empty = TextView(this)
            empty.text = "Sin resultados"
            empty.setPadding(0, 40, 0, 0)
            empty.gravity = Gravity.CENTER
            list.addView(empty)
            return
        }

        for (entry in filtered) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(6, 14, 6, 14)

            val icon = ImageView(this)
            val size = (44 * resources.displayMetrics.density).toInt()
            icon.layoutParams = LinearLayout.LayoutParams(size, size)
            icon.setImageDrawable(entry.icon)
            row.addView(icon)

            val texts = LinearLayout(this)
            texts.orientation = LinearLayout.VERTICAL
            texts.setPadding((14 * resources.displayMetrics.density).toInt(), 0, 0, 0)

            val label = TextView(this)
            label.text = entry.label
            label.textSize = 16f
            label.setTextColor(getColor(R.color.text))
            texts.addView(label)

            val pkg = TextView(this)
            pkg.text = entry.pkg
            pkg.textSize = 11f
            pkg.setTextColor(getColor(R.color.muted))
            texts.addView(pkg)

            row.addView(texts)
            row.setOnClickListener {
                Prefs.setTarget(this, entry.pkg, entry.label)
                finish()
            }
            list.addView(row)
        }
    }
}
