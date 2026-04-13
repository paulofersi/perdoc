package com.paulofersi.perdoc

import android.app.Application
import com.google.firebase.crashlytics.FirebaseCrashlytics

class PerdocApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        PerdocNotificationHelper.createDefaultChannel(this)
        val crashlytics = FirebaseCrashlytics.getInstance()
        crashlytics.isCrashlyticsCollectionEnabled = true
        crashlytics.log("PerdocApplication onCreate")
    }
}
