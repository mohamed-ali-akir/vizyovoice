package dev.vizyovoice.domain.port.outbound

import dev.vizyovoice.domain.model.Weather

/** Weather at home, from a free forecast service; null when it cannot be read (no network). */
fun interface WeatherPort {
    suspend fun current(): Weather?
}
