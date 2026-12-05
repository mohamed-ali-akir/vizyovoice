package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.Limits
import dev.vizyovoice.domain.model.Routine
import dev.vizyovoice.domain.port.inbound.ManageRoutines
import dev.vizyovoice.domain.port.outbound.StoragePort
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime

/**
 * Stores routines (phone, HTTP) and the reminders set by voice ([Command.Remind], served as an assistant action).
 * Each routine is checked like a spoken sentence when saved, and checked again when it runs.
 */
class ManageRoutinesService(
    private val storage: StoragePort,
    private val available: AvailableActionsProvider,
    private val validator: CommandValidator,
    private val now: () -> LocalDateTime = LocalDateTime::now,
) : ManageRoutines,
    AssistantActions {
    /** Count check and write in one step: two phones saving at once never go past the limit. */
    private val lock = Mutex()

    override suspend fun list(): List<Routine> =
        safely(emptyList()) {
            storage.routines()
        }.sortedWith(compareBy({ it.minuteOfDay }, { it.name }))

    override suspend fun save(routine: Routine): Outcome<Routine> = lock.withLock { saveLocked(routine) }

    private suspend fun saveLocked(routine: Routine): Outcome<Routine> {
        val name = Routine.normalizeName(routine.name)
        val existing = safely<List<Routine>?>(null) { storage.routines() } ?: return Outcome.Failure(DomainError.StorageUnavailable)
        val error =
            when {
                name.isEmpty() || name.length > Limits.MAX_MACRO_NAME_LENGTH -> DomainError.RoutineNameInvalid
                routine.minuteOfDay !in 0 until Limits.MINUTES_PER_DAY -> DomainError.RoutineTimeInvalid(routine.minuteOfDay)
                routine.commands.any { it is Command.Remind } -> DomainError.ReminderInRoutine
                existing.none { it.name == name } && existing.size >= Limits.MAX_ROUTINES -> DomainError.TooManyRoutines
                else -> contentError(routine.commands)
            }
        if (error != null) return Outcome.Failure(error)
        val normalized = routine.copy(name = name)
        val stored = safely(false) { storage.saveRoutine(normalized).let { true } }
        return if (stored) Outcome.Success(normalized) else Outcome.Failure(DomainError.StorageUnavailable)
    }

    override suspend fun delete(name: String): Outcome<Unit> = lock.withLock { deleteLocked(name) }

    private suspend fun deleteLocked(name: String): Outcome<Unit> =
        if (safely(false) { storage.deleteRoutine(Routine.normalizeName(name)) }) {
            Outcome.Success(Unit)
        } else {
            Outcome.Failure(DomainError.UnknownRoutine(name))
        }

    /** "Rappel enregistré : à 18 h 30, sortir le linge." */
    override suspend fun run(command: Command): Outcome<String>? {
        if (command !is Command.Remind) return null
        val text = command.text.trim()
        val current = now()
        val tomorrow = !command.daily && command.minuteOfDay <= current.hour * MINUTES_PER_HOUR + current.minute
        val date = if (command.daily) null else current.toLocalDate().plusDays(if (tomorrow) 1 else 0)
        val routine =
            Routine(
                name = reminderName(command.minuteOfDay, text, command.daily),
                minuteOfDay = command.minuteOfDay,
                commands = listOf(Command.Announce(text)),
                once = !command.daily,
                date = date,
            )
        return when (val saved = save(routine)) {
            is Outcome.Failure -> {
                saved
            }

            is Outcome.Success -> {
                val time = hourMinute(command.minuteOfDay)
                val prefix =
                    when {
                        command.daily -> "Rappel chaque jour à"
                        tomorrow -> "Rappel demain à"
                        else -> "Rappel à"
                    }
                Outcome.Success("$prefix $time : $text")
            }
        }
    }

    private suspend fun contentError(commands: List<Command>): DomainError? {
        val macros = if (commands.any { it is Command.RunMacro }) safely(emptyList()) { storage.macros() } else emptyList()
        return (validator.validateUtterance(commands, available.current(), macros) as? Outcome.Failure)?.error
    }

    /** Readable and unique per time and text: a long text gets a short hash, so two reminders never overwrite each other. */
    private fun reminderName(
        minuteOfDay: Int,
        text: String,
        daily: Boolean,
    ): String {
        val full = Routine.normalizeName("${if (daily) "chaque jour" else "rappel"} ${hourMinute(minuteOfDay)} $text")
        if (full.length <= Limits.MAX_MACRO_NAME_LENGTH) return full
        val hash = "%04x".format(full.hashCode() and HASH_MASK)
        return full.take(Limits.MAX_MACRO_NAME_LENGTH - hash.length - 1).trimEnd() + " " + hash
    }
}

