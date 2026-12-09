package com.astrosodo.roxy

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.SwitchCompat
import androidx.core.os.LocaleListCompat

class SettingsActivity : AppCompatActivity() {

    private val pad = 14

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        title = getString(R.string.settings)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val container = findViewById<LinearLayout>(R.id.settingsContainer)

        val search = section(getString(R.string.search_title))
        spinner(search, getString(R.string.default_engine),
            RoxyPrefs.ENGINES.map { it.name } + getString(R.string.engine_custom),
            if (RoxyPrefs.useCustomEngine) RoxyPrefs.ENGINES.size else RoxyPrefs.engineIndex
        ) { pos ->
            if (pos == RoxyPrefs.ENGINES.size) {
                RoxyPrefs.useCustomEngine = true
            } else {
                RoxyPrefs.useCustomEngine = false
                RoxyPrefs.engineIndex = pos
            }
        }
        editText(search, getString(R.string.custom_engine), RoxyPrefs.customEngine,
            getString(R.string.custom_engine_hint)) { RoxyPrefs.customEngine = it }

        val privacy = section(getString(R.string.privacy_title))
        switch(privacy, getString(R.string.tracking_protection), RoxyPrefs.trackingProtection) {
            RoxyPrefs.trackingProtection = it
        }
        switch(privacy, getString(R.string.block_third_party_cookies), RoxyPrefs.blockThirdPartyCookies) {
            RoxyPrefs.blockThirdPartyCookies = it
        }
        switch(privacy, getString(R.string.https_only), RoxyPrefs.httpsOnly) {
            RoxyPrefs.httpsOnly = it
        }
        switch(privacy, getString(R.string.javascript), RoxyPrefs.javascript) {
            RoxyPrefs.javascript = it
        }
        switch(privacy, getString(R.string.clear_on_exit), RoxyPrefs.clearOnExit) {
            RoxyPrefs.clearOnExit = it
        }

        val appearance = section(getString(R.string.appearance_title))
        spinner(appearance, getString(R.string.theme_color),
            listOf("Roxy violet", "Teal", "Rose", "Blue", "Amber"), RoxyPrefs.accentIndex
        ) { RoxyPrefs.accentIndex = it }
        spinner(appearance, getString(R.string.language),
            listOf("System", "العربية", "English"),
            listOf("system", "ar", "en").indexOf(RoxyPrefs.language).coerceAtLeast(0)
        ) { pos ->
            val lang = listOf("system", "ar", "en")[pos]
            RoxyPrefs.language = lang
            val locales = when (lang) {
                "ar" -> LocaleListCompat.create(java.util.Locale.forLanguageTag("ar"))
                "en" -> LocaleListCompat.create(java.util.Locale.forLanguageTag("en"))
                else -> LocaleListCompat.getEmptyLocaleList()
            }
            AppCompatDelegate.setApplicationLocales(locales)
        }
        spinner(appearance, getString(R.string.dark_mode),
            listOf("System", "Light", "Dark"),
            listOf(-1, 1, 2).indexOf(RoxyPrefs.darkMode).coerceAtLeast(0)
        ) { pos ->
            val mode = listOf(-1, 1, 2)[pos]
            RoxyPrefs.darkMode = mode
            AppCompatDelegate.setDefaultNightMode(mode)
        }
        spinner(appearance, getString(R.string.text_size),
            listOf("Small", "Normal", "Large", "Extra large"),
            listOf(85, 100, 115, 130).indexOf(RoxyPrefs.textSize).coerceAtLeast(0)
        ) { RoxyPrefs.textSize = listOf(85, 100, 115, 130)[it] }
        switch(appearance, getString(R.string.show_tab_bar), RoxyPrefs.showTabBar) {
            RoxyPrefs.showTabBar = it
        }
        switch(appearance, getString(R.string.bottom_toolbar), RoxyPrefs.bottomToolbar) {
            RoxyPrefs.bottomToolbar = it
        }
        editText(appearance, getString(R.string.homepage), RoxyPrefs.homepage, "about:blank") {
            RoxyPrefs.homepage = it
        }

        val about = section(getString(R.string.about))
        val info = TextView(this).apply {
            text = getString(R.string.about_text)
            setTextColor(resources.getColor(R.color.roxy_text_secondary, theme))
            textSize = 14f
            setPadding(pad, 8, pad, 16)
        }
        about.addView(info)
        val clear = Button(this).apply {
            text = getString(R.string.clear_data)
            setOnClickListener {
                HistoryStore.clearAll()
                Toast.makeText(this@SettingsActivity, R.string.data_cleared, Toast.LENGTH_SHORT).show()
            }
        }
        clear.setPadding(pad, 8, pad, 8)
        about.addView(clear)
    }

    private fun section(title: String): LinearLayout {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 18 }
            background = GradientDrawable().apply {
                setColor(resources.getColor(R.color.roxy_surface, theme))
                cornerRadius = 16f
            }
            setPadding(pad, 14, pad, 14)
        }
        val header = TextView(this).apply {
            text = title
            setTextColor(resources.getColor(R.color.roxy_primary, theme))
            textSize = 17f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 8)
        }
        layout.addView(header)
        findViewById<LinearLayout>(R.id.settingsContainer).addView(layout)
        return layout
    }

    private fun switch(parent: LinearLayout, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(0, 6, 0, 6)
        }
        val text = TextView(this).apply {
            this.text = label
            setTextColor(resources.getColor(R.color.roxy_text, theme))
            textSize = 15f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val toggle = SwitchCompat(this).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, value -> onChange(value) }
        }
        row.addView(text)
        row.addView(toggle)
        parent.addView(row)
    }

    private fun spinner(parent: LinearLayout, label: String, entries: List<String>, selected: Int, onSelect: (Int) -> Unit) {
        val text = TextView(this).apply {
            this.text = label
            setTextColor(resources.getColor(R.color.roxy_text_secondary, theme))
            textSize = 13f
            setPadding(0, 8, 0, 0)
        }
        parent.addView(text)
        val spin = Spinner(this).apply {
            adapter = ArrayAdapter(this@SettingsActivity, android.R.layout.simple_spinner_item, entries).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            setSelection(selected)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: android.view.View?, pos: Int, id: Long) = onSelect(pos)
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        parent.addView(spin)
    }

    private fun editText(parent: LinearLayout, label: String, value: String, hint: String, onChange: (String) -> Unit) {
        val text = TextView(this).apply {
            this.text = label
            setTextColor(resources.getColor(R.color.roxy_text_secondary, theme))
            textSize = 13f
            setPadding(0, 8, 0, 0)
        }
        parent.addView(text)
        val edit = EditText(this).apply {
            setText(value)
            this.hint = hint
            setTextColor(resources.getColor(R.color.roxy_text, theme))
            setHintTextColor(resources.getColor(R.color.roxy_text_secondary, theme))
            isSingleLine = true
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) {
                    val v = s?.toString()?.trim().orEmpty()
                    if (v.isNotEmpty()) onChange(v)
                }
            })
        }
        parent.addView(edit)
    }

    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean {
        if (item.itemId == android.R.id.home) { finish(); return true }
        return super.onOptionsItemSelected(item)
    }
}
