# Verrouille l'ADB, puis fais parler ton salon

Le premier ajout ne coûte rien et ne se voit pas : aujourd'hui, **n'importe quel appareil connecté au Wi-Fi peut prendre le contrôle du projecteur par ADB sur le port 5555 sans aucune demande d'autorisation** (`ro.adb.secure=0`). Il faut donc couper le débogage réseau en dehors des installations, avant tout le reste. Ensuite, les gains les plus forts pour le moins d'argent viennent de trois endroits. D'abord la pièce : obscurité, projecteur centré avec le trapèze à zéro, toile blanc mat, et son filaire en jack vers une barre de son qui met les voix en avant. Ensuite les fonctionnalités de VizyoVoice qui touchent le quotidien de tes parents : horaires de prière à la voix, rappel qui met la vidéo en pause, Coran récité avec la traduction à l'écran, réponses parlées, photo envoyée du téléphone vers l'écran, sélecteur de vidéos numéroté. Enfin un petit homelab hébergé d'abord sur ton PC Windows, avec Immich pour les photos de famille et Jellyfin plus tard. Le matériel vraiment utile tient en grande partie sous 200 €, à condition d'étaler les achats : rideaux, câble jack, barre de son avec entrée AUX, et émetteur IR Wi-Fi à environ 26 $. Un boîtier Google TV certifié (60 à 119 €) ne se justifie que si DRM Info confirme le Widevine L3, qui limite Netflix à 480p. L'effet « waouh » repose moins sur la technique que sur trois règles. Les réponses de la démo passent par les règles en moins d'une seconde, jamais par le LLM. Le contenu est personnel : leurs photos, leurs prières, leurs sourates. Et une voix répond. Cinq points restent à tester sur l'appareil avant d'acheter : le niveau Widevine, la webcam USB, AirScreen face à AWBMS, le rallumage après une coupure de courant et l'allumage par HDMI-CEC depuis un boîtier.

## Un Android bridé mais pilotable, avec une porte ADB grande ouverte

### Points forts

Ton installation a déjà ce qui manque à la plupart des projecteurs bas de gamme : **une couche de contrôle à toi**. VizyoHub tourne en service de premier plan, démarre avec le projecteur et s'annonce en mDNS. Il est protégé par un appairage PIN, un jeton bearer, un filtre d'IP privées et une limite de débit. L'interpréteur passe par les règles avant le LLM : il atteint **93,5 % de réussite sur 62 phrases** et répond en 0,1 à 0,4 s sur les formulations fixes. C'est la base de presque tout le classement : la plupart des meilleurs ajouts sont des fonctionnalités logicielles gratuites qui s'appuient sur ce socle.

