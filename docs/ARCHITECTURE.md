# Architecture

VizyoVoice suit une architecture hexagonale (ports et adaptateurs). Le domaine est au centre, en Kotlin/JVM pur. Il ne connaît ni Android, ni Ktor, ni Ollama. Tout le reste dépend de lui, jamais l'inverse. Un test Konsist (`core/domain/src/test/.../ArchitectureTest.kt`) fait échouer le build si le domaine importe `android.*`, `androidx.*`, `io.ktor.*`, `org.koin.*` ou un adaptateur.

```mermaid
flowchart LR
    subgraph Phone["Téléphone : VizyoRemote"]
        Mic[SpeechRecognizer fr-FR] --> Client[Client Ktor OkHttp]
        Buttons[Boutons rapides] --> Client
    end

    subgraph Hub["Projecteur : VizyoHub"]
        HTTP["in-http<br/>Ktor CIO :8765<br/>gardes IP / débit / Bearer"]
        subgraph Domain[":core:domain"]
            UC["Cas d'usage<br/>HandleUtterance, ExecuteCommand,<br/>ManageMacros, PairDevice, GetStatus"]
            Val[CommandValidator]
            Exe[CommandExecutor]
            UC --> Val --> Exe
        end
        Ollama["out-llm-ollama"]
        Rules["out-llm-rules"]
        Android["out-android<br/>volume, applis, médias,<br/>overlay, minuteur"]
        Store["out-storage<br/>DataStore"]
        YT["out-youtube<br/>page de résultats + RSS"]
        HTTP --> UC
        UC -. InterpreterPort .-> Ollama
        UC -. InterpreterPort .-> Rules
        Exe -. ports matériels .-> Android
        UC -. StoragePort .-> Store
        Exe -. VideoFinderPort .-> YT
    end

    PC[("Ollama sur le PC<br/>qwen3.5:4b")]
    Client -- "REST + WebSocket" --> HTTP
    Ollama -- "/api/chat + tools" --> PC
```

## Modules

| Module | Type | Rôle | Dépend de |
|---|---|---|---|
| `:core:domain` | Kotlin/JVM | Modèles (`Command`, `KnownApp`, `Feedback`…), erreurs métier, ports, cas d'usage, validation | rien (coroutines seulement) |
| `:core:contracts` | Kotlin/JVM | DTO partagés téléphone ↔ projecteur, routes, `Json` | rien |
| `:adapters:in-http` | Kotlin/JVM | Serveur Ktor CIO : REST, WebSocket, sécurité, mapping DTO ↔ domaine | domain, contracts |
| `:adapters:out-llm-ollama` | Kotlin/JVM | `InterpreterPort` par tool calling sur `/api/chat` | domain |
| `:adapters:out-llm-rules` | Kotlin/JVM | `InterpreterPort` à règles en français (repli hors ligne) | domain |
| `:adapters:out-storage` | Kotlin/JVM | `StoragePort` et réglages sur DataStore Preferences | domain |
| `:adapters:out-youtube` | Kotlin/JVM | `VideoFinderPort` : trouve une vidéo YouTube sans clé d'API (page de résultats, flux RSS de la chaîne) | domain |
| `:adapters:out-mawaqit` | Kotlin/JVM | `PrayerTimesPort` : horaires de la mosquée lus sur sa page Mawaqit, mis en cache | domain |
| `:adapters:out-quran` | Kotlin/JVM | `QuranPort` : sourates (texte Uthmani, Hamidullah, audio Alafasy) d'AlQuranCloud, gardées sur disque | domain |
| `:adapters:out-weather` | Kotlin/JVM | `WeatherPort` : Open-Meteo, sans clé | domain |
| `:adapters:out-voice` | Kotlin/JVM | `SpeechPort` : phrase envoyée au serveur Piper du PC, WAV joué sur le projecteur | domain |
| `:adapters:out-android` | Android library | Volume, lancement d'applis, médias, overlay, écran plein (messages, photos, prières), récitation, grille de vidéos, ADB réseau, minuteur de veille et télécommande à la voix (accessibilité) | domain |
| `:app-projector` | Android app (minSdk 30) | VizyoHub : composition Koin, service foreground, UI Compose TV | domain + tous les adaptateurs |
| `:app-remote` | Android app (minSdk 26) | VizyoRemote : micro, boutons, macros, appairage | contracts seulement |
| `:eval` | Kotlin/JVM | Mesure la précision des interpréteurs sur `eval/utterances.csv` | domain, rules, ollama |

