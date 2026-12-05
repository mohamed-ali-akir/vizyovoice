# Décisions d'architecture (ADR courts)

Format : contexte → décision → conséquences.

## ADR-001 — Build : Gradle 9.9 + AGP 9.5 + Kotlin 2.5, convention plugins

- **Contexte** : le prompt demande les dernières versions stables, un version catalog et des convention plugins.
- **Décision** : Gradle 9.9.3 (wrapper), AGP 9.5.3, Kotlin 2.5.0, compileSdk/targetSdk 37. Quatre plugins de convention dans `build-logic/` : `vizyo.jvm.library`, `vizyo.android.library`, `vizyo.android.application`, `vizyo.compose`.
- **Conséquences** : AGP 9 compile Kotlin lui-même, on n'applique donc pas `org.jetbrains.kotlin.android`. Les modules JVM produisent du bytecode Java 17 pour rester consommables par Android.

## ADR-002 — detekt 1.23.8 plutôt que 2.0

- **Contexte** : detekt 2.0 n'existe qu'en alpha ; 1.23.8 embarque Kotlin 2.0.21.
- **Décision** : detekt 1.23.8, avec la version de Kotlin forcée sur la configuration `detekt` (sinon conflit avec Kotlin 2.5).
- **Conséquences** : analyse sans résolution de types (suffisant ici). Passage à detekt 2 dès sa sortie stable.

## ADR-003 — JUnit 5 sur les modules Android sans plugin tiers

