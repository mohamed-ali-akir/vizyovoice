package dev.vizyovoice.adapters.rules

import dev.vizyovoice.domain.model.AvailableActions
import dev.vizyovoice.domain.model.BrowseAction
import dev.vizyovoice.domain.model.Command
import dev.vizyovoice.domain.model.Command.AdjustVolume
import dev.vizyovoice.domain.model.Command.LaunchApp
import dev.vizyovoice.domain.model.Command.Media
import dev.vizyovoice.domain.model.Command.PlayVideo
import dev.vizyovoice.domain.model.Command.RunMacro
import dev.vizyovoice.domain.model.Command.Search
import dev.vizyovoice.domain.model.Command.SetVolume
import dev.vizyovoice.domain.model.Command.ShowMessage
import dev.vizyovoice.domain.model.Command.SleepTimer
import dev.vizyovoice.domain.model.KnownApp
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.model.NavKey
import dev.vizyovoice.domain.port.outbound.Interpretation
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.Arguments.arguments
import org.junit.jupiter.params.provider.MethodSource
import org.junit.jupiter.params.provider.ValueSource

class RulesInterpreterTest {
    private val interpreter = RulesInterpreter()
    private val available =
        AvailableActions(installedApps = KnownApp.entries.toSet(), macroNames = setOf("mode film", "Je vais dormir", "Ciné"))

    private fun interpret(
        text: String,
        actions: AvailableActions = available,
    ): Interpretation = runBlocking { interpreter.interpret(text, actions) }

    private fun commandsOf(text: String): List<Command> = interpret(text).shouldBeInstanceOf<Interpretation.Understood>().commands

    @ParameterizedTest(name = "{0}")
    @MethodSource("singleCommands", "channelApps", "navigation")
    fun `understands each supported phrasing`(
        text: String,
        expected: Command,
    ) {
        commandsOf(text) shouldBe listOf(expected)
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["Éteins dans 30 minutes", "ÉTEINS DANS 30 MINUTES", "eteins dans 30 minutes", "Éteins-toi dans 30 minutes !"])
    fun `ignores case and accents`(text: String) {
        commandsOf(text) shouldBe listOf(SleepTimer(30))
    }

    @Test
    fun `understands an upper-case app launch`() {
        commandsOf("LANCE YOUTUBE") shouldBe listOf(LaunchApp(KnownApp.YOUTUBE))
    }

    @Test
    fun `chains two commands joined by et`() {
        commandsOf("Mets le son un peu plus fort et lance YouTube") shouldBe listOf(AdjustVolume(10), LaunchApp(KnownApp.YOUTUBE))
    }

    @Test
    fun `chains commands joined by puis and commas in spoken order`() {
        commandsOf("coupe le son, mets pause puis éteins dans 1 heure") shouldBe
            listOf(SetVolume(0), Media(MediaAction.PAUSE), SleepTimer(60))
    }

    @Test
    fun `ignores politeness clauses`() {
        commandsOf("ok, pause s'il te plaît, merci") shouldBe listOf(Media(MediaAction.PAUSE))
        commandsOf("tu peux mettre le son à 30 stp") shouldBe listOf(SetVolume(30))
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = ["lance YouTube et fais-moi un café", "quelle heure est-il", "", "   ", "merci", "s'il te plaît"])
    fun `refuses the whole utterance when a clause is not understood`(text: String) {
        interpret(text) shouldBe Interpretation.NotUnderstood()
    }

    @Test
    fun `passes more than five clauses on so the domain explains the limit`() {
        commandsOf("pause et lecture et pause et lecture et pause et lecture").size shouldBe 6
        interpret(List(21) { "pause" }.joinToString(" et ")) shouldBe Interpretation.NotUnderstood()
        commandsOf("pause et lecture et pause et lecture et pause").size shouldBe 5
    }

    @Test
    fun `does not validate bounds`() {
        commandsOf("mets le son à 140") shouldBe listOf(SetVolume(140))
        commandsOf("éteins dans 10 heures") shouldBe listOf(SleepTimer(600))
    }

    @Test
    fun `does not mark its answers as offline`() {
        interpret("pause") shouldBe Interpretation.Understood(listOf(Media(MediaAction.PAUSE)), offline = false)
    }

