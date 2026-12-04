package dev.vizyovoice.hub

import android.content.Context
import dev.vizyovoice.hub.di.hubModule
import io.ktor.client.engine.HttpClientEngine
import org.junit.jupiter.api.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.test.verify.verify

class HubModuleTest {
    /**
     * Every constructor-injected service finds its dependencies in the composition root. Extra types are the
     * values passed by hand in factory lambdas (Android context, Ollama engine/config, timeouts, version).
     */
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun `composition root is complete`() {
        hubModule("test").verify(
            extraTypes =
                listOf(
                    Context::class,
                    HttpClientEngine::class,
                    Function1::class,
                    Function2::class,
                    java.io.File::class,
                    Long::class,
                    String::class,
                ),
        )
    }
}
