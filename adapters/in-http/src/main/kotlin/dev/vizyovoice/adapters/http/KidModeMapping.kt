package dev.vizyovoice.adapters.http

import dev.vizyovoice.contracts.KidModeDto
import dev.vizyovoice.domain.model.KidMode
import dev.vizyovoice.domain.model.KidModeStatus

internal fun KidModeStatus.toDto(): KidModeDto = KidModeDto(mode.enabled, mode.dailyMinutes, mode.channels, usedToday)

/** `usedToday` is the hub's to count: a phone cannot change it. */
internal fun KidModeDto.toDomain(): KidMode = KidMode(enabled, dailyMinutes, channels)