## Ports

**Entrants** (appelés par `in-http` et l'UI du projecteur) : `HandleUtterance`, `ExecuteCommand`, `ManageMacros`, `PairDevice`, `GetStatus`, `ObserveFeedback`, `ShowOnScreen`, `ManageRoutines`, `ManagePrayerAlerts`, `ManageKidMode`, `HomeBoard`.

**Sortants** (implémentés par les adaptateurs) :

| Port | Adaptateur |
|---|---|
| `InterpreterPort` | `RulesInterpreter` d'abord (`ExactFirstInterpreter`), puis `OllamaInterpreter` avec repli sur les règles (`FallbackInterpreter`) |
| `VolumePort` | `AndroidVolume` (`AudioManager`, `STREAM_MUSIC`) |
| `AppLauncherPort` | `AndroidAppLauncher` (`getLaunchIntentForPackage`, recherche et lecture YouTube par URL) |
| `MediaPort` | `AndroidMedia` : touches média (`dispatchMediaKeyEvent`) et déplacement dans la vidéo par la session média du lecteur (`MediaController.seekTo`) |
| `OverlayPort` | `AndroidOverlay` (`TYPE_APPLICATION_OVERLAY`, repli sur un Toast) |
| `TimerPort` | `AccessibilitySleepTimer` (`GLOBAL_ACTION_LOCK_SCREEN`) |
| `VideoFinderPort` | `YouTubeVideoFinder` (Ktor client, délai de 6 s, `null` en cas d'échec), enveloppé par `KidSafeFinder` (chaînes autorisées du mode enfant) |
| `StoragePort`, `KidModeStorePort` | `DataStoreStorage` |
| `PlaybackStatePort` | `AndroidMedia` (sessions média qui jouent, pour le temps d'écran du mode enfant) |
| `NavigationPort` | `AccessibilityNavigation` (actions globales, focus des nœuds, clic sur un texte) |
| `ScreenPort`, `RecitationPort`, `VideoGridPort`, `DebugBridgePort` | `AndroidScreen`, `AndroidRecitation`, `AndroidVideoGrid`, `AndroidDebugBridge` |
| `PrayerTimesPort`, `QuranPort`, `WeatherPort` | `MawaqitPrayerTimes`, `AlQuranCloud`, `OpenMeteoWeather` |
| `SpeechPort` | `PiperSpeech` (voix du PC) |
| `AnswerPort` | `OllamaAnswerer` (questions générales, sans outils) |
| `Clock`, `SecretGenerator` | horloge système, `SecureRandom` |

Les noms de paquets Android (`com.google.android.youtube.tv`…) vivent uniquement dans `out-android/KnownPackages.kt`.

## Flux d'une phrase, de bout en bout

```mermaid
sequenceDiagram
    actor U as Utilisateur
    participant R as VizyoRemote
    participant H as in-http
    participant D as HandleUtterance
    participant O as Ollama (PC)
    participant L as Règles
    participant A as out-android

    U->>R: « mets le son à 30 et lance YouTube »
    R->>H: POST /v1/utterances {text} + Bearer
    H->>H: IP privée ? débit ≤ 10/s ? jeton valide ?
    H->>D: handle(text)
    D->>L: interpret(text), formulations fixes
    alt les règles comprennent toute la phrase et chaque commande est valide
        L-->>D: set_volume(30), launch_app(YOUTUBE)
    else phrase libre (« c'est trop fort »)
        D->>O: /api/chat + tools (timeout 2,5 s)
        alt Ollama répond avec des tool calls valides
            O-->>D: adjust_volume(-10)
        else hors ligne, timeout, JSON invalide, outil inconnu
            D->>L: interpret(text)
            L-->>D: commandes ou non compris (offline = true)
        end
    end
    D->>D: CommandPlan : retire un lancement d'appli rendu inutile par une recherche ou une lecture
    D->>D: CommandValidator : bornes, liste blanche, ≤ 5 commandes
    D->>A: exécution dans l'ordre (mutex)
    A-->>D: résultat de chaque commande
    D-->>H: Feedback « Volume 30 %, YouTube lancé »
    H-->>R: 200 FeedbackDto
    D--)R: même Feedback sur WebSocket /v1/events
    D--)A: overlay sur l'écran projeté
```

Points clés :

1. **Les formulations fixes d'abord.** « monte le son à 70 » ou « avance de 2 minutes » sont lues par les règles, sans IA : l'action est exactement celle demandée, en 0,1 à 0,3 s. L'IA ne traite que les phrases libres (ADR-012).
1. **L'IA choisit, le domaine décide.** Ollama ne voit qu'une liste fermée d'outils, limitée aux applis installées et aux macros existantes. Sa réponse est convertie en `Command`, puis validée comme n'importe quelle autre entrée. Aucun texte de l'IA n'est exécuté.
2. **Tout ou rien.** Une seule commande invalide rejette toute la phrase, avec un message en français (`DomainError`). Le contenu des macros est validé avant la première action.
3. **Pas d'exception métier.** Les erreurs sont des valeurs (`Outcome`, `DomainError`). Les pannes d'infrastructure sont converties par `safely` (ADR-008).
4. **Exécution en série.** Un `Mutex` empêche deux phrases simultanées d'entrelacer leurs lectures et écritures du volume.

## Sécurité (in-http)

Ordre des gardes : réseau privé → limite de débit → taille du corps sur toutes les requêtes, routes inconnues comprises (plugin applicatif, avant le routage), puis jeton Bearer sur les routes métier (pas `/v1/pair`).

- **Réseau** : seules les adresses de boucle locale et les plages privées IPv4 et IPv6 sont acceptées. L'adresse vient de la socket, jamais d'un en-tête `X-Forwarded-For`.
- **Débit** : fenêtre glissante de 10 requêtes par seconde et par adresse (préfixe /64 en IPv6) ; au-delà, réponse 429 avec `Retry-After`. Les clients inactifs sont oubliés en premier, puis le moins récemment vu.
- **Taille** : corps limité à 16 Ko (`Content-Length` obligatoire sur POST, PUT et PATCH), sinon 413 ; trames WebSocket limitées à 64 Ko.
- **Appairage** : le PIN est généré seulement depuis l'écran du projecteur. Il compte 6 chiffres, vaut 2 minutes, sert une seule fois et est détruit après 5 erreurs (ADR-007). Le téléphone reçoit un jeton aléatoire de 256 bits. Le projecteur n'en garde que le SHA-256 et compare en temps constant.
- **Journaux** : le jeton n'apparaît dans aucun log ni aucune réponse. Un test le vérifie sur stdout, stderr et les corps HTTP.

## Cycle de vie sur le projecteur

`BootReceiver` (`BOOT_COMPLETED`) ou l'ouverture de l'appli démarre `HubService`, un service foreground. Le service lance alors, dans l'ordre :

1. le serveur Ktor sur `0.0.0.0:8765` ;
2. l'annonce mDNS `_vizyo._tcp` ;
3. le préchargement du modèle Ollama (`keep_alive` 30 min).

Le premier appel ne paie donc pas les 8 s de chargement.
