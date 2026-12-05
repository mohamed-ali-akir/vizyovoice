# VizyoVoice

## Objectif

Assistant vocal local qui pilote un vidéoprojecteur Metronic Vizyo (AOSP Android 11, 1 Go de RAM).
On parle au téléphone, le texte part au projecteur sur le Wi-Fi, un LLM local (Ollama sur le PC)
choisit des actions parmi une liste fermée, le domaine les valide puis le projecteur les exécute.
Sans IA, un interpréteur à règles prend le relais. Projet vitrine de portfolio (BTS SIO SLAM) :
architecture hexagonale stricte, code testé et documenté, budget 0 €.

## Utilisateurs et cas d'usage

- Utilisateur unique (le propriétaire du projecteur), sur son réseau domestique.
- « Mets le son un peu plus fort et lance YouTube » → volume +, YouTube ouvert, overlay de retour.
- Boutons rapides sur le téléphone (volume ±, pause, YouTube, Netflix) sans IA.
- Macros (« mode film »), minuteur de veille, recherche YouTube.
- IA hors ligne → règles, avec mention « mode hors ligne » dans le retour.

## Périmètre

Inclus : `:core:domain`, `:core:contracts`, adaptateurs `in-http`, `out-llm-ollama`, `out-llm-rules`,
`out-android`, `out-storage`, applis `app-projector` (VizyoHub) et `app-remote` (VizyoRemote),
jeu d'évaluation `eval/`, CI GitHub Actions (fichier), docs (README, ARCHITECTURE, DECISIONS, DEVICE).

Exclu : extinction matérielle complète du projecteur (droits système), publication sur un store,
reconnaissance vocale côté projecteur, API payantes, iOS.

## Contraintes techniques

- Projecteur : Android 11 (API 30), minSdk 30, RAM appli < 80 Mo, pas de Hilt ni de lib lourde.
- Téléphone : minSdk 26.
- Domaine Kotlin/JVM pur ; dépendances orientées vers `:core:domain` (test Konsist).
- Erreurs métier en sealed class + `Result`-like, pas d'exceptions métier.
- Code et commentaires en anglais ; textes visibles en français (`strings.xml`).
- Ollama sur le PC (192.168.1.43:11434), timeout 2,5 s, repli sur les règles.

## Définition de « terminé » (critères vérifiables)

