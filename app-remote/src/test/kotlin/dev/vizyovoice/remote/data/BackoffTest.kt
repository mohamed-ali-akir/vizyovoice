package dev.vizyovoice.remote.data

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class BackoffTest {
    @Test
    fun `doubles from one second and caps at thirty`() {
        (0..7).map(Backoff::delayFor) shouldBe listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 30_000L, 30_000L)
    }

    @Test
    fun `negative attempts use the initial delay`() {
        Backoff.delayFor(-3) shouldBe 1_000L
    }
}
