package dev.vizyovoice.domain.model

import dev.vizyovoice.domain.error.DomainError

/** A named, reusable list of commands ("mode film"). Names are stored normalized (see [Macro.normalizeName]). */
data class Macro(
    val name: String,
    val commands: List<Command>,
) {
    companion object {
        fun normalizeName(raw: String): String = raw.trim().lowercase().replace(Regex("\\s+"), " ")
    }
}

/** What an interpreter is allowed to choose from right now. */
data class AvailableActions(
    val installedApps: Set<KnownApp>,
    val macroNames: Set<String>,
    /** Videos in the numbered grid on screen, 0 when none: "mets la 5" only means a video while one is shown. */
    val gridVideos: Int = 0,
)

/**
 * Result of handling an utterance or a direct command, shown to the user (overlay + phone).
 *
 * @property message French summary ("Volume 60 %, YouTube lancé") or the reason nothing was done.
 * @property offline true when the rules fallback had to replace the AI.
 */
data class Feedback(
    val success: Boolean,
    val message: String,
    val executed: List<Command> = emptyList(),
    val offline: Boolean = false,
    val error: DomainError? = null,
    val utterance: String? = null,
)

/** A paired phone. Only the SHA-256 of its bearer token is kept. */
data class PairedDevice(
    val name: String,
    val tokenHash: String,
    val pairedAtMillis: Long,
)

/** PIN currently displayed on the projector. */
data class PairingChallenge(
    val pin: String,
    val expiresAtMillis: Long,
)

/** What the projector pairing screen shows. */
sealed interface PairingState {
    /** No PIN: never started, cancelled, or expired on a late attempt. */
    data object Idle : PairingState

    data class Showing(
        val challenge: PairingChallenge,
    ) : PairingState

    /** A phone entered the right PIN; the PIN is consumed. */
    data object Paired : PairingState

    /** Too many wrong PINs: the PIN was burned. */
    data object Locked : PairingState
}

/** Snapshot returned by the status endpoint. */
data class HubStatus(
    val version: String,
    val volume: Int,
    val installedApps: Set<KnownApp>,
    val aiOnline: Boolean,
    val debugBridgeOpen: Boolean = false,
)
