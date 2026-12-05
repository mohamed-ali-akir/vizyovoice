# VizyoVoice

**Assistant vocal local qui pilote un vidéoprojecteur Android avec une IA hébergée chez soi.**

Sur le téléphone, on appuie sur le micro et on dit : « mets le son un peu plus fort et lance YouTube ». La phrase part au projecteur par le Wi-Fi. Un petit LLM qui tourne sur le PC (Ollama) choisit des actions dans une liste fermée. Le projecteur les valide, les exécute et affiche « Volume 50 %, YouTube lancé ». Si l'IA est éteinte, un interpréteur à règles en français prend le relais : l'assistant fonctionne toujours.

Conçu pour un Metronic Vizyo (AOSP Android 11, 1 Go de RAM, télécommande D-pad), sans service cloud ni API payante : budget 0 €.

> L'IA ne fait que **choisir** parmi des actions codées. Le domaine reste seul juge de ce qui s'exécute : bornes, liste blanche des applis installées, 5 actions au plus. Aucun texte produit par l'IA n'est exécuté tel quel.

## Points techniques

- **Architecture hexagonale stricte** : domaine en Kotlin pur, entouré de six adaptateurs. Un test Konsist casse le build si le domaine importe Android, Ktor ou un adaptateur.
- **Chaîne de responsabilité** pour l'interprétation : les règles en français traitent d'abord les formulations fixes (exactes et instantanées), Ollama (tool calling, délai de 2,5 s) les phrases libres, avec repli sur les règles si le PC est éteint.
- **Erreurs métier en valeurs** (`sealed class` + `Outcome`) : aucune exception métier, et chaque échec est expliqué en français.
- **Sécurité réseau** : appairage par PIN, jeton de 256 bits, filtre d'IP privées, 10 requêtes/s par client, jeton jamais journalisé (testé).
- **Testé sur l'appareil réel** : volume, lancement d'applis, overlay, minuteur de veille et démarrage au boot vérifiés sur le projecteur (voir [docs/DEVICE.md](docs/DEVICE.md)). Cela a permis de trouver et contourner un gestionnaire d'arrière-plan de la ROM qui bloquait le service sans aucun log.
- **Qualité outillée** : 627 tests (JUnit 5, Kotest, MockK, Turbine, `testApplication`, `MockEngine`, Robolectric pour les écrans), couverture du domaine imposée à 80 % minimum par Kover (97,6 % mesurés), detekt, ktlint, CI GitHub Actions.
- **Choix mesurés** : un jeu de 62 phrases réelles compare les interpréteurs. Le modèle par défaut a été choisi sur ces chiffres (voir [Mesures](#mesures)).

## Architecture

```mermaid
flowchart LR
    Phone["VizyoRemote<br/>(téléphone)"] -- "REST + WebSocket<br/>Bearer" --> HTTP

    subgraph Hub["VizyoHub (projecteur)"]
        HTTP[in-http<br/>Ktor CIO]
        Domain(("core:domain<br/>cas d'usage<br/>validation"))
        Ollama[out-llm-ollama]
        Rules[out-llm-rules]
        Android[out-android]
        Storage[out-storage]
        YouTube[out-youtube]
        HTTP --> Domain
        Domain --> Ollama
        Domain --> Rules
        Domain --> Android
        Domain --> Storage
        Domain --> YouTube
    end

    Ollama -- "/api/chat + tools" --> PC[("Ollama<br/>sur le PC")]
```

| Composant | Rôle | Tourne sur |
|---|---|---|
| **VizyoHub** (`:app-projector`) | Serveur local sur le port 8765, domaine, exécution des actions, UI Compose TV | Projecteur, Android 11 |
| **VizyoRemote** (`:app-remote`) | Micro (`SpeechRecognizer` fr-FR), boutons rapides, macros, appairage | Téléphone, Android 8+ |
| **Cerveau IA** | Ollama + `qwen3.5:4b` en tool calling | PC du réseau local |

Le détail (modules, ports, flux complet d'une phrase, sécurité) se trouve dans [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). Les choix sont justifiés dans [docs/DECISIONS.md](docs/DECISIONS.md).

## Vague 2 : la maison autour du projecteur

La seconde vague (jalons J9 à J17 de [SPEC.md](SPEC.md)) ajoute ce qui sert à toute la famille, gratuit et sans cloud :

- **Sécurité** : l'ADB réseau du projecteur (ouvert sans mot de passe sur cette ROM) est surveillé, signalé à l'écran et refermé automatiquement.
- **Prières** : horaires de la mosquée lus sur Mawaqit, date hégirienne, mode Ramadan ; à l'heure de chaque prière, pause de la vidéo et nom de la prière en plein écran (voix seule, sans musique).
- **Coran** : récitation audio verset par verset, texte arabe et sens en français ; un verset du jour sur l'écran d'accueil.
- **Écran d'accueil** : heure, dates, prochaine prière, météo.
- **Voix** : Piper sur le PC dit les réponses, annonces et rappels ; questions générales au LLM local avec garde-fous.
- **Téléphone** : mode « Papa » à gros boutons, envoi de photos et de messages vers l'écran, routines, réglages des prières et du mode enfant.
- **Navigation** : flèches, validation et clic sur un texte à la voix, dans toutes les applis.
- **Mode enfant** : minutes de vidéo par jour, avertissement parlé, mise en veille, chaînes YouTube autorisées.
- **Médias** : grille de vidéos numérotée, chaînes gratuites, serveur Jellyfin sur le PC.
- **Entretien** : sauvegarde de l'état du projecteur et désactivation réversible des applis inutiles (`tools/projector/`).

## Ce qu'on peut dire

| Exemple | Action |
|---|---|
| « monte le son », « monte le son à 70 », « baisse le son de 40 », « coupe le son » | Volume : « à » fixe le niveau, « de » le fait varier (jusqu'à 100 points) |
| « lance YouTube », « ouvre Netflix », « lance Kodi » | Lancement d'appli (si installée) |
| « lance la dernière vidéo de MrBeast », « mets une vidéo de chats » | Lecture directe d'une vidéo YouTube |
| « cherche recette de crêpes sur YouTube » | Page de résultats YouTube |
| « pause », « reprends », « avance », « recule » | Lecture, pause, saut de 30 s |
| « mets la vidéo à 10 minutes », « va à 1 heure 20 », « reviens au début » | Position précise dans la vidéo |
| « avance de 2 minutes », « recule de 30 secondes » | Déplacement d'une durée |
| « éteins dans 30 minutes » | Minuteur de veille : pause, puis verrouillage de l'écran |
| « mode film », « je vais dormir » | Macro (suite de commandes enregistrée) |
| « baisse le son et mets pause » | Jusqu'à 5 actions enchaînées |
| « cherche des recettes de couscous », « montre la chaîne de Cuisine Ensemble », puis « mets la 5 », « page suivante », « les plus vues » | Grille de vidéos numérotée par-dessus l'écran |
| « c'est quand Icha », « quelle est la prochaine prière », « c'est quand l'iftar », « c'est quoi la date hégirienne » | Horaires de la mosquée (Mawaqit) et date hégirienne |
| « récite la sourate Yassine », « récite-moi la sourate al-Kahf à partir du verset dix » | Récitation verset par verset, arabe et traduction à l'écran |
| « dis à tout le monde que le dîner est prêt », « rappelle-moi à 18 h d'acheter du pain et du lait » | Annonce et rappel parlés (voix Piper du PC) |
| « quel temps fait-il ? », « il va pleuvoir demain ? » | Météo Open-Meteo |
| « pourquoi le ciel est bleu ? » | Réponse courte du LLM local ; refus poli pour l'actualité, la religion et la santé |
| « flèche bas », « descends 3 fois », « valide », « retour », « clique sur Profil » | Télécommande à la voix dans n'importe quelle appli (accessibilité) |
| « lance Arte », « ouvre Pluto TV », « lance Jellyfin » | Chaînes gratuites et films de la famille |

## Prérequis

| Outil | Version |
|---|---|
| JDK | 17 ou 21 (Temurin), `JAVA_HOME` défini |
| Android SDK | `platform-tools`, plateforme 37, `ANDROID_HOME` défini |
| Ollama | récent, modèle `qwen3.5:4b` (`ollama pull qwen3.5:4b`) |
| scrcpy | facultatif, pour voir l'écran du projecteur sur le PC |

Le Gradle wrapper est fourni : aucune installation de Gradle n'est nécessaire.

## Construire

```powershell
./gradlew check assembleDebug
```

Cette commande lance detekt, ktlint, tous les tests et la vérification de couverture, puis produit les deux APK debug :

- `app-projector/build/outputs/apk/debug/app-projector-debug.apk`
- `app-remote/build/outputs/apk/debug/app-remote-debug.apk`

Pour le projecteur, préférer le build release, non débogable : 69 Mo de RAM au lieu de 100.

```powershell
./gradlew :app-projector:assembleRelease
```

## Configurer Ollama sur le PC

Ollama doit écouter sur le réseau local, et pas seulement sur `localhost`.

1. Définir la variable d'environnement **persistante** `OLLAMA_HOST=0.0.0.0`, puis redémarrer Ollama.
2. Ouvrir le port TCP 11434 dans le pare-feu, **pour le réseau privé uniquement**. Sous Windows, le réseau Wi-Fi ou Ethernet doit être classé « Privé » pour que la règle s'applique.
3. Vérifier : `curl http://localhost:11434/api/tags`.
4. Noter l'IP locale du PC. Elle se saisit dans l'écran **Réglages** de VizyoHub (URL et modèle).

## Installer sur le projecteur

1. Sur le projecteur : Paramètres → À propos → 7 appuis sur « Numéro de build », puis activer « Débogage USB » dans les options développeur.
2. Si le projecteur ne propose pas « Débogage sans fil », brancher une première fois en USB et lancer `adb tcpip 5555`.
3. Depuis le PC :

```powershell
adb connect <IP-projecteur>:5555
```

```powershell
adb install -r app-projector/build/outputs/apk/release/app-projector-release.apk
```

4. Autoriser l'overlay de retour (le projecteur n'a pas d'écran de réglage pour cette permission) :

```powershell
adb shell appops set dev.vizyovoice.hub SYSTEM_ALERT_WINDOW allow
```

5. Activer le service d'accessibilité du minuteur de veille (Paramètres → Accessibilité, ou par ADB). La commande ADB **remplace** la liste : lire d'abord la valeur actuelle, puis la réécrire en ajoutant le service de VizyoVoice après un `:`. Exemple sur le Vizyo, qui a déjà un service de pointeur souris :

```powershell
adb shell settings get secure enabled_accessibility_services
```

```powershell
adb shell settings put secure enabled_accessibility_services "com.yyl.automouse/com.yyl.automouse.GlobalPointerAccessibilityService:dev.vizyovoice.hub/dev.vizyovoice.adapters.android.SleepAccessibilityService"
```

Android peut désactiver ce service à une mise à jour de l'APK : le réactiver si le minuteur ne marche plus.

6. Autoriser l'accès aux sessions média, pour avancer ou reculer dans une vidéo YouTube (sans cet accès, « avance » retombe sur la touche média et « mets la vidéo à 10 minutes » échoue) :

```powershell
adb shell cmd notification allow_listener dev.vizyovoice.hub/dev.vizyovoice.adapters.android.MediaSessionAccess
```

7. Facultatif, pour regarder YouTube sans publicité : installer [SmartTube](https://github.com/yuliskov/SmartTube/releases) (APK `armeabi-v7a` pour le Vizyo). VizyoVoice l'utilise alors pour toutes les commandes YouTube (ADR-014).

```powershell
adb install SmartTube_stable_32.80_armeabi-v7a.apk
```

8. Lancer VizyoHub une fois. Il redémarre ensuite seul à chaque allumage (`BOOT_COMPLETED`).

> **Sécurité : désactivez le débogage ADB une fois l'installation terminée.** Tant qu'il est actif, n'importe quel appareil du réseau peut tenter de se connecter au projecteur sur le port 5555.

## Appairer le téléphone

1. Installer `app-remote-debug.apk` sur le téléphone.
2. Sur le projecteur : **Appairer un téléphone**. Un PIN à 6 chiffres s'affiche pendant 2 minutes.
3. Sur le téléphone : choisir le projecteur trouvé par mDNS (ou saisir `IP:8765`), puis taper le PIN.

Pour tester l'API sans téléphone, toutes les routes sont décrites avec des exemples `curl` dans [docs/CURL.md](docs/CURL.md).

## API du projecteur (port 8765)

| Méthode | Route | Rôle |
|---|---|---|
| POST | `/v1/pair` | `{pin, deviceName}` → `{token}` |
| POST | `/v1/utterances` | `{text}` → `Feedback` (IA puis règles) |
| POST | `/v1/commands` | `{command}` → `Feedback` (sans IA) |
| GET | `/v1/status` | version, volume, applis disponibles, IA en ligne |
| GET / POST / DELETE | `/v1/macros` | gestion des macros |
| WS | `/v1/events` | retours en temps réel |
| GET / POST / DELETE | `/v1/routines` | routines et rappels à heure fixe |
| GET / PUT | `/v1/prayer-alerts` | rappel de chaque prière (aucun, discret, complet) |
| GET / PUT | `/v1/kid-mode` | mode enfant : minutes par jour, chaînes autorisées, minutes du jour |
| POST | `/v1/display/message`, `/v1/display/photo` | message ou photo en plein écran |

Toutes les routes sauf `/v1/pair` exigent `Authorization: Bearer <token>`.

## Tests

```powershell
./gradlew check
```

```powershell
./gradlew :core:domain:koverHtmlReport
```

```powershell
./gradlew :eval:run
```

La dernière commande lit `eval/utterances.csv` (62 phrases et commandes attendues). Elle interroge les règles, puis chaque modèle Ollama joignable (`OLLAMA_URL`, `EVAL_MODELS`), et écrit [eval/REPORT.md](eval/REPORT.md).

## Mesures

Précision sur les 62 phrases du jeu d'évaluation, latence mesurée sur le PC de développement avec le modèle déjà chargé :

| Interpréteur | Précision | Latence moyenne | p95 |
|---|---:|---:|---:|
| Règles seules (hors ligne) | 83,9 % | 0,1 ms | 0,2 ms |
| `qwen2.5:3b` puis règles | 75,8 % | 325 ms | 515 ms |
| `qwen3.5:4b` puis règles | 88,7 % | 932 ms | 1 462 ms |
| **Règles exactes, puis `qwen3.5:4b` (`think: false`), puis règles (défaut)** | **93,5 %** | **233 ms** | **1 155 ms** |

Une phrase compte comme réussie si le projecteur exécuterait exactement les actions attendues : un « lance YouTube » ajouté devant une recherche ou une lecture YouTube ne change rien à l'écran et n'est pas compté comme une erreur. Le raisonnement actif de `qwen3.5:4b` (86 %, 1,8 s en moyenne sur les 50 premières phrases) a été écarté (ADR-006).

Les règles échouent sur les phrases libres (« on se regarde des vidéos de chats », « c'est trop fort ») ; le LLM les comprend. À l'inverse, le LLM se trompe parfois sur un ordre précis (« monte le son à 70 » → +20) que les règles lisent sans erreur. D'où l'ordre retenu : les règles quand elles comprennent toute la phrase, le LLM sinon (ADR-012).

| Mesure sur le projecteur | Valeur |
|---|---|
| RAM de VizyoHub, build release (`dumpsys meminfo`, PSS total) | **69 Mo** (objectif < 80 Mo ; build debug : 100 Mo) |
| « mets le son à 30 et lance youtube », de la requête à la réponse | 0,7 s (1,85 s quand l'IA lisait toutes les phrases) |
| « pause » | 0,1 à 0,4 s (1,0 s avant) |
| « c'est un peu trop fort », phrase libre lue par l'IA | 1,6 s |
| « lance la dernière vidéo de MrBeast », jusqu'au lancement de la lecture | 3,6 s |
| Taille des APK | VizyoHub 40 Mo (release), VizyoRemote 30 Mo (debug), non minifiés |

## Limites connues

- **Extinction** : une appli non système ne peut pas éteindre le projecteur. Le minuteur met la vidéo en pause puis verrouille l'écran (`GLOBAL_ACTION_LOCK_SCREEN`). Sur le Vizyo, cela met l'appareil en veille complète. Il faut pour cela le service d'accessibilité.
- **ROM Allwinner** : le gestionnaire d'arrière-plan AWBMS est contourné par une API privée du constructeur (ADR-010). Une mise à jour de la ROM pourrait casser ce contournement.
- **Lecture YouTube sans clé d'API** : la vidéo est trouvée en lisant la page de résultats et le flux RSS public de la chaîne (ADR-011). Si YouTube change sa page, la commande retombe sur la page de résultats de recherche. Avec l'appli YouTube officielle, une publicité peut précéder la vidéo ; avec SmartTube, non.
- **Recherche Netflix** : aucun deep link de recherche fiable. « Cherche X sur Netflix » lance Netflix et l'indique dans le message.
- **Overlay** : la permission `SYSTEM_ALERT_WINDOW` s'accorde par ADB. Sans elle, le retour s'affiche dans un Toast.
- **HTTP en clair sur le réseau local** : le jeton Bearer circule sans TLS. Le risque est limité à un réseau domestique de confiance (filtre d'IP privées).
- **Jeton côté téléphone** : il est stocké dans le DataStore privé de l'appli, pas dans le Keystore, et il est exclu des sauvegardes.
- **SmartTube** : appli tierce qui va contre les conditions d'utilisation de YouTube. YouTube la casse parfois ; elle se met alors à jour d'elle-même. Elle reprend une vidéo déjà vue là où on l'avait laissée.
- **Position dans la vidéo** : avec l'appli officielle, impossible pendant une publicité YouTube (le lecteur refuse alors tout déplacement). Avancer au-delà d'une coupure publicitaire peut lancer une pub avant la reprise au bon endroit.
- **IA** : le PC doit être allumé, sinon les règles prennent le relais (« mode hors ligne » dans le retour).
- **Navigation à la voix** : le projecteur est en Android 11, sans les touches D-pad globales d'Android 13. Les flèches déplacent le focus par l'accessibilité ; une appli qui dessine son interface sans nœuds d'accessibilité n'y réagit pas.
- **Mode enfant** : le filtre de chaînes porte sur la voix, pas sur la navigation à la télécommande dans SmartTube.
- **Jellyfin** : serveur installé sur le PC ; l'assistant de démarrage, la règle de pare-feu et le client du projecteur restent à faire à la main ([docs/DEVICE.md](docs/DEVICE.md)).

## Licence et auteur

Projet personnel de portfolio (BTS SIO SLAM), par Mohamed Ali AKIR.
