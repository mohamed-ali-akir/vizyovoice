# Appareil cible : Metronic Vizyo

## Fiche (à compléter avec les relevés ADB)

| Élément | Valeur | Commande |
|---|---|---|
| Modèle | à relever | `adb shell getprop ro.product.model` |
| Version d'Android | 11 attendu (API 30) | `adb shell getprop ro.build.version.release` |
| RAM totale | 1 Go annoncé | `adb shell cat /proc/meminfo` (3 premières lignes) |
| Résolution | à relever | `adb shell wm size` |
| Applis tierces | à relever | `adb shell pm list packages -3` |
| YouTube présent | à relever | paquet exact attendu dans `out-android/KnownPackages.kt` |
| Netflix présent | à relever | idem |

## Connexion ADB

Ce projecteur n'a pas d'option « Débogage sans fil » : seul « Débogage USB » existe dans les options développeur. Deux cas possibles :

1. Le système écoute déjà sur le port 5555 (fréquent sur l'AOSP des projecteurs) : `adb connect <IP>:5555`, puis accepter « Toujours autoriser » sur l'écran.
2. Sinon, brancher une fois le projecteur en USB au PC, lancer `adb tcpip 5555`, débrancher, puis `adb connect <IP>:5555`.

## Permissions à accorder une fois

| Besoin | Commande |
|---|---|
| Overlay de retour | `adb shell appops set dev.vizyovoice.hub SYSTEM_ALERT_WINDOW allow` |
| Minuteur de veille | `adb shell settings put secure enabled_accessibility_services dev.vizyovoice.hub/dev.vizyovoice.adapters.android.SleepAccessibilityService` puis `adb shell settings put secure accessibility_enabled 1` |

## Mesures

| Mesure | Valeur | Commande |
|---|---|---|
| RAM de VizyoHub (PSS total) | à mesurer, objectif < 80 Mo | `adb shell dumpsys meminfo dev.vizyovoice.hub` |
| Démarrage au boot | à vérifier | redémarrer, puis `adb shell dumpsys activity services dev.vizyovoice.hub` |

## Comportements constatés

À remplir au premier test réel : volume (`STREAM_MUSIC`), touches média, lancement des applis, recherche YouTube, verrouillage de l'écran par le minuteur.
