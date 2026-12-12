# VizyoVoice

**Assistant vocal qui pilote un vidéoprojecteur Android avec une IA hébergée à la maison, sans cloud ni abonnement.**

[![CI](https://github.com/mohamed-ali-akir/vizyovoice/actions/workflows/ci.yml/badge.svg)](https://github.com/mohamed-ali-akir/vizyovoice/actions/workflows/ci.yml)

Sur le téléphone, on appuie sur le micro et on dit : « mets le son un peu plus fort et lance YouTube ». La phrase part au projecteur par le Wi-Fi. Un petit LLM qui tourne sur le PC (Ollama) choisit des actions dans une liste fermée. Le projecteur les valide, les exécute et affiche « Volume 50 %, YouTube lancé ». Si le PC est éteint, un interpréteur à règles en français prend le relais.

Conçu pour un Metronic Vizyo (Android 11, 1 Go de RAM, télécommande D-pad), avec un budget de 0 €.

![Écran d'accueil du projecteur : heure, dates, prochaine prière, météo](docs/screenshots/projector-home.png)

| Télécommande du téléphone | Routines et mode enfant |
|---|---|
| ![Mode simple à gros boutons](docs/screenshots/remote-simple.png) | ![Routines, alertes de prière et mode enfant](docs/screenshots/routines.png) |

*Captures produites par les tests Robolectric, avec des données de test (heure figée, vignettes de couleur).*

## Ce que ça fait

- **Comprend le français parlé** : volume, applis, lecture et position dans une vidéo YouTube, minuteur de veille, macros, jusqu'à 5 actions par phrase.
- **Cherche et lance des vidéos** sans clé d'API YouTube, avec une grille numérotée par-dessus l'écran (« mets la 5 », « page suivante »).
- **Sert de télécommande à la voix** dans n'importe quelle appli : flèches, validation, clic sur un texte affiché (« clique sur Profil »).
- **Accompagne la famille** : horaires de prière de la mosquée (Mawaqit), récitation du Coran verset par verset, météo, annonces et rappels parlés.
- **Protège les enfants** : minutes de vidéo par jour, avertissement parlé, mise en veille, liste de chaînes YouTube autorisées.
- **Surveille le projecteur** : l'ADB réseau, ouvert sans mot de passe sur cette ROM, est signalé à l'écran et refermé automatiquement.

La liste des phrases reconnues et les routes de l'API sont dans [docs/USAGE.md](docs/USAGE.md).

> L'IA ne fait que **choisir** parmi des actions codées. Le domaine reste seul juge de ce qui s'exécute : bornes, liste blanche des applis installées, 5 actions au plus. Aucun texte produit par l'IA n'est exécuté tel quel.

## Stack

| Couche | Outil | Version |
|---|---|---|
| Langage | Kotlin | 2.5.0 |
| Build | Gradle (wrapper), Android Gradle Plugin | AGP 9.5.3 |
| Serveur du projecteur et client HTTP | Ktor (CIO, WebSocket) | 3.6.2 |
| Injection de dépendances | Koin | 4.2.2 |
| Concurrence et sérialisation | kotlinx.coroutines, kotlinx.serialization | 1.11.0, 1.13.0 |
| Interfaces | Jetpack Compose (BOM), Compose for TV (`tv-material`) | 2026.12.00, 1.1.0 |
| Stockage | DataStore | 1.3.0 |
| IA locale | Ollama, modèle `qwen3.5:4b` en tool calling | — |
| Tests | JUnit, Kotest, MockK, Turbine, Robolectric, Konsist | JUnit 6.1.3, Kotest 6.2.7, Robolectric 4.18.1 |
| Qualité | detekt, ktlint, Kover | 1.23.8, 1.8.0, 0.9.11 |

## Démarrer

Prérequis : JDK 17 ou 21 et le SDK Android (plateforme 37) ; Gradle n'est pas à installer.

```powershell
git clone https://github.com/mohamed-ali-akir/vizyovoice.git
```

```powershell
cd vizyovoice
```

```powershell
./gradlew check assembleDebug
```

Cette commande lance detekt, ktlint, tous les tests et le contrôle de couverture, puis produit les deux APK debug :

- `app-projector/build/outputs/apk/debug/app-projector-debug.apk` (le projecteur)
- `app-remote/build/outputs/apk/debug/app-remote-debug.apk` (le téléphone)

Il n'y a pas de compte de démonstration : le téléphone s'appaire avec un PIN à 6 chiffres affiché sur le projecteur. La configuration d'Ollama sur le PC, l'installation sur le projecteur par ADB et l'appairage sont détaillés dans [docs/INSTALL.md](docs/INSTALL.md). Pour tester l'API sans téléphone : [docs/CURL.md](docs/CURL.md).

## Tests

```powershell
./gradlew check
```

```powershell
./gradlew :eval:run
```

- **642 tests** : domaine (cas d'usage, validation), routes HTTP avec `testApplication`, adaptateurs avec `MockEngine`, règles en français, écrans Compose avec Robolectric.
- **Couverture du domaine** imposée à 80 % minimum par Kover ; 97,6 % des lignes mesurées.
- **Architecture vérifiée** : un test Konsist casse le build si le domaine importe Android, Ktor ou un adaptateur.
- **Évaluation des interpréteurs** : `:eval:run` passe 62 phrases réelles aux règles et à chaque modèle Ollama joignable, puis écrit [eval/REPORT.md](eval/REPORT.md).

| Interpréteur | Précision sur 62 phrases | Latence moyenne |
|---|---:|---:|
| Règles seules (hors ligne) | 83,9 % | 0,1 ms |
| `qwen3.5:4b` puis règles | 88,7 % | 932 ms |
| **Règles exactes, puis `qwen3.5:4b`, puis règles (défaut)** | **93,5 %** | **233 ms** |

J'ai choisi cet ordre sur ces chiffres : les règles lisent sans erreur un ordre précis (« monte le son à 70 »), le LLM comprend les phrases libres (« c'est un peu trop fort »). Toutes les mesures, dont la RAM et les temps de réponse sur le projecteur, sont dans [docs/MESURES.md](docs/MESURES.md).

## Architecture

```mermaid
flowchart LR
    Phone["VizyoRemote<br/>(téléphone)"] -- "REST + WebSocket<br/>Bearer" --> HTTP

    subgraph Hub["VizyoHub (projecteur)"]
        HTTP[in-http<br/>Ktor CIO]
        Domain(("core:domain<br/>cas d'usage<br/>validation"))
        LLM[out-llm-ollama<br/>out-llm-rules]
        Device[out-android<br/>out-storage]
        Web[out-youtube, out-mawaqit<br/>out-quran, out-weather<br/>out-voice]
        HTTP --> Domain
        Domain --> LLM
        Domain --> Device
        Domain --> Web
    end

    LLM -- "/api/chat + tools" --> PC[("Ollama et Piper<br/>sur le PC")]
```

- **Hexagonale stricte** : le domaine est en Kotlin pur, entouré de dix adaptateurs.
- **Chaîne de responsabilité** pour l'interprétation : règles exactes, puis Ollama (délai de 2,5 s), puis règles en repli.
- **Erreurs métier en valeurs** (`sealed class` + `Outcome`) : aucune exception métier, chaque échec est expliqué en français.
- **Testé sur l'appareil réel** : ces essais ont révélé un gestionnaire d'arrière-plan de la ROM qui tuait le service sans log ; il est contourné ([docs/DEVICE.md](docs/DEVICE.md)).

Détail des modules, des ports et du flux d'une phrase : [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). Les choix sont justifiés dans 27 décisions : [docs/DECISIONS.md](docs/DECISIONS.md). Le découpage en jalons est dans [SPEC.md](SPEC.md).

## Sécurité

- Appairage par PIN à 6 chiffres valable 2 minutes ; cinq erreurs annulent le PIN.
- Jeton aléatoire de 256 bits exigé sur toutes les routes ; le projecteur n'en garde que l'empreinte SHA-256.
- Filtre d'IP privées et limite de 10 requêtes par seconde et par client.
- Le jeton n'apparaît jamais dans un log (vérifié par un test).
- L'IA choisit dans une liste fermée d'actions, toutes bornées et validées par le domaine.
- Le jeton du téléphone est exclu des sauvegardes Android.

## Limites connues

- **Pas d'extinction** : une appli non système ne peut pas éteindre le projecteur. Le minuteur met en pause puis verrouille l'écran, ce qui met le Vizyo en veille.
- **HTTP en clair** : le jeton circule sans TLS sur le réseau local. Le risque est limité à un réseau domestique de confiance.
- **Jeton côté téléphone** : stocké dans le DataStore privé de l'appli, pas dans le Keystore.
- **ROM Allwinner** : le contournement du gestionnaire d'arrière-plan passe par une API privée du constructeur ; une mise à jour de la ROM pourrait le casser.
- **YouTube sans clé d'API** : la vidéo est trouvée en lisant la page de résultats et le flux RSS de la chaîne. Si YouTube change sa page, la commande retombe sur la recherche.
- **Navigation à la voix** : Android 11 n'a pas les touches D-pad globales. Une appli sans nœuds d'accessibilité n'y réagit pas.
- **Mode enfant** : le filtre de chaînes porte sur la voix, pas sur la navigation à la télécommande dans SmartTube.
- **IA** : le PC doit être allumé ; sinon les règles prennent le relais (« mode hors ligne » dans le retour).

Liste complète, avec Netflix, SmartTube, l'overlay et Jellyfin : [docs/LIMITES.md](docs/LIMITES.md).

## Licence et auteur

Projet personnel de portfolio (BTS SIO SLAM), par Mohamed Ali AKIR, sous licence [MIT](LICENSE).
