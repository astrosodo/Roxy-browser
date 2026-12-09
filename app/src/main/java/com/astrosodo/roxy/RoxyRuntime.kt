package com.astrosodo.roxy

import android.content.Context
import android.util.Log
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

object RoxyRuntime {
    private var instance: GeckoRuntime? = null

    @Synchronized
    fun get(context: Context): GeckoRuntime {
        instance?.let { return it }

        val blocking = ContentBlocking.Settings.Builder()
            .enhancedTrackingProtectionLevel(
                if (RoxyPrefs.trackingProtection) ContentBlocking.EtpLevel.STRICT
                else ContentBlocking.EtpLevel.NONE
            )
            .enhancedTrackingProtectionCategory(
                if (RoxyPrefs.trackingProtection) ContentBlocking.EtpCategory.STRICT
                else ContentBlocking.EtpCategory.STANDARD
            )
            .cookieBehavior(
                if (RoxyPrefs.blockThirdPartyCookies)
                    ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
                else ContentBlocking.CookieBehavior.ACCEPT_ALL
            )
            .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
            .build()

        val settings = GeckoRuntimeSettings.Builder()
            .javaScriptEnabled(RoxyPrefs.javascript)
            .contentBlocking(blocking)
            .allowInsecureConnections(
                if (RoxyPrefs.httpsOnly) GeckoRuntimeSettings.HTTPS_ONLY
                else GeckoRuntimeSettings.ALLOW_ALL
            )
            .globalPrivacyControlEnabled(true)
            .fontSizeFactor(RoxyPrefs.textSize / 100f)
            .build()

        val runtime = GeckoRuntime.create(context.applicationContext, settings)
        instance = runtime
        ensureBuiltIns(runtime)
        return runtime
    }

    fun ensureBuiltIns(runtime: GeckoRuntime) {
        runtime.getWebExtensionController()
            .ensureBuiltIn(
                "resource://android/assets/extensions/roxy-shield/",
                "roxy-shield@astrosodo"
            )
            .accept(
                { Log.i("Roxy", "Built-in add-on ready: ${it?.id}") },
                { e -> Log.w("Roxy", "Built-in add-on failed", e) }
            )
    }
}
