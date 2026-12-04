package dev.vizyovoice.adapters.http

import dev.vizyovoice.domain.port.inbound.ExecuteCommand
import dev.vizyovoice.domain.port.inbound.GetStatus
import dev.vizyovoice.domain.port.inbound.HandleUtterance
import dev.vizyovoice.domain.port.inbound.ManageMacros
import dev.vizyovoice.domain.port.inbound.ObserveFeedback
import dev.vizyovoice.domain.port.inbound.PairDevice
import io.ktor.server.routing.Route

/** Inbound use cases the HTTP adapter drives. Pairing is exposed when [pairDevice] is set. */
class HttpDependencies(
    val handleUtterance: HandleUtterance,
    val executeCommand: ExecuteCommand,
    val manageMacros: ManageMacros,
    val getStatus: GetStatus,
    val observeFeedback: ObserveFeedback,
    /** When set, `POST /v1/pair` is exposed (public route: no bearer token yet). */
    val pairDevice: PairDevice? = null,
    val extraPublicRoutes: Route.() -> Unit = {},
)