    @Test
    fun `returns saved macros with their stored name`() {
        commandsOf("je vais dormir") shouldBe listOf(RunMacro("Je vais dormir"))
        commandsOf("JE VAIS DORMIR") shouldBe listOf(RunMacro("Je vais dormir"))
        commandsOf("lance ciné") shouldBe listOf(RunMacro("Ciné"))
        commandsOf("cine") shouldBe listOf(RunMacro("Ciné"))
        commandsOf("active le mode film") shouldBe listOf(RunMacro("mode film"))
    }

    @Test
    fun `turns an unknown mode into a macro request for the domain to refuse`() {
        commandsOf("mode Soirée Jeux") shouldBe listOf(RunMacro("mode soiree jeux"))
        commandsOf("passe en mode cinéma") shouldBe listOf(RunMacro("mode cinema"))
    }

    @Test
    fun `macros saved by the user win over built-in phrasings`() {
        val withPauseMacro = available.copy(macroNames = setOf("pause"))
        interpret("Pause", withPauseMacro) shouldBe Interpretation.Understood(listOf(RunMacro("pause")))
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("numbersInWords")
    fun `reads numbers written in words`(
        text: String,
        expected: Command,
    ) {
        commandsOf(text) shouldBe listOf(expected)
    }

    @Test
    fun `keeps the original wording of search queries and messages`() {
        commandsOf("Cherche « Les Misérables » sur Netflix") shouldBe listOf(Search(KnownApp.NETFLIX, "Les Misérables"))
        commandsOf("recherche l'exorciste") shouldBe listOf(Command.FindVideos("l'exorciste"))
        commandsOf("Affiche Bonne nuit à l'écran") shouldBe listOf(ShowMessage("Bonne nuit"))
    }

    @Test
    fun `plays videos directly, keeping the original wording`() {
        commandsOf("Lance la dernière vidéo de MrBeast") shouldBe listOf(PlayVideo("MrBeast", latestFromChannel = true))
        commandsOf("mets la nouvelle vidéo de Squeezie sur YouTube") shouldBe listOf(PlayVideo("Squeezie", latestFromChannel = true))
        commandsOf("la dernière vidéo d'Amixem") shouldBe listOf(PlayVideo("Amixem", latestFromChannel = true))
        commandsOf("mets une vidéo de chats") shouldBe listOf(PlayVideo("chats"))
        commandsOf("ouvre la chaîne Arte") shouldBe listOf(LaunchApp(KnownApp.ARTE))
        commandsOf("va sur la chaîne YouTube") shouldBe listOf(LaunchApp(KnownApp.YOUTUBE))
        // Weather words inside another command stay in it.
        commandsOf("annonce qu'il va pleuvoir").single().shouldBeInstanceOf<Command.Announce>()
        commandsOf("affiche il neige").single().shouldBeInstanceOf<Command.ShowMessage>()
        commandsOf("joue des vidéos de cuisine sur YouTube") shouldBe listOf(PlayVideo("cuisine"))
        commandsOf("montre-moi une vidéo sur les pyramides") shouldBe listOf(PlayVideo("les pyramides"))
    }

    @Test
    fun `moves to a position in the video`() {
        commandsOf("mets la vidéo à 10 minutes") shouldBe listOf(Command.SeekTo(600))
        commandsOf("va à 1 heure 20") shouldBe listOf(Command.SeekTo(4800))
        commandsOf("mets le film à 1h30") shouldBe listOf(Command.SeekTo(5400))
        commandsOf("avance à 10 minutes et 30 secondes") shouldBe listOf(Command.SeekTo(630))
        commandsOf("à 2 minutes 15") shouldBe listOf(Command.SeekTo(135))
        commandsOf("reviens au début") shouldBe listOf(Command.SeekTo(0))
        commandsOf("recommence la vidéo depuis le début") shouldBe listOf(Command.SeekTo(0))
        commandsOf("mets la vidéo à une heure et demie") shouldBe listOf(Command.SeekTo(5400))
    }

    @Test
    fun `moves by a duration, forward or back`() {
        commandsOf("avance de 2 minutes") shouldBe listOf(Command.SeekBy(120))
        commandsOf("avance la vidéo de 5 minutes et 30 secondes") shouldBe listOf(Command.SeekBy(330))
        commandsOf("recule de trente secondes") shouldBe listOf(Command.SeekBy(-30))
        commandsOf("reviens en arrière de 1 minute") shouldBe listOf(Command.SeekBy(-60))
        commandsOf("avance de 10 minutes et mets pause") shouldBe listOf(Command.SeekBy(600), Media(MediaAction.PAUSE))
    }

    @Test
    fun `volume levels stay volume, not positions`() {
        commandsOf("monte le son à 70") shouldBe listOf(Command.SetVolume(70))
        commandsOf("baisse le son à 10") shouldBe listOf(Command.SetVolume(10))
        commandsOf("monte le son de 50") shouldBe listOf(Command.AdjustVolume(50))
        commandsOf("éteins dans 30 minutes et mets pause") shouldBe listOf(SleepTimer(30), Media(MediaAction.PAUSE))
        interpret("mets à 40") shouldBe Interpretation.NotUnderstood()
        interpret("avance de beaucoup") shouldBe Interpretation.NotUnderstood()
    }

    @Test
    fun `announcements keep the user's own words`() {
        commandsOf("Dis à tout le monde que le dîner est prêt") shouldBe listOf(Command.Announce("le dîner est prêt"))
        commandsOf("annonce qu'on part dans 10 minutes") shouldBe listOf(Command.Announce("on part dans 10 minutes"))
        commandsOf("préviens la famille que Papa arrive") shouldBe listOf(Command.Announce("Papa arrive"))
        commandsOf("affiche bonne nuit") shouldBe listOf(ShowMessage("bonne nuit"))
    }

    @Test
    fun `spoken reminders keep the user's words and understand French times`() {
        commandsOf("Rappelle-moi à 18 h 30 de sortir le linge") shouldBe listOf(Command.Remind(18 * 60 + 30, "sortir le linge"))
        commandsOf("rappelle moi a 18h de sortir le linge") shouldBe listOf(Command.Remind(18 * 60, "sortir le linge"))
        commandsOf("rappelle à tout le monde à vingt et une heures que demain il y a école") shouldBe
            listOf(Command.Remind(21 * 60, "demain il y a école"))
        commandsOf("Tous les jours à 7 h rappelle-moi de prendre mes médicaments") shouldBe
            listOf(Command.Remind(7 * 60, "prendre mes médicaments", daily = true))
        commandsOf("rappelle-moi chaque soir à 21 h 15 d'éteindre le four") shouldBe
            listOf(Command.Remind(21 * 60 + 15, "éteindre le four", daily = true))
        commandsOf("rappelle-moi de sortir le linge à six heures du soir") shouldBe listOf(Command.Remind(18 * 60, "sortir le linge"))
        commandsOf("rappelle-moi à dix huit heures trente d'appeler mamie") shouldBe
            listOf(Command.Remind(18 * 60 + 30, "appeler mamie"))
        commandsOf("rappelle-moi à 7 h et demie de partir") shouldBe listOf(Command.Remind(7 * 60 + 30, "partir"))
        commandsOf("rappelle-moi à 7 h moins le quart de partir") shouldBe listOf(Command.Remind(6 * 60 + 45, "partir"))
        commandsOf("rappelle-moi à midi de manger") shouldBe listOf(Command.Remind(12 * 60, "manger"))
        commandsOf("rappelle-moi à minuit et demie de dormir") shouldBe listOf(Command.Remind(30, "dormir"))
    }

    @Test
    fun `a reminder without a valid time is not guessed`() {
        interpret("rappelle-moi à 25 h de dormir").shouldBeInstanceOf<Interpretation.NotUnderstood>()
        interpret("rappelle-moi de sortir le linge").shouldBeInstanceOf<Interpretation.NotUnderstood>()
        // Day words would be silently ignored: refused rather than set for the wrong day.
        interpret("rappelle-moi de sortir le linge demain à 8 h").shouldBeInstanceOf<Interpretation.NotUnderstood>()
        interpret("rappelle-moi à 8 h vendredi d'appeler mamie").shouldBeInstanceOf<Interpretation.NotUnderstood>()
    }

    @Test
    fun `evening words, quarter hours, one o'clock and minutes to the hour`() {
        commandsOf("tous les soirs à 8 h rappelle-moi de fermer les volets") shouldBe
            listOf(Command.Remind(20 * 60, "fermer les volets", daily = true))
        commandsOf("rappelle-moi ce soir à 8 h de fermer les volets") shouldBe listOf(Command.Remind(20 * 60, "fermer les volets"))
        commandsOf("rappelle-moi à 8 h ce soir de fermer les volets") shouldBe listOf(Command.Remind(20 * 60, "fermer les volets"))
        commandsOf("rappelle-moi à 7 h et quart de partir") shouldBe listOf(Command.Remind(7 * 60 + 15, "partir"))
        commandsOf("rappelle-moi à une heure de manger") shouldBe listOf(Command.Remind(60, "manger"))
        commandsOf("rappelle-moi à 6 h moins 10 de partir") shouldBe listOf(Command.Remind(5 * 60 + 50, "partir"))
    }

    @Test
    fun `a reminder keeps its own "et" and commas`() {
        commandsOf("rappelle-moi à 18 h d'acheter du pain et du lait") shouldBe
            listOf(Command.Remind(18 * 60, "acheter du pain et du lait"))
        commandsOf("Rappelle-moi à 18 h : pain, lait, œufs") shouldBe listOf(Command.Remind(18 * 60, "pain, lait, œufs"))
        // Two real commands are still two commands.
        commandsOf("pause et lance youtube") shouldBe listOf(Media(MediaAction.PAUSE), LaunchApp(KnownApp.YOUTUBE))
    }

    @Test
    fun `a dot ends a clause, except before a web suffix`() {
        commandsOf("pause.lance youtube") shouldBe listOf(Media(MediaAction.PAUSE), LaunchApp(KnownApp.YOUTUBE))
        commandsOf("Pause. Lance YouTube") shouldBe listOf(Media(MediaAction.PAUSE), LaunchApp(KnownApp.YOUTUBE))
        commandsOf("ouvre France.TV") shouldBe listOf(LaunchApp(KnownApp.FRANCE_TV))
    }

    @Test
    fun `does not read numbers inside search queries`() {
        commandsOf("cherche les quatre saisons") shouldBe listOf(Command.FindVideos("les quatre saisons"))
    }

    /**
     * Free phrasings the rules must leave to the LLM. With rules first (ExactFirstInterpreter), a too broad new rule
     * would silently take them over and run the wrong command: add here any phrase the model is meant to read.
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(
        strings = [
            "on se regarde des vidéos de chats",
            "c'est un peu trop fort",
            "appuie sur pause",
            "appuie sur lecture",
            "choisis un dessin animé",
            "va tout en bas",
            "clique sur la",
            "mets-nous un truc sympa",
        ],
    )
    fun `free phrasings are left to the LLM`(text: String) {
        interpret(text).shouldBeInstanceOf<Interpretation.NotUnderstood>()
    }

    companion object {
        /** Free channel apps (wave 2, n°11). */
        @JvmStatic
        fun channelApps(): List<Arguments> =
            listOf(
                arguments("mets Arte", LaunchApp(KnownApp.ARTE)),
                arguments("mets la chaîne Arte", LaunchApp(KnownApp.ARTE)),
                arguments("lance France TV", LaunchApp(KnownApp.FRANCE_TV)),
                arguments("ouvre francetv", LaunchApp(KnownApp.FRANCE_TV)),
                arguments("ouvre France.tv", LaunchApp(KnownApp.FRANCE_TV)),
                arguments("lance Pluto TV", LaunchApp(KnownApp.PLUTO_TV)),
                arguments("ouvre plutotv", LaunchApp(KnownApp.PLUTO_TV)),
                arguments("démarre Molotov", LaunchApp(KnownApp.MOLOTOV)),
                arguments("lance Jellyfin", LaunchApp(KnownApp.JELLYFIN)),
            )

        /** The voice remote (J17): keys and clicks in any app. */
        @JvmStatic
        fun navigation(): List<Arguments> =
            listOf(
                arguments("flèche bas", Command.Navigate(NavKey.DOWN)),
                arguments("descends trois fois", Command.Navigate(NavKey.DOWN, 3)),
                arguments("flèche droite 2 fois", Command.Navigate(NavKey.RIGHT, 2)),
                arguments("va à gauche", Command.Navigate(NavKey.LEFT)),
                arguments("vers le haut", Command.Navigate(NavKey.UP)),
                arguments("valide", Command.Navigate(NavKey.OK)),
                arguments("appuie sur entrée", Command.Navigate(NavKey.OK)),
                arguments("retour", Command.Navigate(NavKey.BACK)),
                arguments("touche retour", Command.Navigate(NavKey.BACK)),
                arguments("vers le bas", Command.Navigate(NavKey.DOWN)),
                // Already taken: "descends" alone lowers the volume, "reviens en arrière" seeks back.
                arguments("descends", AdjustVolume(-10)),
                arguments("reviens en arrière", Media(MediaAction.SEEK_BACK)),
                arguments("va à l'accueil", Command.Navigate(NavKey.HOME)),
                arguments("clique sur Profil", Command.ClickText("Profil")),
                arguments("sélectionne Paramètres", Command.ClickText("Paramètres")),
                arguments("appuie sur le bouton Films de famille", Command.ClickText("Films de famille")),
                // "ok" is a filler word: never a click on the word "sur".
                arguments("clique sur OK", Command.Navigate(NavKey.OK)),
                arguments("appuie sur ok", Command.Navigate(NavKey.OK)),
                arguments("appuie sur le bouton retour", Command.Navigate(NavKey.BACK)),
            )

        @JvmStatic
        fun singleCommands(): List<Arguments> =
            listOf(
                arguments("monte le son", AdjustVolume(10)),
                arguments("augmente le volume", AdjustVolume(10)),
                arguments("baisse le son", AdjustVolume(-10)),
                arguments("diminue le volume", AdjustVolume(-10)),
                arguments("plus fort", AdjustVolume(10)),
                arguments("moins fort", AdjustVolume(-10)),
                arguments("un peu plus fort", AdjustVolume(10)),
                arguments("un peu moins fort", AdjustVolume(-10)),
                arguments("beaucoup plus fort", AdjustVolume(20)),
                arguments("beaucoup moins fort", AdjustVolume(-20)),
                arguments("baisse beaucoup le son", AdjustVolume(-20)),
                arguments("monte le son de 15", AdjustVolume(15)),
                arguments("mets le son à 40", SetVolume(40)),
                arguments("volume 40", SetVolume(40)),
                arguments("son à 40 %", SetVolume(40)),
                arguments("son à 40%", SetVolume(40)),
                arguments("monte le volume à 70", SetVolume(70)),
                arguments("coupe le son", SetVolume(0)),
                arguments("silence", SetVolume(0)),
                arguments("mute", SetVolume(0)),
                arguments("lance YouTube", LaunchApp(KnownApp.YOUTUBE)),
                arguments("ouvre Netflix", LaunchApp(KnownApp.NETFLIX)),
                arguments("démarre Kodi", LaunchApp(KnownApp.KODI)),
                arguments("mets SmartTube", LaunchApp(KnownApp.SMARTTUBE)),
                arguments("lance smart tube", LaunchApp(KnownApp.SMARTTUBE)),
                arguments("ouvre l'appli you tube", LaunchApp(KnownApp.YOUTUBE)),
                arguments("cherche lofi hip hop sur YouTube", Search(KnownApp.YOUTUBE, "lofi hip hop")),
                arguments("recherche recette de crêpes", Command.FindVideos("recette de crêpes")),
                arguments("cherche Stranger Things sur Netflix", Search(KnownApp.NETFLIX, "Stranger Things")),
                arguments("cherche sur Netflix la casa de papel", Search(KnownApp.NETFLIX, "la casa de papel")),
                arguments("pause", Media(MediaAction.PAUSE)),
                arguments("mets en pause", Media(MediaAction.PAUSE)),
                arguments("reprends", Media(MediaAction.PLAY)),
                arguments("reprends la lecture", Media(MediaAction.PLAY)),
                arguments("lecture", Media(MediaAction.PLAY)),
                arguments("play", Media(MediaAction.PLAY)),
                arguments("continue", Media(MediaAction.PLAY)),
                arguments("avance", Media(MediaAction.SEEK_FWD)),
                arguments("avance de 30 secondes", Command.SeekBy(30)),
                arguments("avance rapide", Media(MediaAction.SEEK_FWD)),
                arguments("recule", Media(MediaAction.SEEK_BACK)),
                arguments("reviens en arrière", Media(MediaAction.SEEK_BACK)),
                arguments("reviens un peu en arrière", Media(MediaAction.SEEK_BACK)),
                arguments("éteins dans 30 minutes", SleepTimer(30)),
                arguments("mets en veille dans 1 heure", SleepTimer(60)),
                arguments("minuteur 45 min", SleepTimer(45)),
                arguments("minuteur 45min", SleepTimer(45)),
                arguments("éteins dans 1h30", SleepTimer(90)),
                arguments("éteins dans une heure et demie", SleepTimer(90)),
                arguments("éteins dans une demi-heure", SleepTimer(30)),
                arguments("dans 20 minutes éteins-toi", SleepTimer(20)),
                arguments("mets un minuteur de 2 heures", SleepTimer(120)),
                arguments("mode film", RunMacro("mode film")),
                arguments("affiche bonne nuit", ShowMessage("bonne nuit")),
            )

        @JvmStatic
        fun numbersInWords(): List<Arguments> =
            listOf(
                arguments("mets le son à dix", SetVolume(10)),
                arguments("volume vingt", SetVolume(20)),
                arguments("mets le son à trente", SetVolume(30)),
                arguments("son à quarante", SetVolume(40)),
                arguments("mets le volume à cinquante", SetVolume(50)),
                arguments("mets le son à soixante", SetVolume(60)),
                arguments("mets le son à soixante-dix", SetVolume(70)),
                arguments("mets le son à quatre-vingt", SetVolume(80)),
                arguments("mets le son à quatre-vingts", SetVolume(80)),
                arguments("mets le son à quatre-vingt-dix", SetVolume(90)),
                arguments("mets le son à cent", SetVolume(100)),
                arguments("mets le son à vingt et un", SetVolume(21)),
                arguments("mets le son à soixante et onze", SetVolume(71)),
                arguments("mets le son à trente-cinq", SetVolume(35)),
                arguments("éteins dans quarante-cinq minutes", SleepTimer(45)),
                arguments("éteins dans deux heures", SleepTimer(120)),
                arguments("monte le son de vingt", AdjustVolume(20)),
            )
    }

