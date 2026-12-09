package com.astrosodo.roxy

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class ListActivity : AppCompatActivity() {

    private lateinit var kind: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        kind = intent.getStringExtra("kind") ?: "history"
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val title = if (kind == "bookmarks") getString(R.string.bookmarks) else getString(R.string.history)
        findViewById<TextView>(R.id.listTitle).text = title
        this.title = title

        val container = findViewById<LinearLayout>(R.id.listContainer)
        val empty = findViewById<TextView>(R.id.emptyText)
        val entries = HistoryStore.getAll(kind)
        empty.visibility = if (entries.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE

        entries.forEach { e ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(16, 12, 16, 12)
                setOnClickListener {
                    val data = Intent().putExtra("url", e.url)
                    setResult(Activity.RESULT_OK, data)
                    finish()
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            val label = TextView(this).apply {
                text = "${e.title}\n${e.url}"
                setTextColor(resources.getColor(R.color.roxy_text, theme))
                textSize = 15f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val remove = Button(this).apply {
                text = getString(R.string.remove)
                setTextColor(resources.getColor(R.color.roxy_primary, theme))
                setBackgroundColor(Color.TRANSPARENT)
                setOnClickListener {
                    HistoryStore.remove(kind, e.url)
                    setResult(Activity.RESULT_CANCELED)
                    finish()
                }
            }
            row.addView(label)
            row.addView(remove)
            container.addView(row)
        }

        findViewById<android.widget.ImageButton>(R.id.btnClearList).setOnClickListener {
            HistoryStore.clear(kind)
            setResult(Activity.RESULT_CANCELED)
            finish()
        }
    }

    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean {
        if (item.itemId == android.R.id.home) { finish(); return true }
        return super.onOptionsItemSelected(item)
    }
}
