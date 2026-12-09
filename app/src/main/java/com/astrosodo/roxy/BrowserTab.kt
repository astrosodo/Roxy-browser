package com.astrosodo.roxy

import android.content.Context
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.WebResponse
import java.util.UUID

class BrowserTab(
    private val host: Host,
    val isPrivate: Boolean = false
) {
    interface Host {
        fun appName(): String
        fun context(): Context
        fun onTabChanged(tab: BrowserTab)
        fun onProgress(tab: BrowserTab, progress: Int)
        fun onDownload(response: WebResponse)
    }

    val id: String = UUID.randomUUID().toString()
    var title: String = host.appName()
    var url: String? = null
    var canGoBack: Boolean = false
    var canGoForward: Boolean = false

    val session: GeckoSession = GeckoSession(
        GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .useTrackingProtection(RoxyPrefs.trackingProtection)
            .allowJavascript(RoxyPrefs.javascript)
            .build()
    )

    init {
        session.setContentDelegate(object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                this@BrowserTab.title = title?.takeIf { it.isNotBlank() } ?: this@BrowserTab.title
                host.onTabChanged(this@BrowserTab)
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                host.onDownload(response)
            }
        })

        session.setNavigationDelegate(object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                this@BrowserTab.url = url
                if (!isPrivate && !url.isNullOrBlank() && !url.startsWith("about:")) {
                    HistoryStore.add("history", title, url)
                }
                host.onTabChanged(this@BrowserTab)
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                this@BrowserTab.canGoBack = canGoBack
                host.onTabChanged(this@BrowserTab)
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                this@BrowserTab.canGoForward = canGoForward
                host.onTabChanged(this@BrowserTab)
            }
        })

        session.setProgressDelegate(object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                host.onProgress(this@BrowserTab, 10)
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                host.onProgress(this@BrowserTab, 100)
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                host.onProgress(this@BrowserTab, progress)
            }
        })

        session.setContentBlockingDelegate(object : ContentBlocking.Delegate {
            override fun onContentBlocked(session: GeckoSession, event: ContentBlocking.BlockEvent) {
                // Blocked trackers are counted by Gecko; no data leaves the device.
            }
        })

        session.open(RoxyRuntime.get(host.context()))
    }

    fun load(url: String) {
        this.url = url
        session.loadUri(url)
        host.onTabChanged(this)
    }

    fun close() {
        session.close()
    }
}
