package dev.vizyovoice.adapters.http

import dev.vizyovoice.contracts.Api
import dev.vizyovoice.contracts.CommandRequest
import dev.vizyovoice.contracts.DisplayMessageRequest
import dev.vizyovoice.contracts.ErrorDto
import dev.vizyovoice.contracts.FeedbackDto
import dev.vizyovoice.contracts.KidModeDto
import dev.vizyovoice.contracts.MacroDto
import dev.vizyovoice.contracts.PairRequest
import dev.vizyovoice.contracts.PairResponse
import dev.vizyovoice.contracts.PrayerAlertsDto
import dev.vizyovoice.contracts.RoutineDto
import dev.vizyovoice.contracts.UtteranceRequest
import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Feedback
import dev.vizyovoice.domain.model.Limits
import dev.vizyovoice.domain.port.inbound.ManageKidMode
import dev.vizyovoice.domain.port.inbound.ManagePrayerAlerts
import dev.vizyovoice.domain.port.inbound.ManageRoutines
import dev.vizyovoice.domain.port.inbound.PairDevice
import dev.vizyovoice.domain.port.inbound.ShowOnScreen
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.ContentTransformationException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.contentType
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.request.receive
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.RouteSelector
import io.ktor.server.routing.RouteSelectorEvaluation
import io.ktor.server.routing.RoutingResolveContext
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.webSocket
import io.ktor.utils.io.readRemaining
import io.ktor.websocket.Frame
import kotlinx.io.readByteArray
import kotlinx.serialization.SerializationException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

private val BAD_REQUEST = ErrorDto("bad_request", "Requête invalide.")
private val NOT_AN_IMAGE = ErrorDto("unsupported_media_type", "Seules les photos (JPEG, PNG, WebP) peuvent être envoyées.")
private val INTERNAL_ERROR = ErrorDto("internal_error", "Erreur interne du projecteur.")

fun Application.vizyoModule(
    deps: HttpDependencies,
    security: HttpSecurity = HttpSecurity.NONE,
) {
    install(ContentNegotiation) { json(Api.json) }
    install(WebSockets) {
        pingPeriod = PING_SECONDS.seconds
        // Clients never need to send large frames: cap what a frame may make the hub buffer.
        maxFrameSize = MAX_FRAME_BYTES
    }
    install(StatusPages) {
        exception<BadRequestException> { call, _ -> call.respond(HttpStatusCode.BadRequest, BAD_REQUEST) }
        exception<ContentTransformationException> { call, _ -> call.respond(HttpStatusCode.BadRequest, BAD_REQUEST) }
        exception<SerializationException> { call, _ -> call.respond(HttpStatusCode.BadRequest, BAD_REQUEST) }
        // Anything else is our bug, not the client's: 500, logged with the method and path only (never headers,
        // which carry the bearer token), and no detail in the body.
        exception<Throwable> { call, cause ->
            // A cancelled call (client gone, server stopping) is not an error: let Ktor finish it.
            if (cause is CancellationException) throw cause
            call.application.log.error("Unhandled error on ${call.request.httpMethod.value} ${call.request.path()}", cause)
            call.respond(HttpStatusCode.InternalServerError, INTERNAL_ERROR)
        }
    }
    // Public guards (network, rate limit) run on every call, unknown paths included, before routing:
    // a public client gets 403, never a 404 that would reveal which routes exist.
    install(
        createApplicationPlugin("PublicGuards") {
            onCall { call -> runGuards(call, security.publicGuards) }
        },
    )
    routing {
        deps.pairDevice?.let { pairingRoute(it) }
        deps.extraPublicRoutes(this)
        guarded("ProtectedGuards", security.protectedGuards) {
            protectedRoutes(deps)
            deps.household.showOnScreen?.let { displayRoutes(it) }
            deps.household.manageRoutines?.let { routineRoutes(it) }
            deps.household.managePrayerAlerts?.let { prayerAlertRoutes(it) }
            deps.household.manageKidMode?.let { kidModeRoutes(it) }
        }
    }
}

private fun Route.pairingRoute(pairing: PairDevice) {
    post(Api.PAIR) {
        val request = call.receive<PairRequest>()
        when (val result = pairing.pair(request.pin, request.deviceName)) {
            is Outcome.Success -> {
                call.respond(PairResponse(result.value))
            }

            is Outcome.Failure -> {
                val status =
                    when (result.error) {
                        DomainError.InvalidPin -> HttpStatusCode.Unauthorized
                        DomainError.StorageUnavailable -> HttpStatusCode.ServiceUnavailable
                        else -> HttpStatusCode.Conflict
                    }
                call.respond(status, ErrorDto(result.error.code(), result.error.message))
            }
        }
    }
}

private fun Route.protectedRoutes(deps: HttpDependencies) {
    post(Api.UTTERANCES) {
        val request = call.receive<UtteranceRequest>()
        call.respond(deps.handleUtterance(request.text).toDto())
    }
    post(Api.COMMANDS) {
        val request = call.receive<CommandRequest>()
        val feedback: FeedbackDto = deps.executeCommand(request.command.toDomain()).toDto()
        call.respond(if (feedback.success) HttpStatusCode.OK else HttpStatusCode.UnprocessableEntity, feedback)
    }
    get(Api.STATUS) {
        call.respond(deps.getStatus().toDto())
    }
    get(Api.MACROS) {
        call.respond(deps.manageMacros.list().map { it.toDto() })
    }
    post(Api.MACROS) {
        val macro = call.receive<MacroDto>().toDomain()
        when (val saved = deps.manageMacros.save(macro)) {
            is Outcome.Success -> {
                call.respond(HttpStatusCode.Created, saved.value.toDto())
            }

            is Outcome.Failure -> {
                call.respond(HttpStatusCode.UnprocessableEntity, ErrorDto(saved.error.code(), saved.error.message))
            }
        }
    }
    delete("${Api.MACROS}/{name}") {
        val name = call.parameters["name"].orEmpty()
        when (val deleted = deps.manageMacros.delete(name)) {
            is Outcome.Success -> call.respond(HttpStatusCode.NoContent)
            is Outcome.Failure -> call.respond(HttpStatusCode.NotFound, ErrorDto(deleted.error.code(), deleted.error.message))
        }
    }
    webSocket(Api.EVENTS) {
        deps.observeFeedback.feedback.collect { feedback ->
            send(Frame.Text(Api.json.encodeToString(FeedbackDto.serializer(), feedback.toDto())))
        }
    }
}

