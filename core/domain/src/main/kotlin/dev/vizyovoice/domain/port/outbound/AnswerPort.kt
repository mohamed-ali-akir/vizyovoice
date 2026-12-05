package dev.vizyovoice.domain.port.outbound

/**
 * Short answers to general questions, from the local LLM. Returns null when it cannot answer now (offline, timeout);
 * an answer containing [UNKNOWN] means the model does not know.
 */
fun interface AnswerPort {
    suspend fun answer(question: String): String?

    companion object {
        /** What the model is told to say instead of guessing. */
        const val UNKNOWN = "JE_NE_SAIS_PAS"
    }
}
