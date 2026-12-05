package dev.vizyovoice.domain.service

import dev.vizyovoice.domain.error.DomainError
import dev.vizyovoice.domain.error.Outcome
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.port.outbound.AnswerPort
import dev.vizyovoice.domain.port.outbound.Clock
import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap

/**
 * General questions ("pourquoi le ciel est bleu ?", "c'est quoi un volcan ?") answered aloud in two sentences by the
 * local LLM. Questions whose answer changes (news, prices, scores, who holds an office) are refused before the
 * model is asked: a small offline model would answer them wrongly and with confidence. Religious rulings and health
 * questions are sent to the people who know.
 */
class AnswerService(
    private val answers: AnswerPort,
    private val clock: Clock,
) : AssistantActions,
    Prefetch {
    /** Answers fetched by [before], outside the executor's lock, waiting for [run]. */
    private val ready = ConcurrentHashMap<String, Fetched>()

    private class Fetched(
        val answer: String?,
    )

    override suspend fun before(commands: List<Command>) {
        commands
            .filterIsInstance<Command.Ask>()
            .map { it.question.trim() }
            .filter { Questions.clockTopic(it) == null && Questions.refusal(it) == null }
            .forEach { ready[it] = Fetched(fetch(it)) }
    }

    override fun after(commands: List<Command>) {
        commands.filterIsInstance<Command.Ask>().forEach { ready.remove(it.question.trim()) }
    }

    override suspend fun run(command: Command): Outcome<String>? {
        if (command !is Command.Ask) return null
        val question = command.question.trim()
        val local = clockAnswer(question) ?: Questions.refusal(question)
        if (local != null) return Outcome.Success(local)
        val answer = (ready.remove(question) ?: Fetched(fetch(question))).answer
        return when {
            answer == null -> Outcome.Failure(DomainError.AssistantUnavailable)
            answer.isBlank() || AnswerPort.UNKNOWN in answer -> Outcome.Success(DONT_KNOW)
            else -> Outcome.Success(shorten(answer.trim()))
        }
    }

    /** "quelle heure est-il ?", "on est quel jour ?": from the projector's clock, never from the model. */
    private fun clockAnswer(question: String): String? {
        val now = Instant.ofEpochMilli(clock.nowMillis()).atZone(ZoneId.systemDefault())
        return when (Questions.clockTopic(question)) {
            Questions.ClockTopic.TIME -> "Il est ${hm(now)}."
            Questions.ClockTopic.DATE -> "Nous sommes le ${longDate(now.toLocalDate())}."
            null -> null
        }
    }

    private suspend fun fetch(question: String): String? = safely<String?>(null) { answers.answer(question) }

    /** At most [MAX_ANSWER] characters, cut after a whole sentence when there is one. */
    private fun shorten(answer: String): String {
        if (answer.length <= MAX_ANSWER) return answer
        val cut = answer.take(MAX_ANSWER)
        val end = cut.lastIndexOfAny(charArrayOf('.', '!', '?'))
        return if (end > MAX_ANSWER / 2) cut.take(end + 1) else "${cut.trimEnd()}…"
    }

    private companion object {
        const val MAX_ANSWER = 320
        const val DONT_KNOW = "Je ne sais pas répondre à cette question."
    }
}

/** Which sentences are questions, and which questions are not for the LLM. Text is compared without accents. */
internal object Questions {
    private val START =
        Regex(
            "^(?:qui|que|quoi|quel|quelle|quels|quelles|comment|pourquoi|combien|ou|quand|est ce que|est ce qu|" +
                "c est quoi|c est qui|qu est ce que|qu est ce qu|explique|expliquez|raconte|racontez|dis moi|dites moi|" +
                "sais tu|savez vous|tu sais|connais tu|peux tu m expliquer|donne moi la definition|definition)(?: |$)",
        )