private fun Route.displayRoutes(screen: ShowOnScreen) {
    post(Api.DISPLAY_MESSAGE) {
        val request = call.receive<DisplayMessageRequest>()
        call.respondFeedback(screen.message(request.from, request.text))
    }
    post(Api.DISPLAY_PHOTO) {
        if (call.request.contentType().contentType != ContentType.Image.Any.contentType) {
            call.respond(HttpStatusCode.UnsupportedMediaType, NOT_AN_IMAGE)
            return@post
        }
        val from = call.request.queryParameters["from"].orEmpty()
        val caption = call.request.queryParameters["caption"]
        // Bounded read: a body sent without Content-Length (chunked) cannot fill the memory either. One byte more
        // than the limit is enough for the domain to answer "too large".
        val bytes = call.receiveChannel().readRemaining(Limits.MAX_PHOTO_BYTES.toLong() + 1).readByteArray()
        call.respondFeedback(screen.photo(from, caption, bytes))
    }
}

private fun Route.routineRoutes(routines: ManageRoutines) {
    get(Api.ROUTINES) {
        call.respond(routines.list().map { it.toDto() })
    }
    post(Api.ROUTINES) {
        val routine = call.receive<RoutineDto>().toDomain()
        when (val saved = routines.save(routine)) {
            is Outcome.Success -> call.respond(HttpStatusCode.Created, saved.value.toDto())
            is Outcome.Failure -> call.respond(HttpStatusCode.UnprocessableEntity, ErrorDto(saved.error.code(), saved.error.message))
        }
    }
    delete("${Api.ROUTINES}/{name}") {
        when (val deleted = routines.delete(call.parameters["name"].orEmpty())) {
            is Outcome.Success -> call.respond(HttpStatusCode.NoContent)
            is Outcome.Failure -> call.respond(HttpStatusCode.NotFound, ErrorDto(deleted.error.code(), deleted.error.message))
        }
    }
}

private fun Route.kidModeRoutes(kidMode: ManageKidMode) {
    get(Api.KID_MODE) {
        call.respond(kidMode.status().toDto())
    }
    put(Api.KID_MODE) {
        when (val saved = kidMode.save(call.receive<KidModeDto>().toDomain())) {
            is Outcome.Success -> {
                call.respond(saved.value.toDto())
            }

            is Outcome.Failure -> {
                val status =
                    if (saved.error ==
                        DomainError.StorageUnavailable
                    ) {
                        HttpStatusCode.ServiceUnavailable
                    } else {
                        HttpStatusCode.UnprocessableEntity
                    }
                call.respond(status, ErrorDto(saved.error.code(), saved.error.message))
            }
        }
    }
}

private fun Route.prayerAlertRoutes(alerts: ManagePrayerAlerts) {
    get(Api.PRAYER_ALERTS) {
        call.respond(alerts.alerts().toDto())
    }
    put(Api.PRAYER_ALERTS) {
        // Only the prayers sent change: the others keep their current mode (merged by the use case, under its lock).
        when (val saved = alerts.save(call.receive<PrayerAlertsDto>().toDomain())) {
            is Outcome.Success -> call.respond(saved.value.toDto())
            is Outcome.Failure -> call.respond(HttpStatusCode.ServiceUnavailable, ErrorDto(saved.error.code(), saved.error.message))
        }
    }
}

private suspend fun ApplicationCall.respondFeedback(feedback: Feedback) {
    val dto = feedback.toDto()
    respond(if (dto.success) HttpStatusCode.OK else HttpStatusCode.UnprocessableEntity, dto)
}

/** Adds a transparent child route (no path segment) whose routes all pass through [guards] first. */
private fun Route.guarded(
    name: String,
    guards: List<RequestGuard>,
    build: Route.() -> Unit,
): Route =
    createChild(GuardSelector(name)).apply {
        install(guardPlugin(name, guards))
        build()
    }

private class GuardSelector(
    private val name: String,
) : RouteSelector() {
    override suspend fun evaluate(
        context: RoutingResolveContext,
        segmentIndex: Int,
    ): RouteSelectorEvaluation = RouteSelectorEvaluation.Transparent

    override fun toString(): String = "(guard $name)"
}

private fun guardPlugin(
    name: String,
    guards: List<RequestGuard>,
) = createRouteScopedPlugin(name) {
    onCall { call -> runGuards(call, guards) }
}

/**
 * Runs [guards] in order; the first rejection answers the call. Ktor skips the route handler of an answered call
 * but still runs route-scoped plugin hooks, hence the early return.
 */
private suspend fun runGuards(
    call: ApplicationCall,
    guards: List<RequestGuard>,
) {
    if (call.response.isCommitted) return
    for (guard in guards) {
        val result = guard.check(call)
        if (result is GuardResult.Rejected) {
            call.respond(result.status, result.error)
            return
        }
    }
}

private const val PING_SECONDS = 15
private const val MAX_FRAME_BYTES = 64L * 1024
