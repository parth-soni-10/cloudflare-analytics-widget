package dev.parthsoni.cfwidget

import android.app.Application
import dev.parthsoni.cfwidget.data.RefreshScheduler

class CloudflareApp : Application() {
    override fun onCreate() {
        super.onCreate()
        RefreshScheduler.ensurePeriodic(this)
    }
}
