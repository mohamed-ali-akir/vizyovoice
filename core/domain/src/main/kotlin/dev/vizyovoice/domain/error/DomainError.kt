package dev.vizyovoice.domain.error

import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.Limits

/** Business errors, each with a clear French message for the user. */
sealed class DomainError(
    val message: String,
) {
    data object EmptyUtterance : DomainError("Je n'ai rien entendu.")

    data object UtteranceTooLong : DomainError("La phrase est trop longue (${Limits.MAX_UTTERANCE_LENGTH} caractères maximum).")

    data object NotUnderstood : DomainError("Je n'ai pas compris la demande.")

    data object AssistantUnavailable : DomainError("L'assistant est indisponible pour le moment.")

    data class TooManyCommands(
        val count: Int,
    ) : DomainError("Trop d'actions dans une seule phrase ($count, maximum ${Limits.MAX_COMMANDS_PER_UTTERANCE}).")

    data class VolumeOutOfRange(
        val level: Int,
    ) : DomainError("Le volume doit être entre ${Limits.VOLUME.first} et ${Limits.VOLUME.last} % (reçu : $level).")

    data class VolumeDeltaOutOfRange(
        val delta: Int,
    ) : DomainError("La variation de volume doit être entre 1 et ${Limits.MAX_VOLUME_DELTA} points (reçu : $delta).")

    data class SeekOutOfRange(
        val seconds: Int,
    ) : DomainError(
            "Le déplacement dans la vidéo doit faire entre 1 seconde et ${Limits.MAX_SEEK_HOURS} heures (reçu : $seconds s).",
        )

    data class SleepTimerOutOfRange(
        val minutes: Int,
    ) : DomainError("Le minuteur doit être entre ${Limits.SLEEP_MINUTES.first} et ${Limits.SLEEP_MINUTES.last} minutes (reçu : $minutes).")

    data object MessageBlank : DomainError("Le message à afficher est vide.")

    data class MessageTooLong(
        val length: Int,
    ) : DomainError("Le message est trop long ($length caractères, maximum ${Limits.MAX_MESSAGE_LENGTH}).")

    data object SenderInvalid : DomainError("Le nom de l'expéditeur doit faire entre 1 et ${Limits.MAX_SENDER_LENGTH} caractères.")

    data object PhotoInvalid : DomainError("Ce fichier n'est pas une photo JPEG, PNG ou WebP.")

    data class PhotoTooLarge(
        val bytes: Int,
    ) : DomainError("La photo est trop lourde (${bytes / Limits.KB} Ko, maximum ${Limits.MAX_PHOTO_BYTES / Limits.MB} Mo).")

    data object ScreenUnavailable : DomainError("Le projecteur n'a pas pu afficher l'envoi.")

    data object QueryBlank : DomainError("La recherche est vide.")

    data object NoVideoFound : DomainError("Aucune vidéo trouvée sur YouTube.")

    data object NoVideoGrid : DomainError("Aucune liste de vidéos à l'écran : dites d'abord « cherche… ».")

    data class VideoNumberInvalid(
        val number: Int,
        val count: Int,
    ) : DomainError("Il n'y a pas de vidéo $number (de 1 à $count).")

    data class QueryTooLong(
        val length: Int,
    ) : DomainError("La recherche est trop longue ($length caractères, maximum ${Limits.MAX_QUERY_LENGTH}).")

    data class AppNotInstalled(
        val app: KnownApp,
    ) : DomainError("${app.label} n'est pas installée sur le projecteur.")

    data class UnknownMacro(
        val name: String,
    ) : DomainError("La macro « $name » n'existe pas.")

    data object MacroNameInvalid :
        DomainError("Le nom de la macro doit faire entre 1 et ${Limits.MAX_MACRO_NAME_LENGTH} caractères.")

    data class MacroSizeInvalid(
        val count: Int,
    ) : DomainError("Une macro contient entre 1 et ${Limits.MAX_COMMANDS_PER_MACRO} actions (reçu : $count).")

    data object NestedMacro : DomainError("Une macro ne peut pas lancer une autre macro.")

    data object RoutineNameInvalid :
        DomainError("Le nom de la routine doit faire entre 1 et ${Limits.MAX_MACRO_NAME_LENGTH} caractères.")

    data class RoutineTimeInvalid(
        val minuteOfDay: Int,
    ) : DomainError("L'heure de la routine n'est pas valide.")

    data object ReminderInRoutine : DomainError("Une routine ou une macro ne peut pas créer un rappel.")

    data object TooManyRoutines : DomainError("Trop de routines (${Limits.MAX_ROUTINES} maximum) : supprimez-en une d'abord.")

    data class UnknownRoutine(
        val name: String,
    ) : DomainError("La routine « $name » n'existe pas.")

    data object StorageUnavailable : DomainError("Le stockage du projecteur est indisponible.")

    data class ExecutionFailed(
        val action: String,
    ) : DomainError("Échec de l'action : $action.")

    data object DebugBridgeLocked :
        DomainError("Le projecteur n'autorise pas encore la coupure du débogage : autorisation à donner une fois par ADB.")

    data class DebugWindowOutOfRange(
        val minutes: Int,
    ) : DomainError(
            "La maintenance ADB dure entre ${Limits.DEBUG_WINDOW_MINUTES.first} et ${Limits.DEBUG_WINDOW_MINUTES.last} minutes " +
                "(reçu : $minutes).",
        )

    data object DirectCommandOnly :
        DomainError("Cette action se lance seulement depuis l'appli du téléphone, pas à la voix ni dans une macro.")

    data class SurahInvalid(
        val number: Int,
    ) : DomainError("La sourate $number n'existe pas (1 à 114).")

    data class AyahInvalid(
        val number: Int,
        val count: Int,
    ) : DomainError("Cette sourate n'a que $count versets (verset $number demandé).")

    data object RecitationUnavailable :
        DomainError("Le projecteur n'a pas pu lancer la récitation (affichage ou son refusé).")

    data object QuranUnavailable :
        DomainError("Le Coran n'a pas pu être chargé : vérifiez la connexion Internet du projecteur.")

    data class KidModeInvalid(
        val detail: String,
    ) : DomainError(detail)

    data object ChannelsOnly :
        DomainError(
            "Mode enfant : seules les vidéos des chaînes choisies par les parents s'affichent. " +
                "Dites « cherche » suivi de ce que vous voulez voir.",
        )

    data object NothingToSelect : DomainError("Rien à sélectionner dans cette direction.")

    data class ClickRefused(
        val text: String,
    ) : DomainError("« $text » est à l'écran mais ne réagit pas au clic.")

    data object NavigationUnavailable :
        DomainError("La navigation à la voix demande le service d'accessibilité de VizyoVoice (voir DEVICE.md).")

    data class TextNotOnScreen(
        val text: String,
    ) : DomainError("« $text » n'est pas à l'écran.")

    data class NavigationInvalid(
        val detail: String,
    ) : DomainError(detail)

    data object WeatherUnavailable :
        DomainError("Météo indisponible : vérifiez la connexion Internet du projecteur.")

    data object PrayerTimesUnavailable :
        DomainError("Horaires de prière indisponibles : la page Mawaqit de la mosquée n'a pas encore pu être lue.")

    data object NoPairingInProgress : DomainError("Aucun appairage en cours : affichez un code sur le projecteur.")

    data object PinExpired : DomainError("Le code a expiré : affichez-en un nouveau sur le projecteur.")

    data object InvalidPin : DomainError("Code incorrect.")

    data object PairingLocked : DomainError("Trop d'essais : affichez un nouveau code sur le projecteur.")
}