Côté logiciels, le projecteur est déjà bien équipé. SmartTube donne YouTube sans publicité. Kodi est installé. AirScreen reçoit AirPlay, Google Cast (émulé), Miracast et DLNA, et sa compatibilité Cast « a étonnamment bien marché » sur un appareil non Google dans un test ([AFTVnews](https://www.aftvnews.com/airscreen-turns-your-fire-tv-into-a-chromecast-with-support-for-google-cast-and-apple-airplay/)).

Côté matériel, plusieurs portes sont ouvertes :

- le service HDMI-CEC tourne, le projecteur joue le rôle d'un « téléviseur » CEC et le contrôle est activé ;
- l'hôte USB est présent, et Android déclare savoir gérer une caméra et un micro externes ;
- le Bluetooth fonctionne ;
- il reste 4,2 Go de stockage libre ;
- le PC Windows fait tourner Ollama sur le réseau local.

### Points faibles

Les limites sont matérielles et ne se corrigent pas en logiciel. Le projecteur a **932 Mo de RAM, dont environ 420 Mo libres au repos**, un Android 32 bits et une dalle native en 1280x720. Les revendeurs annoncent pourtant du « Full HD 1080p » et « 25 000 lumens » sans valeur ANSI ([Cdiscount](https://www.cdiscount.com/f-0-AABSG63270.html)).

Aucune mesure indépendante de la luminosité du Vizyo n'existe. Pour une marque économique, un utilisateur a mesuré moins de 300 lumens réels pour 600 « ANSI » annoncés ([Dealabs, ETOE E3 Pro](https://www.dealabs.com/bons-plans/videoprojecteur-etoe-e3-pro-full-hd-1080p-600-ansi-android-tv-11-officiel-avec-netflix-autofocus-et-son-20w-entrepot-eu-3333521)). Le Vizyo fournit très probablement quelques centaines de lumens réels tout au plus. **La pièce compte donc plus que l'appareil.**

Le son se limite à **3 W par canal**. Les sorties sont le jack 3,5 mm et le Bluetooth, sans HDMI ARC ni sortie optique ([Boulanger](https://www.boulanger.com/ref/9000914603)). Le projecteur n'a que le Wi-Fi : la fonction Ethernet est déclarée, mais aucune interface n'existe.

Le système n'est pas certifié par Google, ce qui pose trois problèmes :

- **pas de Widevine L1 sans système sécurisé**, alors que Netflix exige le L1 au-delà de 480p ([CNX Software](https://www.cnx-software.com/2015/12/30/why-doesnt-your-android-tv-box-play-full-hd-or-4k-videos-in-netflix/?amp=1&noamp=mobile)) ;
- Netflix indique qu'un appareil non certifié Play Protect ne peut pas utiliser son application ([aide Netflix](https://help.netflix.com/fr/node/47985)) ;
- les applications de chaînes françaises qui vérifient l'intégrité de l'appareil via Play Integrity peuvent refuser de fonctionner ([Android Developers](https://developer.android.com/google/play/integrity/improvements?hl=fr)).

Enfin, AWBMS bloque sans prévenir les services des applications qui ne sont pas sur sa liste blanche. C'est le piège caché derrière chaque application qui doit tourner en arrière-plan : récepteur AirScreen, économiseur d'écran photo, raccourci du lanceur.

### Risques

Le risque principal est l'ADB réseau ouvert sans autorisation. Les boîtiers Android non certifiés sont une cible connue : Google a attaqué en justice, le 17 juillet 2025, les opérateurs d'un botnet de **plus de 10 millions d'appareils, tous non certifiés** ([Selectra](https://selectra.info/telecom/actualites/marche/boitier-android-tv-black-friday-play-protect)).

Les autres risques sont plus modestes :

- SmartTube n'est pas sur le Play Store parce qu'il enfreint les conditions d'utilisation de YouTube ([BGR](https://bgr.com/2028233/android-tv-apps-install-before-google-removes-sideloading)). Le risque pour le compte reste faible tant que tu ne te connectes pas.
- La version téléphone de Netflix peut cesser de fonctionner du jour au lendemain.
- Une mise à jour peut casser une application installée hors store sans prévenir ([XDA](https://xda-developers.com/how-to-sideload-apps-android-tv/)).
- Des commandes ADB non vérifiées, y compris générées par une IA, peuvent endommager durablement un Android TV ([Notebookcheck](https://www.notebookcheck.com/Projekt-tv-detox-Android-TV-mit-KI-und-ADB-von-Bloatware-befreien.1429434.0.html)). Cet avertissement vaut aussi pour les commandes de ce rapport.

## Le classement : sécurité d'abord, puis la prière, la pièce et la voix

**Méthode.** Le classement repose sur un jugement, pas sur une formule automatique. Chaque ajout reçoit trois notes sur 5 : **impact** (changement réel pour la famille), **qualité de vie** (gain au quotidien) et **waouh** (effet sur tes parents). Je compte l'impact à peu près double, puis j'ajoute un bonus quand l'ajout est gratuit et rapide. Je retire des points quand il dépend d'un test matériel non fait ou qu'il coûte cher. La sécurité passe avant tout le reste, quelle que soit sa note waouh.

Deux ajouts méritent une explication. La sauvegarde des photos (n°21) arrive tard dans la liste, mais **elle devient obligatoire dès que tu fais le n°12**. Le boîtier Google TV (n°15) est **conditionné au test DRM Info**.

Légende des coûts : 0 € signifie que c'est du logiciel ou ton propre code. **€€** signale un achat de plus de 50 €. Les prix marqués « estim. » sont des estimations non sourcées.

| Rang | Ajout | Catégorie | Ce que ça apporte | Coût | Effort | Impact | QdV | Waouh |
|---|---|---|---|---|---|---|---|---|
| 1 | Couper l'ADB réseau hors maintenance, avec alerte et coupure automatique par VizyoHub | sécurité | Ferme la prise de contrôle par n'importe quel appareil du Wi-Fi | 0 € | très faible | 5 | 3 | 1 |
| 2 | Horaires de prière à la voix (« C'est quand le Maghrib ? ») avec affichage à l'écran | fonctionnalité VizyoVoice | Réponse instantanée, utile cinq fois par jour | 0 € | faible | 5 | 5 | 5 |
| 3 | Rideaux occultants | matériel | Le plus gros gain d'image pour un projecteur faible | 20-60 € (estim.) | très faible | 5 | 4 | 4 |
| 4 | Projecteur centré, trapèze à zéro, image de 80 à 90 pouces, toile fournie bien tendue | réglage | Netteté et luminosité retrouvées gratuitement | 0 € | faible | 4 | 3 | 4 |
| 5 | Réponses parlées (voix Piper en français) et annonces à la maison | fonctionnalité VizyoVoice | Le projecteur répond, et « dis à tout le monde que le repas est prêt » | 0 € | moyen | 4 | 4 | 5 |
| 6 | « Envoie sur la télé » : photo ou message du téléphone vers l'écran | fonctionnalité VizyoVoice | Partage familial instantané, avec le nom de l'expéditeur | 0 € | faible à moyen | 4 | 4 | 5 |
| 7 | Sélecteur de vidéos numéroté (« montre la chaîne de… », « mets la 5 ») | fonctionnalité VizyoVoice | Choisir une vidéo sans télécommande | 0 € | moyen | 4 | 5 | 4 |
| 8 | Rappel de prière : pause automatique de la vidéo, adhan récité (en option) puis reprise | fonctionnalité VizyoVoice | Le projecteur respecte les prières au lieu de les concurrencer | 0 € | moyen | 4 | 4 | 5 |
| 9 | « Récite Yassine » : récitation avec le texte arabe et la traduction Hamidullah verset par verset | fonctionnalité VizyoVoice | Usage familial fort, contenu choisi par les parents | 0 € | moyen | 4 | 4 | 5 |
| 10 | Câble jack 3,5 mm et barre de son avec entrée AUX et mode dialogue | matériel | Voix claires sans décalage avec l'image | ~10 € + 100-150 € **€€** | faible | 4 | 5 | 3 |
| 11 | Chaînes françaises légales et gratuites (Arte, Pluto TV, Molotov gratuit, Arte +7 dans Kodi) lancées par la voix | logiciel | Télé en direct et replay pour les parents | 0 € | faible (tests) | 4 | 5 | 3 |
| 12 | Immich sur le PC et « Montre les photos de l'été 2019 » | homelab et VizyoVoice | Les photos de famille par la voix, en grand | 0 € (+ disque) | élevé | 5 | 4 | 5 |
| 13 | Écran d'accueil : horloge, date grégorienne et hégirienne, météo, prochaine prière, verset du jour | fonctionnalité VizyoVoice | Le projecteur « vit » dans la pièce au lieu d'un écran vide | 0 € | moyen | 3 | 4 | 5 |
| 14 | Télécommande simplifiée « Papa » : six gros boutons et un micro dans l'appli téléphone | fonctionnalité VizyoVoice | Utilisable par des parents non techniciens | 0 € | faible | 3 | 5 | 3 |
| 15 | DRM Info, puis boîtier Google TV certifié si le niveau est L3 | matériel | Netflix et Prime en HD, applis TF1+, M6+ et france.tv officielles | 60-119 € **€€** | faible (rebranchement de VizyoVoice : moyen) | 4 | 4 | 3 |
| 16 | Émetteur IR Wi-Fi (Broadlink RM4 mini) : « Allume le projecteur » | matériel | Allumage à la voix depuis la veille | ~26 $ (~25-35 €) | moyen | 3 | 4 | 4 |
| 17 | Navigation dans les applis par l'accessibilité (flèches à la voix, clic sur un texte, profil Netflix) | fonctionnalité VizyoVoice | Piloter Netflix, Prime et Kodi sans télécommande | 0 € | élevé | 4 | 4 | 4 |
| 18 | Mode Ramadan : compte à rebours de l'iftar, rappel du suhoor, carte du jour | fonctionnalité VizyoVoice | Moment fort de l'année, se branche sur le n°2 | 0 € | faible | 3 | 4 | 5 |
| 19 | Routines à heure fixe et rappels parlés (médicaments, « bonne nuit » à 22 h 30) | fonctionnalité VizyoVoice | Automatise le quotidien, sans aucun son musical | 0 € | faible | 3 | 4 | 3 |
| 20 | Allègement du projecteur (désactivation réversible, animations) et sauvegarde de son état | réglage | Plus de RAM libre et retour arrière possible | 0 € | faible | 3 | 3 | 1 |
| 21 | Sauvegarde 3-2-1 des photos et de la base Immich | homelab | Ne jamais perdre les photos de famille | disque USB (prix non sourcé) | moyen | 5 | 2 | 1 |
| 22 | Micro mains libres « Hé Vizyo » (vieux téléphone ou Voice PE) | fonctionnalité VizyoVoice et matériel | Parler sans sortir son téléphone | 0 € ou 59 € **€€** | élevé | 4 | 5 | 5 |
| 23 | Jellyfin sur le PC et client Android TV 0.20 en 32 bits | homelab | Vidéos de famille et films possédés, pilotables à la voix | 0 € | moyen | 3 | 3 | 3 |
| 24 | Mode enfant : chaînes autorisées et temps d'écran | fonctionnalité VizyoVoice | Contrôle parental adapté au foyer, sans musique | 0 € | moyen | 3 | 4 | 2 |
| 25 | Questions générales au LLM avec garde-fous (« Explique-moi les volcans ») | fonctionnalité VizyoVoice | Effet « assistant intelligent » | 0 € | faible à moyen | 2 | 3 | 4 |
| 26 | Souris aérienne Bluetooth | matériel | Pointeur fiable pour Netflix en version téléphone | 10-20 € (estim.) | très faible | 2 | 3 | 2 |
| 27 | Lanceur familial léger (FLauncher ou Projectivy) | réglage | Accueil simplifié, applis inutiles cachées | 0 € | moyen (risque sur la touche Accueil) | 2 | 3 | 3 |
| 28 | Home Assistant en machine virtuelle sur le PC | homelab | Scènes « mode cinéma », prises et lumières, sonnette | 0 € | élevé | 2 | 2 | 3 |
| 29 | AdGuard Home (filtrage familial) et Tailscale (accès à distance) | homelab | Filtrage des sites adultes et des traqueurs, accès à distance pour la famille | 0 € | moyen | 2 | 2 | 1 |
| 30 | Appel vidéo sur grand écran (webcam USB et Jitsi, ou téléphone en miroir) | matériel et VizyoVoice | « Voir les petits-enfants en grand » | webcam 20-40 € (estim.) | élevé, incertain | 3 | 3 | 5 |

## Sécurité et entretien : trois gestes gratuits qui protègent tout le reste

### N°1 : couper l'ADB réseau en dehors des installations

Comme `ro.adb.secure=0`, activer le « débogage USB » revient en pratique à ouvrir le port 5555 à tout le Wi-Fi, invités compris, sans aucune fenêtre de confirmation. **Cette propriété est en lecture seule et ne se change pas sans root** (connaissance générale, non sourcée). Seule l'habitude te protège donc. Elle tient en trois règles :

1. Désactive le débogage dans les options développeur dès que tu as fini d'installer VizyoHub.
2. Pour une installation, active le débogage depuis la télécommande, installe avec `adb install`, puis désactive-le aussitôt.
3. **Ne redirige jamais le port 5555 sur ta box.** Si ta box le permet, place le projecteur sur un réseau invités ou un réseau dédié aux objets connectés (non sourcé).

VizyoHub peut aussi faire un rappel gratuit : afficher un message à l'écran quand `adb_enabled` vaut 1.

Une piste plus ambitieuse reste à tester. Tu accorderais une fois `WRITE_SECURE_SETTINGS` à VizyoHub avec `pm grant`. VizyoHub pourrait alors remettre `adb_enabled` à 0 après 30 minutes de maintenance. C'est de la connaissance générale, à valider sur l'appareil. Le contexte justifie l'effort : les appareils non certifiés sont la cible des botnets ([Selectra](https://selectra.info/telecom/actualites/marche/boitier-android-tv-black-friday-play-protect)).

### N°20 : alléger le projecteur et sauvegarder son état

Avant de toucher à quoi que ce soit, note quatre choses : la liste des paquets, le composant « Accueil » actuel, la liste des services d'accessibilité et le dossier `userdata` de Kodi. C'est la méthode recommandée par les guides d'allègement des téléviseurs ([tv.cobanov.dev](https://tv.cobanov.dev/en/)).

Pour désactiver une appli, préfère `pm disable-user --user 0`, réversible avec `pm enable`, à `pm uninstall --user 0`. Cette dernière se rattrape aussi, avec `cmd package install-existing` ([FAQ UAD-NG](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/wiki/FAQ)), mais c'est moins direct. Sur une TV TCL de 2 Go, l'allègement a fait passer la mémoire de l'écran d'accueil **de 192 Mo à 83 Mo** ([hwbusters](https://hwbusters.com/software/ai-tv-debloating-tcl-98c7k-benchmarks/6/)). Le gain sera différent ici, mais l'ordre de grandeur montre l'intérêt.

Les candidats évidents :

- **YouTube TV**, puisque VizyoVoice passe désormais par SmartTube pour tout YouTube ;
- WPS Office TV, si personne ne s'en sert ;
- le démarrage automatique d'AirScreen, si vous ne diffusez presque jamais.

Ne touche jamais à `systemui`, aux paramètres, aux `providers`, au clavier actif ni aux paquets `com.softwinner.*`, dont tu ne connais pas le rôle.

Les échelles d'animation à 0,5 rendent l'interface plus vive (connaissance générale). En revanche, **ne règle pas de « limite de processus en arrière-plan »** : AWBMS tue déjà assez de services comme ça.

### N°29 : AdGuard Home et Tailscale

AdGuard Home apporte un contrôle parental par DNS et bloque les traqueurs. Mais **un filtre DNS ne peut pas bloquer les pubs YouTube** : elles viennent des mêmes domaines que les vidéos ([discussion Pi-hole](https://discourse.pi-hole.net/t/youtube-ads-getting-through-pihole-any-advances-in-100-blocking-without-also-blocking-youtube-videos/60951) ; [ticket AdGuard Home](https://www.github.com/AdguardTeam/AdGuardHome/issues/6943)). SmartTube règle déjà ce problème chez toi, d'où le rang bas.

Tailscale est gratuit pour un usage personnel : jusqu'à **6 utilisateurs et un nombre illimité d'appareils** ([Tailscale, tarifs v4](https://tailscale.com/blog/pricing-v4)). Il devient utile le jour où des proches veulent envoyer des photos de loin ou consulter Immich et Jellyfin. Ce n'est pas une raison de rouvrir l'ADB à distance.

## La pièce et le son pèsent plus que le projecteur

### N°3 et n°4 : l'obscurité et le placement

Avec un projecteur de quelques centaines de lumens réels, **l'obscurité de la pièce est le levier d'image le plus fort**. Un écran ou un mur blanc se délave dès que la pièce est éclairée ([Valerion](https://valerion.com/blog/projector-screen-vs-wall)). Les rideaux occultants (20 à 60 €, estimation) rendent aussi possible le visionnage de jour.

Côté placement, la correction de trapèze numérique fait perdre des pixels. Elle réduit l'image avant de la redresser ([Wikipédia, Keystone effect](https://en.wikipedia.org/wiki/Keystone_effect)). Les fabricants conseillent de centrer le projecteur et de ne corriger le trapèze qu'en dernier recours ([Best Buy Canada](https://blog.bestbuy.ca/tv-audio-home-theatre/projectors/what-is-keystone-on-projector)). Sur une dalle déjà en 720p, chaque pixel perdu se voit. Deux autres réglages gratuits complètent le tableau :

- Une image plus petite (80 à 90 pouces) est plus lumineuse qu'une image de 120 pouces, puisque la même lumière s'étale sur moins de surface (déduction).
- Le Vizyo est vendu avec un **écran de 60 pouces** ([Cdiscount](https://www.cdiscount.com/f-0-AABSG63270.html)) : vérifie qu'il est utilisé et bien tendu.

Une toile blanc mat donne un gain d'environ 1,0 à 1,3, contre 0,7 à 0,9 pour un mur blanc ([Homecinesolutions](https://en.homecinesolutions.fr/blog/posts/2024-projector-screen-or-white-wall-which-solution-for-your-projector), source commerciale). **Évite les écrans ALR** : plus sombres, ils demandent un projecteur puissant ([Valerion](https://valerion.com/blog/projector-screen-vs-wall)).

### N°10 : le son par jack vers une barre de son

Le Bluetooth ajoute un décalage entre le son et l'image. Sur les projecteurs qui n'utilisent que le codec SBC, ce décalage est souvent impossible à corriger ([BenQ](https://www.benq.eu/en-eu/support/faq/0322028.html)). Une liaison filaire en jack ramène la latence à **5 à 10 ms, imperceptible** ([ViewSonic](https://support.viewsonic.com/en/support/solutions/articles/33000255692-why-is-there-audio-lag-with-my-bluetooth-speaker-and-how-to-fix-it-)).

Pour le foyer, le bon critère est l'intelligibilité des voix, pas la puissance. Cherche un mode dialogue et un canal central ([MediaMarkt](https://www.mediamarkt.be/fr/content/television-audio/meilleures-barres-de-son) ; [Futura](https://www.futura-sciences.com/conso/guides-achat/guides-tv-son-barre-son-pas-chere-meilleurs-modeles-moins-300-452/)). **Vérifie qu'il y a une entrée AUX analogique sur la fiche avant d'acheter** : la Sonos Ray n'a qu'une entrée optique ([TechRadar FR](https://global.techradar.com/fr-fr/reviews/test-sonos-ray)). La Samsung HW-T420 est citée comme meilleur choix sous 150 €, mais avec une connectique très limitée ([Meilleurtest](https://meilleurtest.fr/comparatif-barre-de-son-pas-chere/)) : à vérifier.

Commence par le câble seul, à moins de 10 € (estimation), si tu as déjà des enceintes avec une entrée AUX.

### N°15 : un boîtier Google TV certifié, seulement si DRM Info le justifie

Installe d'abord l'appli DRM Info et lis le « Security Level ». Dans Netflix, regarde aussi la rubrique de spécification de lecture dans les paramètres de l'appli ([9to5Google](https://9to5google.com/2021/05/03/pixel-widevine-l3/)). Sans système sécurisé (`secure_os_exist=0`), **attends-toi au niveau L3**, donc à Netflix et Prime en définition standard.

Aucun contournement logiciel légal n'existe. Les bidouilles qui imitent un modèle certifié ne sont pas fiables ([CNX Software](https://www.cnx-software.com/2016/11/28/how-to-play-netflix-hd-on-any-android-device-with-widevine-level-1-drm/)) et sont exclues ici. Si le niveau est bien L3, deux boîtiers s'imposent :

- **Xiaomi TV Box S 3e génération** : environ 60 $, 2 Go de RAM, pas d'Ethernet. Elle est sortie première d'un test d'utilisateur face au Google TV Streamer ([Notebookcheck](https://www.notebookcheck.net/Xiaomi-TV-Box-S-3rd-Gen-comes-out-on-top-in-tests-versus-Google-TV-Streamer-and-RockTek-GX1-streaming-boxes.1009111.0.html)). Le prix en France n'a pas été trouvé.
- **Google TV Streamer** : 119 € sur le Google Store France, parfois 89 € en promotion, avec un port Ethernet Gigabit ([Google Store](https://store.google.com/fr/product/google_tv_streamer?hl=fr) ; [AFTVnews](https://www.aftvnews.com/google-tv-streamer-announced-with-4gb-ram-32gb-storage-matter-thread-radio-better-performance-and-more/)).

**Évite le Fire TV Stick 4K 2026**, qui tourne sous Vega OS et n'accepte aucun APK : ni SmartTube, ni Kodi, ni VizyoHub ([AFTVnews](https://www.aftvnews.com/?p=46821)). Évite aussi la Shield TV Pro, passée à 299,99 $ ([Journal du Geek](https://www.journaldugeek.com/2026/10/03/la-nvidia-shield-tv-pro-prend-100-dans-les-dents-sept-ans-apres-sa-sortie/)).

Le boîtier règle aussi les chaînes françaises (n°11), puisque TF1+, M6+ et france.tv s'installent depuis le store officiel ([m8d.io](https://m8d.io/fr/meilleur-boitier-android-tv/)). Il a deux conséquences :

- **VizyoHub devra tourner sur le boîtier**, ce qui demande un vrai travail d'architecture.
- Le projecteur se comporte en « téléviseur » CEC avec le contrôle activé. Le boîtier pourra donc probablement l'allumer et l'éteindre par HDMI, ce qui rendrait le n°16 inutile. **C'est à tester avant d'acheter les deux.**

### N°16 et n°26 : l'émetteur IR et la souris aérienne

Le Broadlink RM4 mini coûte environ 25,99 $. Il ne gère que l'infrarouge et s'intègre à Home Assistant en local ([SmartHomeCompared](https://smarthomecompared.com/ir-remote-controls/broadlink-rm4-mini-vs-switchbot-hub-mini)). Il apprend les codes de la télécommande du Vizyo et les rejoue depuis le PC. Tu obtiens ainsi « Allume le projecteur », que VizyoHub ne peut pas exécuter lui-même quand le projecteur est en veille. Le SwitchBot Hub Mini passe par le cloud pour Home Assistant, sauf dans sa version Matter, plus chère ([SwitchBot](https://eu.switch-bot.com/pages/home-assistant)).

La souris aérienne Bluetooth (10 à 20 €, estimation) remplacerait l'appli de pointeur par accessibilité dans les applis prévues pour téléphone. Son micro ne servira à rien sans Assistant Google, sauf si VizyoHub l'écoute un jour (déduction).

## La prière et le Coran, le cœur du waouh familial

### N°2 : les horaires de prière à la voix

Toutes les briques sont gratuites. L'API Aladhan ne demande **ni clé ni inscription** et accepte une ville ou des coordonnées ([islamic.network](https://islamic.network/api/)). Elle propose la méthode **UOIF (France)**, ainsi que les méthodes de la Diyanet, de l'Algérie, de la Tunisie, du Maroc et de la Ligue islamique mondiale. Elle permet aussi des réglages sur mesure et fournit un calendrier hégirien ([méthodes Aladhan](https://aladhan.com/calculation-methods)). Laisse tes parents choisir la méthode de leur mosquée : les mosquées françaises n'utilisent pas toutes la même (hypothèse).

Mets les horaires en cache chaque jour sur VizyoHub et réponds par une **règle déterministe**, sans LLM. « C'est quand le Maghrib ? » répond alors en moins d'une seconde, même si le PC est éteint. C'est la question la plus fréquente du foyer et la démo la plus sûre.

### N°8 : le rappel qui met la vidéo en pause

À l'heure de la prière, VizyoHub met la vidéo en pause, affiche le nom de la prière en plein écran, propose un adhan récité ou un rappel parlé, puis offre de reprendre. Un module MagicMirror existant montre ce qu'il faut éviter. Il jouait l'adhan par défaut, parfois **au lever du soleil**, avec les dernières secondes coupées et un écran noir ([forum MagicMirror](https://forum.magicmirror.builders/topic/2040/mmm-prayertime/27?page=3)). Les règles qui en découlent :

- Rends chaque son activable prière par prière.
- Garde le Fajr discret.
- N'ajoute aucun carillon ni signal musical avant l'annonce : seulement la voix.

### N°9 : la récitation du Coran avec la traduction

QuranEnc fournit la traduction française de Muhammad Hamidullah, révisée par le centre Rowwad. Elle est découpée par sourate et par verset, avec les notes, et des fichiers MP3 par verset ([QuranEnc API](https://quranenc.com/fr/home/api)). alquran.cloud propose des éditions audio verset par verset ([alquran.cloud](https://alquran.cloud/api)). L'API Quran.com v4 renvoie un MP3 par sourate et par récitant ([alihmada/Islamic-APIs](https://github.com/alihmada/Islamic-APIs), exemple de seconde main).

Les fichiers audio verset par verset évitent d'avoir besoin d'horodatages. Tu passes simplement au verset suivant à la fin de chaque fichier, en affichant le texte arabe et la traduction en même temps. La licence de redistribution n'a pas été vérifiée : garde la fonction en usage privé tant que ce n'est pas fait.

### N°18 : le mode Ramadan

Le mode Ramadan reprend les mêmes données. Il affiche un compte à rebours de l'iftar en plein écran, rappelle le suhoor et compte les nuits, en se déclenchant tout seul grâce au calendrier hégirien. Un outil en ligne de commande, ramadan-cli, s'appuie déjà sur Aladhan pour ces horaires ([ramadan-cli](https://www.mintlify.com/ahmadawais/ramadan-cli/api/prayer-times)). Le prochain Ramadan tombe début 2027 : vérifie la date exacte avec l'API hégirienne d'Aladhan. C'est faisable ce mois-ci.

## Une voix qui répond et des photos qui arrivent

### N°5 : les réponses parlées et les annonces

Piper propose plusieurs voix françaises : siwis (féminine, licence CC BY 4.0), upmc, tom (masculine, environ 63,5 Mo), mls et gilles. **La mention « medium/high » désigne la taille du modèle, pas sa qualité**, et la licence change d'une voix à l'autre ([rhasspy/piper-voices](https://huggingface.co/rhasspy/piper-voices/tree/main/fr/fr_FR/tom/medium) ; [micdrop](https://micdrop.dev/docs/ai-integration/provided-integrations/piper)).

Fais tourner Piper sur le PC et envoie l'audio à VizyoHub, qui le joue sur le projecteur. Affiche la même phrase en surimpression pour les parents qui entendent mal. Home Assistant a réduit le délai avant la première parole **de plus de 5 s à environ 0,5 s** en diffusant la synthèse au fil de l'eau ([HA, Voice chapter 11](https://www.home-assistant.io/blog/2025/10/22/voice-chapter-11)) : la diffusion progressive vaut le coup.

Les annonces (« Dis à tout le monde que le repas est prêt ») sont alors un simple ajout. Prévois une solution de secours : le moteur de synthèse vocale d'Android sur le projecteur, s'il existe (à vérifier).

### N°6 : « Envoie sur la télé »

C'est l'équivalent de la fonction de partage des cadres photo Amazon, mis en avant dans leur gamme 2026 ([TechCrunch](https://techcrunch.com/2026/10/28/amazon-debuts-the-alexa-photo-frame-and-echo-time-smart-clock-plus-other-upgraded-devices/)). Ajoute une cible de partage dans l'appli téléphone. L'image part en POST vers Ktor, avec le jeton existant, et s'affiche en plein écran avec « Photo de Yasmine ». La faisabilité est très bonne parce que tout le transport existe déjà. Seul le flux d'envoi est nouveau.

### N°13 : l'écran d'accueil

Les constructeurs convergent vers la même recette pour l'écran de veille : photos personnelles, plus heure, météo et actualités ([blog Google TV](https://blog.google/products-and-platforms/platforms/google-tv/enjoy-new-ways-to-create-search-and-stream-on-google-tv/) ; [TechCrunch](https://techcrunch.com/2026/10/28/amazon-debuts-the-alexa-photo-frame-and-echo-time-smart-clock-plus-other-upgraded-devices/)). Les fonctions Gemini de Google TV demandent Android TV 14 ([Google, CES 2026](https://blog.google/products/google-tv/ces-2026/)) : ton projecteur ne les aura jamais.

Ta version à toi tient dans une page HTML locale affichée dans une WebView, avec les données récupérées par Ktor. Elle montre une grande horloge, la date grégorienne et la date hégirienne, la prochaine prière, la météo et un verset du jour. L'API météo Open-Meteo ne demande pas de clé (connaissance générale). Garde la page légère à cause des 420 Mo libres.

### N°12 : Immich et les photos par la voix

Immich est arrivé en version 3. La v3.2 a ajouté une page de souvenirs avec des favoris qui ne s'effacent jamais, la v3.3 les souvenirs d'anniversaire ([Immich v3.2](https://immich.app/blog/v3.2.0-release) ; [v3.3](https://immich.app/blog/v3.3.0-release)). Il demande **au moins 6 Go de RAM, 8 Go recommandés** ([documentation Immich](https://docs.immich.app/installation/requirements)) : il doit donc tourner sur le PC, jamais sur le projecteur.

Pour l'affichage, il n'existe pas d'appli Android TV officielle ([discussion Immich #13748](https://github.com/immich-app/immich/discussions/13748)). Le client libre giejay/Immich-Android-TV peut servir d'économiseur d'écran. Il affiche des miniatures plutôt que les originaux et propose une rangée de souvenirs « ce jour-là » depuis la v5.2 ([GitHub](https://github.com/giejay/Immich-Android-TV) ; [v5.2.0](https://newreleases.io/project/github/giejay/Immich-Android-TV/release/v5.2.0)). Mais **sa compatibilité 32 bits n'est pas documentée** : teste-la d'abord. À défaut, VizyoHub affichera lui-même un diaporama alimenté par l'API de recherche d'Immich (noms des points d'accès à vérifier).

Ce que ça permet : « Montre les photos de l'été 2019 », « les photos avec Mamie ». C'est la démo la plus spectaculaire de tout le rapport, mais elle a deux conditions :

- **le PC doit être allumé**, sauf si tu achètes plus tard un mini-PC (voir « Écartés ») ;
- **la sauvegarde (n°21) devient obligatoire.**

### N°21 : la sauvegarde 3-2-1 des photos

Immich doit sauvegarder la base de données en plus du dossier de photos (documentation non lue). La règle 3-2-1 demande trois copies, sur deux supports, dont une hors de la maison. Ici, cela donne :

1. les photos sur le disque du PC ;
2. une copie chaque nuit sur un disque USB ;
3. une copie hors de la maison, par exemple chez un proche via Tailscale ou dans un stockage en ligne chiffré.

Les outils restic, Kopia ou rclone conviennent (versions non vérifiées). Attention au budget : les prix des SSD ont bondi de **55 à 60 % sur un trimestre** début 2026 selon une analyse ([StarryHope](https://www.starryhope.com/minipcs/dram-price-spike-mini-pc-raspberry-pi-2026/)).

### N°22 : le micro mains libres « Hé Vizyo »

Un guide communautaire explique comment entraîner un **mot d'éveil français personnalisé** avec openWakeWord dans Google Colab, à partir d'échantillons générés par Piper ([forum Home Assistant](https://community.home-assistant.io/t/guide-train-a-custom-french-wake-word-for-home-assistant-with-openwakeword-colab/943111)). La Voice Preview Edition coûte 59 € chez Domadoo ([Domadoo](https://www.domadoo.fr/en/smart-home-hub/7558-nabu-casa-home-assistant-voice-preview-edition-0860011789727.html)), mais un propriétaire signale qu'elle n'entend qu'à environ 1 m ([forum Home Assistant](https://community.home-assistant.io/t/home-assistant-voice-preview-edition-weak-mic/814551)).

La voie gratuite : un vieux téléphone Android posé près du canapé. L'appli VizyoVoice y tourne en service de premier plan avec la détection du mot d'éveil. Faire tourner la détection sur le projecteur lui-même (32 bits, 932 Mo) est risqué.

### N°25 : les questions générales au LLM

Envoie au LLM les phrases qui ne sont pas des commandes, avec une consigne de réponse courte en français. Refuse poliment les faits qui changent (scores, actualités) quand aucun outil ne les fournit. Un modèle de 4B est faible pour les questions ouvertes. Garde-le en dernier recours et **jamais dans la démo**.

### N°30 : l'appel vidéo sur grand écran

C'est la fonction la plus émouvante pour des parents et la plus fragile techniquement :

- Les appels Google Meet sur Android TV ont pris fin début 2025 ([support Google](https://support.google.com/androidtv/answer/10079968?hl=en)).
- Le SDK Jitsi demande Android 7 ou plus ([manuel Jitsi](https://jitsi.github.io/handbook/docs/dev-guide/dev-guide-android-sdk)), et sa compatibilité 32 bits n'est pas vérifiée.
- Sur Android TV avec une caméra USB, des utilisateurs de Jami voient la vidéo s'arrêter après environ 20 minutes ([forum Jami](https://forum.jami.net/t/jami-on-android-tv-usb-camera-stops-video-after-20-mins-camera-api-issue/4934)), ou le micro de la webcam ne produire que du bruit ([forum Jami](https://forum.jami.net/t/android-tv-usb-webcam-microphone-produces-only-digital-noise-philips-tv-papalook-pa452/5765)).

**Teste une webcam UVC avant de promettre quoi que ce soit.** Une solution de repli marche presque à coup sûr : l'appel WhatsApp sur le téléphone, affiché en miroir via AirScreen. La latence de 180 à 650 ms reste acceptable pour une conversation ([AirServer](https://support.airserver.com/support/solutions/articles/43000512459) ; [Airtame](https://help.airtame.com/hc/en-us/articles/5131229897117)).

## Piloter sans télécommande : sélecteur, accessibilité, routines

### N°7 : le sélecteur de vidéos numéroté

Le sélecteur numéroté (« Montre la chaîne de MrBeast », « Trie par popularité », « Mets la 5 ») est déjà dans tes prochaines étapes. Il mérite un rang élevé parce qu'il comble le seul vrai trou du parcours vocal : choisir parmi plusieurs résultats. Il ne dépend d'aucun matériel. Ajoute ces phrases à ton jeu d'évaluation de 62 phrases avant de les montrer.

### N°17 : la navigation par l'accessibilité

Les flèches à la voix, le clic sur un texte visible et le choix du profil Netflix débloquent Netflix, Prime et Kodi. Ces applis n'ont pas d'API exploitable, ce qui explique l'effort élevé.

**Le même piège vaut pour le lanceur (n°27).** Lis la liste avec `settings get secure enabled_accessibility_services` et ajoute-y les nouveaux services avec le séparateur `:`. Ne l'écrase jamais : tu désactiverais l'appli de pointeur et le service de veille de VizyoHub ([mustafa.net](https://mustafa.net/2026/11/01/replace-google-tv-launcher-without-root/)).

### N°14 : la télécommande simplifiée et N°19 : les routines

La télécommande « Papa » ne réutilise que des points d'accès qui existent déjà : six gros boutons (Pause, Volume +, Volume −, Retour, YouTube, Prière) et un gros micro. Les routines à heure fixe (« Bonne nuit » à 22 h 30, horaires de prière et météo le matin, rappels de médicaments) prolongent tes macros avec un planificateur dans Ktor. Le tout reste **sans aucun carillon** : la voix seulement.

### N°24 : le mode enfant

Le mode enfant réutilise « dernière vidéo d'une chaîne » avec une liste de chaînes autorisées, filtrées pour respecter le refus de la musique dans le foyer. Il ajoute un compteur de minutes par profil, un avertissement parlé 5 minutes avant la fin, puis la mise en veille par ton minuteur existant. Aucune source n'a été trouvée sur des listes de chaînes françaises sans musique : la liste est à constituer toi-même.

### N°27 : le lanceur familial

FLauncher est libre et léger ([GitHub](https://github.com/svrooij/flauncher)). Projectivy est plus riche et peut remplacer l'accueil sans root grâce à son option « override launcher » par l'accessibilité ([gadgethacks](https://android.gadgethacks.com/how-to/best-google-tv-launcher-replacement-projectivy-setup-guide/)).

Le remplacement par `cmd package set-home-activity` a marché sur des TV Xiaomi et Sony, mais **il a échoué sur une Hisense** : le système avalait la touche Accueil ([mustafa.net](https://mustafa.net/2026/11/01/replace-google-tv-launcher-without-root/)). Deux précautions :

- Vérifie avec `logcat` le code de touche que la télécommande IR envoie vraiment.
- **Ne désactive jamais le lanceur Zeasn avant d'avoir validé le nouveau.** AWBMS peut aussi tuer le service du lanceur, ce qui renverrait la touche Accueil vers Zeasn.

## Contenus légaux et homelab : commencer sur le PC Windows

### N°11 : les chaînes françaises gratuites

C'est probablement le plus gros gain de qualité de vie pour des parents, à condition que les applis fonctionnent. Molotov gratuit propose environ 34 à 40 chaînes, dont France 2 à France 5, Arte, BFM TV et CNews, avec un compte obligatoire ([JeChange](https://www.jechange.fr/telecom/tv/molotov) ; [gtlf.fr](https://gtlf.fr/streaming-gratuit-legal-france-2026/)). Pluto TV propose des chaînes thématiques gratuites financées par la publicité ([Korben](https://korben.info/sites-streaming-gratuit-legal.html)).

Dans Kodi, l'extension officielle Arte +7 est à jour : version 1.4.4 de novembre 2025 ([dépôt Kodi](https://mirrors.mit.edu/kodi/addons/piers/plugin.video.arteplussept)). L'extension france.tv date d'avril 2024 et risque d'être cassée ([dépôt Kodi](https://mirrors.mit.edu/kodi/addons/matrix/plugin.video.francetv)).

Teste dans cet ordre : Arte, Pluto TV, Molotov, france.tv, puis TF1+ et M6+. Ces deux dernières risquent d'échouer à cause de Play Integrity (déduction). Installe uniquement les APK officiels depuis APKMirror, qui vérifie les signatures. Ensuite, « Mets Arte » n'est qu'un lancement d'appli, ce que VizyoVoice sait déjà faire.

### N°23 : Jellyfin

Jellyfin pour Android TV 0.20 est sorti le 10 novembre 2026 ([blog Jellyfin](https://jellyfin.org/posts/androidtv-v0.20.0)). Il demande Android 6 au minimum, et Android 7 bientôt : ton Android 11 est au-dessus. Il est publié en **armeabi-v7a** sur IzzyOnDroid ([IzzyOnDroid](https://apt.izzysoft.de/ftp/repo/fdroid/index/apk/org.jellyfin.androidtv?repo=main)). Plex, lui, fait désormais payer la lecture à distance ([blog Plex](https://plex.tv/blog/important-2025-plex-updates/)). Jellyfin est donc le choix naturel.

Pour éviter le transcodage, stocke les vidéos en H.264 720p ou 1080p avec un son AAC stéréo et des sous-titres SRT (déduction). La consommation de RAM sur moins de 1 Go n'est documentée nulle part : teste. Les contenus légaux sont tes vidéos de famille, les films du domaine public et les DVD que vous possédez. **La légalité de la copie privée d'un DVD protégé en France n'a pas été vérifiée.**

### N°28 : Home Assistant

Home Assistant s'installe sur Windows en machine virtuelle (Hyper-V, VirtualBox ou VMware), avec au minimum 2 Go de RAM et 2 processeurs virtuels ([documentation HA](https://www.home-assistant.io/installation/windows)). Il apporte une chaîne vocale entièrement locale en français, avec Speech-to-Phrase, Whisper et Piper ([documentation HA](https://www.home-assistant.io/voice_control/voice_remote_local_assistant/) ; [Voice chapter 9](https://www.home-assistant.io/blog/2025/02/13/voice-chapter-9-speech-to-phrase/)). Il gère aussi les scènes et l'émetteur IR, et peut afficher une alerte de sonnette en image incrustée ([forum HA](https://community.home-assistant.io/t/integration-android-tv-live-cam-video-streams-in-a-picture-in-picture-triggered-by-motion-detection-aka-video-doorbell/339759)).

Il arrive en fin de liste parce que **VizyoHub fait déjà l'essentiel de ce que HA apporterait au projecteur**. Installe-le le jour où des prises, des lumières ou une sonnette entrent dans la maison.

### Écartés ou repoussés, et pourquoi

Le **mini-PC N100** est le bon serveur toujours allumé à terme : 6 à 12 W au repos ([StarryHope](https://www.starryhope.com/minipcs/processor/intel-processor-n100/)). Mais il coûte environ **240 à 270 $ en 16 Go** à cause de la pénurie de mémoire ([StarryHope](https://www.starryhope.com/minipcs/dram-price-spike-mini-pc-raspberry-pi-2026/)). Le Raspberry Pi 5 n'est plus une affaire : 180 $ en 8 Go ([Phoronix](https://www.phoronix.com/news/Raspberry-Pi-5-2GB-Price-77.50)). Commence donc sur le PC Windows et achète seulement quand Immich doit être disponible jour et nuit.

D'autres pistes sont écartées :

- **La prise connectée** n'allume le projecteur que s'il redémarre seul au retour du courant, ce qui est à tester. Ne coupe jamais le courant pendant que le ventilateur refroidit la LED.
- **Le CPL** ne sert à rien sans port Ethernet sur le projecteur.
- **Le remplacement du projecteur** (130 à 500 € pour un modèle Google TV certifié, [Futura](https://www.futura-sciences.com/conso/guides-achat/guides-tv-son-meilleurs-videoprojecteurs-moins-500-898/)) ne vient qu'après rideaux, toile et boîtier, et seulement si la famille regarde souvent de jour.
- **Les sous-titres Whisper en temps réel** par-dessus n'importe quelle appli n'existent pas sous une forme mature ([Reddit](https://nyc1.lr.ggtyler.dev/r/JTV/comments/1gre6rb/is_there_an_ai_subtitle_generating_app_that_will)).

## Ce qu'il faut tester sur le projecteur avant d'acheter

Ces vérifications décident de plusieurs achats. Fais-les avant toute dépense.

| Test | Comment | Ce que ça décide |
|---|---|---|
| Niveau Widevine | Appli DRM Info, puis la spécification de lecture dans Netflix ([9to5Google](https://9to5google.com/2021/05/03/pixel-widevine-l3/)) | Achat ou non du boîtier (n°15) |
| Webcam USB | Brancher une webcam UVC empruntée et vérifier qu'une appli voit la caméra et le micro | Appel vidéo sur le projecteur ou repli sur le téléphone en miroir (n°30) |
| AirScreen face à AWBMS | Lancer AirScreen, laisser 30 minutes sans rien faire, puis vérifier que le téléphone voit encore le projecteur ; voir si le mécanisme de liste blanche de VizyoHub peut couvrir AirScreen | Fiabilité de la diffusion depuis le téléphone |
| Rallumage après coupure | Débrancher puis rebrancher le projecteur et noter s'il démarre seul | Intérêt d'une prise connectée |
| Allumage par CEC | Brancher le PC ou un boîtier en HDMI et vérifier si son allumage réveille le projecteur | Boîtier seul, ou émetteur IR (n°16) |
| Touche Accueil | Observer dans `logcat` le code envoyé par la télécommande IR | Faisabilité du lanceur (n°27) |
| Applis 32 bits | Installer Immich-Android-TV et Jellyfin 0.20, puis mesurer la RAM avec `dumpsys meminfo` | Affichage des photos et des films (n°12, n°23) |
| VizyoHub en veille | Après le minuteur de sommeil, envoyer une commande à Ktor | Faut-il l'IR pour « Allume le projecteur » ? |

## Ordre d'exécution : cette semaine, ce mois, plus tard

### Cette semaine

Tout est gratuit ou presque, dans cet ordre :

1. Coupe l'ADB réseau (n°1).
2. Sauvegarde l'état du projecteur et désactive YouTube TV (n°20).
3. Règle le placement, le trapèze et la taille de l'image avec la toile fournie (n°4).
4. Fais la série de tests du tableau ci-dessus.
5. Teste les chaînes gratuites (n°11).
6. Code les horaires de prière à la voix (n°2), la pièce maîtresse de la démo.

Si le budget le permet, achète les rideaux (n°3) et le câble jack (n°10).

### Ce mois

1. Ajoute les réponses parlées Piper (n°5) et « Envoie sur la télé » (n°6).
2. Termine le sélecteur numéroté (n°7).
3. Ajoute le rappel de prière (n°8), le Coran (n°9) et la télécommande « Papa » (n°14).
4. Construis l'écran d'accueil (n°13) et les routines (n°19).
5. Termine le mode Ramadan (n°18) avant le début du mois de jeûne.
6. Côté achats : la barre de son si le câble seul ne suffit pas, puis l'émetteur IR si le test CEC est négatif.

### Plus tard

1. Immich et sa sauvegarde, ensemble et jamais l'un sans l'autre (n°12 et n°21).
2. Le boîtier, seulement si le niveau est L3 et que Netflix compte pour la famille (n°15).
3. La navigation par l'accessibilité (n°17), le micro mains libres (n°22), Jellyfin (n°23) et le mode enfant (n°24).
4. Le reste du classement au fil des besoins.
5. Le mini-PC quand le PC Windows ne suffira plus.

## Démo parents en six moments

Chaque moment de la démo s'appuie sur un chemin **par règles, sans LLM**, répété au moins trois fois la veille. Ajoute les phrases exactes à ton jeu d'évaluation.

| Moment | Ce que dit ou fait la personne | Ce qui se passe | Ajouts |
|---|---|---|---|
| 1. L'accueil | On entre dans le salon | Le projecteur affiche l'heure, la date hégirienne et « Asr dans 42 min » | n°13 et n°2 |
| 2. La question | Ton père : « C'est quand le Maghrib ? » | Réponse parlée et écrite en moins d'une seconde | n°2 et n°5 |
| 3. La photo | Tu partages une photo de famille depuis ton téléphone | Elle s'affiche en plein écran avec « Photo de [prénom] » ; plus tard : « Montre les photos de l'été 2019 » | n°6, puis n°12 |
| 4. La sourate | « Récite la sourate Yassine » | Récitation avec le texte arabe et la traduction française qui défilent verset par verset | n°9 |
| 5. La vidéo | « Montre la chaîne de [chaîne aimée des parents] », « Mets la 3 », « Avance de 5 minutes » | Grille numérotée, lecture, saut dans la vidéo | n°7 et fonctions existantes |
| 6. Le soir | Règle l'heure de rappel quelques minutes plus tôt pour la démo, puis « Bonne nuit » | La vidéo se met en pause pour la prière ; ensuite le volume baisse, « Bonne nuit » est dit à voix haute et le minuteur se lance | n°8, n°19 et macros existantes |

## Conclusion

Le classement montre que **ta meilleure ressource n'est ni le projecteur ni le budget, mais VizyoHub**. Treize des trente ajouts sont uniquement du code, et trois autres en partie, qui réutilise un serveur, un appairage et un interpréteur déjà en place. Le matériel le plus rentable améliore la pièce, pas l'appareil. Le seul achat « électronique » important, le boîtier certifié, dépend d'un test gratuit. L'ADB ouvert rappelle aussi qu'un projet personnel exposé sur le réseau familial a les mêmes devoirs de sécurité qu'un produit, et cette discipline vaut d'être mise en avant à l'oral du BTS.

Pour tes parents, le waouh ne viendra pas d'une IA qui sait tout. Il viendra d'un appareil qui connaît leurs horaires de prière, leurs sourates et leurs photos, et qui répond sans hésiter. Garde le LLM en coulisses et les règles sur scène, et teste chaque matériel avant de l'acheter.
