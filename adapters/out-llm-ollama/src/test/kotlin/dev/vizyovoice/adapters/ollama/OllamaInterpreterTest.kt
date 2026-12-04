package dev.vizyovoice.adapters.ollama

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.port.outbound.Interpretation
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import java.io.IOException

class OllamaInterpreterTest {
    private val available = AvailableActions(setOf(KnownApp.YOUTUBE, KnownApp.NETFLIX), setOf("mode film"))
    private val requests = mutableListOf<String>()

    private fun interpreter(
        timeoutMillis: Long = 2_500,
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> io.ktor.client.request.HttpResponseData,
    ) = OllamaInterpreter(
        MockEngine { request ->
            requests += String(request.body.toByteArray())
            handler(request)
        },
        config = { OllamaConfig("http://pc:11434/", "qwen2.5:3b") },
        timeoutMillis = timeoutMillis,
    )

    private fun MockRequestHandleScope.json(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
    ) = respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    /** Shape of a real Ollama 0.x /api/chat answer with tool calls (stream=false). */
    private fun chatAnswer(toolCalls: String) =
        """
        {"model":"qwen2.5:3b","created_at":"2026-12-04T19:00:00Z",
         "message":{"role":"assistant","content":"","tool_calls":[$toolCalls]},
         "done_reason":"stop","done":true,"total_duration":812345678,"eval_count":42}
        """.trimIndent()

    @Test
    fun `tool calls become commands, in order`(): Unit =
        runBlocking {
            val result =
                interpreter { request ->
                    request.url.toString() shouldBe "http://pc:11434/api/chat"
                    json(
                        chatAnswer(
                            """{"function":{"name":"adjust_volume","arguments":{"delta":10}}},
                               {"function":{"name":"launch_app","arguments":{"app":"YOUTUBE"}}}""",
                        ),
                    )
                }.interpret("mets le son un peu plus fort et lance youtube", available)

            result shouldBe Interpretation.Understood(listOf(Command.AdjustVolume(10), Command.LaunchApp(KnownApp.YOUTUBE)))
        }

    @Test
    fun `request carries model, French system prompt, user text and one tool per command type`(): Unit =
        runBlocking {
            interpreter { json(chatAnswer("""{"function":{"name":"media","arguments":{"action":"PAUSE"}}}""")) }
                .interpret("pause", available)
            val body = Json.parseToJsonElement(requests.single()).jsonObject
            body["model"]!!.jsonPrimitive.content shouldBe "qwen2.5:3b"
            body["stream"]!!.jsonPrimitive.content shouldBe "false"
            body["think"]!!.jsonPrimitive.content shouldBe "false"
            val messages = body["messages"]!!.jsonArray
            messages[0].jsonObject["content"]!!.jsonPrimitive.content shouldContain "Tu pilotes un vidéoprojecteur"
            messages[0].jsonObject["content"]!!.jsonPrimitive.content shouldContain "YouTube, Netflix"
            messages[1].jsonObject["content"]!!.jsonPrimitive.content shouldBe "pause"
            val tools =
                (body["tools"] as JsonArray).map {
                    it.jsonObject["function"]!!
                        .jsonObject["name"]!!
                        .jsonPrimitive.content
                }
            tools shouldContainExactly
                listOf(
                    "set_volume",
                    "adjust_volume",
                    "launch_app",
                    "search",
                    "play_video",
                    "media",
                    "seek_to",
                    "seek_by",
                    "sleep_timer",
                    "show_message",
                    "run_macro",
                )
        }

    @Test
    fun `no installed app and no macro hides the matching tools`() {
        val names =
            OllamaTools.definitions(AvailableActions(emptySet(), emptySet())).map {
                it.jsonObject["function"]!!
                    .jsonObject["name"]!!
                    .jsonPrimitive.content
            }
        names shouldContainExactly listOf("set_volume", "adjust_volume", "media", "seek_to", "seek_by", "sleep_timer", "show_message")
    }

