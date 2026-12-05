package dev.vizyovoice.hub.di

import android.util.Log
import dev.vizyovoice.adapters.android.AccessibilityNavigation
import dev.vizyovoice.adapters.android.AccessibilitySleepTimer
import dev.vizyovoice.adapters.android.AndroidAppLauncher
import dev.vizyovoice.adapters.android.AndroidDebugBridge
import dev.vizyovoice.adapters.android.AndroidMedia
import dev.vizyovoice.adapters.android.AndroidOverlay
import dev.vizyovoice.adapters.android.AndroidRecitation
import dev.vizyovoice.adapters.android.AndroidScreen
import dev.vizyovoice.adapters.android.AndroidVideoGrid
import dev.vizyovoice.adapters.android.AndroidVolume
import dev.vizyovoice.adapters.android.AndroidWavPlayer
import dev.vizyovoice.adapters.http.HouseholdServices
import dev.vizyovoice.adapters.http.HttpDependencies
import dev.vizyovoice.adapters.http.HttpSecurity
import dev.vizyovoice.adapters.http.VizyoHttpServer
import dev.vizyovoice.adapters.mawaqit.MawaqitPrayerTimes
import dev.vizyovoice.adapters.ollama.OllamaAnswerer
import dev.vizyovoice.adapters.ollama.OllamaConfig
import dev.vizyovoice.adapters.ollama.OllamaInterpreter
import dev.vizyovoice.adapters.quran.AlQuranCloud
import dev.vizyovoice.adapters.rules.RulesInterpreter
import dev.vizyovoice.adapters.storage.DataStoreStorage
import dev.vizyovoice.adapters.storage.SettingsStore
import dev.vizyovoice.adapters.voice.PiperSpeech
import dev.vizyovoice.adapters.weather.OpenMeteoWeather
import dev.vizyovoice.adapters.youtube.YouTubeVideoFinder
import dev.vizyovoice.domain.model.MediaAction
import dev.vizyovoice.domain.port.inbound.ExecuteCommand
import dev.vizyovoice.domain.port.inbound.GetStatus
import dev.vizyovoice.domain.port.inbound.HandleUtterance
import dev.vizyovoice.domain.port.inbound.HomeBoard
import dev.vizyovoice.domain.port.inbound.ManageKidMode
import dev.vizyovoice.domain.port.inbound.ManageMacros
import dev.vizyovoice.domain.port.inbound.ManagePrayerAlerts
import dev.vizyovoice.domain.port.inbound.ManageRoutines
import dev.vizyovoice.domain.port.inbound.ObserveFeedback
import dev.vizyovoice.domain.port.inbound.PairDevice
import dev.vizyovoice.domain.port.inbound.ShowOnScreen
import dev.vizyovoice.domain.port.outbound.AnswerPort
import dev.vizyovoice.domain.port.outbound.AppLauncherPort
import dev.vizyovoice.domain.port.outbound.Clock
import dev.vizyovoice.domain.port.outbound.DebugBridgePort
import dev.vizyovoice.domain.port.outbound.InterpreterPort
import dev.vizyovoice.domain.port.outbound.KidModeStorePort
import dev.vizyovoice.domain.port.outbound.MediaPort
import dev.vizyovoice.domain.port.outbound.NavigationPort
import dev.vizyovoice.domain.port.outbound.OverlayPort
import dev.vizyovoice.domain.port.outbound.PlaybackStatePort
import dev.vizyovoice.domain.port.outbound.PrayerTimesPort
import dev.vizyovoice.domain.port.outbound.QuranPort
import dev.vizyovoice.domain.port.outbound.RecitationPort
import dev.vizyovoice.domain.port.outbound.ScreenPort
import dev.vizyovoice.domain.port.outbound.SecretGenerator
import dev.vizyovoice.domain.port.outbound.SpeechPort
import dev.vizyovoice.domain.port.outbound.StoragePort
import dev.vizyovoice.domain.port.outbound.TimerPort
import dev.vizyovoice.domain.port.outbound.VideoFinderPort
import dev.vizyovoice.domain.port.outbound.VideoGridPort
import dev.vizyovoice.domain.port.outbound.VolumePort
import dev.vizyovoice.domain.port.outbound.WeatherPort
import dev.vizyovoice.domain.service.AnswerService
import dev.vizyovoice.domain.service.AssistantActions
import dev.vizyovoice.domain.service.AvailableActionsProvider
import dev.vizyovoice.domain.service.CommandExecutor
import dev.vizyovoice.domain.service.CommandPipeline
import dev.vizyovoice.domain.service.CommandValidator
import dev.vizyovoice.domain.service.DebugBridgeGuard
import dev.vizyovoice.domain.service.ExactFirstInterpreter
import dev.vizyovoice.domain.service.ExecuteCommandService
import dev.vizyovoice.domain.service.FallbackInterpreter
import dev.vizyovoice.domain.service.FeedbackHub
import dev.vizyovoice.domain.service.GetStatusService
import dev.vizyovoice.domain.service.HandleUtteranceService
import dev.vizyovoice.domain.service.HomeService
import dev.vizyovoice.domain.service.KidModeService
import dev.vizyovoice.domain.service.KidSafeFinder
import dev.vizyovoice.domain.service.ManageMacrosService
import dev.vizyovoice.domain.service.ManageRoutinesService
import dev.vizyovoice.domain.service.NavigationService
import dev.vizyovoice.domain.service.PairDeviceService
import dev.vizyovoice.domain.service.PrayerAlertService
import dev.vizyovoice.domain.service.PrayerService
import dev.vizyovoice.domain.service.Prefetch
import dev.vizyovoice.domain.service.QuranService
import dev.vizyovoice.domain.service.RoutineScheduler
import dev.vizyovoice.domain.service.SecureSecretGenerator
import dev.vizyovoice.domain.service.ShowOnScreenService
import dev.vizyovoice.domain.service.VideoGridState
import dev.vizyovoice.domain.service.VideoPickerService
import dev.vizyovoice.domain.service.WeatherService
import dev.vizyovoice.hub.service.MdnsAdvertiser
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module
import java.io.File

