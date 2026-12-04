package dev.vizyovoice.adapters.http

import dev.vizyovoice.domain.port.inbound.ExecuteCommand
import dev.vizyovoice.domain.port.inbound.GetStatus
import dev.vizyovoice.domain.port.inbound.HandleUtterance
import dev.vizyovoice.domain.port.inbound.ManageMacros
import dev.vizyovoice.domain.port.inbound.ObserveFeedback
import io.ktor.server.routing.Route

/** Inbound use cases the HTTP adapter drives. Pairing routes are added by [pairingRoutes]. */
class HttpDependencies(
    val handleUtterance: HandleUtterance,
    val executeCommand: ExecuteCommand,
    val manageMacros: ManageMacros,
    val getStatus: GetStatus,
    val observeFeedback: ObserveFeedback,
    val extraPublicRoutes: Route.() -> Unit = {},
)