    @Test
    fun `play_video calls become direct playback, latest flag included`(): Unit =
        runBlocking {
            val result =
                interpreter {
                    json(
                        chatAnswer(
                            """{"function":{"name":"play_video","arguments":{"query":"MrBeast","latest":true}}},
                               {"function":{"name":"play_video","arguments":{"query":"chats","latest":"false"}}},
                               {"function":{"name":"play_video","arguments":{"query":"cuisine"}}}""",
                        ),
                    )
                }.interpret("…", available)

            result shouldBe
                Interpretation.Understood(
                    listOf(
                        Command.PlayVideo("MrBeast", latestFromChannel = true),
                        Command.PlayVideo("chats"),
                        Command.PlayVideo("cuisine"),
                    ),
                )
        }

    @Test
    fun `seek calls add up hours, minutes and seconds, back is negative`(): Unit =
        runBlocking {
            val result =
                interpreter {
                    json(
                        chatAnswer(
                            """{"function":{"name":"seek_to","arguments":{"hours":1,"minutes":20,"seconds":0}}},
                               {"function":{"name":"seek_to","arguments":{"minutes":"10"}}},
                               {"function":{"name":"seek_by","arguments":{"direction":"FORWARD","minutes":2,"seconds":0}}},
                               {"function":{"name":"seek_by","arguments":{"direction":"back","minutes":0,"seconds":30}}}""",
                        ),
                    )
                }.interpret("…", available)

            result shouldBe
                Interpretation.Understood(
                    listOf(Command.SeekTo(4800), Command.SeekTo(600), Command.SeekBy(120), Command.SeekBy(-30)),
                )
        }

    @Test
    fun `unusable seek arguments fall back to the rules`(): Unit =
        runBlocking {
            for (args in listOf("{}", """{"direction":"UP","seconds":5}""", """{"hours":9999999}""")) {
                val result =
                    interpreter {
                        json(chatAnswer("""{"function":{"name":"seek_${if ("direction" in args) "by" else "to"}","arguments":$args}}"""))
                    }.interpret("…", available)
                (result is Interpretation.Unavailable) shouldBe true
            }
        }

    @Test
    fun `no play_video tool without YouTube`(): Unit =
        runBlocking {
            interpreter { json(chatAnswer("")) }.interpret("mets une vidéo", AvailableActions(setOf(KnownApp.NETFLIX), emptySet()))

            requests.last() shouldNotContain "play_video"
        }

    @Test
    fun `string-encoded arguments and numbers as strings are accepted`(): Unit =
        runBlocking {
            interpreter {
                json(
                    chatAnswer(
                        """{"function":{"name":"set_volume","arguments":"{\"level\":\"40 %\"}"}},
                           {"function":{"name":"search","arguments":{"query":"lofi"}}},
                           {"function":{"name":"media","arguments":{"action":"seek_back"}}},
                           {"function":{"name":"sleep_timer","arguments":{"minutes":30}}},
                           {"function":{"name":"show_message","arguments":{"text":"Bonne nuit"}}},
                           {"function":{"name":"run_macro","arguments":{"name":"mode film"}}},
                           {"function":{"name":"launch_app","arguments":{"app":"smart tube"}}}""",
                    ),
                )
            }.interpret("x", available) shouldBe
                Interpretation.Understood(
                    listOf(
                        Command.SetVolume(40),
                        Command.Search(KnownApp.YOUTUBE, "lofi"),
                        Command.Media(MediaAction.SEEK_BACK),
                        Command.SleepTimer(30),
                        Command.ShowMessage("Bonne nuit"),
                        Command.RunMacro("mode film"),
                        Command.LaunchApp(KnownApp.SMARTTUBE),
                    ),
                )
        }

    @Test
    fun `no tool call means off-topic`(): Unit =
        runBlocking {
            interpreter {
                json("""{"message":{"role":"assistant","content":"Il est 20 h."},"done":true}""")
            }.interpret("quelle heure est-il", available) shouldBe Interpretation.NotUnderstood()
            interpreter { json(chatAnswer("")) }.interpret("bonjour", available) shouldBe Interpretation.NotUnderstood()
        }

