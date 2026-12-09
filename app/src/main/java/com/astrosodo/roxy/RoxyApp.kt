package com.astrosodo.roxy

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class RoxyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        RoxyPrefs.init(this)
        HistoryStore.init(this)
        when (RoxyPrefs.language) {
            "ar" -> AppCompatDelegate.setApplicationLocales(
                androidx.core.os.LocaleListCompat.forLanguageTag("ar")
            )
            "en" -> AppCompatDelegate.setApplicationLocales(
                androidx.core.os.LocaleListCompat.forLanguageTag("en")
            )
        }
        AppCompatDelegate.setDefaultNightMode(RoxyPrefs.darkMode)
    }
}
