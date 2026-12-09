package com.astrosodo.roxy

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.MenuItem
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.ColorUtils
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.navigation.NavigationView
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebResponse

class MainActivity : AppCompatActivity(), BrowserTab.Host {

    private lateinit var drawer: DrawerLayout
    private lateinit var root: LinearLayout
    private lateinit var topBar: LinearLayout
    private lateinit var bottomBar: LinearLayout
    private lateinit var addressBar: EditText
    private lateinit var tabStrip: LinearLayout
    private lateinit var tabStripScroll: android.widget.HorizontalScrollView
    private lateinit var progress: ProgressBar
    private lateinit var container: FrameLayout
    private lateinit var geckoView: GeckoView

    private val tabs = mutableListOf<BrowserTab>()
    private var active = 0
    private var attached: GeckoSession? = null

    private val listLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val url = result.data?.getStringExtra("url")
            if (!url.isNullOrBlank()) navigate(url)
        }
    }

    private val settingsLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        recreate()
    }

    private val addonsLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

    override fun appName(): String = getString(R.string.app_name)
    override fun context(): Context = this

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        drawer = findViewById(R.id.drawer)
        root = findViewById(R.id.rootLayout)
        topBar = findViewById(R.id.topBar)
        bottomBar = findViewById(R.id.bottomBar)
        addressBar = findViewById(R.id.addressBar)
        tabStrip = findViewById(R.id.tabStrip)
        tabStripScroll = findViewById(R.id.tabStripScroll)
        progress = findViewById(R.id.progress)
        container = findViewById(R.id.browserContainer)

        geckoView = GeckoView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        container.addView(geckoView)

        addressBar.setOnEditorActionListener { view, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_NULL) {
                navigate(view.text.toString())
                true
            } else false
        }

        findViewById<ImageButton>(R.id.btnHome).setOnClickListener {
            val home = RoxyPrefs.homepage
            tabs.getOrNull(active)?.load(if (home.isBlank()) "about:blank" else home)
        }
        findViewById<ImageButton>(R.id.btnEngine).setOnClickListener { showEngineDialog() }
        findViewById<ImageButton>(R.id.btnTabs).setOnClickListener { showTabsDialog() }
        findViewById<ImageButton>(R.id.btnMenu).setOnClickListener { drawer.openDrawer(androidx.core.view.GravityCompat.START) }
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener {
            tabs.getOrNull(active)?.let { tab -> if (tab.canGoBack) tab.session.goBack() }
        }
        findViewById<ImageButton>(R.id.btnForward).setOnClickListener {
            tabs.getOrNull(active)?.let { tab -> if (tab.canGoForward) tab.session.goForward() }
        }
        findViewById<ImageButton>(R.id.btnReload).setOnClickListener {
            tabs.getOrNull(active)?.session?.reload()
        }
        findViewById<ImageButton>(R.id.btnNewTab).setOnClickListener { addTab() }
        findViewById<ImageButton>(R.id.btnAddons).setOnClickListener {
            addonsLauncher.launch(Intent(this, AddonsActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            settingsLauncher.launch(Intent(this, SettingsActivity::class.java))
        }

        findViewById<NavigationView>(R.id.navView).setNavigationItemSelectedListener { item ->
            handleDrawer(item)
            drawer.closeDrawers()
            true
        }

        val home = RoxyPrefs.homepage
        addTab(if (home.isBlank()) "about:blank" else home)
        applyAppearance()

        intent?.data?.let { uri -> navigate(uri.toString()) }
    }

    private fun addTab(url: String? = null, privateMode: Boolean = false) {
        val tab = BrowserTab(this, privateMode)
        tabs.add(tab)
        selectTab(tabs.lastIndex)
        tab.load(url ?: "about:blank")
    }

    private fun selectTab(index: Int) {
        if (index !in tabs.indices) return
        active = index
        val tab = tabs[index]
        attached?.let { geckoView.releaseSession() }
        attached = tab.session
        geckoView.setSession(tab.session)
        val controller = RoxyRuntime.get(this).getWebExtensionController()
        tabs.forEachIndexed { i, t -> controller.setTabActive(t.session, i == active) }
        onTabChanged(tab)
        addressBar.clearFocus()
    }

    private fun closeTab(index: Int) {
        if (index !in tabs.indices) return
        if (tabs.size == 1) {
            val home = RoxyPrefs.homepage
            tabs[0].load(if (home.isBlank()) "about:blank" else home)
            return
        }
        val tab = tabs[index]
        if (tab === tabs.getOrNull(active)) {
            geckoView.releaseSession()
            attached = null
        }
        tabs.removeAt(index)
        tab.close()
        active = active.coerceAtMost(tabs.lastIndex)
        selectTab(active)
    }

    private fun navigate(input: String) {
        val text = input.trim()
        if (text.isBlank()) return
        val url = when {
            text.startsWith("http://") || text.startsWith("https://") ||
                text.startsWith("about:") || text.startsWith("file:") || text.startsWith("data:") -> text
            text.contains(".") && !text.contains(" ") -> "https://$text"
            else -> RoxyPrefs.currentEngine().template.replace("%s", Uri.encode(text))
        }
        tabs.getOrNull(active)?.load(url)
        addressBar.setText(url)
        addressBar.clearFocus()
    }

    private fun showEngineDialog() {
        val names = RoxyPrefs.ENGINES.map { it.name } + getString(R.string.engine_custom)
        val selected = if (RoxyPrefs.useCustomEngine) names.lastIndex else RoxyPrefs.engineIndex
        AlertDialog.Builder(this)
            .setTitle(R.string.search_engine)
            .setSingleChoiceItems(names.toTypedArray(), selected) { dialog, which ->
                if (which == RoxyPrefs.ENGINES.size) {
                    RoxyPrefs.useCustomEngine = true
                } else {
                    RoxyPrefs.useCustomEngine = false
                    RoxyPrefs.engineIndex = which
                }
                Toast.makeText(this, getString(R.string.engine_changed, names[which]), Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showTabsDialog() {
        val titles = tabs.mapIndexed { i, t -> "${i + 1}. ${t.title.take(30)}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.tabs)
            .setItems(titles) { _, which -> selectTab(which) }
            .setPositiveButton(R.string.new_tab) { _, _ -> addTab() }
            .setNeutralButton(R.string.close_tab) { _, _ -> closeTab(active) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun handleDrawer(item: MenuItem) {
        when (item.itemId) {
            R.id.action_new_tab -> addTab()
            R.id.action_private_tab -> addTab(privateMode = true)
            R.id.action_bookmarks -> listLauncher.launch(
                Intent(this, ListActivity::class.java).putExtra("kind", "bookmarks")
            )
            R.id.action_history -> listLauncher.launch(
                Intent(this, ListActivity::class.java).putExtra("kind", "history")
            )
            R.id.action_addons -> addonsLauncher.launch(Intent(this, AddonsActivity::class.java))
            R.id.action_settings -> settingsLauncher.launch(Intent(this, SettingsActivity::class.java))
            R.id.action_share -> {
                val url = tabs.getOrNull(active)?.url ?: return
                startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, url)
                }, getString(R.string.share)))
            }
            R.id.action_clear -> {
                HistoryStore.clearAll()
                Toast.makeText(this, R.string.data_cleared, Toast.LENGTH_SHORT).show()
            }
            R.id.action_about -> AlertDialog.Builder(this)
                .setTitle(R.string.about)
                .setMessage(R.string.about_text)
                .setPositiveButton(R.string.ok, null)
                .show()
        }
    }

    override fun onTabChanged(tab: BrowserTab) {
        if (tab !== tabs.getOrNull(active)) return
        if (!addressBar.isFocused) addressBar.setText(tab.url ?: "")
        title = tab.title
        rebuildTabs()
    }

    override fun onProgress(tab: BrowserTab, value: Int) {
        if (tab !== tabs.getOrNull(active)) return
        progress.progress = value
        progress.visibility = if (value in 1..99) android.view.View.VISIBLE else android.view.View.GONE
    }

    override fun onDownload(response: WebResponse) {
        try {
            val source = response.uri.toString()
            val name = Uri.parse(source).lastPathSegment?.take(80) ?: "roxy-download"
            val request = DownloadManager.Request(Uri.parse(source))
            request.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, name)
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
            Toast.makeText(this, R.string.download_started, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, e.message ?: "Download failed", Toast.LENGTH_SHORT).show()
        } finally {
            response.body?.close()
        }
    }

    private fun rebuildTabs() {
        tabStrip.removeAllViews()
        val scale = RoxyPrefs.textSize / 100f
        tabs.forEachIndexed { index, tab ->
            val selected = index == active
            val view = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT
                ).apply { setMargins(2, 3, 2, 3) }
                background = GradientDrawable().apply {
                    setColor(
                        if (selected) ColorUtils.blendARGB(
                            resources.getColor(R.color.roxy_surface, theme), accentColor(), 0.22f
                        ) else Color.TRANSPARENT
                    )
                    cornerRadius = 12f
                }
                setPadding(8, 2, 2, 2)
            }
            val label = TextView(this).apply {
                text = tab.title.take(22)
                textSize = 12f * scale
                maxLines = 1
                setTextColor(if (selected) accentColor() else resources.getColor(R.color.roxy_text_secondary, theme))
                setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { selectTab(index) }
            }
            val close = ImageButton(this).apply {
                setImageResource(R.drawable.ic_close)
                setColorFilter(resources.getColor(R.color.roxy_icon, theme))
                background = null
                layoutParams = LinearLayout.LayoutParams(28, 28)
                setOnClickListener { closeTab(index) }
            }
            view.addView(label)
            view.addView(close)
            tabStrip.addView(view)
        }
    }

    private fun accentColor(): Int = Color.parseColor(RoxyPrefs.ACCENTS[RoxyPrefs.accentIndex])

    private fun applyAppearance() {
        val accent = accentColor()
        val surface = resources.getColor(R.color.roxy_surface, theme)
        val tinted = ColorUtils.blendARGB(surface, accent, 0.13f)
        topBar.background = ColorDrawable(tinted)
        bottomBar.background = ColorDrawable(tinted)
        window.statusBarColor = ColorUtils.blendARGB(accent, Color.BLACK, 0.35f)
        progress.progressTintList = ColorStateList.valueOf(accent)
        addressBar.background = GradientDrawable().apply {
            cornerRadius = 19f
            setColor(resources.getColor(R.color.roxy_bg, theme))
            setStroke(1, ColorUtils.blendARGB(accent, surface, 0.65f))
        }
        addressBar.textSize = 14f * RoxyPrefs.textSize / 100f
        findViewById<ImageButton>(R.id.btnHome).setColorFilter(accent)
        findViewById<ImageButton>(R.id.btnEngine).setColorFilter(accent)
        tabStripScroll.visibility = if (RoxyPrefs.showTabBar) android.view.View.VISIBLE else android.view.View.GONE

        root.removeView(topBar)
        if (RoxyPrefs.bottomToolbar) root.addView(topBar) else root.addView(topBar, 0)
        rebuildTabs()
    }

    override fun onResume() {
        super.onResume()
        applyAppearance()
    }

    override fun onBackPressed() {
        val tab = tabs.getOrNull(active)
        when {
            tab?.canGoBack == true -> tab.session.goBack()
            tabs.size > 1 -> closeTab(active)
            else -> super.onBackPressed()
        }
    }

    override fun onDestroy() {
        if (RoxyPrefs.clearOnExit) HistoryStore.clearAll()
        tabs.forEach { it.close() }
        super.onDestroy()
    }
}
