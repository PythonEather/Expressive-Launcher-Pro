package com.example.expressivelauncher

import android.app.Application
import com.example.expressivelauncher.data.AppRepository
import com.example.expressivelauncher.data.IconThemeManager
import com.example.expressivelauncher.data.effectiveIconTheme
import com.example.expressivelauncher.data.LayoutStore
import com.example.expressivelauncher.data.SettingsStore
import com.example.expressivelauncher.data.WidgetHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class LauncherApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val settings by lazy { SettingsStore(this) }
    val layout by lazy { LayoutStore(this, appScope) }
    val repo by lazy { AppRepository(this, appScope, IconThemeManager(this), settings.state.value.effectiveIconTheme) }
    val widgets by lazy { WidgetHolder(this) }

    override fun onCreate() {
        super.onCreate()
        com.example.expressivelauncher.data.Diagnostics.install(this)
        com.example.expressivelauncher.data.CrashLog.install(this)
        com.example.expressivelauncher.data.AppStyles.load(this)
        com.example.expressivelauncher.data.BadgeListenerService.ensureBound(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        com.example.expressivelauncher.ui.components.IconBitmaps.trim(level)
    }
}
