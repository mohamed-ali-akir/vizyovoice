package dev.vizyovoice.hub

import android.app.Application
import dev.vizyovoice.hub.di.hubModule
import dev.vizyovoice.hub.service.AwbmsWhitelist
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class VizyoHubApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Must run before any startForegroundService on Allwinner ROMs (boot receiver and activity alike).
        AwbmsWhitelist.add(packageName)
        startKoin {
            androidContext(this@VizyoHubApp)
            modules(hubModule(BuildConfig.HUB_VERSION))
        }
    }
}