- **Contexte** : le prompt impose JUnit 5. Les tests unitaires locaux d'AGP sont de simples tâches Gradle `Test`.
- **Décision** : `useJUnitPlatform()` sur toutes les tâches `Test`, sans le plugin `android-junit5`.
- **Conséquences** : pas de JUnit 5 pour les tests instrumentés (on n'en a pas besoin : la logique testable vit dans des modules JVM).

## ADR-004 — `out-storage` en Kotlin/JVM

- **Contexte** : DataStore Preferences existe en version JVM (`datastore-preferences-core`).
- **Décision** : `out-storage` est un module JVM ; l'appli Android lui passe le chemin du fichier.
- **Conséquences** : stockage testé sans émulateur, module plus léger.

## ADR-005 — Pas de `.claude/` ni de dépôt GitHub pour l'instant

- **Contexte** : l'utilisateur n'a pas autorisé les hooks/agents dans `.claude/` ni la création du dépôt distant.
- **Décision** : vérification par `./gradlew check assembleDebug` lancée à la main à chaque jalon ; la CI est écrite (`.github/workflows/ci.yml`) mais ne tourne qu'une fois le dépôt poussé.

## ADR-006 — Modèle IA par défaut

- **Contexte** : le prompt propose `qwen2.5:3b` ; `qwen3.5:4b` est déjà présent sur le PC. Mesures sur les 50 phrases de `eval/` (PC de dev, modèle chargé) :

  | Interpréteur | Précision | Latence moyenne | p95 |
  |---|---:|---:|---:|
  | Règles seules | 80 % | 0,1 ms | 0,1 ms |
  | qwen2.5:3b puis règles | 74 % | 258 ms | 454 ms |
  | qwen3.5:4b puis règles, raisonnement actif | 86 % | 1 813 ms | 2 506 ms |
  | qwen3.5:4b puis règles, `"think": false` | 90 % | 628 ms | 1 020 ms |

- **Décision** : `qwen3.5:4b` par défaut, avec `"think": false` dans chaque requête `/api/chat`. Le 3B se trompe plus que les règles seules (il invente des paliers de volume, répond par `show_message` aux phrases ambiguës). Le raisonnement du 4B frôle le délai de 2,5 s sans gagner en précision.
- **Conséquences** : le modèle reste modifiable dans l'écran Réglages du projecteur. Si le modèle n'est pas installé, Ollama répond 404 et les règles prennent le relais (« mode hors ligne »). Relancer `./gradlew :eval:run` (variable `EVAL_MODELS`) avant tout changement de modèle.

## ADR-007 — Appairage : démarrage réservé au projecteur, PIN brûlé après 5 erreurs

- **Contexte** : un PIN à 6 chiffres résiste mal à la force brute si un client peut générer des PIN à volonté.
- **Décision** : `startPairing()` n'est appelé que par l'UI du projecteur (aucune route HTTP). Cinq PIN faux détruisent le défi ; PIN à usage unique, valable 2 min ; comparaison en temps constant ; seul le SHA-256 du jeton (256 bits) est stocké. L'UI masque le PIN passé `expiresAtMillis`. Quitter l'écran d'appairage annule le PIN (`cancelPairing`) ; l'état `PairingState` distingue un appairage réussi (retour à l'accueil) d'un PIN brûlé (« Trop d'essais, code annulé »).
- **Conséquences** : un attaquant a au plus 5 essais par code affiché volontairement par l'utilisateur.

## ADR-008 — Pannes d'infrastructure converties en valeurs dans le domaine

- **Contexte** : un adaptateur peut lever une exception (DataStore, audio, réseau).
- **Décision** : les cas d'usage appellent les ports via `safely`, qui transforme l'exception en valeur de repli (jamais d'estimation dangereuse : un volume illisible fait échouer « plus fort » au lieu de supposer 50 %). L'annulation de coroutine est toujours propagée.
- **Conséquences** : la couche HTTP ne voit jamais d'exception métier ; chaque échec donne un `Feedback` en français.

## ADR-009 — Build release non débogable, sans R8

- **Contexte** : l'appli projecteur doit tenir sous 80 Mo de RAM. Le build debug mesure 100 Mo de PSS sur le projecteur, dont 50 Mo de code non optimisé.
- **Décision** : un build `release` non débogable, signé avec la clé debug (installation locale uniquement), **sans** minification R8. Il mesure 69 Mo. Le build R8 (33 Mo, APK de 4 Mo) a été écarté : sur le projecteur, il n'a jamais démarré `HubService`. L'essai a eu lieu avant la découverte d'AWBMS (ADR-010), qui pourrait en être la vraie cause.
- **Conséquences** : APK de 40 Mo. Piste ouverte : réessayer R8 maintenant qu'AWBMS est contourné, avec un démarrage à froid et un redémarrage complet.

## ADR-010 — Contournement d'AWBMS (ROM Allwinner)

- **Contexte** : la ROM du projecteur ignore en silence les démarrages de service des applis hors liste blanche (`dumpsys background`, `enableSkipService:true`). Le serveur ne démarrait donc ni au boot ni après un `force-stop`.
- **Décision** : à chaque démarrage du processus, l'appli s'ajoute à la liste blanche utilisateur d'AWBMS par un appel binder (`android.aw.IBackgroundManager`, transaction 4, `setUserWhitelist`). Le code est isolé dans `app-projector/service/AwbmsWhitelist.kt` et ne fait rien si le service n'existe pas.
- **Conséquences** : l'appel remplace la liste blanche utilisateur, vide d'origine sur ce projecteur. Il dépend d'une API privée du constructeur : si une mise à jour de la ROM la retire, le symptôme réapparaîtra (serveur muet au boot) et `docs/DEVICE.md` explique comment le diagnostiquer.

## ADR-011 — Lecture directe d'une vidéo YouTube sans clé d'API

- **Contexte** : « lance la dernière vidéo de MrBeast » n'ouvrait que la page de recherche. L'API YouTube Data v3 demande une clé Google et un quota. Le projet vise 0 € et aucun compte tiers.
- **Décision** : un port `VideoFinderPort` et un adaptateur `out-youtube` qui lit deux sources publiques. Pour une chaîne : la recherche filtrée sur les chaînes (`sp=EgIQAg==`) donne l'identifiant `UC…`, puis le flux RSS `feeds/videos.xml?channel_id=` donne la vidéo la plus récente, Shorts exclus. Pour un sujet : le premier `videoRenderer` de la page de résultats. La vidéo est ouverte par l'intent `youtube.com/watch?v=<id>`, l'identifiant étant vérifié (11 caractères `[A-Za-z0-9_-]`). Toute panne (délai de 6 s, page changée, réseau) donne `null`, et le domaine retombe sur la page de recherche.
- **Corollaire** : les modèles ajoutent souvent `launch_app(YOUTUBE)` devant `play_video` ou `search`. `CommandPlan` retire, dans le domaine, un lancement d'appli rendu inutile par une recherche ou une lecture dans la même appli. Les deux interpréteurs donnent donc le même plan, et l'évaluation compare ce qui s'exécute.
- **Conséquences** : dépend du format non documenté de la page YouTube : un changement dégrade la commande en simple recherche, sans panne. Le cookie `SOCS=CAI` refuse le bandeau de consentement ; aucun cookie de compte n'est envoyé.

## ADR-012 — Formulations fixes lues par les règles avant l'IA

- **Contexte** : « monte le son à 70 » donnait `adjust_volume(+20)` avec `qwen3.5:4b`. Un ordre précis doit s'exécuter tel quel. Les règles ne se trompent jamais sur le jeu d'évaluation : quand elles échouent, c'est en répondant « non compris ».
- **Décision** : `ExactFirstInterpreter` interroge d'abord les règles. Si elles comprennent toute la phrase et que chaque commande est valide, leur réponse est retenue sans appeler Ollama. Sinon, la chaîne habituelle (Ollama, puis règles) répond. Une réponse invalide des règles (macro inconnue, appli absente) laisse sa chance à l'IA, qui sait par exemple relier « mode cinéma » à « mode film ».
- **Conséquences** : les commandes courantes passent de 1 à 1,8 s à 0,1 à 0,3 s sur le projecteur, et ne dépendent plus du PC. Le retour ne porte la mention « mode hors ligne » que lorsque l'IA aurait été utile. Une formulation fixe mal lue par les règles ne serait plus rattrapée par l'IA : chaque nouvelle règle doit être couverte par un test.

## ADR-013 — Déplacement dans la vidéo par la session média

- **Contexte** : « avance » envoyait `KEYCODE_MEDIA_FAST_FORWARD`, que YouTube TV traite comme une pause, et aucune commande ne permettait d'aller à une minute précise. Le lecteur de YouTube TV publie une session média qui accepte `ACTION_SEEK_TO`.
- **Décision** : deux commandes, `SeekTo(secondes)` et `SeekBy(secondes)`, bornées à 6 h. `AndroidMedia` les exécute par `MediaController.transportControls.seekTo`, sur la session la plus récente qui joue ou est en pause. La position actuelle est extrapolée depuis le dernier état publié. Lire les sessions des autres applis demande un accès aux notifications : l'appli déclare pour cela `MediaSessionAccess`, un `NotificationListenerService` vide, autorisé une fois par ADB. « avance » et « recule » sans durée passent aussi par la session (30 s) et ne retombent sur la touche média que si aucune session n'accepte le déplacement. La variation de volume est portée à 100 points dans le même esprit : l'utilisateur demande, l'appareil exécute, et le niveau reste borné à 0–100 %.
- **Conséquences** : impossible pendant une publicité (le lecteur retire `ACTION_SEEK_TO`). Sans l'accès aux notifications, « mets la vidéo à 10 minutes » répond par un échec clair. La règle detekt `CyclomaticComplexMethod` ignore désormais les entrées simples des `when` (`ignoreSimpleWhenEntries`), qui ne sont que des correspondances une à une sur le type `Command`.

## ADR-014 — SmartTube prioritaire pour les commandes YouTube

- **Contexte** : l'appli YouTube officielle impose des publicités, parfois longues et musicales, et refuse tout déplacement dans la vidéo pendant qu'elles passent. Le blocage par DNS ou par une appli comme AdGuard est inefficace : YouTube sert ses pubs depuis les mêmes serveurs que les vidéos. YouTube Premium est payant (le projet vise 0 €).
- **Décision** : installer SmartTube (client YouTube open source pour Android TV, sans publicité, avec SponsorBlock), téléchargé depuis les releases GitHub de son auteur. Dans `KnownPackages`, les paquets SmartTube passent avant l'appli officielle pour `KnownApp.YOUTUBE`. Le domaine ne change pas : SmartTube ouvre les mêmes liens `youtube.com/watch?v=` et `results?search_query=`, et sa session média accepte `ACTION_SEEK_TO`. Sans SmartTube, l'appli officielle reprend la main.
- **Conséquences** : plus de publicité, et les commandes de position marchent toujours. SmartTube va contre les conditions d'utilisation de YouTube ; YouTube le casse parfois et l'appli se met à jour d'elle-même. « lance YouTube » ouvre SmartTube. Pour revenir à l'appli officielle, il suffit de désinstaller SmartTube.

## ADR-015 — L'ADB réseau surveillé et coupé par VizyoHub

- **Contexte** : sur ce projecteur, `ro.adb.secure=0`. Dès que le « Débogage USB » est actif, n'importe quel appareil du Wi-Fi peut se connecter au port 5555 sans fenêtre d'autorisation, puis installer une appli ou prendre la main. La propriété est en lecture seule sans root. La ROM accorde `WRITE_SECURE_SETTINGS` à VizyoHub sans `pm grant` (constaté le 4 décembre 2026).
- **Décision** : `DebugBridgeGuard` (domaine) lit `Settings.Global.ADB_ENABLED` chaque minute. Tant que l'ADB est ouvert, il affiche un rappel à l'écran, toutes les 30 minutes au plus. Il le coupe ensuite au bout du délai réglé (`debugAutoOffMinutes`, 30 par défaut, 0 = jamais). « Coupe le débogage » le coupe tout de suite. L'ADB ne se rouvre jamais à la voix. Seule la commande directe `open_debugging` le peut : elle exige un téléphone appairé (jeton Bearer, réseau privé), dure de 1 à 120 minutes, et le gardien la referme à la fin. Elle est refusée dans une phrase et dans une macro. `/v1/status` expose `debugBridgeOpen`.
- **Conséquences** : l'ADB ouvert en permanence devient une fenêtre de maintenance courte, ouverte par le détenteur d'un jeton. Le jeton d'appairage devient donc aussi la clé de l'ADB : à garder secret comme un mot de passe. Si le hub ne tourne pas, rien ne coupe l'ADB. Le téléphone décode désormais les types de commande inconnus en `CommandDto.Unsupported` : un projecteur plus récent ne casse plus une ancienne appli.

## ADR-016 — Horaires de prière lus sur la page Mawaqit de la mosquée

- **Contexte** : la famille suit les horaires de sa mosquée sur Mawaqit, pas un calcul astronomique. Ces horaires sont fixés par la mosquée : Icha à heure fixe, Joumoua, décalage hégirien. L'API Mawaqit exige un compte (HTTP 401), mais la page publique de chaque mosquée embarque toute sa configuration (`confData`) avec le calendrier de l'année.
- **Décision** : le module `out-mawaqit` lit cette page, extrait `confData` en appariant les accolades hors des chaînes, puis garde le calendrier annuel dans `mawaqit.json`. Le calendrier est relu tous les 3 jours, ou dès que la mosquée change dans les réglages. Sans réseau, la copie en cache répond. `PrayerService` (domaine) répond par des règles, sans LLM : prochaine prière, heure d'une prière (avec Joumoua le vendredi), journée entière, date hégirienne (Umm al-Qura de `java.time`, plus le décalage de la mosquée), iftar, suhour et Ramadan. Le mode Ramadan se déclenche seul, selon le mois hégirien. Les minutes restantes sont arrondies au-dessus : une prière n'est jamais annoncée plus tard qu'elle n'a lieu. Mosquée par défaut : Essalam de Chalon-sur-Saône (`m-essalam-cs`), modifiable dans les réglages du projecteur.
- **Conséquences** : la réponse ne dépend ni du PC ni d'Internet une fois le cache rempli. Un changement de format de la page Mawaqit garde l'ancien calendrier jusqu'à correction. Le début du Ramadan reste une estimation (Umm al-Qura) : la mosquée annonce la date réelle selon l'observation de la lune.

## ADR-017 — Voix française par Piper sur le PC

- **Contexte** : les réponses (prières, Ramadan) et les annonces doivent s'entendre dans la pièce, pas seulement se lire. Le projecteur (32 bits, 930 Mo de RAM) n'a pas de moteur de synthèse vocale française fiable. Le PC de la famille fait déjà tourner Ollama.
- **Décision** : Piper (voix `fr_FR-siwis-medium`, hors ligne) tourne sur le PC derrière `tools/voice/voice_server.py`. Ce petit serveur HTTP, en Python sans dépendance, garde un seul processus Piper chargé (`--json-input`) : environ 0,2 s par phrase. Il ne sert que les adresses privées, limite le texte à 500 caractères et traite une phrase à la fois. `tools/voice/install.ps1` le copie dans `%USERPROFILE%\VizyoVoice\piper` et crée la tâche planifiée « VizyoVoice » à l'ouverture de session. `AppData` est évité, car l'appli Claude empaquetée y redirige les écritures. Sur le projecteur, `PiperSpeech` (module `out-voice`) met les phrases en file : 3 au plus, la plus ancienne est abandonnée. `AndroidWavPlayer` les joue en baissant le son de la vidéo le temps de la phrase. `FeedbackHub` fait parler seulement les réponses réussies (`Tell`) et les annonces (`Announce`, « dis à tout le monde que… ») ; un réglage du volume ou un lancement d'appli reste muet. L'adresse se règle sur le projecteur ; vide = sans voix.
- **Conséquences** : PC éteint, la bulle à l'écran reste et rien n'est dit. Le pare-feu Windows doit laisser entrer le port 5002 depuis le sous-réseau local (règle donnée par `install.ps1`, à lancer en administrateur). Voix seulement, sans musique ni jingle.

## ADR-018 — Envoi vers le grand écran par une fenêtre superposée

- **Contexte** : la famille veut afficher sur le projecteur une photo ou un message envoyé du téléphone (« Partager » depuis la galerie). Le service tourne en arrière-plan : depuis Android 10, il ne peut pas ouvrir une activité. Le projecteur n'a que 930 Mo de RAM, et une photo de téléphone fait souvent 12 Mpx.
- **Décision** : deux routes protégées par le jeton, `POST /v1/display/message` (JSON) et `POST /v1/display/photo` (octets bruts, `?from=&caption=`). La photo est la seule route qui accepte plus de 16 Ko : `BodySizeGuard` lui accorde 3 Mo (+ 64 Ko de marge) avant l'authentification, sans lire le corps. Le domaine (`ShowOnScreenService`) vérifie le prénom, le texte, la taille et la signature JPEG/PNG/WebP, puis fait dire « Message de Papa : … » ou « Photo de Sarah ». `AndroidScreen` affiche le contenu dans une fenêtre plein écran `TYPE_APPLICATION_OVERLAY` (même permission que la bulle), décodée par `ImageDecoder` à la taille de l'écran. N'importe quelle touche de la télécommande la ferme, sauf le volume ; sinon elle se ferme seule après 60 s. Sur le téléphone, VizyoRemote est une cible de partage : la photo est réduite à 1920 px en JPEG (≤ 2,8 Mo) avant l'envoi, et le prénom est retenu.
- **Conséquences** : pas d'activité à démarrer ni de permission en plus. Un envoi remplace celui à l'écran. Sans la permission de superposition, l'envoi échoue avec un message clair. Sur Android 8 (téléphone), la rotation EXIF n'est pas appliquée.

## ADR-019 — Routines et rappels exécutés par le projecteur

- **Contexte** : « rappelle-moi à 18 h de sortir le linge », « mode film tous les vendredis à 20 h 30 ». Ni le téléphone ni le PC ne sont toujours allumés : c'est le projecteur qui doit déclencher.
- **Décision** : une `Routine` = un nom, une minute de la journée, des jours (aucun = tous les jours), un drapeau « une fois », et des commandes ordinaires (`Announce` pour un rappel, `RunMacro` pour une macro). Elle est validée à l'enregistrement comme une phrase dite, puis encore à l'exécution par le `CommandPipeline` habituel. Au plus 30 routines. `RoutineScheduler.tick` est appelé par `HubService` juste après le début de chaque minute. Il exécute ce qui tombe dans l'intervalle depuis le tick précédent : chaque minute est couverte une seule fois malgré la dérive. Après une pause (projecteur en veille), seules les 5 dernières minutes sont rattrapées. Un rappel « une fois » est supprimé après son passage. À la voix, `Command.Remind` (règle `RemindRule` : heures en chiffres ou en lettres, « et demie », « moins le quart », « midi », « du soir », « tous les jours ») passe par `ManageRoutinesService` comme action d'assistant. Les autres routines se gèrent dans l'appli (« Routines et rappels ») et par `/v1/routines`.
- **Conséquences** : l'heure est celle du fuseau du projecteur. Un rappel est relu en entier quand le découpage en clauses échoue : son « et » et ses virgules restent dans le texte. Un jour ou « ce soir » au bord du texte (« … demain à 8 h ») est refusé plutôt que deviné. Le texte d'un rappel n'est jamais écrit dans les journaux. L'outil Ollama ne connaît pas encore les rappels : les règles passent en premier.

## ADR-020 — Rappel à l'heure de la prière, sans adhan

- **Contexte** : la famille veut que la vidéo s'arrête à l'heure de la prière, sans réveiller la maison à Fajr. Pas de musique ni d'instrument : voix seule.
- **Décision** : un mode par prière (`AlertMode` : `OFF`, `DISCREET`, `FULL`) ; par défaut Fajr discret, lever du soleil sans rien, les quatre autres complets. `PrayerAlertService.tick` tourne chaque minute avec les routines, dans le fuseau de la mosquée (Mawaqit) : il traite les heures passées depuis le tick précédent, 5 minutes au plus après une pause, et rien si l'horloge recule (une prière déjà annoncée ce jour-là ne l'est pas deux fois). Une alerte complète arrête d'abord une récitation en cours. Complet : touche pause de la vidéo, nom de la prière en plein écran (`ScreenPort.showPrayer`, même fenêtre que les envois), phrase dite par Piper ; « reprends » ferme l'écran de la prière puis relance la vidéo. Discret : bulle muette. Pas d'adhan enregistré. Les modes se règlent dans « Routines et rappels » sur le téléphone (`GET`/`PUT /v1/prayer-alerts`, un `PUT` partiel ne change que les prières envoyées).
- **Conséquences** : la pause passe par la session média ; une appli qui l'ignore continue sous l'écran. Sans horaires (Mawaqit jamais lu), aucun rappel.

## ADR-021 — Récitation du Coran par alquran.cloud

- **Contexte** : « récite la sourate Yassine » doit faire entendre la récitation et montrer l'arabe et la traduction française, sans compte ni clé.
- **Décision** : `AlQuranCloud` (module `out-quran`) lit en un appel `api.alquran.cloud/v1/surah/{n}/editions/quran-uthmani,fr.hamidullah,ar.alafasy` (texte Uthmani, Hamidullah, audio Alafasy 128 kb/s en HTTPS) et garde chaque sourate dans `files/quran/surah-N.json` : le texte reste disponible hors ligne, l'audio est lu en flux. `AndroidRecitation` affiche verset par verset (titre, arabe en grand de droite à gauche, français) et joue chaque verset avec `MediaPlayer`, en prenant le focus audio (la vidéo se met en pause). Un verset injoignable est sauté, trois de suite arrêtent. N'importe quelle touche, la perte du focus audio, ou « pause »/« stop »/« arrête la récitation » à la voix arrêtent la récitation. `ReciteRule` reconnaît le nom (114 translittérations comparées par une clé phonétique : « Yassine », « Ya Sin », « Yasin »), le numéro ou un titre français (« la caverne »), et « à partir du verset N ». Sans le mot « sourate », seul le verbe « réciter » est pris : « mets X » reste une recherche vidéo.
- **Conséquences** : la première récitation d'une sourate demande Internet, et son téléchargement (10 s au plus) retient les autres commandes le temps qu'il dure. La basmala que l'édition Uthmani colle au verset 1 (sauf sourates 1 et 9) n'est pas affichée avec lui. Un nom mal reconnu ne donne jamais une autre sourate : il n'est pas compris.

## ADR-022 — Grille de vidéos numérotée plutôt que la page de recherche de YouTube

- **Contexte** : « cherche des recettes de couscous » ouvrait la recherche de l'appli YouTube, où il faut ensuite viser une vignette à la télécommande. Les parents veulent dire « mets la 3 ».
- **Décision** : sans appli nommée, « cherche X » et « montre la chaîne de X » donnent `FindVideos`. `YouTubeVideoFinder.list` lit la page de résultats (24 vidéos au plus : titre, chaîne, vues, âge, durée) ou, pour une chaîne, son flux RSS (15 dernières vidéos, sans les Shorts, vues de `media:statistics`). `VideoPickerService` garde la liste et l'affiche 8 par 8 par `VideoGridPort` ; les numéros continuent d'une page à l'autre. `AndroidVideoGrid` dessine la grille par-dessus toute appli (vignettes `i.ytimg.com/vi/<id>/mqdefault.jpg`, cache de 24). « mets la 5 », « page suivante », « les plus vues », « ordre normal », « ferme la liste » ne sont compris que tant qu'une grille est à l'écran (`AvailableActions.gridVideos`), pour que « la 5 » ne veuille rien dire ailleurs. À la télécommande, OK lance la tuile choisie, ◀ sur la première colonne et ▶ sur la dernière changent de page, Retour ferme : ces touches passent par `ExecuteCommand`, comme la voix (même validation, même réponse parlée).
- **Conséquences** : la page de recherche n'est pas une API ; si YouTube la change, la liste est vide et l'assistant le dit (« aucune vidéo trouvée »). Le tri « les plus vues » ne trie que les 24 résultats lus. « cherche X sur Netflix » garde la recherche de l'appli nommée.

## ADR-023 — Écran d'accueil du projecteur et météo Open-Meteo

- **Contexte** : quand rien ne joue, l'appli du projecteur montrait l'adresse IP et l'état de l'IA, utiles au réglage mais pas à la famille.
- **Décision** : l'accueil affiche l'heure, la date grégorienne et la date hégirienne (réglage de la mosquée), la prochaine prière, la météo et un verset du jour ; l'état du hub et ses deux boutons restent en petit en bas. La météo vient d'Open-Meteo (gratuit, sans clé ni compte, coordonnées de Chalon 46,78 ; 4,85), gardée 30 min et resservie hors ligne pendant 6 h (module `out-weather`). Les mêmes données répondent à « quel temps fait-il ? » et « il va pleuvoir demain ? » (`InfoTopic.WEATHER`, `WEATHER_TOMORROW`), jamais par le LLM. Le verset change chaque jour dans une liste fixe de 59 versets courts et connus (patience, miséricorde, gratitude, parents), lus par `QuranPort` : un verset entier, jamais coupé au milieu d'un récit.
- **Conséquences** : la ville est fixée dans le code (pas de réglage) ; un déménagement demandera de changer `OpenMeteoWeather.Place.CHALON`. La première lecture d'un verset télécharge sa sourate (gardée ensuite).

## ADR-024 — Questions générales au LLM local, avec garde-fous

- **Contexte** : les parents posent aussi des questions (« pourquoi le ciel est bleu ? », « c'est quoi un volcan ? ») ; « je n'ai pas compris » déçoit. Mais un petit modèle local répond faux, avec aplomb, sur tout ce qui change (actualité, prix, scores, qui est président).
- **Décision** : quand aucun interpréteur ne comprend une phrase et qu'elle est une question (« ? » final ou mot interrogatif en tête), elle devient `Command.Ask`. `AnswerService` répond d'abord seul : l'heure et la date viennent de l'horloge ; les faits changeants sont refusés poliment ; la religion (halal, haram, fatwa…) renvoie à l'imam de la mosquée, la santé à un médecin. Sinon `OllamaAnswerer` demande au même modèle (`/api/chat` sans outils, 2 phrases, 160 jetons, 12 s au plus) de répondre ou de dire `JE_NE_SAIS_PAS`. La réponse, nettoyée du markdown et coupée à 320 caractères sur une fin de phrase, est dite par la voix du J13. Elle est préparée avant le verrou de l'exécuteur (`Prefetch`), pour que « pause » ou le volume ne l'attendent pas.
- **Conséquences** : PC éteint, la question reçoit « l'assistant est indisponible ». Le filtre des faits changeants est une liste de mots : il refuse parfois une question sans risque (« que coûtait le pain en 1900 ? »), ce qui est préféré à une réponse fausse.

## ADR-025 — Télécommande à la voix par le service d'accessibilité

- **Contexte** : les parents veulent dire « flèche bas », « valide » ou « clique sur Profil » dans n'importe quelle appli (Netflix, Jellyfin, réglages). Une appli ordinaire ne peut pas injecter de touches dans une autre (`INJECT_EVENTS` est réservé au système), et les actions globales `GLOBAL_ACTION_DPAD_*` n'existent qu'à partir d'Android 13 ; le projecteur est en Android 11.
- **Décision** : deux commandes, `Navigate(key, times)` (haut, bas, gauche, droite, OK, retour, accueil, 1 à 10 fois) et `ClickText(text)`, servies par `NavigationService` à travers `NavigationPort`. `AccessibilityNavigation` réutilise le service d'accessibilité du minuteur, qui lit désormais la fenêtre au premier plan (`canRetrieveWindowContent`). Retour et Accueil sont des actions globales. Les flèches utilisent les actions D-pad sur Android 13+, et avant déplacent le focus : nœud focalisé, `focusSearch(direction)`, `ACTION_FOCUS` ; OK clique le nœud focalisé ou son premier parent cliquable. « Clique sur X » cherche parmi les nœuds visibles (1 500 au plus) le texte ou la description qui contient X en mots entiers, accents et casse ignorés, préfère le libellé exact, puis clique le premier parent cliquable. Les règles ne prennent ces phrases qu'en dernier : « descends » seul baisse toujours le son, « reviens en arrière » recule toujours la vidéo, « ok » reste un mot ignoré.
- **Conséquences** : le service d'accessibilité doit être réactivé après chaque mise à jour (déjà le cas). Le service peut maintenant lire l'écran ; il ne le fait qu'à une demande vocale et n'enregistre rien (description du service mise à jour). Une appli qui dessine son interface sans nœuds d'accessibilité (certains lecteurs vidéo plein écran, jeux) ne réagit pas aux flèches : l'assistant répond « rien à sélectionner dans cette direction » au lieu de faire semblant. Les appuis répétés (« descends 5 fois ») sont espacés de 150 ms et s'arrêtent au bord de la liste, et la réponse dit combien ont porté. « ok » étant un mot ignoré, « clique sur OK » valide ; les mots de lecture (« appuie sur pause ») ne sont jamais pris pour un libellé. Ces phrases ne passent que par les règles : le LLM n'a pas d'outil de navigation, une formulation libre (« va tout en bas ») n'est pas comprise.

## ADR-026 — Jellyfin pour les films de la famille

- **Contexte** : les films et vidéos de la famille sont sur le PC ; il faut les regarder sur le projecteur sans clé USB.
- **Décision** : serveur Jellyfin 12.4 sur le PC (`winget install Jellyfin.Server`, service Windows à démarrage automatique, port 8096), client officiel « Jellyfin for Android TV » sur le projecteur, lancé par « lance Jellyfin » (`KnownApp.JELLYFIN`, paquets `org.jellyfin.androidtv` puis `org.jellyfin.mobile`). Gratuit, sans compte en ligne, rien ne sort du réseau local.
- **Conséquences** : trois gestes restent à l'utilisateur (DEVICE.md) : l'assistant de démarrage (création du compte administrateur, dont le mot de passe n'est jamais saisi par l'agent), la règle de pare-feu limitée au réseau local (réglage de sécurité de Windows), l'installation de l'APK quand ADB est rouvert.

## ADR-027 — Mode enfant : temps d'écran et chaînes autorisées

- **Contexte** : les parents veulent limiter le temps de vidéo des enfants et ce qu'une recherche à la voix peut afficher.
- **Décision** : réglage `KidMode` (actif, minutes par jour de 15 à 600, jusqu'à 20 chaînes YouTube), modifié depuis le téléphone (`GET`/`PUT /v1/kid-mode`, carte « Mode enfant » de l'écran Routines). `KidModeService.tick` tourne chaque minute avec les autres tâches du hub : une minute compte quand une session média joue, ou quand l'appareil ne peut pas le dire (accès aux notifications absent), une seule fois par minute d'horloge, et repart de zéro chaque jour. Cinq minutes avant la fin, le projecteur le dit et l'affiche ; à la fin, il l'annonce et demande la veille dans une minute par le minuteur existant (pause puis verrouillage). Rallumé et relancé plus tard, il recommence au bout de 2 minutes. Avec des chaînes choisies, `KidSafeFinder` enveloppe la recherche YouTube : grille et lecture directe ne gardent que les vidéos de ces chaînes (nom comparé sans accents, espaces ni casse).
- **Conséquences** : le filtre couvre la voix, pas la navigation dans SmartTube à la télécommande. Une recherche libre peut ne rien trouver dans les chaînes autorisées ; l'assistant le dit (`ChannelsOnly`) et n'ouvre jamais la page de recherche de YouTube, ni pour « mets une vidéo de… » ni pour « cherche … sur YouTube ». Si le minuteur de veille ne répond pas (service d'accessibilité coupé), l'assistant le dit et remet la vidéo en pause à chaque minute jouée. Un disque illisible garde les derniers réglages lus : le mode enfant ne se coupe jamais tout seul. Le compteur est gardé sur le projecteur ; un redémarrage ne le remet pas à zéro.
