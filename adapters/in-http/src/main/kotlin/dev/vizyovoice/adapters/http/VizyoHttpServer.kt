package dev.vizyovoice.adapters.http

import dev.vizyovoice.contracts.Api
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer

/** Local HTTP + WebSocket server hosted by the projector's foreground service. */
class VizyoHttpServer(
    private val deps: HttpDependencies,
    private val security: HttpSecurity = HttpSecurity.NONE,
    private val port: Int = Api.DEFAULT_PORT,
) {
    private var server: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null

    @Synchronized
    fun start() {
        if (server != null) return
        val created = embeddedServer(CIO, port = port, host = "0.0.0.0") { vizyoModule(deps, security) }
        try {
            created.start(wait = false)
        } catch (
            // Rethrown as is: only the cleanup depends on the failure, whatever its type.
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            // Port busy or bind refused: release the engine so a later start() can retry cleanly.
            runCatching { created.stop(0, 0) }.onFailure { /* engine never bound */ }
            throw e
        }
        server = created
    }

    @Synchronized
    fun stop() {
        server?.stop(gracePeriodMillis = GRACE_MILLIS, timeoutMillis = TIMEOUT_MILLIS)
        server = null
    }

    val isRunning: Boolean
        @Synchronized get() = server != null

    private companion object {
        const val GRACE_MILLIS = 500L
        const val TIMEOUT_MILLIS = 2_000L
    }
}
