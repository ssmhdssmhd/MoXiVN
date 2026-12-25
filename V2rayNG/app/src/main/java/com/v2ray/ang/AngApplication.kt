package com.v2ray.ang

import android.app.Application
import android.content.Context
import androidx.work.Configuration
import androidx.work.WorkManager
import com.v2ray.ang.AppConfig.ANG_PACKAGE
import com.v2ray.ang.handler.AppLocaleManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.handler.SubscriptionUpdater
import com.v2ray.ang.ui.mobile.compose.Layout2State
import com.v2ray.ang.ui.mobile.compose.ThemeManager
import com.v2ray.ang.util.LogUtil

class AngApplication : Application() {
    companion object {
        lateinit var application: AngApplication
    }

    /**
     * Attaches the base context to the application.
     * @param base The base context.
     */
    override fun attachBaseContext(base: Context?) {
        // AppCompat reads the system locale from this context on Android 12 and earlier.
        super.attachBaseContext(base)
        application = this
    }

    private val workManagerConfiguration: Configuration = Configuration.Builder()
        .setDefaultProcessName("${ANG_PACKAGE}:bg")
        .build()

    /**
     * Initializes the application.
     */
    override fun onCreate() {
        super.onCreate()

        MmkvManager.initialize(this)

        AppLocaleManager.initialize(this)

        // Initialize WorkManager with the custom configuration
        WorkManager.initialize(this, workManagerConfiguration)

        // Ensure critical preference defaults are present in MMKV early
        SettingsManager.initApp(this)

        // Load the selected UI layout once, so every screen follows it from the first frame.
        Layout2State.init(
            MmkvManager.decodeSettingsString(AppConfig.PREF_LIST_LAYOUT, AppConfig.LAYOUT_STYLE_GLASS)
                ?: AppConfig.LAYOUT_STYLE_GLASS
        )

        // Drop periodic subscription workers left by earlier versions unless the user re-enables
        // background updates; they wake the device and re-download every subscription on a timer.
        if (MmkvManager.decodeSettingsBool(AppConfig.PREF_BACKGROUND_SUB_UPDATE, false) != true) {
            runCatching { SubscriptionUpdater.cancelAll(this) }
                .onFailure { LogUtil.e(AppConfig.TAG, "Failed to cancel stale subscription work", it) }
        }

        // Initialize theme state from MMKV
        ThemeManager.refresh()
    }
}
