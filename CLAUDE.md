# VizyoVoice — consignes de travail

## Commandes
- Vérification complète (doit renvoyer 0 avant tout commit) : `./gradlew check assembleDebug`
- Formater : `./gradlew ktlintFormat`
- Tests d'un module : `./gradlew :core:domain:test`
- Couverture domaine : `./gradlew :core:domain:koverHtmlReport` (seuil 80 %, vérifié par `check`)
- Captures des écrans du téléphone (Robolectric, sans appareil) : `./gradlew :app-remote:testDebugUnitTest --tests "*Screenshot*"` → `app-remote/build/screenshots/`
- Évaluation des interpréteurs : `./gradlew :eval:run` (écrit `eval/REPORT.md`)
- Installer sur le projecteur : `adb connect <IP>:5555` puis `adb install -r app-projector/build/outputs/apk/debug/app-projector-debug.apk`

## Environnement (Windows)
- JDK : Temurin 21 (`JAVA_HOME`). SDK Android : `%LOCALAPPDATA%\Android\Sdk` (`ANDROID_HOME`, `local.properties`).
- Ollama sur le PC : `http://192.168.1.43:11434`, `OLLAMA_HOST=0.0.0.0`.

## Conventions
- Code et commentaires en anglais ; textes visibles en français dans `strings.xml` (ou constantes FR du domaine pour les `Feedback`).
- Commits Conventional Commits, atomiques, sans mention de Claude (ni trailer, ni « Generated with »).
- `:core:domain` ne dépend de rien : jamais d'`android.*`, `io.ktor.*` ni d'adaptateur (test Konsist).
- Erreurs métier = sealed class + `Outcome`, jamais d'exception métier.
- Noms de paquets Android des applis connues : uniquement dans `adapters/out-android`.
- Nouvelle dépendance : version dans `gradle/libs.versions.toml`, jamais en dur.
- Décision non triviale : ajouter un ADR court dans `docs/DECISIONS.md`.

## Pièges
- AGP 9 compile Kotlin lui-même : ne pas appliquer `org.jetbrains.kotlin.android`.
- detekt 1.23.8 embarque Kotlin 2.0.21 : la convention force cette version sur la configuration `detekt`.
- Les modules JVM ciblent Java 17 (consommés par Android) même si le JDK est 21.
- Le jeton d'appairage ne doit jamais apparaître dans un log.
- Tests JUnit 5 en expression (`fun x() = runBlocking { … }`) : typer `: Unit`, sinon JUnit ignore le test sans rien dire.
- Script qui modifie des fichiers (Python, sed) : vérifier que chaque texte visé existe (`assert`), sinon échouer. ktlint réécrit le code (`${X}` → `$X`, retours à la ligne) et un remplacement raté passe inaperçu.
- Nouvelle règle en français : lancer le test « free phrasings are left to the LLM » ; une règle trop large prend des phrases destinées au LLM.
