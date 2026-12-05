package dev.vizyovoice.adapters.http

import dev.vizyovoice.contracts.Api
import dev.vizyovoice.contracts.AppDto
import dev.vizyovoice.contracts.CommandDto
import dev.vizyovoice.contracts.CommandRequest
import dev.vizyovoice.contracts.DisplayMessageRequest
import dev.vizyovoice.contracts.ErrorDto
import dev.vizyovoice.contracts.FeedbackDto
import dev.vizyovoice.contracts.KidModeDto
import dev.vizyovoice.contracts.MacroDto
import dev.vizyovoice.contracts.MediaActionDto
import dev.vizyovoice.contracts.PrayerAlertsDto
import dev.vizyovoice.contracts.RoutineDto
import dev.vizyovoice.contracts.StatusDto
import dev.vizyovoice.contracts.UtteranceRequest
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.Feedback
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.MediaAction
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.ktor.client.call.body
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import org.junit.jupiter.api.Test

class RoutesTest {
    private val fakes = FakeUseCases()

    private fun withApp(block: suspend io.ktor.server.testing.ApplicationTestBuilder.() -> Unit) =
        testApplication {
            application { vizyoModule(fakes.dependencies()) }
            block()
        }

    @Test
    fun `utterance is forwarded and feedback returned`() =
        withApp {
            val response =
                jsonClient().post(Api.UTTERANCES) {
                    contentType(ContentType.Application.Json)
                    setBody(UtteranceRequest("mets pause"))
                }
            response.status shouldBe HttpStatusCode.OK
            val feedback = response.body<FeedbackDto>()
            feedback.message shouldBe "Pause"
            feedback.executed shouldContainExactly listOf(CommandDto.Media(MediaActionDto.PAUSE))
            feedback.utterance shouldBe "mets pause"
            fakes.utterances shouldContainExactly listOf("mets pause")
        }

    @Test
    fun `malformed or incomplete bodies get 400 with a JSON error`() =
        withApp {
            val client = jsonClient()
            listOf("{not json", """{"txt":"pause"}""", """{"command":{"type":"teleport"}}""").forEach { body ->
                val route = if (body.contains("command")) Api.COMMANDS else Api.UTTERANCES
                val response =
                    client.post(route) {
                        contentType(ContentType.Application.Json)
                        setBody(body)
                    }
                response.status shouldBe HttpStatusCode.BadRequest
                response.body<ErrorDto>().code shouldBe "bad_request"
            }
        }

    @Test
    fun `direct command is mapped to the domain, invalid one gets 422`() =
        withApp {
            val client = jsonClient()
            val ok =
                client.post(Api.COMMANDS) {
                    contentType(ContentType.Application.Json)
                    setBody(CommandRequest(CommandDto.LaunchApp(AppDto.NETFLIX)))
                }
            ok.status shouldBe HttpStatusCode.OK
            val ko =
                client.post(Api.COMMANDS) {
                    contentType(ContentType.Application.Json)
                    setBody(CommandRequest(CommandDto.SetVolume(140)))
                }
            ko.status shouldBe HttpStatusCode.UnprocessableEntity
            ko.body<FeedbackDto>().errorCode shouldBe "volume_out_of_range"
            fakes.commands shouldContainExactly listOf(Command.LaunchApp(KnownApp.NETFLIX), Command.SetVolume(140))
        }

    @Test
    fun `status lists apps in a stable order`() =
        withApp {
            val status = jsonClient().get(Api.STATUS).body<StatusDto>()
            status shouldBe StatusDto("0.1.0", 42, listOf(AppDto.YOUTUBE, AppDto.NETFLIX), aiOnline = true)
        }

