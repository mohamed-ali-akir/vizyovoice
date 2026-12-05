# Installer VizyoVoice

Guide complet : construire les APK, préparer le PC, installer le projecteur et appairer le téléphone. Retour au [README](../README.md).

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

Pour tester l'API sans téléphone, toutes les routes sont décrites avec des exemples `curl` dans [docs/CURL.md](CURL.md).
