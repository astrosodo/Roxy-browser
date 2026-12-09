package com.astrosodo.roxy

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController

class AddonsActivity : AppCompatActivity() {

    private lateinit var list: LinearLayout
    private lateinit var empty: TextView

    private val importLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) importXpi(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_addons)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        list = findViewById(R.id.addonList)
        empty = findViewById(R.id.emptyText)
        findViewById<Button>(R.id.btnImport).setOnClickListener { importLauncher.launch("*/*") }

        val runtime = RoxyRuntime.get(this)
        val controller = runtime.getWebExtensionController()
        try {
            controller.setPromptDelegate(object : WebExtensionController.PromptDelegate {
                override fun onInstallPromptRequest(
                    extension: WebExtension,
                    permissions: Array<String>,
                    origins: Array<String>,
                    dataCollectionPermissions: Array<String>
                ): GeckoResult<WebExtension.PermissionPromptResponse> =
                    GeckoResult.fromValue(WebExtension.PermissionPromptResponse(true, true, false))
            })
        } catch (_: Throwable) { }

        RoxyRuntime.ensureBuiltIns(runtime)
        loadAddons()
    }

    private fun loadAddons() {
        RoxyRuntime.get(this).getWebExtensionController()
            .list()
            .accept(
                { extensions -> runOnUiThread { render(extensions.orEmpty()) } },
                { error -> runOnUiThread { toast(error?.message ?: "Failed to list add-ons") } }
            )
    }

    private fun importXpi(uri: Uri) {
        try {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes == null) { toast(getString(R.string.import_failed)); return }
            val file = java.io.File(cacheDir, "imported-addon.xpi")
            file.writeBytes(bytes)
            val fileUri = Uri.fromFile(file).toString()
            RoxyRuntime.get(this).getWebExtensionController()
                .install(fileUri, WebExtensionController.INSTALLATION_METHOD_FROM_FILE)
                .accept(
                    { runOnUiThread { toast(getString(R.string.imported)); loadAddons() } },
                    { _ -> runOnUiThread { toast(getString(R.string.import_failed)) } }
                )
        } catch (_: Exception) {
            toast(getString(R.string.import_failed))
        }
    }

    private fun render(extensions: List<WebExtension>) {
        list.removeAllViews()
        empty.visibility = if (extensions.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
        extensions.forEach { ext ->
            val enabled = ext.metaData?.enabled ?: false
            val name = ext.metaData?.name ?: ext.id
            val version = ext.metaData?.version ?: ""
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 10 }
                setPadding(12, 12, 12, 12)
                background = GradientDrawableCompat.surface(this@AddonsActivity)
            }
            val title = TextView(this).apply {
                text = "$name  $version"
                textSize = 16f
                setTextColor(resources.getColor(R.color.roxy_text, theme))
            }
            val state = TextView(this).apply {
                text = getString(R.string.addon_state, enabled.toString())
                textSize = 13f
                setTextColor(resources.getColor(R.color.roxy_text_secondary, theme))
            }
            val actions = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END
            }
            val toggle = Button(this).apply {
                text = getString(if (enabled) R.string.disable else R.string.enable)
                setOnClickListener {
                    val controller = RoxyRuntime.get(this@AddonsActivity).getWebExtensionController()
                    val source = WebExtensionController.EnableSource.USER
                    val result = if (enabled) controller.disable(ext, source) else controller.enable(ext, source)
                    result.accept({ runOnUiThread { loadAddons() } }, { e -> runOnUiThread { toast(e?.message ?: "Error") } })
                }
            }
            val remove = Button(this).apply {
                text = getString(R.string.uninstall)
                setOnClickListener {
                    RoxyRuntime.get(this@AddonsActivity).getWebExtensionController()
                        .uninstall(ext)
                        .accept({ runOnUiThread { loadAddons() } }, { e -> runOnUiThread { toast(e?.message ?: "Error") } })
                }
            }
            actions.addView(toggle)
            actions.addView(remove)
            card.addView(title)
            card.addView(state)
            card.addView(actions)
            list.addView(card)
        }
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    private object GradientDrawableCompat {
        fun surface(context: Context): android.graphics.drawable.Drawable =
            android.graphics.drawable.GradientDrawable().apply {
                setColor(context.resources.getColor(R.color.roxy_surface, context.theme))
                cornerRadius = 14f
            }
    }

    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean {
        if (item.itemId == android.R.id.home) { finish(); return true }
        return super.onOptionsItemSelected(item)
    }
}