private object SystemClock : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

/** Composition root of the projector app: the only place that knows every adapter. */
fun hubModule(version: String) =
    module {
        // Last-resort net: a failing background job is logged, never allowed to crash the hub in a restart loop.
        single {
            CoroutineScope(
                SupervisorJob() + Dispatchers.IO +
                    CoroutineExceptionHandler { _, e -> Log.e("VizyoHub", "Background job failed", e) },
            )
        }

        // Outbound adapters
        single { DataStoreStorage.create(File(androidContext().filesDir, "vizyo.preferences_pb"), get()) }
        single<StoragePort> { get<DataStoreStorage>() }
        single<KidModeStorePort> { get<DataStoreStorage>() }
        single<SettingsStore> { get<DataStoreStorage>() }
        devicePorts()
        // The remote's keys on the grid run as commands, resolved lazily: the executor itself needs the grid.
        single<VideoGridPort> {
            AndroidVideoGrid(
                androidContext(),
            ) { command -> get<CoroutineScope>().launch { get<ExecuteCommand>()(command) } }
        }
        singleOf(::VideoPickerService) { bind<VideoGridState>() }
        single<Clock> { SystemClock }
        single<SecretGenerator> { SecureSecretGenerator() }
        interpreters()

        // Domain
        assistantServices()
        singleOf(::CommandValidator)
        singleOf(::CommandExecutor)
        single { FeedbackHub(get(), get<SpeechPort>()) }
        single<ObserveFeedback> { get<FeedbackHub>() }
        singleOf(::AvailableActionsProvider)
        singleOf(::CommandPipeline)
        singleOf(::HandleUtteranceService) { bind<HandleUtterance>() }
        singleOf(::ExecuteCommandService) { bind<ExecuteCommand>() }
        singleOf(::ManageMacrosService) { bind<ManageMacros>() }
        singleOf(::PairDeviceService) { bind<PairDevice>() }
        singleOf(::ShowOnScreenService) { bind<ShowOnScreen>() }
        single<GetStatus> { GetStatusService(version, get(), get(), get(), get()) }

        // Inbound adapter
        single {
            HttpDependencies(
                get(),
                get(),
                get(),
                get(),
                get(),
                pairDevice = get(),
                household =
                    HouseholdServices(
                        showOnScreen = get(),
                        manageRoutines = get(),
                        managePrayerAlerts = get(),
                        manageKidMode = get(),
                    ),
            )
        }
        single { VizyoHttpServer(get(), HttpSecurity.standard(get())) }
        single { MdnsAdvertiser(androidContext()) }
    }

