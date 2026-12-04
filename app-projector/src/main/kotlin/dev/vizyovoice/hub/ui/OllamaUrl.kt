package dev.vizyovoice.hub.ui

/** Normalizes the Ollama address typed with the remote: adds `http://` when missing, rejects anything else. */
internal object OllamaUrl {
    private val valid = Regex("""^https?://[A-Za-z0-9.\-]+(:\d{1,5})?/?$""")

    fun normalize(input: String): String? {
        val trimmed = input.trim()
        val withScheme = if ("://" in trimmed) trimmed else "http://$trimmed"
        return withScheme.trimEnd('/').takeIf { valid.matches(it) }
    }
}
