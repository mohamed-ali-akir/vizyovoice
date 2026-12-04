package dev.vizyovoice.remote.data

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class ProjectorAddressTest {
    @Test
    fun `parses ip and port`() {
        ProjectorAddress.parse("192.168.1.50:8765") shouldBe ProjectorAddress("192.168.1.50", 8765)
    }

    @Test
    fun `uses the default port when missing`() {
        ProjectorAddress.parse(" 192.168.1.50 ") shouldBe ProjectorAddress("192.168.1.50", 8765)
    }

    @Test
    fun `accepts an http prefix and a trailing slash`() {
        ProjectorAddress.parse("http://10.0.0.7:9000/") shouldBe ProjectorAddress("10.0.0.7", 9000)
    }

    @Test
    fun `accepts a host name`() {
        ProjectorAddress.parse("vizyo.local:8765") shouldBe ProjectorAddress("vizyo.local", 8765)
    }

    @Test
    fun `accepts bracketed ipv6 with port`() {
        val address = ProjectorAddress.parse("[fd00::1]:8765")
        address shouldBe ProjectorAddress("fd00::1", 8765)
        address?.baseUrl shouldBe "http://[fd00::1]:8765"
    }

    @Test
    fun `accepts bare ipv6 without port`() {
        ProjectorAddress.parse("fd00::1") shouldBe ProjectorAddress("fd00::1", 8765)
        ProjectorAddress.parse("1:2:3:4:5:6:7:8") shouldBe ProjectorAddress("1:2:3:4:5:6:7:8", 8765)
        ProjectorAddress.parse("::ffff:192.168.1.50") shouldBe ProjectorAddress("::ffff:192.168.1.50", 8765)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "",
            "   ",
            "192.168.1.50:",
            "192.168.1.50:0",
            "192.168.1.50:65536",
            "192.168.1.50:abc",
            "192.168.1.256",
            "192.168.1",
            "192.168.1.50:8765:1",
            "192.168 .1.50",
            "http://192.168.1.50/v1",
            "-bad-.local",
            "[fd00::1",
            "[fd00::1]x",
            "[]:8765",
            "[fd00::1::2]:8765",
            "fd00::12345",
            "1:2:3:4:5:6:7",
            "[fd00::1]:99999",
        ],
    )
    fun `rejects invalid entries`(input: String) {
        ProjectorAddress.parse(input).shouldBeNull()
    }

    @Test
    fun `builds the urls`() {
        val address = ProjectorAddress("192.168.1.50", 8765)
        address.baseUrl shouldBe "http://192.168.1.50:8765"
        address.webSocketUrl shouldBe "ws://192.168.1.50:8765"
        address.toString() shouldBe "192.168.1.50:8765"
    }

    @Test
    fun `pairing toString never shows the token`() {
        val pairing = Pairing(ProjectorAddress("192.168.1.50"), "deadbeefcafe")
        pairing.toString() shouldNotContain "deadbeefcafe"
    }
}
