# Appareil cible : Metronic Vizyo

Relevés faits par ADB le 4 décembre 2026.

## Fiche

| Élément | Valeur | Commande |
|---|---|---|
| Modèle déclaré | `ADT-3` (fabricant `askey`, ROM `custom`) | `adb shell getprop ro.product.model` |
| Plateforme | Allwinner (paquets `com.softwinner.*`), lanceur Zeasn « whale » | `adb shell pm list packages` |
| Android | 11 (API 30), `armeabi-v7a` (32 bits) | `getprop ro.build.version.release`, `ro.product.cpu.abi` |
| RAM totale | 932 Mo (`MemTotal: 954248 kB`), environ 420 Mo disponibles au repos | `adb shell cat /proc/meminfo` |
| Écran | 1280 × 720, 160 dpi | `adb shell wm size`, `wm density` |
| Type | Android TV (`android.software.leanback`, `android.hardware.type.television`) | `adb shell pm list features` |
| YouTube | `com.google.android.youtube.tv`, et SmartTube 32.80 (`org.smarttube.stable`, installé le 4 décembre 2026) | `adb shell pm list packages -3` |
| Netflix | `com.netflix.mediaclient` (version mobile, pas `com.netflix.ninja`) | idem |
| Kodi | `org.xbmc.kodi` | idem |
| Autres applis tierces | Prime Video (`com.amazon.amazonvideo.livingroom`), WPS Office TV, AirScreen | idem |
| Accessibilité déjà active | `com.yyl.automouse/.GlobalPointerAccessibilityService` (pointeur souris de la télécommande) | `settings get secure enabled_accessibility_services` |

Les trois applis installées correspondent déjà à `KnownPackages` : aucun nom de paquet n'a eu besoin d'être changé.

## Connexion ADB

Le projecteur n'a pas d'option « Débogage sans fil ». Avec « Débogage USB » activé, il écoute pourtant directement sur le port 5555 : `adb connect 192.168.1.178:5555` a marché du premier coup, sans fenêtre d'autorisation.

## Particularités de la ROM (important)

### AWBMS bloque les services en silence

La ROM Allwinner embarque un gestionnaire d'arrière-plan, AWBMS (`dumpsys background`). Son réglage `enableSkipService:true` ignore **sans aucun log** les `startService` et `startForegroundService` des applis absentes de sa liste blanche. Les applis débogables (build debug) ne sont pas concernées, ce qui masquait le problème pendant le développement.

Symptôme : après un redémarrage ou un `force-stop`, l'écran de VizyoHub s'affiche mais le serveur ne démarre jamais (port 8765 fermé).

Correctif (ADR-010) : à chaque démarrage du processus, `AwbmsWhitelist` ajoute l'appli à la liste blanche utilisateur d'AWBMS, par un appel binder `android.aw.IBackgroundManager.setUserWhitelist`, transaction 4. Cette liste n'est gardée qu'en mémoire, d'où l'appel répété à chaque fois. Sur un autre appareil, le service `background` n'existe pas et l'appel ne fait rien.

Vérification à la main :

```powershell
adb shell dumpsys background whitelist
```

La section « User Whitelist » doit contenir `dev.vizyovoice.hub`.

### Accessibilité perdue à chaque mise à jour

Android retire le service d'accessibilité de la liste des services actifs à chaque `adb install -r`. Il faut ensuite le réactiver **en conservant** le service souris déjà présent :

```powershell
adb shell settings put secure enabled_accessibility_services "com.yyl.automouse/com.yyl.automouse.GlobalPointerAccessibilityService:dev.vizyovoice.hub/dev.vizyovoice.adapters.android.SleepAccessibilityService"
```

Si le service reste « activé mais non lié » (`dumpsys accessibility`, section « Bound services »), redémarrer le projecteur.

Depuis le J17, le même service sert aussi la télécommande à la voix (« flèche bas », « valide », « clique sur Profil ») : il lit la fenêtre au premier plan, seulement au moment d'une demande. Après la mise à jour qui l'introduit, Android peut redemander l'accord : le réactiver avec la même commande.

### Le verrouillage d'écran met le projecteur en veille

Le minuteur appelle `GLOBAL_ACTION_LOCK_SCREEN`. Sur ce projecteur, cette action ne fait pas que verrouiller l'écran : l'appareil passe en veille complète. Image et Wi-Fi sont coupés, et ADB se déconnecte. On le rallume avec la télécommande.

## Permissions à accorder une fois

| Besoin | Commande |
|---|---|
| Overlay de retour | `adb shell appops set dev.vizyovoice.hub SYSTEM_ALERT_WINDOW allow` |
| Minuteur de veille | commande `settings put secure enabled_accessibility_services` ci-dessus |
| Avance et position dans les vidéos | `adb shell cmd notification allow_listener dev.vizyovoice.hub/dev.vizyovoice.adapters.android.MediaSessionAccess` |

## Mesures

| Mesure | Valeur |
|---|---|
| RAM de VizyoHub, build **release** (PSS total, en arrière-plan, après plusieurs commandes) | **69 Mo** (Java 12 Mo, natif 8 Mo, code 28 Mo) |
| RAM de VizyoHub, build debug | 100 Mo (code non optimisé : 50 Mo) |
| « mets le son à 30 et lance youtube » (requête HTTP → réponse, IA comprise) | 1,85 s |
| « pause » | 1,0 s |
| « mets le son à 25 et lance kodi » | 1,5 s |
| Démarrage au boot | serveur à l'écoute environ 1 min après la mise sous tension, préchauffage d'Ollama compris |

