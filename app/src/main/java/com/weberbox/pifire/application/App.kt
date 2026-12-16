package com.weberbox.pifire.application

import android.app.Application
import android.content.Context
import android.os.StrictMode
import android.os.StrictMode.ThreadPolicy
import android.os.StrictMode.VmPolicy
import com.weberbox.pifire.BuildConfig
import com.weberbox.pifire.core.constants.AppConfig
import com.weberbox.pifire.core.data.crypto.LostKeyCleanup
import com.weberbox.pifire.core.data.pref.Pref
import com.weberbox.pifire.core.data.pref.Prefs
import com.weberbox.pifire.core.log.DebugLogTree
import com.weberbox.pifire.core.log.SentryIO
import com.weberbox.pifire.core.notification.StreamAlertNotifier
import com.weberbox.pifire.core.notification.createAlertChannels
import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class App : Application() {
    @Inject
    lateinit var prefs: Prefs

    @Inject
    lateinit var sentryIO: SentryIO

    @Inject
    lateinit var streamAlertNotifier: StreamAlertNotifier

    @Inject
    lateinit var lostKeyCleanup: LostKeyCleanup

    override fun onCreate() {
        super.onCreate()
        app = this

        // Before Sentry or anything else reads encrypted data
        lostKeyCleanup.run()

        if (!AppConfig.DEBUG) {
            sentryIO.init()
        } else {
            Timber.plant(DebugLogTree("PiFireTag"))
            if (prefs.get(Pref.sentryDebugEnabled)) {
                sentryIO.init()
            }
        }

        Timber.d("Startup - Application Start")

        // Before any push can arrive: relay alerts post to these channels, OneSignal's name them.
        createAlertChannels(this)
        streamAlertNotifier.start()
    }

    companion object {
        private lateinit var app: App

        fun getApp(): App = app

        fun getAppContext(): Context = app.applicationContext
    }

    @Suppress("unused")
    private fun strictMode() {
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                ThreadPolicy.Builder().detectAll().penaltyLog().build(),
            )
            StrictMode.setVmPolicy(VmPolicy.Builder().detectAll().penaltyLog().build())
        }
    }
}
