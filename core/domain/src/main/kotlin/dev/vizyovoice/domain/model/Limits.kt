package dev.vizyovoice.domain.model

/** Business bounds, in one place so validators, tool schemas and docs agree. */
object Limits {
    val VOLUME = 0..100
    const val MAX_VOLUME_DELTA = 100
    const val MAX_SEEK_HOURS = 6
    const val MAX_SEEK_SECONDS = MAX_SEEK_HOURS * 60 * 60

    /** Step of "avance" / "recule" without a duration. */
    const val DEFAULT_SEEK_SECONDS = 30
    val SLEEP_MINUTES = 1..240
    const val MAX_MESSAGE_LENGTH = 200

    /** Name a phone gives when it sends something to the screen ("Papa", "Sarah"). */
    const val MAX_SENDER_LENGTH = 30

    /** Photo sent to the screen: the phone downscales it first, this bound only protects the projector. */
    const val KB = 1024
    const val MB = 1024 * KB
    const val MAX_PHOTO_BYTES = 3 * MB

    const val SURAH_COUNT = 114
    const val MAX_QUERY_LENGTH = 100
    const val MAX_COMMANDS_PER_UTTERANCE = 5
    const val MAX_UTTERANCE_LENGTH = 300
    const val MAX_MACRO_NAME_LENGTH = 40
    const val MAX_COMMANDS_PER_MACRO = 10
    const val MINUTES_PER_DAY = 24 * 60
    const val MAX_ROUTINES = 30

    /** "descends 3 fois": more than this is surely a misheard number. */
    val NAV_REPEAT = 1..10
    const val MAX_CLICK_TEXT_LENGTH = 60

    /** A routine due while the projector was off is still run if it is at most this late (minutes). */
    const val ROUTINE_CATCH_UP_MINUTES = 5
    const val PIN_LENGTH = 6
    const val PIN_VALIDITY_MILLIS = 2 * 60 * 1000L
    const val MAX_PIN_ATTEMPTS = 5
    const val TOKEN_BYTES = 32

    /** Network ADB is closed automatically after this delay by default (0 = never). */
    const val DEFAULT_DEBUG_AUTO_OFF_MINUTES = 30
    val DEBUG_AUTO_OFF_MINUTES = 0..240
    val DEBUG_WINDOW_MINUTES = 1..120

    /** Reminder interval while network ADB stays open. */
    const val DEBUG_WARNING_INTERVAL_MINUTES = 30
}
