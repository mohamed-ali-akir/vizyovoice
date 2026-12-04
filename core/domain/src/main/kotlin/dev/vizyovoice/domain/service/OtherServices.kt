package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.HubStatus
import dev.vizyovoice.domain.model.Macro
import dev.vizyovoice.domain.port.inbound.GetStatus
import dev.vizyovoice.domain.port.inbound.ManageMacros
import dev.vizyovoice.domain.port.outbound.DebugBridgePort
import dev.vizyovoice.domain.port.outbound.InterpreterPort
import dev.vizyovoice.domain.port.outbound.StoragePort
import dev.vizyovoice.domain.port.outbound.VolumePort

class ManageMacrosService(
    private val storage: StoragePort,
    private val available: AvailableActionsProvider,
    private val validator: CommandValidator,
) : ManageMacros {
    override suspend fun list(): List<Macro> = safely(emptyList()) { storage.macros() }.sortedBy { it.name }

    override suspend fun save(macro: Macro): Outcome<Macro> =
        when (val checked = validator.validateMacro(macro, available.current())) {
            is Outcome.Success -> {
                val stored = safely(false) { storage.saveMacro(checked.value).let { true } }
                if (stored) checked else Outcome.Failure(DomainError.StorageUnavailable)
            }

            is Outcome.Failure -> {
                checked
            }
        }

    override suspend fun delete(name: String): Outcome<Unit> =
        if (safely(false) { storage.deleteMacro(Macro.normalizeName(name)) }) {
            Outcome.Success(Unit)
        } else {
            Outcome.Failure(DomainError.UnknownMacro(name))
        }
}

class GetStatusService(
    private val version: String,
    private val volume: VolumePort,
    private val available: AvailableActionsProvider,
    private val interpreter: InterpreterPort,
    private val debugBridge: DebugBridgePort? = null,
) : GetStatus {
    override suspend fun invoke(): HubStatus =
        HubStatus(
            version = version,
            volume = safely(-1) { volume.level() },
            installedApps = available.current().installedApps,
            aiOnline = interpreter.isOnline(),
            debugBridgeOpen = debugBridge?.let { safely(false) { it.isOpen() } } ?: false,
        )
}