    /** Words whose answer changes with time, whatever the sentence. */
    private val CHANGING =
        Regex(
            "(?:^| )(?:actualite|actualites|infos|informations du jour|nouvelles|aujourd hui|en ce moment|maintenant|" +
                "actuel|actuelle|actuels|actuelles|actuellement|cette semaine|ce mois|cette annee|hier|demain|" +
                "recent|recente|dernier|derniere|derniers|dernieres|prix|coute|coutent|vaut|valent|taux|tarif|bourse|" +
                "cours du|cours de l|bitcoin|euro|euros|dollar|dollars|score|classement|champion|championne|election|" +
                "elections|sondage|meteo|temps qu il fait|trafic|bouchons|greve|tombe|sortie|nouvel episode|" +
                "nouvelle saison|heure est il|quelle heure)(?: |$)",
        )

    /** Offices and results: they change, unless the question is plainly about the past ("le premier roi de France"). */
    private val OFFICE =
        Regex(
            "(?:^| )(?:president|presidente|ministre|maire|depute|gouvernement|roi|reine|pape|chef|patron|entraineur|" +
                "gagne|gagnant|resultat|resultats|match|journal)(?: |$)",
        )
    private val PAST =
        Regex(
            "(?:^| )(?:etait|etaient|a ete|fut|furent|premier|premiere|ancien|ancienne|histoire|historique|bataille|" +
                "guerre|siecle|antiquite|moyen age|revolution|empire)(?: |$)|[0-9]{3,4}",
        )
    private val RELIGION =
        Regex(
            "(?:^| )(?:halal|haram|licite|illicite|permis en islam|interdit en islam|fatwa|un peche|makrouh|" +
                "j ai le droit)(?: |$)",
        )
    private val HEALTH =
        Regex("(?:^| )(?:medicament|medicaments|dose|doliprane|antibiotique|symptome|symptomes|maladie|fievre|douleur|enceinte)(?: |$)")

    enum class ClockTopic { TIME, DATE }

    /** The whole question is about the time now: "quelle heure est-il à Tokyo ?" is not. */
    private val TIME =
        Regex(
            "^(?:dis moi |tu peux me dire |peux tu me dire )?" +
                "(?:quelle heure est il|quelle heure il est|il est quelle heure|c est quelle heure|l heure qu il est)$",
        )

    /** The whole question is about today's date: "quel jour tombe l'Aïd ?" is not. */
    private val DATE =
        Regex(
            "^(?:dis moi )?(?:on est quel jour|quel jour on est|quel jour sommes nous|quel jour est on|c est quel jour|" +
                "on est le combien|nous sommes le combien|quelle est la date|quelle date on est|quelle date sommes nous|" +
                "quelle date est on|c est quelle date)(?: aujourd hui)?$",
        )

    fun isChanging(keys: String): Boolean = CHANGING.containsMatchIn(keys) || (OFFICE.containsMatchIn(keys) && !PAST.containsMatchIn(keys))

    fun clockTopic(question: String): ClockTopic? {
        val keys = keys(question)
        return when {
            TIME.containsMatchIn(keys) -> ClockTopic.TIME
            DATE.containsMatchIn(keys) -> ClockTopic.DATE
            else -> null
        }
    }

    /** Answered without the model: the clock, or a polite refusal. */
    fun answeredLocally(question: String): Boolean = clockTopic(question) != null || refusal(question) != null

    /** A question nothing else understood: "?" at the end, or a question word first. */
    fun isQuestion(text: String): Boolean = text.trim().endsWith("?") || START.containsMatchIn(keys(text))

    /** The polite answer to a question the LLM must not answer, or null when it may. */
    fun refusal(question: String): String? {
        val keys = keys(question)
        return when {
            RELIGION.containsMatchIn(keys) -> {
                "Pour une question de religion, demandez plutôt à l'imam de la mosquée."
            }

            HEALTH.containsMatchIn(keys) -> {
                "Pour la santé, demandez plutôt à un médecin ou à un pharmacien."
            }

            isChanging(keys) -> {
                "Je ne connais pas les informations du moment : sur l'actualité, les prix ou les résultats, je pourrais me tromper."
            }

            else -> {
                null
            }
        }
    }

    /** Lower case, no accents, every non-letter a single space: "Qu'est-ce que ?" -> "qu est ce que". */
    private fun keys(text: String): String =
        Normalizer
            .normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(DIACRITICS, "")
            .replace(NON_LETTERS, " ")
            .trim()

    private val DIACRITICS = Regex("\\p{Mn}+")
    private val NON_LETTERS = Regex("[^a-z0-9]+")
}
