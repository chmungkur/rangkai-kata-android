package com.contoh.kumpulanpantun

import android.app.Application
import com.contoh.kumpulanpantun.preferences.AppPreferences

class PantunApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppPreferences(this).applySavedThemeMode()
    }
}
