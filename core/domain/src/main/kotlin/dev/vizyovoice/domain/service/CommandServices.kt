package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.CommandPlan
import dev.vizyovoice.domain.model.Feedback
import dev.vizyovoice.domain.model.Limits
import dev.vizyovoice.domain.port.inbound.ExecuteCommand
import dev.vizyovoice.domain.port.inbound.HandleUtterance
import dev.vizyovoice.domain.port.outbound.AppLauncherPort
import dev.vizyovoice.domain.port.outbound.Interpretation
import dev.vizyovoice.domain.port.outbound.InterpreterPort
import dev.vizyovoice.domain.port.outbound.StoragePort

/** Builds the whitelist given to interpreters and validators. */
class AvailableActionsProvider(
    private val launcher: AppLauncherPort,
    private val storage: StoragePort,
    private val grid: VideoGridState = VideoGridState.NONE,
) {
    suspend fun current(): AvailableActions =
        AvailableActions(
            installedApps = safely(emptySet()) { launcher.installedApps() },
            macroNames = safely(emptyList()) { storage.macros() }.map { it.name }.toSet(),
            gridVideos = safely(0) { grid.visibleVideos() },
        )
}

/**
 * Slow work for valid commands done before the executor's lock is taken (an LLM answer takes seconds): meanwhile
 * "pause" or the volume keys still run.
 */
fun interface Prefetch {
    suspend fun before(commands: List<Command>)

    /** Forgets what [before] prepared and the executor did not use (a command before it failed). */
    fun after(commands: List<Command>) = Unit

    companion object {
        val NONE = Prefetch { }
    }
}

/** Validates then executes, and turns the report into a [Feedback]. Shared by both use cases. */
class CommandPipeline(
    private val storage: StoragePort,
    private val validator: CommandValidator,
    private val executor: CommandExecutor,
    private val hub: FeedbackHub,
    private val prefetch: Prefetch = Prefetch.NONE,
) {
    suspend fun run(
        commands: List<Command>,
        available: AvailableActions,
        offline: Boolean,
        utterance: String?,
        direct: Boolean = false,
    ): Feedback {
        val plan = CommandPlan.withoutRedundantLaunches(commands)
        val feedback =
            when (val checked = validator.validateUtterance(plan, available, macrosFor(plan), direct)) {
                is Outcome.Failure -> {
                    failure(checked.error, offline, utterance)
                }

                is Outcome.Success -> {
                    val report =
                        try {
                            safely(Unit) { prefetch.before(checked.value) }
                            executor.execute(checked.value, available)
                        } finally {
                            prefetch.after(checked.value)
                        }
                    val summary = report.phrases.joinToString(", ")
                    val message =
                        when {
                            report.failure == null -> summary
                            summary.isEmpty() -> report.failure.message
                            else -> "$summary. ${report.failure.message}"
                        }
                    Feedback(
                        success = report.failure == null,
                        message = withOfflineNote(message, offline),
                        executed = report.executed,
                        offline = offline,
                        error = report.failure,
                        utterance = utterance,
                    )
                }
            }
        return hub.publish(feedback)
    }

    private suspend fun macrosFor(commands: List<Command>) =
        if (commands.any { it is Command.RunMacro }) safely(emptyList()) { storage.macros() } else emptyList()

    suspend fun reject(
        error: DomainError,
        offline: Boolean,
        utterance: String?,
    ): Feedback = hub.publish(failure(error, offline, utterance))

    private fun failure(
        error: DomainError,
        offline: Boolean,
        utterance: String?,
    ) = Feedback(
        success = false,
        message = withOfflineNote(error.message, offline),
        offline = offline,
        error = error,
        utterance = utterance,
    )

    private fun withOfflineNote(
        message: String,
        offline: Boolean,
    ) = if (offline) "$message (mode hors ligne)" else message
}

class HandleUtteranceService(
    private val interpreter: InterpreterPort,
    private val available: AvailableActionsProvider,
    private val pipeline: CommandPipeline,
) : HandleUtterance {
    override suspend fun invoke(text: String): Feedback {
        val utterance = text.trim()
        if (utterance.isEmpty()) return pipeline.reject(DomainError.EmptyUtterance, offline = false, utterance = null)
        if (utterance.length > Limits.MAX_UTTERANCE_LENGTH) {
            return pipeline.reject(DomainError.UtteranceTooLong, offline = false, utterance = null)
        }
        val actions = available.current()
        val interpretation =
            safely(Interpretation.Unavailable("interpreter crashed")) { interpreter.interpret(utterance, actions) }
        return when (interpretation) {
            is Interpretation.Understood -> {
                pipeline.run(interpretation.commands, actions, interpretation.offline, utterance)
            }

            is Interpretation.NotUnderstood -> {
                // Not a command, but a question: a short spoken answer rather than "pas compris".
                if (Questions.isQuestion(utterance) && (!interpretation.offline || Questions.answeredLocally(utterance))) {
                    pipeline.run(listOf(Command.Ask(utterance)), actions, interpretation.offline, utterance)
                } else {
                    pipeline.reject(DomainError.NotUnderstood, offline = interpretation.offline, utterance = utterance)
                }
            }

            is Interpretation.Unavailable -> {
                pipeline.reject(DomainError.AssistantUnavailable, offline = true, utterance = utterance)
            }
        }
    }
}

class ExecuteCommandService(
    private val available: AvailableActionsProvider,
    private val pipeline: CommandPipeline,
) : ExecuteCommand {
    override suspend fun invoke(command: Command): Feedback =
        pipeline.run(listOf(command), available.current(), offline = false, utterance = null, direct = true)
}