/** The projector itself: volume, apps, media, screen, sleep timer, voice remote. */
private fun Module.devicePorts() {
    single<VolumePort> { AndroidVolume(androidContext()) }
    single<AppLauncherPort> { AndroidAppLauncher(androidContext()) }
    single { AndroidMedia(androidContext()) }
    single<MediaPort> { get<AndroidMedia>() }
    single<PlaybackStatePort> { get<AndroidMedia>() }
    single<OverlayPort> { AndroidOverlay(androidContext()) }
    single<ScreenPort> { AndroidScreen(androidContext()) }
    speechServices()
    single<TimerPort> {
        val media = get<MediaPort>()
        AccessibilitySleepTimer(scope = get(), beforeLock = { media.send(MediaAction.PAUSE) })
    }
    // Kid mode filters every voice search by channel, the grid's and the direct "mets une vidéo de…".
    single<VideoFinderPort> { KidSafeFinder(YouTubeVideoFinder.create()) { get<KidModeService>().settings() } }
    single<NavigationPort> { AccessibilityNavigation() }
}

/** Spoken answers and announcements: Piper on the PC, played on the projector. */
private fun Module.interpreters() {
    single {
        val settings = get<SettingsStore>()
        OllamaInterpreter.create { settings.settings.first().let { OllamaConfig(it.ollamaUrl, it.model) } }
    }
    single<AnswerPort> {
        val settings = get<SettingsStore>()
        OllamaAnswerer.create { settings.settings.first().let { OllamaConfig(it.ollamaUrl, it.model) } }
    }
    // Chain of responsibility: local LLM first, French rules when it is offline or does not understand.
    single<InterpreterPort> {
        val rules = RulesInterpreter()
        ExactFirstInterpreter(
            exact = rules,
            general = FallbackInterpreter(primary = get<OllamaInterpreter>(), fallback = rules),
            validator = get(),
        )
    }
}

private fun Module.speechServices() {
    single { AndroidWavPlayer(androidContext()) }
    single<SpeechPort> {
        val settings = get<SettingsStore>()
        val player = get<AndroidWavPlayer>()
        PiperSpeech.create(
            baseUrl = {
                settings.settings
                    .first()
                    .voiceUrl
                    .takeIf { it.isNotBlank() }
            },
            player = player::play,
            scope = get(),
        )
    }
}

/** Wave 2 assistant: network ADB guard, prayer times, routines and reminders. */
private fun Module.assistantServices() {
    single<DebugBridgePort> { AndroidDebugBridge(androidContext()) }
    single {
        val settings = get<SettingsStore>()
        MawaqitPrayerTimes.create(
            slug = { settings.settings.first().mawaqitSlug },
            cacheFile = File(androidContext().filesDir, "mawaqit.json"),
        )
    }
    single<PrayerTimesPort> { get<MawaqitPrayerTimes>() }
    single<QuranPort> { AlQuranCloud.create(File(androidContext().filesDir, "quran")) }
    single<RecitationPort> { AndroidRecitation(androidContext()) }
    singleOf(::QuranService)
    single {
        val settings = get<SettingsStore>()
        DebugBridgeGuard(get(), get(), get()) { settings.settings.first().debugAutoOffMinutes }
    }
    singleOf(::PrayerService)
    single<WeatherPort> { OpenMeteoWeather.create() }
    singleOf(::AnswerService) { bind<Prefetch>() }
    singleOf(::WeatherService)
    singleOf(::HomeService) { bind<HomeBoard>() }
    single { ManageRoutinesService(get(), get(), get()) } bind ManageRoutines::class
    singleOf(::RoutineScheduler)
    singleOf(::PrayerAlertService) { bind<ManagePrayerAlerts>() }
    singleOf(::NavigationService)
    single { KidModeService(get(), get(), get(), get(), get(), get()) } bind ManageKidMode::class
    single<AssistantActions> {
        AssistantActions.of(
            get<DebugBridgeGuard>(),
            get<WeatherService>(),
            get<PrayerService>(),
            get<ManageRoutinesService>(),
            get<QuranService>(),
            get<AnswerService>(),
            get<VideoPickerService>(),
            get<ShowOnScreenService>(),
            get<NavigationService>(),
        )
    }
}