    @Test
    fun `macros can be created, listed and deleted`() =
        withApp {
            val client = jsonClient()
            val created =
                client.post(Api.MACROS) {
                    contentType(ContentType.Application.Json)
                    setBody(MacroDto("Mode Film", listOf(CommandDto.SetVolume(30), CommandDto.LaunchApp(AppDto.NETFLIX))))
                }
            created.status shouldBe HttpStatusCode.Created
            created.body<MacroDto>().name shouldBe "mode film"

            client.get(Api.MACROS).body<List<MacroDto>>().map { it.name } shouldContainExactly listOf("mode film")

            val invalid =
                client.post(Api.MACROS) {
                    contentType(ContentType.Application.Json)
                    setBody(MacroDto("vide", emptyList()))
                }
            invalid.status shouldBe HttpStatusCode.UnprocessableEntity
            invalid.body<ErrorDto>().code shouldBe "macro_size_invalid"

            // A step this projector cannot read (unknown app or type) is refused, not stored as something else.
            val unreadable =
                client.post(Api.MACROS) {
                    contentType(ContentType.Application.Json)
                    setBody("""{"name":"futur","commands":[{"type":"launch_app","app":"FUTURE_APP"}]}""")
                }
            unreadable.status shouldBe HttpStatusCode.BadRequest

            client.delete("${Api.MACROS}/mode%20film").status shouldBe HttpStatusCode.NoContent
            val missing = client.delete("${Api.MACROS}/mode%20film")
            missing.status shouldBe HttpStatusCode.NotFound
            missing.body<ErrorDto>().message shouldBe "La macro « mode film » n'existe pas."
        }

    @Test
    fun `events are pushed over the WebSocket`() =
        withApp {
            jsonClient().webSocket(Api.EVENTS) {
                // The server subscribes asynchronously: publish until the first frame arrives.
                val feedback = Feedback(true, "Volume 60 %", listOf(Command.SetVolume(60)))
                var frame: Frame? = null
                while (frame == null) {
                    fakes.events.emit(feedback)
                    frame = kotlinx.coroutines.withTimeoutOrNull(100) { incoming.receive() }
                }
                val dto = Api.json.decodeFromString(FeedbackDto.serializer(), (frame as Frame.Text).readText())
                dto.message shouldBe "Volume 60 %"
                dto.executed shouldContainExactly listOf(CommandDto.SetVolume(60))
            }
        }

    @Test
    fun `unknown route is 404`() =
        withApp {
            jsonClient().get("/v1/nope").status shouldBe HttpStatusCode.NotFound
        }

    @Test
    fun `a message and a photo go to the screen`() =
        withApp {
            val client = jsonClient()
            val message =
                client.post(Api.DISPLAY_MESSAGE) {
                    contentType(ContentType.Application.Json)
                    setBody(DisplayMessageRequest("Papa", "À table !"))
                }
            message.status shouldBe HttpStatusCode.OK
            message.body<FeedbackDto>().success shouldBe true
            val photo =
                client.post("${Api.DISPLAY_PHOTO}?from=Sarah&caption=La%20plage") {
                    contentType(ContentType.Image.PNG)
                    setBody(byteArrayOf(1, 2, 3))
                }
            photo.status shouldBe HttpStatusCode.OK
            fakes.shownOnScreen shouldBe listOf("message Papa: À table !", "photo Sarah: La plage (3 B)")
        }

    @Test
    fun `refused sends are 422, a non-image body is 415`() =
        withApp {
            val client = jsonClient()
            val blank =
                client.post(Api.DISPLAY_MESSAGE) {
                    contentType(ContentType.Application.Json)
                    setBody(DisplayMessageRequest("Papa", " "))
                }
            blank.status shouldBe HttpStatusCode.UnprocessableEntity
            blank.body<FeedbackDto>().errorCode shouldBe "message_blank"
            val text =
                client.post("${Api.DISPLAY_PHOTO}?from=Papa") {
                    contentType(ContentType.Text.Plain)
                    setBody("hello")
                }
            text.status shouldBe HttpStatusCode.UnsupportedMediaType
            text.body<ErrorDto>().code shouldBe "unsupported_media_type"
            fakes.shownOnScreen shouldBe emptyList()
        }