    @Test
    fun `unknown tool or bad arguments fall back`(): Unit =
        runBlocking {
            interpreter { json(chatAnswer("""{"function":{"name":"reboot","arguments":{}}}""")) }
                .interpret("redémarre", available)
                .shouldBeInstanceOf<Interpretation.Unavailable>()
            interpreter { json(chatAnswer("""{"function":{"name":"set_volume","arguments":{"level":"fort"}}}""")) }
                .interpret("fort", available)
                .shouldBeInstanceOf<Interpretation.Unavailable>()
            interpreter { json(chatAnswer("""{"nofunction":true}""")) }
                .interpret("x", available)
                .shouldBeInstanceOf<Interpretation.Unavailable>()
        }

    @Test
    fun `invalid JSON falls back`(): Unit =
        runBlocking {
            interpreter { json("{\"message\": oops") }.interpret("pause", available) shouldBe Interpretation.Unavailable("invalid json")
        }

    @Test
    fun `http error falls back`(): Unit =
        runBlocking {
            interpreter { json("""{"error":"model 'qwen2.5:3b' not found"}""", HttpStatusCode.NotFound) }
                .interpret("pause", available) shouldBe Interpretation.Unavailable("http 404")
        }

    @Test
    fun `slow model times out and falls back`(): Unit =
        runBlocking {
            val started = System.nanoTime()
            interpreter(timeoutMillis = 200) {
                delay(5_000)
                json(chatAnswer(""))
            }.interpret("pause", available) shouldBe Interpretation.Unavailable("timeout")
            ((System.nanoTime() - started) / 1_000_000 < 2_000) shouldBe true
        }

    @Test
    fun `network error falls back`(): Unit =
        runBlocking {
            interpreter { throw IOException("connection refused") }
                .interpret("pause", available) shouldBe Interpretation.Unavailable("network: IOException")
        }

    @Test
    fun `online probe uses the tags endpoint`(): Unit =
        runBlocking {
            interpreter { request ->
                request.url.encodedPath shouldBe "/api/tags"
                json("""{"models":[]}""")
            }.isOnline() shouldBe true
            interpreter { throw IOException("down") }.isOnline() shouldBe false
            interpreter { json("{}", HttpStatusCode.InternalServerError) }.isOnline() shouldBe false
        }

    @Test
    fun `warm-up loads the configured model with keep-alive`(): Unit =
        runBlocking {
            interpreter { request ->
                request.url.encodedPath shouldBe "/api/generate"
                json("""{"model":"qwen2.5:3b","done":true}""")
            }.warmUp() shouldBe true
            requests.last() shouldContain "\"keep_alive\":\"30m\""
            requests.last() shouldContain "\"model\":\"qwen2.5:3b\""
            interpreter { throw IOException("down") }.warmUp() shouldBe false
        }

    @Test
    fun `system prompt lists apps and macros`() {
        OllamaInterpreter.systemPrompt(AvailableActions(emptySet(), emptySet())) shouldContain
            "Applications installées : aucune. Macros : aucune."
    }

    @Test
    fun `malformed url never throws`(): Unit =
        runBlocking {
            // "IP:port" without scheme, as a user may type it in the settings screen.
            val broken =
                OllamaInterpreter(
                    MockEngine { error("must not be reached") },
                    config = { OllamaConfig("192.168.1.43:11434", "qwen3.5:4b") },
                )
            broken.warmUp() shouldBe false
            broken.isOnline() shouldBe false
            broken.interpret("pause", available).shouldBeInstanceOf<Interpretation.Unavailable>()
        }

    @Test
    fun `unexpected engine failure is reported as unavailable`(): Unit =
        runBlocking {
            val failing = interpreter { error("engine bug") }
            failing.warmUp() shouldBe false
            failing.isOnline() shouldBe false
            failing.interpret("pause", available).shouldBeInstanceOf<Interpretation.Unavailable>()
        }
}