/**
 * Runs the routines that fell due since the previous tick, called about once a minute by the hub. Every minute is
 * covered exactly once whatever the drift of the tick; after a pause (projector asleep) only the last
 * [Limits.ROUTINE_CATCH_UP_MINUTES] minutes are caught up, so a morning routine never fires in the evening.
 */
class RoutineScheduler(
    private val storage: StoragePort,
    private val available: AvailableActionsProvider,
    private val pipeline: CommandPipeline,
) {
    private val lock = Mutex()
    private var lastCheck: LocalDateTime? = null

    /** @return the names of the routines run by this tick. */
    suspend fun tick(now: LocalDateTime): List<String> =
        lock.withLock {
            val last = lastCheck
            // The clock went back (DST fall-back, NTP): wait until it passes the last check again, so nothing runs
            // twice. A large jump back is a manual correction: start again from there.
            if (last != null && !now.isAfter(last) && !now.isBefore(last.minusHours(CLOCK_RESET_HOURS))) return@withLock emptyList()
            val oldest = now.minusMinutes(Limits.ROUTINE_CATCH_UP_MINUTES.toLong())
            val since = if (last == null || now.isBefore(last)) now.minusMinutes(1) else maxOf(last, oldest)
            lastCheck = now
            val routines = safely(emptyList()) { storage.routines() }
            routines.filter { it.isMissed(oldest) }.forEach { forget(it) }
            routines
                .filter { it.isDueBetween(since, now) }
                .map { routine ->
                    pipeline.run(routine.commands, available.current(), offline = false, utterance = null)
                    if (routine.once) forget(routine)
                    routine.name
                }
        }

    /** Deletes a one-time routine, unless it was changed meanwhile (the new version is kept). */
    private suspend fun forget(routine: Routine) {
        val stored = safely<Routine?>(null) { storage.routines().firstOrNull { it.name == routine.name } }
        if (stored == routine) safely(false) { storage.deleteRoutine(routine.name) }
    }

    /** A dated reminder whose time passed while nothing ran (projector off). */
    private fun Routine.isMissed(oldest: LocalDateTime): Boolean =
        once && date != null && date.atStartOfDay().plusMinutes(minuteOfDay.toLong()).isBefore(oldest)

    /** Due at an occurrence in (since, now]: today's or, across midnight, yesterday's. */
    private fun Routine.isDueBetween(
        since: LocalDateTime,
        now: LocalDateTime,
    ): Boolean =
        listOf(now.toLocalDate(), now.toLocalDate().minusDays(1)).any { day ->
            val at = day.atStartOfDay().plusMinutes(minuteOfDay.toLong())
            at.isAfter(since) && !at.isAfter(now) && runsOn(day)
        }
}

/** 1110 → "18 h 30", 420 → "7 h". */
internal fun hourMinute(minuteOfDay: Int): String {
    val hour = minuteOfDay / MINUTES_PER_HOUR
    val minute = minuteOfDay % MINUTES_PER_HOUR
    return if (minute == 0) "$hour h" else "%d h %02d".format(hour, minute)
}

private const val MINUTES_PER_HOUR = 60
private const val HASH_MASK = 0xFFFF
private const val CLOCK_RESET_HOURS = 3L
