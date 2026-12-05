package dev.vizyovoice.adapters.http

import dev.vizyovoice.domain.port.inbound.ExecuteCommand
import dev.vizyovoice.domain.port.inbound.GetStatus
import dev.vizyovoice.domain.port.inbound.HandleUtterance
import dev.vizyovoice.domain.port.inbound.ManageKidMode
import dev.vizyovoice.domain.port.inbound.ManageMacros
import dev.vizyovoice.domain.port.inbound.ManagePrayerAlerts
import dev.vizyovoice.domain.port.inbound.ManageRoutines
import dev.vizyovoice.domain.port.inbound.ObserveFeedback
import dev.vizyovoice.domain.port.inbound.PairDevice
import dev.vizyovoice.domain.port.inbound.ShowOnScreen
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
    val household: HouseholdServices = HouseholdServices(),
    val extraPublicRoutes: Route.() -> Unit = {},
)

/** Family features, each route exposed only when its use case is set. */
class HouseholdServices(
    /** `POST /v1/display/message` and `/v1/display/photo`. */
    val showOnScreen: ShowOnScreen? = null,
    /** `/v1/routines` (list, save, delete). */
    val manageRoutines: ManageRoutines? = null,
    /** `/v1/prayer-alerts` (read, save). */
    val managePrayerAlerts: ManagePrayerAlerts? = null,
    /** `/v1/kid-mode` (read, save). */
    val manageKidMode: ManageKidMode? = null,
)
