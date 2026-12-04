package dev.vizyovoice.hub

import android.app.Application
import dev.vizyovoice.hub.di.hubModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class VizyoHubApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@VizyoHubApp)
            modules(hubModule(BuildConfig.HUB_VERSION))
        }
    }
}
