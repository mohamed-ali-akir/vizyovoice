package dev.vizyovoice.domain.model

/**
 * Closed set of actions the projector can perform. Interpreters (LLM or rules) may only pick among these;
 * nothing produced by an interpreter is ever executed as free text.
 */
sealed interface Command {
    /** Absolute volume, 0..100 %. */
    data class SetVolume(
        val level: Int,
    ) : Command

    /** Relative volume change, -100..+100 points (0 excluded); the result is clamped to 0..100 %. */
    data class AdjustVolume(
        val delta: Int,
    ) : Command

    data class LaunchApp(
        val app: KnownApp,
    ) : Command

    data class Search(
        val app: KnownApp,
        val query: String,
    ) : Command

    data class Media(
        val action: MediaAction,
    ) : Command

    /** Sleep timer, 1..240 minutes. */
    data class SleepTimer(
        val minutes: Int,
    ) : Command

    /** On-screen message, at most 200 characters. */
    data class ShowMessage(
        val text: String,
    ) : Command

    /** Message for the whole room: shown like [ShowMessage] and also said aloud ("dis à tout le monde que…"). */
    data class Announce(
        val text: String,
    ) : Command

    /**
     * Plays one video directly on YouTube: the first result for [query], or with [latestFromChannel]
     * the latest upload of the channel named [query] ("lance la dernière vidéo de MrBeast").
     */
    data class PlayVideo(
        val query: String,
        val latestFromChannel: Boolean = false,
    ) : Command

    data class RunMacro(
        val name: String,
    ) : Command

    /**
     * Numbered grid of videos for [query] ("cherche des recettes de couscous"), or of the latest uploads of the
     * channel named [query] with [fromChannel] ("montre la chaîne de Cuisine Ensemble").
     */
    data class FindVideos(
        val query: String,
        val fromChannel: Boolean = false,
    ) : Command

    /** Plays video [number] of the grid on screen ("mets la 5"). */
    data class PickVideo(
        val number: Int,
    ) : Command

    /** Moves through or sorts the grid on screen ("page suivante", "trie par popularité", "ferme"). */
    data class BrowseVideos(
        val action: BrowseAction,
    ) : Command

    /** Moves the playing video to an absolute position ("mets la vidéo à 10 minutes"), 0..6 h. */
    data class SeekTo(
        val seconds: Int,
    ) : Command

    /** Moves the playing video forward (positive) or back (negative), at most 6 h, 0 excluded. */
    data class SeekBy(
        val seconds: Int,
    ) : Command

    /** Closes network ADB now ("coupe le débogage"). Re-opening is only possible from the projector itself. */
    data object DisableDebugging : Command

    /**
     * Opens network ADB for a maintenance window of [minutes] (1..120), then the guard closes it.
     * Direct command only (paired phone, `/v1/commands`): never from a spoken sentence nor a macro.
     */
    data class OpenDebugging(
        val minutes: Int,
    ) : Command

    /**
     * Spoken reminder at [minuteOfDay] (0..1439, projector time): announced once at the next occurrence, or every
     * day when [daily] ("rappelle-moi à 18 h de sortir le linge", "tous les jours à 21 h rappelle que…").
     */
    data class Remind(
        val minuteOfDay: Int,
        val text: String,
        val daily: Boolean = false,
    ) : Command

    /**
     * Recitation of surah [surah] (1..114) from verse [fromAyah]: the reciter's audio verse after verse, with the
     * Arabic text and its French meaning on screen ("récite la sourate Yassine").
     */
    data class Recite(
        val surah: Int,
        val fromAyah: Int = 1,
    ) : Command

    /** Presses a key of the remote [times] times (1..10) in whatever app is in front ("flèche bas", "valide"). */
    data class Navigate(
        val key: NavKey,
        val times: Int = 1,
    ) : Command

    /** Clicks what shows [text] on screen, in any app ("clique sur Profil"), at most 60 characters. */
    data class ClickText(
        val text: String,
    ) : Command

    /** A general question nothing else understood ("pourquoi le ciel est bleu ?"): a short spoken answer. */
    data class Ask(
        val question: String,
    ) : Command

    /** A spoken or displayed answer: prayer times, Hijri date, Ramadan. [prayer] is set for [InfoTopic.PRAYER_TIME]. */
    data class Tell(
        val topic: InfoTopic,
        val prayer: Prayer? = null,
    ) : Command
}

/** Apps the assistant knows about. Android package names live in the Android adapter, not here. */
enum class KnownApp(
    val label: String,
) {
    YOUTUBE("YouTube"),
    NETFLIX("Netflix"),
    KODI("Kodi"),
    SMARTTUBE("SmartTube"),

    // Free French TV channels and replays (wave 2, n°11).
    ARTE("Arte"),
    FRANCE_TV("France TV"),
    PLUTO_TV("Pluto TV"),
    MOLOTOV("Molotov"),

    // The family's own films, served from the PC (wave 2, J17).
    JELLYFIN("Jellyfin"),
}

/** Keys of the remote the voice can press. */
enum class NavKey(
    val label: String,
) {
    UP("Flèche haut"),
    DOWN("Flèche bas"),
    LEFT("Flèche gauche"),
    RIGHT("Flèche droite"),
    OK("Validé"),
    BACK("Retour"),
    HOME("Accueil"),
}

enum class BrowseAction {
    NEXT_PAGE,
    PREVIOUS_PAGE,
    MOST_VIEWED,
    FIRST_ORDER,
    CLOSE,
}

enum class MediaAction {
    PLAY,
    PAUSE,
    SEEK_FWD,
    SEEK_BACK,
}
