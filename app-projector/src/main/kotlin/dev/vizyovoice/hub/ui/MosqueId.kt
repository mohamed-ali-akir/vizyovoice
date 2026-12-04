package dev.vizyovoice.hub.ui

/** Accepts the identifier or the whole page address ("https://mawaqit.net/fr/m-essalam-cs" → "m-essalam-cs"). */
internal object MosqueId {
    fun clean(raw: String): String =
        raw
            .trim()
            .substringBefore('?')
            .trimEnd('/')
            .substringAfterLast('/')
            .filter { it.isLetterOrDigit() || it == '-' || it == '_' }
            .lowercase()
}
