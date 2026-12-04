package dev.vizyovoice.hub.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import dev.vizyovoice.adapters.http.VizyoHttpServer
import dev.vizyovoice.adapters.ollama.OllamaInterpreter
import dev.vizyovoice.contracts.Api
import dev.vizyovoice.hub.R
import dev.vizyovoice.hub.ui.LocalAddress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/** Foreground service hosting the local HTTP server; survives the UI and restarts after boot. */
class HubService : Service() {
    private val server: VizyoHttpServer by inject()
    private val scope: CoroutineScope by inject()
    private val mdns: MdnsAdvertiser by inject()
    private val ollama: OllamaInterpreter by inject()

    override fun onCreate() {
        super.onCreate()
        startInForeground()
        scope.launch {
            runCatching { server.start() }
                .onSuccess {
                    Log.i(TAG, "HTTP server listening on port ${Api.DEFAULT_PORT}")
                    mdns.start()
                }.onFailure { Log.e(TAG, "HTTP server failed to start", it) }
        }
        // Load the model now: its first load takes seconds, far above the 2.5 s interpretation budget.
        scope.launch { Log.i(TAG, "Ollama warm-up: ${ollama.warmUp()}") }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int = START_STICKY

    override fun onDestroy() {
        mdns.stop()
        server.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startInForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW),
        )
        val address = "${LocalAddress.ipv4() ?: "?"}:${Api.DEFAULT_PORT}"
        val notification =
            Notification
                .Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(getString(R.string.notification_title))
                .setContentText(getString(R.string.notification_text, address))
                .setOngoing(true)
                .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val TAG = "VizyoHub"
        private const val CHANNEL = "hub"
        private const val NOTIFICATION_ID = 1

        fun start(context: Context) {
            context.startForegroundService(Intent(context, HubService::class.java))
        }
    }
}