## Comportements constatés

| Action | Résultat |
|---|---|
| Volume (`STREAM_MUSIC`) | OK : 100 → 30 → 40 → 25 %, relu par `/v1/status` |
| Lancement YouTube, Kodi | OK : l'appli passe au premier plan (`mResumedActivity`) |
| Touches média (pause) | OK |
| Position dans la vidéo | OK par la session média de YouTube : « mets la vidéo à 3 minutes » → 3:00, « avance de 2 minutes » → 5:01, « recule de 1 minute » → 4:02, « avance » → +30 s, la lecture continue. La touche `MEDIA_FAST_FORWARD` mettait au contraire YouTube en pause. Pendant une pub, le lecteur n'accepte aucun déplacement (`actions` sans `ACTION_SEEK_TO`). |
| SmartTube | OK : lecture directe sans publicité (« lance la dernière vidéo de MrBeast », 1,4 s), page de recherche, lancement. Sa session média accepte aussi `ACTION_SEEK_TO` : position, avance, recul, pause et reprise vérifiés. |
| Volume exact | « monte le son à 70 » → 70 %, « baisse le son à 10 » → 10 %, « monte le son de 50 » → 60 %, en 0,1 à 0,3 s (règles, sans IA) |
| Lecture directe YouTube | OK : « lance la dernière vidéo de MrBeast » ouvre la dernière vidéo de la chaîne (3,6 s), « mets une vidéo de chats » lance la première vidéo trouvée. Une pub YouTube peut passer avant. |
| Overlay de retour | OK : bulle « Volume 30 %, YouTube lancé » en bas de l'écran |
| Refus du domaine | OK : volume 140 → HTTP 422 `volume_out_of_range` |
| Minuteur de veille (1 min) | OK : le projecteur passe en veille après 60 s |
| Appairage | OK : PIN affiché, jeton de 64 caractères hexadécimaux, 401 sans jeton |
| IA | Ollama joignable depuis le projecteur (`aiOnline: true`), réponses `offline: false` |

## Sauvegarde et allègement (J16)

À lancer depuis le PC, une fois « Débogage USB » réactivé et `adb connect <IP>:5555` fait :

```powershell
.\tools\projector\Backup-Projector.ps1 -Device <IP>:5555
.\tools\projector\Set-ProjectorApps.ps1 -Device <IP>:5555
```

- `Backup-Projector.ps1` ne change rien : il écrit dans `docs/projector-state/<date>/` la liste des applis (toutes, tierces, désactivées), les réglages `global`/`secure`/`system`, les permissions et appops de VizyoVoice et le service d'accessibilité actif. Les lignes qui identifient l'appareil ou le réseau (android_id, adresse Bluetooth, Wi-Fi, comptes, mots de passe, jetons) sont retirées ; les données privées des applis (dont le jeton d'appairage) ne sont jamais lues.
- `Set-ProjectorApps.ps1` désactive YouTube TV (SmartTube le remplace, VizyoVoice l'ouvre en premier) et WPS Office par `pm disable-user` : rien n'est désinstallé ni effacé. La liste est gardée dans `docs/projector-state/disabled-by-vizyovoice.txt` ; `-Undo` réactive tout. `-DryRun` affiche seulement les commandes.

## Jellyfin : les films de la famille (J17)

Le serveur tourne sur le PC (installé le 5 décembre 2026 par `winget install Jellyfin.Server`, version 12.4, service Windows `JellyfinServer`, démarrage automatique). Il répond sur `http://localhost:8096`.

Reste à faire à la main, une seule fois :

1. **Assistant de démarrage** : ouvrir `http://localhost:8096` sur le PC, choisir le français, créer le compte administrateur (mot de passe choisi par vous) et ajouter le dossier des films (par exemple `D:\Films`).
2. **Pare-feu** : le réseau Wi-Fi du PC est en profil « Public » et aucune règle n'autorise le port 8096. Le projecteur ne peut donc pas joindre le serveur. Dans un PowerShell administrateur :

   ```powershell
   New-NetFirewallRule -DisplayName "Jellyfin (réseau local)" -Direction Inbound -Protocol TCP -LocalPort 8096 -RemoteAddress LocalSubnet -Action Allow
   ```

   La règle n'ouvre le port qu'aux appareils de la box (`LocalSubnet`), pas à Internet.
3. **Client sur le projecteur** : télécharger l'APK officiel « Jellyfin for Android TV » (`org.jellyfin.androidtv`) depuis `https://repo.jellyfin.org/files/client/android/` ou F-Droid, puis `adb install jellyfin-androidtv.apk` (ADB doit être rouvert, voir « Connexion ADB »). Au premier lancement, entrer l'adresse `http://192.168.1.43:8096`.

Ensuite « lance Jellyfin » ouvre l'appli comme les autres (`KnownApp.JELLYFIN`, paquets `org.jellyfin.androidtv` puis `org.jellyfin.mobile`).