1. `./gradlew check assembleDebug` renvoie 0 (detekt, ktlint, tests, Kover ≥ 80 % sur le domaine, 2 APK debug).
2. Test d'architecture rouge si `:core:domain` importe `android.*`, `io.ktor.*` ou un adaptateur.
3. Validation du domaine couverte : bornes, liste blanche, 5 commandes max, rejet de toute la phrase, ordre d'exécution, `Feedback` avec mode hors ligne.
4. Règles : chaque phrase du §9 du prompt reconnue (tests unitaires), sans casse ni accents.
5. `in-http` : tests `testApplication` sur toutes les routes (codes 200/400/401/429/403).
6. Sécurité : PIN 6 chiffres valable 2 min, jeton 256 bits, IP non privées refusées, 10 req/s par client, jeton jamais loggé (test).
7. `out-llm-ollama` : tests `MockEngine` (réponse avec tool calls, outil inconnu, JSON invalide, timeout → repli).
8. `./gradlew :eval:run` écrit `eval/REPORT.md` avec la précision des règles et d'Ollama sur 50 phrases.
9. Sur le projecteur (dès qu'il est connecté) : APK installé, service lancé, `curl` sur `/v1/utterances` change réellement le volume et lance une appli ; RAM mesurée.
10. README, `docs/ARCHITECTURE.md`, `docs/DECISIONS.md`, `docs/DEVICE.md` à jour.

## Jalons

### J1 — Socle et outillage
- Livrable : dépôt git, Gradle wrapper, version catalog, convention plugins `build-logic/`, tous les modules vides, detekt + ktlint + Kover, CI `.github/workflows/ci.yml`, CLAUDE.md, squelette docs.
- Critères vérifiables : `./gradlew check assembleDebug` vert ; un premier test passe ; `.gitignore` exclut builds et `local.properties`.
- Commande de vérification : `./gradlew check assembleDebug`
- Dépend de : —
- Effort conseillé : medium
- [x] Fait

### J2 — Domaine (TDD) et test d'architecture
- Livrable : `Command`, `KnownApp`, `MediaAction`, `Feedback`, erreurs métier, validation, ports entrants (`HandleUtterance`, `ExecuteCommand`, `ManageMacros`, `PairDevice`) et sortants, chaîne d'interpréteurs, test Konsist.
- Critères vérifiables : critères 2 et 3 ; Kover ≥ 80 % qui fait échouer le build en dessous.
- Commande de vérification : `./gradlew :core:domain:check :core:domain:koverVerify`
- Dépend de : J1
- Effort conseillé : high (règles métier et sécurité de l'appairage)
- [x] Fait

### J3 — Interpréteur à règles et jeu d'évaluation
- Livrable : `out-llm-rules`, `eval/utterances.csv` (50 phrases), module `:eval` avec tâche `run` (règles d'abord).
- Critères vérifiables : critère 4 ; rapport Markdown généré.
- Commande de vérification : `./gradlew :adapters:out-llm-rules:check :eval:run`
- Dépend de : J2
- Parallélisable avec : J4
- Effort conseillé : medium
- [x] Fait

### J4 — Contrats et serveur HTTP
- Livrable : DTO `:core:contracts` + mapping, `in-http` (Ktor CIO, port 8765, REST + WS `/v1/events`), point d'extension d'auth.
- Critères vérifiables : tests `testApplication` (validation, codes d'erreur).
- Commande de vérification : `./gradlew :core:contracts:check :adapters:in-http:check`
- Dépend de : J2
- Parallélisable avec : J3
- Effort conseillé : medium
- [x] Fait

### J5 — VizyoHub sur Android
- Livrable : `out-android` (volume, lancement d'applis, médias, overlay), `out-storage` (DataStore), `app-projector` (Koin, service foreground qui héberge Ktor, `BOOT_COMPLETED`, écran TV minimal), doc de test `curl`.
- Critères vérifiables : APK installable ; test manuel `curl` documenté (critère 9 dès que le projecteur est connecté).
- Commande de vérification : `./gradlew check assembleDebug`
- Dépend de : J3, J4
- Effort conseillé : medium
- [x] Fait

### J6 — Télécommande et sécurité
- Livrable : appairage PIN + Bearer, filtre IP privées, limite 10 req/s, mDNS `_vizyo._tcp` (serveur + découverte), `app-remote` (micro + `SpeechRecognizer` fr-FR, boutons rapides, WS, erreurs).
- Critères vérifiables : critère 6 ; APK téléphone construit.
- Commande de vérification : `./gradlew check assembleDebug`
- Dépend de : J5
- Effort conseillé : high (authentification, concurrence)
- [x] Fait

### J7 — IA locale
- Livrable : `out-llm-ollama` (tools, prompt système, timeout 2,5 s), chaîne Ollama → règles, écran de réglages (URL, modèle), overlay de retour, rapport d'éval avec Ollama.
- Critères vérifiables : critères 7 et 8.
- Commande de vérification : `./gradlew :adapters:out-llm-ollama:check :eval:run`
- Dépend de : J3, J5 (l'adaptateur seul est parallélisable avec J6)
- Effort conseillé : medium
- [x] Fait

### J8 — Finitions et portfolio
- Livrable : macros de bout en bout, minuteur de veille (`AccessibilityService`), recherche YouTube, UI Compose TV soignée (accueil, PIN, état IA), README complet (Mermaid, installation, mesures), ARCHITECTURE.md.
- Critères vérifiables : critères 1 et 10 ; mesures précision/latence/RAM dans le README.
- Commande de vérification : `./gradlew check assembleDebug`
- Dépend de : J6, J7
- Effort conseillé : medium
- [x] Fait

## Vague 2 — ajouts gratuits du top 30 (lancée le 4 décembre 2026)

Source : `reports/Top 30 ajouts projecteur et homelab.md`. Demande : « fait tout du plus important au moins important, rank les en fonction du meilleur ratio des notes ; gratuit et faisable par toi seul ».

### Classement par ratio

Ratio = (impact + qualité de vie + waouh) ÷ effort, avec l'effort noté très faible = 1, faible = 2, faible à moyen = 2,5, moyen = 3, élevé = 4. À ratio égal, une dépendance passe avant ce qui en a besoin.

| Ordre | N° | Ajout | Notes | Effort | Ratio | Jalon |
|---|---|---|---|---|---|---|
| 1 | 1 | ADB réseau : alerte, coupure automatique, coupure à la voix | 5+3+1 | 1 | 9,0 | J10 |
| 2 | 2 | Horaires de prière à la voix (Mawaqit, mosquée Essalam de Chalon) | 5+5+5 | 2 | 7,5 | J11 |
| 3 | 11 | Chaînes françaises gratuites lancées à la voix | 4+5+3 | 2 | 6,0 | J12 |
| 4 | 18 | Mode Ramadan (iftar, suhoor, nuit) | 3+4+5 | 2 | 6,0 | J11 |
| 5 | 14 | Télécommande « Papa » | 3+5+3 | 2 | 5,5 | J12 |
| 6 | 6 | « Envoie sur la télé » (photo ou message) | 4+4+5 | 2,5 | 5,2 | J13 |
| 7 | 19 | Routines à heure fixe et rappels | 3+4+3 | 2 | 5,0 | J13 |
| 8 | 5 | Réponses parlées (Piper sur le PC) et annonces | 4+4+5 | 3 | 4,3 | J13 |
| 9 | 8 | Rappel de prière : pause, annonce, reprise | 4+4+5 | 3 | 4,3 | J14 |
| 10 | 9 | « Récite Yassine » : arabe + traduction Hamidullah | 4+4+5 | 3 | 4,3 | J14 |
| 11 | 7 | Sélecteur de vidéos numéroté | 4+5+4 | 3 | 4,3 | J15 |
| 12 | 13 | Écran d'accueil (heure, dates, prochaine prière, météo, verset) | 3+4+5 | 3 | 4,0 | J15 |
| 13 | 25 | Questions générales au LLM avec garde-fous | 2+3+4 | 2,5 | 3,6 | J16 |
| 14 | 20 | Allègement réversible et sauvegarde de l'état du projecteur | 3+3+1 | 2 | 3,5 | J16 |
| 15 | 17 | Navigation par l'accessibilité (flèches, clic sur un texte) | 4+4+4 | 4 | 3,0 | J17 |
| 16 | 23 | Jellyfin sur le PC et sur le projecteur | 3+3+3 | 3 | 3,0 | J17 |
| 17 | 24 | Mode enfant (chaînes autorisées, temps d'écran) | 3+4+2 | 3 | 3,0 | J17 |

### Écartés (payants, physiques ou impossibles seul)

| N° | Ajout | Raison |
|---|---|---|
| 3, 4 | Rideaux, placement et trapèze | Achat ou geste physique dans la pièce |
| 10, 15, 16, 26, 30 | Barre de son, boîtier Google TV, émetteur IR, souris, webcam | Achats |
| 12, 21 | Immich et sa sauvegarde 3-2-1 | La sauvegarde (obligatoire avec Immich) demande un disque à acheter ; les photos sont à fournir par l'utilisateur |
| 22 | Micro mains libres « Hé Vizyo » | Demande un appareil dédié et l'entraînement d'un mot d'éveil sur Colab |
| 27 | Lanceur familial | La validation passe par la touche Accueil de la télécommande IR : impossible à tester seul, et un échec prive les parents de l'accueil |
| 28 | Home Assistant | Aucun appareil à piloter dans la maison : rien à apporter tant qu'il n'y a ni prise ni lumière connectée |
| 29 | AdGuard Home et Tailscale | AdGuard demande de changer le DNS de la box (réseau de toute la famille) ; Tailscale demande un compte à créer par l'utilisateur |

### J9 — Socle de la vague 2
- Livrable : ce plan, `.claude/progress.md`, vérification de départ au vert.
- Critères vérifiables : `./gradlew check assembleDebug` renvoie 0 avant tout changement.
- Commande de vérification : `./gradlew check assembleDebug`
- Dépend de : J8
- Effort conseillé : medium
- [x] Fait (vérification de départ : exit 0)

### J10 — ADB réseau sous contrôle (n°1)
- Livrable : VizyoHub surveille `adb_enabled` ; bandeau d'alerte à l'écran tant que l'ADB est ouvert ; coupure automatique après 30 min (réglable) si la permission `WRITE_SECURE_SETTINGS` est accordée ; commande vocale « coupe le débogage » ; état ADB dans `/v1/status`.
- Critères vérifiables : tests du domaine (délai, coupure, refus sans permission) ; sur l'appareil, l'alerte s'affiche et `settings get global adb_enabled` passe à 0 après le délai.
- Commande de vérification : `./gradlew check assembleDebug`
- Dépend de : J9
- Effort conseillé : high (sécurité, et la coupure retire l'accès ADB)
- Ajout en cours de route : fenêtre de maintenance `open_debugging` (commande directe, jeton exigé, 1 à 120 min), sinon chaque coupure demanderait la télécommande (ADR-015).
- [x] Fait : `/v1/status` → `debugBridgeOpen:true`, « coupe le débogage » → « Débogage ADB coupé » en 0,30 s, puis `debugBridgeOpen:false` et `adb connect` refusé.

### J11 — Prières et Ramadan (n°2, n°18)
- Livrable : adaptateur Mawaqit (calendrier annuel de la mosquée, mis en cache, réglable par son identifiant) ; règles « c'est quand le Maghrib », « prochaine prière », « horaires de prière », « c'est quand l'iftar » ; date hégirienne (Umm al-Qura, ajustement Mawaqit) ; mode Ramadan automatique (compte à rebours de l'iftar, suhoor, nuit n).
- Critères vérifiables : tests sur une page Mawaqit enregistrée ; réponse en moins de 0,5 s sur l'appareil, PC éteint compris ; horaires identiques à la page Mawaqit du jour.
- Commande de vérification : `./gradlew check assembleDebug`
- Dépend de : J9
- Effort conseillé : high (fuseau horaire, cache, changement d'heure)
- Écart : le compte à rebours de l'iftar en plein écran passe au J14 (même planificateur que le rappel de prière) et au J15 (écran d'accueil).
- [x] Fait : sur la vraie page Mawaqit, « Aujourd'hui : Fajr 6 h 51, Dohr 12 h 36, Asr 14 h 35, Maghrib 16 h 57, Icha 18 h 45 » (identique à la page du 4 décembre), date hégirienne « 24 Joumada al-akhira 1448 », Ramadan « dans 66 jours, vers le lundi 8 février 2027 ». Essai sur le projecteur en attente : ADB coupé par le test du J10.
- Relecture corrigée : durées justes au changement d'heure, Joumoua le vendredi (prochaine prière, liste du jour, « demain »), veille et dernier soir du Ramadan, lendemain absent toléré, 29 février, pas de nouvel essai réseau avant 1 min (sans copie) ou 30 min (copie périmée), mots Ramadan, iftar, suhour et hégire comptés seulement dans une question, alias ambigus retirés (« dor », « thor », « sob ») ou soumis à une question (« Aïcha »).

### J12 — Chaînes et télécommande « Papa » (n°11, n°14)
- Livrable : applis de chaînes gratuites reconnues à la voix (Arte, Pluto TV, Molotov, france.tv, Kodi Arte +7 quand c'est installable) ; mode « Papa » dans VizyoRemote : six gros boutons et un gros micro.
- Critères vérifiables : tests des règles et des paquets ; capture de l'écran « Papa ».
- Dépend de : J11 (bouton Prière)
- Effort conseillé : medium
- Écart : l'extension Arte +7 de Kodi n'est pas installée (il faut ADB, coupé depuis le test du J10). Les quatre applis ne sont pas encore sur le projecteur : « lance Arte » répond pour l'instant « Arte n'est pas installée sur le projecteur ». Il suffit de les installer depuis le Play Store du projecteur, aucune mise à jour de VizyoHub n'est nécessaire.
- [x] Fait : « mets la chaîne Arte », « lance France TV », « ouvre France.tv », « lance Pluto TV », « démarre Molotov » reconnus sans IA (paquets `tv.arte.plus7`, `fr.francetv.pluzz`, `tv.pluto.android`, `tv.molotov.app`, déclarés dans `<queries>`). Mode « Papa » : réglage « Télécommande simplifiée » de VizyoRemote, conservé quand on oublie le projecteur, appliqué dès l'ouverture sans afficher la télécommande complète. Capture rendue par Robolectric : `docs/screenshots/remote-simple.png` (gros micro, Pause, Lecture, Moins fort, Plus fort, YouTube, Prière). Un téléphone plus ancien que le projecteur ignore les applis et commandes qu'il ne connaît pas au lieu d'échouer.

### J13 — Envoi vers l'écran, voix et routines (n°6, n°19, n°5)
- Livrable : `POST /v1/display` (photo ou message, nom de l'expéditeur) et partage depuis VizyoRemote ; serveur de voix Piper sur le PC (tâche planifiée) et lecture sur le projecteur, bulle conservée ; « dis à tout le monde que… » ; routines à heure fixe (macros planifiées, rappels parlés).
- Critères vérifiables : photo affichée en plein écran par `curl` ; phrase parlée sur le projecteur ; routine déclenchée à l'heure.
- Dépend de : J11
- Effort conseillé : high (nouvelle surface HTTP, envoi de fichiers)
- [x] Fait (code, tests et captures `docs/screenshots/share.png`, `routines.png`). Écarts : pas d'essai sur l'appareil (ADB et port 8765 fermés depuis J10, à rejouer dès le retour du « Débogage USB ») ; la route est `POST /v1/display/message` + `/v1/display/photo` (corps binaire, pas de multipart) ; les rappels dictés passent par les règles hors ligne (Ollama ne les produit pas encore) ; un jour ou « ce soir » collé au bord du rappel est refusé plutôt que deviné.

### J14 — Rappel de prière et Coran (n°8, n°9)
- Livrable : à l'heure de chaque prière, pause de la vidéo, nom de la prière en plein écran, annonce parlée (sans aucun son musical), reprise à la voix ; réglage par prière, Fajr discret ; « récite la sourate Yassine » : audio verset par verset, texte arabe et traduction Hamidullah.
- Dépend de : J11, J13
- Effort conseillé : medium
- [x] Fait (code et tests ; capture `docs/screenshots/routines.png` pour les réglages). Écarts : pas d'essai sur l'appareil (ADB fermé) ; pas d'adhan, par choix (voix seule) ; récitation d'Alafasy seulement, audio en flux depuis Internet ; la récitation se demande par les règles hors ligne (Ollama ne la produit pas).

### J15 — Sélecteur de vidéos et écran d'accueil (n°7, n°13)
- Livrable : « montre la chaîne de… », « cherche… », grille numérotée, « mets la 5 », « trie par popularité », « page suivante » ; écran d'accueil : heure, dates grégorienne et hégirienne, prochaine prière, météo Open-Meteo, verset du jour.
- Dépend de : J11
- Effort conseillé : medium
- [x] Fait (code, tests et captures `docs/screenshots/projector-grid.png`, `projector-home.png` ; ADR-022, ADR-023). Écarts : pas d'essai sur l'appareil (ADB fermé) ; en plus du prévu, « quel temps fait-il ? » / « il va pleuvoir demain ? » répondent à la voix avec la même météo ; la liste d'une recherche est lue sur la page de YouTube (24 vidéos au plus), celle d'une chaîne sur son flux RSS (15 dernières) ; la ville de la météo est fixée à Chalon.

### J16 — Questions au LLM et allègement (n°25, n°20)
- Livrable : réponse courte en français aux questions hors commande, avec refus des faits changeants ; sauvegarde de l'état du projecteur (`docs/projector-state/`) ; désactivation réversible de YouTube TV et WPS Office.
- Dépend de : J13 (réponse parlée)
- Effort conseillé : medium
- [x] Fait (code et tests ; ADR-024 ; scripts `tools/projector/`). Écarts : ADB étant fermé, la sauvegarde et l'allègement sont des scripts PowerShell vérifiés à sec (`-DryRun`), à lancer au retour du « Débogage USB » (docs/DEVICE.md) ; en plus, l'heure et la date se demandent à la voix ; la religion renvoie à l'imam, la santé à un médecin.

### J17 — Accessibilité, Jellyfin, mode enfant (n°17, n°23, n°24)
- Livrable : « flèche bas », « valide », « clique sur Profil » dans n'importe quelle appli ; Jellyfin serveur + client installés et lancés à la voix ; mode enfant (chaînes autorisées, minutes par jour, avertissement puis veille).
- Dépend de : J15
- Effort conseillé : high (accessibilité, permissions)
- [x] Fait (ADR-025 à ADR-027). Serveur Jellyfin installé et actif sur le PC (port 8096) ; restent à la main l'assistant de démarrage, la règle de pare-feu et l'APK du client sur le projecteur (ADB fermé), voir DEVICE.md. Navigation et mode enfant vérifiés par les tests JVM, pas encore sur l'appareil.

### Décisions de la vague 2
- Horaires de prière : Mawaqit, comme le demande l'utilisateur, par la page publique de la mosquée (l'API Mawaqit exige une authentification : HTTP 401). Mosquée par défaut : Essalam de Chalon-sur-Saône (`m-essalam-cs`), seule mosquée de Chalon trouvée sur Mawaqit. Réglable.
- Pas de `.claude/` (hooks, relecteur) : refus de l'utilisateur maintenu de la vague 1 ; la relecture passe par un agent neuf lancé à la main.
- Voix : Piper sur le PC (choix de l'utilisateur) ; le projecteur n'a aucun moteur de synthèse vocale.
- La ROM accorde `WRITE_SECURE_SETTINGS` sans `pm grant` : la coupure automatique est donc active dès l'installation.
- Droits : l'utilisateur accorde tous les droits sur le projecteur et le PC (coupure de l'ADB, désactivations réversibles, Jellyfin, tâche planifiée).

## Décisions prises (et pourquoi)

Détail au format ADR dans `docs/DECISIONS.md`. Résumé :
- Enchaînement des sprints sans arrêt (choix de l'utilisateur), point d'étape par jalon.
- Pas de `.claude/` (hooks, agent relecteur) ni de dépôt GitHub : non autorisés par l'utilisateur. La CI est écrite mais ne tourne pas tant que le dépôt n'est pas poussé.
- Commits locaux sans mention de Claude (préférence de l'utilisateur).
- JDK Temurin 21, Gradle 9.9.3, AGP 9.5.3 (Kotlin intégré), Kotlin 2.5.0, compileSdk 37.
- detekt 1.23.8 : seule version stable (2.0 encore en alpha) ; le classpath Kotlin de detekt est forcé sur sa version.
- `out-storage` en Kotlin/JVM via `datastore-preferences-core` : testable sans Android.
- Modèle par défaut `qwen3.5:4b` avec `think: false` : 90 % sur l'éval, p95 1,02 s, contre 74 % pour `qwen2.5:3b` (ADR-006).
- Voix : Piper sur le PC, joué par le projecteur ; seules les réponses et les annonces parlent (ADR-017).
- Envoi vers l'écran : fenêtre superposée plein écran plutôt qu'une activité, photo réduite par le téléphone (ADR-018).
- Routines exécutées par le projecteur, une minute à la fois, rattrapage limité à 5 minutes (ADR-019).

## Écarts avec le prompt d'origine (et pourquoi)

- Modèle `qwen3.5:4b` au lieu de `qwen2.5:3b` : mesuré plus précis que les règles, le 3B ne l'est pas (ADR-006).

- Pas d'arrêt à chaque sprint : choix explicite de l'utilisateur.
- Le projecteur n'a pas « Débogage sans fil » : connexion par `adb connect <IP>:5555`, ou `adb tcpip 5555` après un branchement USB.
- Le réseau du PC est classé « Public » sous Windows, mais le projecteur joint bien Ollama (`aiOnline: true`, réponses `offline: false`) : aucun changement de profil réseau n'a été nécessaire.
- Projecteur Allwinner : AWBMS bloquait le service en silence, contourné par une API privée du constructeur (ADR-010). Build release sans R8 (ADR-009).
- Le minuteur met le projecteur en veille complète (pas seulement l'écran verrouillé).
