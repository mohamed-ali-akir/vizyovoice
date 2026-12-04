package dev.vizyovoice.remote.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

/**
 * Text shown to the user: either a French string resource (with arguments, which may be
 * [UiText] themselves) or a raw text already written in French by the projector.
 * Keeps ViewModels free of Context and easy to test.
 */
sealed interface UiText {
    data class Res(
        @param:StringRes val id: Int,
        val args: List<Any> = emptyList(),
    ) : UiText

    data class Raw(
        val text: String,
    ) : UiText
}

@Composable
fun UiText.asString(): String {
    val context = LocalContext.current
    // Keyed on the configuration so the text is resolved again when the locale changes.
    val configuration = LocalConfiguration.current
    return remember(this, configuration) { resolve(context) }
}

// Format arguments are one or two values: copying them for the vararg call costs nothing.
@Suppress("SpreadOperator")
private fun UiText.resolve(context: Context): String =
    when (this) {
        is UiText.Raw -> text
        is UiText.Res -> context.getString(id, *args.map { if (it is UiText) it.resolve(context) else it }.toTypedArray())
    }
