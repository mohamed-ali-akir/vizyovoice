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

## Décisions prises (et pourquoi)

Détail au format ADR dans `docs/DECISIONS.md`. Résumé :
- Enchaînement des sprints sans arrêt (choix de l'utilisateur), point d'étape par jalon.
- Pas de `.claude/` (hooks, agent relecteur) ni de dépôt GitHub : non autorisés par l'utilisateur. La CI est écrite mais ne tourne pas tant que le dépôt n'est pas poussé.
- Commits locaux sans mention de Claude (préférence de l'utilisateur).
- JDK Temurin 21, Gradle 9.9.3, AGP 9.5.3 (Kotlin intégré), Kotlin 2.5.0, compileSdk 37.
- detekt 1.23.8 : seule version stable (2.0 encore en alpha) ; le classpath Kotlin de detekt est forcé sur sa version.
- `out-storage` en Kotlin/JVM via `datastore-preferences-core` : testable sans Android.
- Modèle par défaut `qwen3.5:4b` avec `think: false` : 90 % sur l'éval, p95 1,02 s, contre 74 % pour `qwen2.5:3b` (ADR-006).

## Écarts avec le prompt d'origine (et pourquoi)

- Modèle `qwen3.5:4b` au lieu de `qwen2.5:3b` : mesuré plus précis que les règles, le 3B ne l'est pas (ADR-006).

- Pas d'arrêt à chaque sprint : choix explicite de l'utilisateur.
- Le projecteur n'a pas « Débogage sans fil » : connexion par `adb connect <IP>:5555`, ou `adb tcpip 5555` après un branchement USB.
- Le réseau du PC est classé « Public » sous Windows, mais le projecteur joint bien Ollama (`aiOnline: true`, réponses `offline: false`) : aucun changement de profil réseau n'a été nécessaire.
- Projecteur Allwinner : AWBMS bloquait le service en silence, contourné par une API privée du constructeur (ADR-010). Build release sans R8 (ADR-009).
- Le minuteur met le projecteur en veille complète (pas seulement l'écran verrouillé).