    @Test
    fun `recitation by surah name or number, from a verse, and stopped by voice`() {
        commandsOf("récite la sourate Yassine") shouldBe listOf(Command.Recite(36))
        commandsOf("mets la sourate Ya Sin") shouldBe listOf(Command.Recite(36))
        commandsOf("récite-moi la sourate al-Kahf à partir du verset dix") shouldBe listOf(Command.Recite(18, 10))
        commandsOf("lis la sourate trente six") shouldBe listOf(Command.Recite(36))
        commandsOf("récite la Fatiha") shouldBe listOf(Command.Recite(1))
        commandsOf("récite la sourate de la caverne") shouldBe listOf(Command.Recite(18))
        commandsOf("arrête la récitation") shouldBe listOf(Command.Media(MediaAction.PAUSE))
        // An unknown name is never turned into some other surah.
        (interpret("récite la sourate inexistante") as? Interpretation.Understood)
            ?.commands
            .orEmpty()
            .filterIsInstance<Command.Recite>()
            .shouldBeEmpty()
    }

    @Test
    fun `video grid by search or channel, then numbers and browsing only while it is on screen`() {
        commandsOf("cherche des vidéos de chats") shouldBe listOf(Command.FindVideos("chats"))
        commandsOf("montre la chaîne de Cuisine Ensemble") shouldBe listOf(Command.FindVideos("Cuisine Ensemble", fromChannel = true))
        commandsOf("montre-moi les vidéos de la chaîne MrBeast") shouldBe listOf(Command.FindVideos("MrBeast", fromChannel = true))
        commandsOf("mets une vidéo de chats") shouldBe listOf(PlayVideo("chats"))

        val grid = AvailableActions(KnownApp.entries.toSet(), emptySet(), gridVideos = 20)

        fun onGrid(text: String) = interpret(text, grid).shouldBeInstanceOf<Interpretation.Understood>().commands
        onGrid("mets la 5") shouldBe listOf(Command.PickVideo(5))
        onGrid("la douze") shouldBe listOf(Command.PickVideo(12))
        onGrid("numéro 3") shouldBe listOf(Command.PickVideo(3))
        onGrid("lance la vidéo 7") shouldBe listOf(Command.PickVideo(7))
        onGrid("page suivante") shouldBe listOf(Command.BrowseVideos(BrowseAction.NEXT_PAGE))
        onGrid("suivant") shouldBe listOf(Command.BrowseVideos(BrowseAction.NEXT_PAGE))
        onGrid("page précédente") shouldBe listOf(Command.BrowseVideos(BrowseAction.PREVIOUS_PAGE))
        onGrid("trie par popularité") shouldBe listOf(Command.BrowseVideos(BrowseAction.MOST_VIEWED))
        onGrid("les plus vues") shouldBe listOf(Command.BrowseVideos(BrowseAction.MOST_VIEWED))
        onGrid("ordre normal") shouldBe listOf(Command.BrowseVideos(BrowseAction.FIRST_ORDER))
        onGrid("ferme la liste") shouldBe listOf(Command.BrowseVideos(BrowseAction.CLOSE))
        // No grid: "mets la 5" is not a video number.
        (interpret("mets la 5") as? Interpretation.Understood)
            ?.commands
            .orEmpty()
            .filterIsInstance<Command.PickVideo>()
            .shouldBeEmpty()
    }
}