    @Test
    fun `prayer alerts list every prayer, a partial change keeps the others, a bad value is a 400`() =
        withApp {
            val client = jsonClient()
            val initial = client.get(Api.PRAYER_ALERTS).body<PrayerAlertsDto>().modes
            initial["FAJR"] shouldBe "DISCREET"
            initial["SHURUQ"] shouldBe "OFF"
            initial["ASR"] shouldBe "FULL"
            initial.size shouldBe 6
            val changed =
                client.put(Api.PRAYER_ALERTS) {
                    contentType(ContentType.Application.Json)
                    setBody(PrayerAlertsDto(mapOf("FAJR" to "OFF")))
                }
            changed.status shouldBe HttpStatusCode.OK
            changed.body<PrayerAlertsDto>().modes shouldBe initial + ("FAJR" to "OFF")
            listOf(mapOf("FAJR" to "LOUD"), mapOf("NOON" to "FULL")).forEach { bad ->
                client
                    .put(Api.PRAYER_ALERTS) {
                        contentType(ContentType.Application.Json)
                        setBody(PrayerAlertsDto(bad))
                    }.status shouldBe HttpStatusCode.BadRequest
            }
            client.get(Api.PRAYER_ALERTS).body<PrayerAlertsDto>().modes["FAJR"] shouldBe "OFF"
        }

    @Test
    fun `kid mode is read with today's minutes, saved whole, and refused with 422 out of bounds`() =
        withApp {
            val client = jsonClient()
            client.get(Api.KID_MODE).body<KidModeDto>() shouldBe KidModeDto(false, 60, emptyList(), usedToday = 12)
            val wanted = KidModeDto(true, 45, listOf("Cuisine Ensemble"), usedToday = 999)
            val saved =
                client.put(Api.KID_MODE) {
                    contentType(ContentType.Application.Json)
                    setBody(wanted)
                }
            saved.status shouldBe HttpStatusCode.OK
            // The phone cannot change the minutes counted by the hub.
            saved.body<KidModeDto>() shouldBe wanted.copy(usedToday = 12)
            val tooLong =
                client.put(Api.KID_MODE) {
                    contentType(ContentType.Application.Json)
                    setBody(wanted.copy(dailyMinutes = 1000))
                }
            tooLong.status shouldBe HttpStatusCode.UnprocessableEntity
            tooLong.body<ErrorDto>().code shouldBe "kid_mode_invalid"
        }

    @Test
    fun `routines are listed, saved with their days, refused with 422, and deleted`() =
        withApp {
            val client = jsonClient()
            val friday =
                RoutineDto("mode film", 20 * 60 + 30, listOf(CommandDto.RunMacro("mode film")), days = listOf("FRIDAY", "SATURDAY"))
            val created =
                client.post(Api.ROUTINES) {
                    contentType(ContentType.Application.Json)
                    setBody(friday)
                }
            created.status shouldBe HttpStatusCode.Created
            created.body<RoutineDto>() shouldBe friday
            client.get(Api.ROUTINES).body<List<RoutineDto>>() shouldBe listOf(friday)

            val late =
                client.post(Api.ROUTINES) {
                    contentType(ContentType.Application.Json)
                    setBody(friday.copy(minuteOfDay = 2000))
                }
            late.status shouldBe HttpStatusCode.UnprocessableEntity
            late.body<ErrorDto>().code shouldBe "routine_time_invalid"
            val badDay =
                client.post(Api.ROUTINES) {
                    contentType(ContentType.Application.Json)
                    setBody(friday.copy(days = listOf("VENDREDI")))
                }
            badDay.status shouldBe HttpStatusCode.BadRequest

            client.delete("${Api.ROUTINES}/mode film").status shouldBe HttpStatusCode.NoContent
            client.delete("${Api.ROUTINES}/mode film").status shouldBe HttpStatusCode.NotFound
        }
}

class MappingTest {
    @Test
    fun `every command maps both ways`() {
        val all =
            listOf(
                Command.SetVolume(10),
                Command.AdjustVolume(-5),
                Command.LaunchApp(KnownApp.SMARTTUBE),
                Command.Search(KnownApp.YOUTUBE, "lofi"),
                Command.SleepTimer(30),
                Command.ShowMessage("Salut"),
                Command.RunMacro("mode film"),
            ) + MediaAction.entries.map { Command.Media(it) } + KnownApp.entries.map { Command.LaunchApp(it) }
        all.forEach { it.toDto().toDomain() shouldBe it }
    }

    @Test
    fun `error codes are snake_case class names`() {
        dev.vizyovoice.domain.error.DomainError
            .AppNotInstalled(KnownApp.KODI)
            .code() shouldBe "app_not_installed"
        dev.vizyovoice.domain.error.DomainError.InvalidPin
            .code() shouldBe "invalid_pin"
    }
}
