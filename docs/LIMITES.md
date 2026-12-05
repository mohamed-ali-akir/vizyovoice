# Limites connues

Ce que VizyoVoice ne fait pas, ou fait avec des réserves. Retour au [README](../README.md). Les ADR cités sont dans [DECISIONS.md](DECISIONS.md).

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
- **Jellyfin** : serveur installé sur le PC ; l'assistant de démarrage, la règle de pare-feu et le client du projecteur restent à faire à la main ([docs/DEVICE.md](DEVICE.md)).
