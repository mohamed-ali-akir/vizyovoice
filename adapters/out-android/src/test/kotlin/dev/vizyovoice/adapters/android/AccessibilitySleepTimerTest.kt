package dev.vizyovoice.adapters.android

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class AccessibilitySleepTimerTest {
    private val events = mutableListOf<String>()

    private fun TestScope.timer(available: Boolean = true) =
        AccessibilitySleepTimer(
            scope = backgroundScope,
            beforeLock = { events += "pause" },
            isAvailable = { available },
            lock = {
                events += "lock"
                true
            },
        )

    @Test
    fun `refuses when the accessibility service is off`() =
        runTest {
            timer(available = false).schedule(1) shouldBe false
            advanceTimeBy(MINUTE * 2)
            events shouldBe emptyList()
        }

    @Test
    fun `pauses then locks once the delay is over`() =
        runTest {
            timer().schedule(30) shouldBe true
            advanceTimeBy(MINUTE * 30 - 1)
            events shouldBe emptyList()
            advanceTimeBy(2)
            runCurrent()
            events shouldBe listOf("pause", "lock")
        }

    @Test
    fun `a new timer replaces the previous one`() =
        runTest {
            val timer = timer()
            timer.schedule(10)
            timer.schedule(60)
            advanceTimeBy(MINUTE * 30)
            events shouldBe emptyList()
            advanceTimeBy(MINUTE * 31)
            events shouldBe listOf("pause", "lock")
        }

    @Test
    fun `still locks when pausing fails`() =
        runTest {
            val timer =
                AccessibilitySleepTimer(
                    scope = backgroundScope,
                    beforeLock = { error("no media session") },
                    isAvailable = { true },
                    lock = {
                        events += "lock"
                        true
                    },
                )
            timer.schedule(1)
            advanceTimeBy(MINUTE + 1)
            events shouldBe listOf("lock")
        }

    private companion object {
        const val MINUTE = 60_000L
    }
}
