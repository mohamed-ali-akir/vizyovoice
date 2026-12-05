package dev.vizyovoice.hub.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.IBinder
import android.util.Log
import dev.vizyovoice.adapters.http.VizyoHttpServer
import dev.vizyovoice.adapters.mawaqit.MawaqitPrayerTimes
import dev.vizyovoice.adapters.ollama.OllamaInterpreter
import dev.vizyovoice.contracts.Api
import dev.vizyovoice.domain.service.DebugBridgeGuard
import dev.vizyovoice.domain.service.KidModeService
import dev.vizyovoice.domain.service.PrayerAlertService
import dev.vizyovoice.domain.service.RoutineScheduler
import dev.vizyovoice.hub.R
import dev.vizyovoice.hub.ui.LocalAddress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject
import java.time.Instant
import java.time.LocalDateTime

/** Foreground service hosting the local HTTP server; survives the UI and restarts after boot. */
class HubService : Service() {
    private val server: VizyoHttpServer by inject()
    private val scope: CoroutineScope by inject()
    private val mdns: MdnsAdvertiser by inject()
    private val ollama: OllamaInterpreter by inject()
    private val debugGuard: DebugBridgeGuard by inject()
    private val prayerTimes: MawaqitPrayerTimes by inject()
    private val routines: RoutineScheduler by inject()
    private val prayerAlerts: PrayerAlertService by inject()
    private val kidMode: KidModeService by inject()

    private var startJob: Job? = null
    private var tickJob: Job? = null
    private val network by lazy { getSystemService(ConnectivityManager::class.java) }
    private val networkCallback =
        object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                // Boot often starts the hub before the Wi-Fi: re-announce and refresh the displayed address.
                if (server.isRunning) mdns.start()
                startInForeground()
            }
        }

    override fun onCreate() {
        super.onCreate()
        startInForeground()
        startJob = scope.launch { startServer() }
        runCatching { network.registerDefaultNetworkCallback(networkCallback) }
            .onFailure { Log.w(TAG, "Network callback unavailable", it) }
        // Load the model now: its first load takes seconds, far above the 2.5 s interpretation budget.
        scope.launch { Log.i(TAG, "Ollama warm-up: ${ollama.warmUp()}") }
        // Read the mosque timetable now (cached for days): the first prayer question must not wait for the network.
        scope.launch { Log.i(TAG, "Mawaqit: ${prayerTimes.timetable()?.name ?: "unavailable"}") }
        tickJob = scope.launch { tickEveryMinute() }
    }

    /** Periodic duties: network ADB watch, prayer alerts, kid mode screen time, routines and reminders. */
    private suspend fun tickEveryMinute() {
        while (currentCoroutineContext().isActive) {
            runCatching { debugGuard.check() }
                .onSuccess { Log.d(TAG, "ADB guard: $it") }
                .onFailure { Log.w(TAG, "ADB guard failed", it) }
            runCatching { prayerAlerts.tick(Instant.now()) }
                .onSuccess { if (it.isNotEmpty()) Log.i(TAG, "Prayer alert: $it") }
                .onFailure { Log.w(TAG, "Prayer alert failed", it) }
            runCatching { kidMode.tick(Instant.now()) }
                .onSuccess { used -> used?.let { Log.d(TAG, "Kid mode: $it min today") } }
                .onFailure { Log.w(TAG, "Kid mode failed", it) }
            // Names only: a reminder's text may be private, it is never logged.
            runCatching { routines.tick(LocalDateTime.now()) }
                .onSuccess { if (it.isNotEmpty()) Log.i(TAG, "Routines run: ${it.size}") }
                .onFailure { Log.w(TAG, "Routines failed", it) }
            // Wake just after each minute starts, so a 18 h 30 reminder is said at 18:30:01, not up to a minute late.
            delay(TICK_MILLIS - System.currentTimeMillis() % TICK_MILLIS + TICK_OFFSET_MILLIS)
        }
    }

    /** Starts Ktor, retrying when the port is still held by a previous instance. */
    private suspend fun startServer() {
        repeat(START_ATTEMPTS) { attempt ->
            val started = runCatching { server.start() }.onFailure { Log.e(TAG, "HTTP server failed to start", it) }
            if (started.isSuccess) {
                if (!currentCoroutineContext().isActive) return server.stop()
                Log.i(TAG, "HTTP server listening on port ${Api.DEFAULT_PORT}")
                mdns.start()
                return
            }
            delay(RETRY_DELAY_MILLIS * (attempt + 1))
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int = START_STICKY

    override fun onDestroy() {
        startJob?.cancel()
        tickJob?.cancel()
        runCatching { network.unregisterNetworkCallback(networkCallback) }.onFailure { /* never registered */ }
        // Stopping Ktor can take seconds: never on the main thread, and never cancelled halfway.
        scope.launch {
            withContext(NonCancellable) {
                startJob?.join()
                mdns.stop()
                server.stop()
            }
        }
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
        private const val START_ATTEMPTS = 3
        private const val RETRY_DELAY_MILLIS = 2_000L
        private const val TICK_MILLIS = 60_000L
        private const val TICK_OFFSET_MILLIS = 1_000L

        fun start(context: Context) {
            context.startForegroundService(Intent(context, HubService::class.java))
        }
    }
}
