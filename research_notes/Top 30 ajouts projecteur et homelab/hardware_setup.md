# Ajouts matériels et installation autour du vidéoprojecteur Metronic Vizyo (France, fin 2026)

Notes de recherche du 04/12/2026. 16 appels d'outils (recherches web), aucune page lue en entier : les citations reposent sur les résumés de résultats de recherche. Les prix sont des prix constatés en ligne à une date donnée et bougent avec les promotions. Les éléments sans source sont placés dans « Inferences » ou « Gaps » et marqués « non sourcé ».

Rappel du contexte utilisateur (fourni par l'utilisateur, non vérifié en ligne) : Metronic Vizyo marque blanche, puce Allwinner, AOSP Android 11 non certifié Google, 32 bits, 932 Mo de RAM, natif 1280x720, Wi-Fi 6, télécommande IR, pas d'Assistant Google, CEC inconnu. Assistant vocal maison (téléphone → serveur sur le projecteur → LLM local Ollama sur PC Windows).

## Q0. Ce que disent les fiches revendeurs du Vizyo (base de toutes les recommandations)

### Takeaway
Les fiches revendeurs sont incohérentes et gonflées (25 000 « lumens », « Full HD 1080p ») alors que l'utilisateur a mesuré un natif 720p. Connectique audio confirmée : jack 3,5 mm et Bluetooth, sans HDMI ARC ni sortie optique. Le Vizyo est vendu avec un écran 60 pouces.

### Cited Findings
- Cdiscount annonce 25 000 lumens pour le Vizyo, sans valeur ANSI ; aucune mesure indépendante trouvée — [Cdiscount, Vizyo blanc](https://www.cdiscount.com/f-0-AABSG63270.html)
- Entrées : HDMI, USB, jack 3,5 mm ; sortie audio filaire jack 3,5 mm ou Bluetooth ; pas d'ARC/eARC ni d'optique mentionnés ; haut-parleurs 3 W RMS par canal — [Boulanger réf. 9000914603](https://www.boulanger.com/ref/9000914603) ; [Cdiscount, Vizyo noir](https://www.cdiscount.com/f-0-AABSG63242.html)
- Les revendeurs annoncent « Full HD 1080p » et un écran 60 pouces (env. 1,50 m) avec crochets plus un câble HDMI fournis — [Cdiscount](https://www.cdiscount.com/f-0-AABSG63270.html). Contredit par la mesure de l'utilisateur (natif 1280x720) : le « 1080p » est très probablement le signal accepté en entrée, pas la matrice native.
- Une marque budget (ETOE) annonce souvent environ deux fois plus de lumens que la réalité, selon un commentaire d'utilisateur qui mesure moins de 300 lumens réels pour 600 « ANSI » annoncés — [Dealabs, ETOE E3 Pro](https://www.dealabs.com/bons-plans/videoprojecteur-etoe-e3-pro-full-hd-1080p-600-ansi-android-tv-11-officiel-avec-netflix-autofocus-et-son-20w-entrepot-eu-3333521) (témoignage isolé, pas une mesure de labo).

### Inferences
- Un projecteur LED 720p de ce prix produit très probablement entre 100 et 300 lumens ANSI réels (non sourcé pour le Vizyo ; ordre de grandeur cohérent avec le témoignage ETOE ci-dessus). Toutes les recommandations « écran » et « lumière ambiante » en découlent : c'est un projecteur faible, donc la pièce sombre et l'écran blanc mat comptent plus que tout.
- Le jack 3,5 mm est la meilleure sortie son disponible : filaire, donc sans latence Bluetooth.
- L'écran 60 pouces fourni est peut-être déjà chez les parents : vérifier s'il est installé avant d'acheter autre chose.

### Gaps
- Pas trouvé de port Ethernet, de CEC, de valeur ANSI ni de niveau Widevine du Vizyo dans les fiches.
- Pas trouvé si le Vizyo se rallume seul après coupure secteur (indispensable pour piloter l'allumage par prise connectée).

## Q1. Surface de projection : écran ALR, blanc mat, toile tendue, peinture ou mur nu

### Takeaway
Pour un projecteur faible en pièce assombrie, un blanc mat (toile ou peinture) est le bon choix ; l'écran ALR est inadapté car il est plus sombre et réclame un projecteur lumineux. Le gain réel d'une toile blanche sur un mur blanc est modéré mais visible (contraste, couleurs, bords nets) ; le gain d'un mur coloré ou texturé vers une toile est grand.

### Cited Findings
- En pièce sombre, la différence mur blanc / écran est notable mais pas énorme ; un écran blanc mat classique reste la meilleure option pour une image douce en pièce sombre — [Sound & Vision, How Do Light Rejecting Screens Work?](https://www.soundandvision.com/content/how-do-light-rejecting-screens-work?qt-related_posts=2)
- Les projecteurs budget (1500 à 2500 lumens) s'accordent avec des écrans blancs qui exploitent chaque lumen ; ils peinent sur les écrans noirs ; les écrans ALR sont plus sombres et un projecteur budget peut manquer de lumière pour en profiter — résumé de guides fabricants ([Valerion, screen vs wall](https://valerion.com/blog/projector-screen-vs-wall) ; [AWOL Vision](https://awolvision.com/blogs/awol-vision-blog/projector-screen-vs-wall) ; [Nothing Projector](https://global.nothingprojector.com/blogs/news/wall-vs-screen-is-a-white-wall-the-best-way-to-use-your-standard-throw-projector)). Attribution précise par page non vérifiée.
- Un mur blanc standard a un gain d'environ 0,7 à 0,9, contre 1,0 à 1,3 pour un écran blanc mat dédié — spécialiste écran ([Homecinesolutions](https://en.homecinesolutions.fr/blog/posts/2024-projector-screen-or-white-wall-which-solution-for-your-projector)). Source commerciale.
- Test fabricant : image sur mur blanc 35 à 45 % plus sombre que sur écran ALR en pièce éclairée — vendeur d'écrans, donc biaisé ([Vividstorm, test BenQ TK850](https://vividstormscreen.com/blogs/news/comparison-test-of-benq-tk850-projection-screen-and-white-wall-are-you-still-projecting-white-wall)).
- Peinture blanche pour écran : 50 à 150 $ pour 100 à 120 pouces ; peinture ALR noire : 200 à 400 $ et plus — guides fabricants (mêmes sources que ci-dessus, attribution précise non vérifiée).
- Démonstration où une bonne toile change nettement le rendu d'un projecteur portable budget — [TechRadar](https://www.techradar.com/televisions/projectors/i-saw-a-perfect-demo-of-why-a-great-projector-screen-is-vital-to-making-the-most-of-your-beamer-especially-a-budget-portable-one)

### Inferences
- Option gratuite : utiliser l'écran 60 pouces fourni avec le Vizyo, bien tendu et à plat (une toile qui ondule déforme l'image). Prix 0 €, difficulté faible.
- Option pas chère : toile blanc mat 100 pouces à cadre tendu ou à crochets, ordre de 40 à 120 € en France (estimation non sourcée). Effet « wow » fort pour les parents : bords noirs nets, aspect « vrai cinéma ».
- Option peinture : un mur peint blanc mat très lisse est une bonne solution pas chère. Une peinture « spéciale écran » n'est utile que si le mur actuel est coloré, satiné ou texturé.
- Écarter l'ALR : avec 100 à 300 lumens réels, un écran ALR (souvent gris ou noir, et pensé pour les projecteurs ultra-courte focale) assombrirait l'image. Le marquer « cher et contre-productif ».
- Taille : avec un projecteur faible, une image plus petite (80 à 90 pouces) est plus lumineuse et plus nette qu'une image de 120 pouces (la lumière s'étale sur une surface plus grande). Gratuit, à essayer d'abord.

### Gaps
- Pas de prix 2026 sourcés pour les toiles en France (Amazon, Leroy Merlin, Son-Vidéo).
- Pas de test indépendant spécifique aux projecteurs de moins de 300 lumens.

## Q2. Son : barre de son, enceinte Bluetooth, latence, clarté des dialogues

### Takeaway
Le Vizyo n'a pas d'ARC ni d'optique : la seule liaison sans latence est le jack 3,5 mm vers une barre de son ou des enceintes avec entrée AUX analogique. Le Bluetooth ajoute un décalage son/image souvent non corrigeable sur des projecteurs qui n'utilisent que le codec SBC. Pour les parents, viser une barre de son avec « mode dialogue / voix » et un canal central, pas la puissance.

### Cited Findings
- BenQ : le décalage Bluetooth vient de l'encodage/décodage audio et est inévitable ; ses projecteurs ne gèrent que le codec SBC — [BenQ FAQ lip sync Bluetooth](https://www.benq.eu/en-eu/support/faq/0322028.html)
- Epson utilise le codec Qualcomm aptX sur certains projecteurs, avec moins de délai audio — [Epson FAQ](https://epson.com/faq/SPT_V11HA14020~faq-0000caf-shared)
- ViewSonic : vérifier que l'enceinte gère un codec basse latence (aptX LL), sinon repli sur SBC à forte latence ; utiliser un réglage « Audio Delay / Lip Sync » de l'appli ou de la source ; rester à moins de 2 m en vue directe ; une liaison filaire (jack 3,5 mm ou HDMI ARC) ramène la latence à 5 à 10 ms, imperceptible — [ViewSonic support](https://support.viewsonic.com/en/support/solutions/articles/33000255692-why-is-there-audio-lag-with-my-bluetooth-speaker-and-how-to-fix-it-)
- Le mode dialogue améliore l'intelligibilité des conversations et journaux télévisés ; un caisson séparé n'est utile que pour les basses — [MediaMarkt, meilleures barres de son](https://www.mediamarkt.be/fr/content/television-audio/meilleures-barres-de-son)
- Pour les voix, privilégier un canal central dédié et des réglages dialogue accessibles plutôt qu'une forte puissance annoncée — [Futura Sciences, barres de son à moins de 300 €](https://www.futura-sciences.com/conso/guides-achat/guides-tv-son-barre-son-pas-chere-meilleurs-modeles-moins-300-452/)
- Comparatif 2026 : Samsung HW-T420 meilleur choix sous 150 €, mais connectique très limitée — [Meilleurtest, barres de son pas chères](https://meilleurtest.fr/comparatif-barre-de-son-pas-chere/)
- Bose Smart Soundbar 600 (test mai 2026) : dialogues très clairs en mode Dialogue même à volume modéré, mais prix élevé — [TechRadar FR](https://global.techradar.com/fr-fr/reviews/test-bose-smart-soundbar-600) (cher)
- Sonos Ray : entrée optique uniquement (pas d'AUX) — [TechRadar FR, test Sonos Ray](https://global.techradar.com/fr-fr/reviews/test-sonos-ray) ; LG S20A : pas d'optique, HDMI ou Bluetooth seulement — [Meilleurtest](https://meilleurtest.fr/comparatif-barre-de-son-pas-chere/)

### Inferences
- Règle d'achat : la barre doit avoir une entrée AUX analogique 3,5 mm (ou une entrée optique si un boîtier externe en HDMI est ajouté, voir Q3). Beaucoup de barres récentes n'ont plus d'AUX : à vérifier sur la fiche (non sourcé, observation générale).
- Câble jack 3,5 mm vers jack ou vers RCA : moins de 10 € (estimation non sourcée). C'est l'amélioration son la plus rentable : 3 W par canal intégrés contre une barre dédiée.
- Enceinte Bluetooth : à déconseiller pour les films parlés à cause du décalage, sauf si l'application lecture propose un réglage de délai audio (ViewSonic ci-dessus). Si utilisée, la placer près du projecteur.
- Bruit du ventilateur : une barre de son placée sous l'écran rapproche les voix de l'image et masque le souffle du ventilateur, alors que les haut-parleurs intégrés sont à côté du ventilateur (non sourcé).
- Si un boîtier externe (Google TV Streamer) est ajouté, le son arrive au projecteur par HDMI puis repart par le jack : la chaîne reste filaire (non sourcé, déduit de la connectique Boulanger).
- Cadrage foyer : aucune recommandation orientée musique ; critère principal = intelligibilité des voix (mode voix, canal central, volume nocturne).

### Gaps
- Pas trouvé de liste 2026 de barres de son pas chères avec entrée AUX analogique et mode dialogue, avec prix France.
- Pas trouvé si l'Android du Vizyo propose un réglage de délai audio Bluetooth.

## Q3. Ajouter un boîtier de streaming externe pour contourner l'Android faible et non certifié

### Takeaway
Oui, c'est l'ajout le plus rentable pour l'image des services payants : un appareil non certifié tombe généralement en Widevine L3 et Netflix le limite à 480p, alors qu'un boîtier Google TV certifié sort du HD (réduit à 720p par le projecteur, mais bien plus net que 480p) et apporte l'Assistant Google et une télécommande vocale. Meilleur choix prix/usage : Xiaomi TV Box S 3e gén. (env. 60 $) ou Google TV Streamer (119 €, souvent 89 €). À éviter : le nouveau Fire TV Stick 4K 2026 sous Vega OS (pas d'APK, donc ni SmartTube ni Kodi ni l'assistant maison). Nvidia Shield : trop cher et souvent en rupture.

### Cited Findings
- Les box Android non certifiées n'ont généralement pas le Widevine L1 et sont limitées à 480p sur Netflix ; Netflix certifie lui-même les appareils pour le HD, donc le L1 seul ne suffit pas toujours — [CNX Software](https://www.cnx-software.com/2015/12/30/why-doesnt-your-android-tv-box-play-full-hd-or-4k-videos-in-netflix/) ; [Android Authority, Widevine explained](https://www.androidauthority.com/widevine-explained-821935/) (sources anciennes ; le principe tient toujours)
- Un APK Netflix non officiel ne dépasse pas 480p, et un utilisateur dit qu'il ne fonctionne pas sur un projecteur Xiaomi — [Kodi forum](https://forum.kodi.tv/printthread.php?tid=357632)
- Les contournements (changer l'identifiant de l'appareil pour imiter un modèle certifié) sont des bidouilles non fiables — [CNX Software, Netflix HD on any device](https://www.cnx-software.com/2016/11/28/how-to-play-netflix-hd-on-any-android-device-with-widevine-level-1-drm/)
- Tableau des niveaux Widevine L1/L2/L3 — [Fora Soft](https://www.forasoft.com/learn/video-streaming/articles-streaming/widevine-l1-l2-l3) (non vérifié contre la doc Netflix)
- Google TV Streamer : 119 € sur le Google Store France, 3 x 39,67 € ; une page affiche 89 € (remise de 30 €, durée inconnue) — [Google Store FR](https://store.google.com/fr/product/google_tv_streamer?hl=fr) ; [fiche technique FR](https://store.google.com/fr/product/google_tv_streamer_specs)
- Google TV Streamer : 4 Go de RAM, 32 Go, Ethernet Gigabit intégré, Wi-Fi 5, Bluetooth 5.1, routeur de bordure Thread, hub Matter / Google Home — [AFTVnews](https://www.aftvnews.com/google-tv-streamer-announced-with-4gb-ram-32gb-storage-matter-thread-radio-better-performance-and-more/) ; [CNX Software 2024](https://www.cnx-software.com/2024/08/07/google-kills-the-chromecast-introduces-the-google-tv-streamer-for-both-video-streaming-and-smart-home-control/) ; [Google support](https://support.google.com/chromecast/answer/15273676)
- Chromecast avec Google TV arrêté par Google (vendu jusqu'à épuisement des stocks), remplacé par le Streamer — [TechRadar](https://www.techradar.com/televisions/streaming-devices/google-has-stopped-selling-the-chromecast-with-google-tv-but-theres-no-way-im-replacing-mine) ; [What Hi-Fi](https://www.whathifi.com/news/google-announces-the-death-of-chromecast-alongside-the-brand-new-google-tv-streamer)
- Xiaomi TV Box S 3e gén. : environ 60 $, sorti premier d'un test Reddit face au Google TV Streamer et au RockTek GX1 (env. 100 $) ; limites : 2 Go de RAM, un seul USB 2.0, pas de port Ethernet — [Notebookcheck](https://www.notebookcheck.net/Xiaomi-TV-Box-S-3rd-Gen-comes-out-on-top-in-tests-versus-Google-TV-Streamer-and-RockTek-GX1-streaming-boxes.1009111.0.html) (test d'un utilisateur, pas un labo)
- Xiaomi TV Box S 3e gén. : quadricœur jusqu'à 2,5 GHz, 2 Go RAM, 32 Go, Google TV — [mi.com](https://www.mi.com/global/product/xiaomi-tv-box-s-3rd-gen/)
- Fire TV Stick 4K 2026 : sous Vega OS (Linux, plus Android) depuis le 30/09/2026 en France ; prix public 74,99 €, offre de lancement 35,99 € jusqu'au 12/10/2026 — [iPhoneSoft](https://iphonesoft.fr/2026/10/01/amazon-fire-tv-stick-4k-2026-vega-os-plus-rapide-telecommande-repensee) ; [Mac4Ever](https://www.mac4ever.com/tv/198290-nouveau-fire-tv-stick-4k-plus-fin-et-plus-rapide-sans-android-a-35-99-euros-au-lancement)
- Vega OS : pas d'installation d'APK, catalogue d'applis bien plus petit ; le Fire TV Stick 4K Max reste le dernier stick Amazon sous Fire OS (Android) — [AFTVnews](https://www.aftvnews.com/?p=46821). Clubic disait plus tôt que le sideload restait possible pour initiés : contredit, AFTVnews plus récent — [Clubic](https://www.clubic.com/actualite-581437-amazon-fire-tv-stick-4k-select-une-cle-de-streaming-moins-chere-mais-au-rabais.html)
- Test iGen du Fire TV Stick 4K Select sous Vega OS : « l'abandon d'Android n'amène que des défauts » — [iGen](https://www.igen.fr/tests/2025/10/test-du-fire-tv-stick-4k-select-sous-vega-os-labandon-dandroid-namene-que-des-defauts-152999)
- Nvidia Shield TV Pro : passée de 199,99 $ à 299,99 $ aux États-Unis le 02/10/2026 (coût de la mémoire) ; Shield TV standard arrêtée ; en France 219 € début octobre 2026 mais en rupture chez Fnac et Boulanger ; Galaxus évoque 329 € en Suisse — [Journal du Geek](https://www.journaldugeek.com/2026/10/03/la-nvidia-shield-tv-pro-prend-100-dans-les-dents-sept-ans-apres-sa-sortie/) ; [Clubic](https://www.clubic.com/actualite-632575-nvidia-shield-tv-pourquoi-son-prix-a-double-7-ans-apres-a-cause-de-l-ia.html) ; [Galaxus](https://www.galaxus.fr/en/page/old-hardware-new-premium-price-nvidia-makes-the-shield-tv-pro-drastically-more-expensive-43991)

### Inferences
- Gain image : passer de 480p (Netflix en L3) à un flux HD réduit en 720p natif est le saut de netteté le plus visible pour Netflix et Prime ; YouTube via SmartTube n'a pas ce problème DRM, donc le gain y est surtout fluidité et stabilité.
- Gain confort parents : télécommande Bluetooth avec bouton micro et Assistant Google en français, interface unifiée, applis officielles à jour.
- Conflit avec l'assistant vocal maison : il pilote les applis Android du projecteur. Avec un boîtier externe, il faudra le rebrancher sur le boîtier (Google TV permet en principe le débogage ADB réseau via les options développeur : non sourcé ici, à vérifier). Point d'architecture à trancher dans le projet.
- Le Google TV Streamer a l'Ethernet : utile si le Wi-Fi est faible à l'endroit du projecteur (voir Q6). Le Xiaomi n'en a pas (adaptateur USB possible, non vérifié).
- Recommandation : Xiaomi TV Box S 3e gén. pour le budget minimal ; Google TV Streamer à 89 € en promo si Ethernet ou hub Matter/Thread utile. Le Fire TV Stick 4K Max (Fire OS) reste possible mais sans Assistant Google ; le nouveau Fire TV Stick 4K Vega OS est incompatible avec SmartTube, Kodi et AirScreen.
- 4K et HDR inutiles sur un projecteur 720p : ne pas payer pour eux.

### Gaps
- Pas trouvé le prix France 2026 du Xiaomi TV Box S 3e gén. ni du Fire TV Stick 4K Max.
- Pas vérifié le niveau Widevine réel du Vizyo (l'appli « DRM Info » le dirait) ni la résolution servie par Prime Video sur ce matériel.
- Pas vérifié que le Vizyo accepte et réduit proprement un signal 1080p du boîtier.

## Q4. Placement, fixation, trapèze, mise au point, lumière ambiante, chaleur, bruit, durée de vie

### Takeaway
La correction de trapèze numérique fait perdre des pixels et de la netteté : sur une matrice déjà en 720p, il faut placer le projecteur bien en face et au centre de l'écran (support plafond ou étagère à la bonne hauteur) et laisser le trapèze à zéro. L'obscurité de la pièce (rideaux occultants) est l'amélioration image la plus forte pour un projecteur faible.

### Cited Findings
- La correction numérique pré-réduit l'image : moins de pixels utilisés, résolution affichée plus basse, qualité dégradée — [Wikipédia, Keystone effect](https://en.wikipedia.org/wiki/Keystone_effect)
- L'interpolation peut causer perte de netteté et crénelage — brevet USPTO cité dans les résultats (référence 6491400)
- Le décalage d'objectif (lens shift) permet de déplacer l'image sans perte de résolution, mais équipe surtout des projecteurs plus chers — [Epson, guide positionnement](https://epson.com/projector-guide-how-to-buy-a-projector-image-position-adjustment) ; [Best Buy Canada](https://blog.bestbuy.ca/tv-audio-home-theatre/projectors/what-is-keystone-on-projector)
- Placer le projecteur le plus au centre possible et n'utiliser la correction numérique qu'en dernier recours — [Best Buy Canada](https://blog.bestbuy.ca/tv-audio-home-theatre/projectors/what-is-keystone-on-projector) ; [BenQ](https://www.benq.com/en-in/knowledge-center/knowledge/benq-portable-what-is-keystone-correction.html)
- Un mur blanc ou un écran blanc se délave en pièce éclairée — guides écran cités en Q1 ([Valerion](https://valerion.com/blog/projector-screen-vs-wall))

### Inferences (non sourcées sauf mention)
- Support plafond universel ou étagère murale : 15 à 40 € (estimation). Difficulté moyenne (perçage). Permet aussi de sortir le projecteur des mains des enfants et de libérer la table.
- Si le projecteur est posé sur une table basse, un trépied ou une cale réglable aide à aligner le centre de l'objectif sur le centre de l'écran.
- Mise au point : la faire sur un texte fin (sous-titres, menu) en plein écran, après 10 minutes de chauffe.
- Rideaux occultants : 20 à 60 € la paire en grande surface (estimation). Gain le plus fort de toute la liste pour un projecteur de quelques centaines de lumens ; aussi utile pour regarder de jour.
- Éclairage d'ambiance (bias lighting) : un ruban LED blanc chaud derrière ou autour de l'écran réduit la fatigue visuelle en pièce noire ; sur un projecteur, la lumière ne doit pas toucher l'écran (sinon délavage). Effet « wow » moyen, 10 à 25 € (estimation). Peut être piloté par l'assistant vocal via une prise ou ampoule connectée.
- Chaleur et bruit : laisser 20 à 30 cm libres autour des grilles, ne pas poser dans un meuble fermé, dépoussiérer les grilles ; la poussière accélère l'échauffement et le bruit du ventilateur.
- Durée de vie LED : les fabricants de projecteurs LED budget annoncent couramment 20 000 à 30 000 heures ; aucune ampoule à changer. À 4 h par jour, cela couvre de nombreuses années. Valeur fabricant non vérifiée pour le Vizyo.

### Gaps
- Pas de source sur la durée de vie LED réelle, le bruit en dB ou le comportement thermique du Vizyo.
- Pas de prix sourcés pour supports, rideaux occultants ou rubans LED.

## Q5. Prises connectées, émetteurs IR, télécommandes

### Takeaway
Un émetteur IR Wi-Fi (Broadlink RM4 mini, env. 26 $) permet au PC ou à l'assistant maison d'envoyer les codes de la télécommande IR du Vizyo, dont l'allumage depuis la veille, en local via Home Assistant. Le SwitchBot Hub Mini fait la même chose avec une appli plus grand public, mais son intégration Home Assistant passe par le cloud sauf version Matter (plus chère).

### Cited Findings
- Broadlink RM4 mini : environ 25,99 $, IR seul, intégrations Google Home, Alexa, Home Assistant — [SmartHomeCompared](https://smarthomecompared.com/ir-remote-controls/broadlink-rm4-mini-vs-switchbot-hub-mini)
- SwitchBot Hub Mini classique : environ 36,10 $ — [SmartHomeCompared](https://smarthomecompared.com/ir-remote-controls/broadlink-rm4-mini-vs-switchbot-hub-mini) ; version Matter à 99,99 $ chez un revendeur australien — [JB Hi-Fi](https://www.jbhifi.com.au/products/switchbot-hub-mini-matter-enabled)
- Les appareils IR pilotés par le hub SwitchBot s'intègrent à Home Assistant via le cloud ; les produits SwitchBot compatibles Matter se connectent directement à Home Assistant via Matter — [SwitchBot, page Home Assistant](https://eu.switch-bot.com/pages/home-assistant)
- Comparaison des deux par des utilisateurs Home Assistant — [forum Home Assistant](https://community.home-assistant.io/t/switchbot-mini-or-broadlink-rm4/691891)

### Inferences
- Le RM4 mini (bibliothèque Python « broadlink », locale) se branche simplement sur le serveur de l'assistant maison ou sur le PC Windows : apprendre les codes IR (allumage, source, volume) puis les rejouer. Utile pour allumer le projecteur depuis la veille, ce que le serveur Android du projecteur ne peut pas faire quand il est éteint. Difficulté moyenne. Prix France estimé 25 à 35 € (non sourcé).
- Prise connectée (10 à 20 €, estimation) : coupe la veille la nuit, mais ne suffit pour allumer que si le projecteur démarre seul au retour du courant (à tester, voir Gaps Q0). Ne jamais couper le courant pendant que le ventilateur refroidit la LED : toujours éteindre d'abord par IR, attendre, puis couper.
- Télécommande Bluetooth avec micro : si un boîtier Google TV est ajouté, sa télécommande vocale suffit. Sur le Vizyo seul (pas d'Assistant), une « air mouse » Bluetooth/2,4 GHz avec micro (10 à 20 €, estimation) aide à naviguer dans les applis version téléphone (Netflix) qui supportent mal la croix directionnelle ; le micro n'aura d'effet que si une appli de reconnaissance vocale est installée.
- Télécommande universelle : peu utile avec seulement le projecteur ; plus utile si boîtier + barre de son. Une télécommande unique simplifie la vie des parents.

### Gaps
- Pas de prix France sourcés pour RM4 mini, SwitchBot Hub Mini, prises connectées.
- Pas trouvé si le Vizyo répond au CEC (un boîtier Google TV pourrait alors l'allumer par HDMI).

## Q6. Réseau : fiabilité Wi-Fi, Ethernet, CPL

### Takeaway
Pour un appareil fixe qui fait du streaming, un débit modéré mais stable vaut mieux qu'un débit élevé et instable ; un kit CPL (dès env. 40 €) apporte un câble Ethernet au salon si le Wi-Fi décroche. Le Vizyo n'a peut-être pas de port Ethernet : le CPL n'aide que si un boîtier avec Ethernet (Google TV Streamer) est ajouté ou si un adaptateur USB est reconnu.

### Cited Findings
- Pour le streaming 4K sur poste fixe, mieux vaut un débit un peu plus faible mais constant ; le CPL est surtout intéressant pour TV, console, PC ; kit CPL à partir d'environ 40 € — [Echos du Net](https://www.echosdunet.net/reseau-internet/wifi/cpl-ou-wifi)
- CPL 1200 Mbps théorique = 400 à 600 Mbps réels dans la plupart des maisons ; éviter multiprises, onduleurs et variateurs de lumière — [Comparateur-gamer](https://www.comparateur-gamer.fr/cpl) (site commercial)
- Clubic recommande le TP-Link TL-PA9025P (2000 Mbps) pour le rapport qualité-prix — [Clubic, meilleure prise CPL](https://www.clubic.com/reseau-informatique/cpl/article-856496-1-meilleure-prise-cpl-comparatif.html)
- Prix relevés : TP-Link G.HN2400 env. 200 €, Deco P9 dès 138,99 € — [Que Choisir, comparatif CPL](https://www.quechoisir.org/comparatif-kits-cpl-n62466)
- Google TV Streamer : port Ethernet Gigabit intégré — [AFTVnews](https://www.aftvnews.com/google-tv-streamer-announced-with-4gb-ram-32gb-storage-matter-thread-radio-better-performance-and-more/)

### Inferences
- Pour du 720p/1080p, 10 à 20 Mbps stables suffisent largement ; un kit CPL d'entrée de gamme (500 à 1000 Mbps) suffit (non sourcé).
- D'abord gratuit : rapprocher la box ou le projecteur, choisir la bande 5 GHz, changer de canal Wi-Fi. Le Vizyo est Wi-Fi 6 : le problème vient plus souvent de la distance et des murs que du projecteur.
- Le réseau compte aussi pour l'assistant vocal maison (téléphone → projecteur → PC Ollama) : une latence Wi-Fi stable rend l'assistant plus réactif.

### Gaps
- Pas vérifié si le Vizyo a un port Ethernet ou reconnaît un adaptateur USB-Ethernet.

## Q7. Quand remplacer le projecteur lui-même (1080p natif, lumens ANSI, Google TV intégré, 200 à 500 €)

### Takeaway
Le remplacement vaut le coup si les parents regardent souvent de jour ou si l'image reste terne après rideaux + toile + boîtier externe. Critères 2026 : 1080p natif, au moins 300 à 500 lumens ANSI réels (pas « lumens » marketing), Netflix officiel (Google TV certifié), autofocus et correction automatique. Plusieurs modèles Google TV certifiés Netflix existent entre 130 et 500 € en promo, mais les fiches lumens des marques budget sont souvent gonflées.

### Cited Findings
- Guide 2026 : viser Full HD natif, au moins 300 à 500 lumens, correction automatique, streaming intégré — [Soundcore (Anker), meilleur projecteur sous 500 €](https://www.soundcore.com/fr/blogs/projectors/best-projector-under-500-euros) (vendeur Nebula, donc biaisé)
- Intérêt d'un accès natif aux applis, sans clé HDMI externe — [Soundcore, guide Netflix Google TV](https://www.soundcore.com/fr/blogs/projectors/netflix-google-tv-projector-guide)
- ETOE E3 Pro : Android TV 11 officiel avec Netflix, Full HD, « 600 ANSI », 126,99 € aux soldes d'été 2026 ; un utilisateur mesure moins de 300 lumens réels et une perte de luminosité sur les bords — [Dealabs](https://www.dealabs.com/bons-plans/videoprojecteur-etoe-e3-pro-full-hd-1080p-600-ansi-android-tv-11-officiel-avec-netflix-autofocus-et-son-20w-entrepot-eu-3333521)
- ETOE Starfish Plus : 1080p, certifié Netflix, 179 € en promo — [Neozone](https://www.neozone.org/bon-plan/le-videoprojecteur-etoe-starfish-plus-4k-et-certifie-netflix-est-a-seulement-179-e/)
- XGIMI Vibe One : environ 169 € via vendeur tiers, Google TV, Netflix, son JBL, batterie — [Dealabs](https://www.dealabs.com/bons-plans/mini-videoprojecteur-xgimi-vibe-one-batterie-google-tv-netflix-jbl-vendeur-tiers-3461017)
- Projecteur Google TV, son JBL, Wi-Fi 6 en promo sous 310 € — [Clubic bon plan](https://www.clubic.com/bons-plans-606931-videoprojecteur-en-promo-son-jbl-google-tv-et-wifi-6-sous-la-barre-des-310.html)
- Nebula Capsule 3 (Anker) : mini-projecteur Google TV, Netflix officiel, jusqu'à 120 pouces — [Anker FR](https://www.anker.com/fr/products/d2425-nebula-capsule-3-google-tv-projector)
- Philips NeoPix 460 : Full HD, 500 lumens ANSI, Google TV avec Netflix, Disney+, Prime Video — cité dans les résultats de recherche, page produit non lue ([Futura, moins de 500 €](https://www.futura-sciences.com/conso/guides-achat/guides-tv-son-meilleurs-videoprojecteurs-moins-500-898/))
- Guides d'achat France : [Futura, moins de 500 €](https://www.futura-sciences.com/conso/guides-achat/guides-tv-son-meilleurs-videoprojecteurs-moins-500-898/) ; [Futura, moins de 300 €](https://www.futura-sciences.com/conso/guides-achat/guides-tv-son-meilleurs-videoprojecteurs-moins-300-905/) ; [Choisir-videoprojecteur, premier prix](https://www.choisir-videoprojecteur.fr/premier-prix)
- Beaucoup de pages de bons plans sont commerciales ou sponsorisées ; certains prix datent de 2025 (avertissement du résumé de recherche sur Oscal PV800 Pro et XIWBSY, test Oscal sponsorisé) — [Futura, XIWBSY](https://futura-sciences.com/conso/bons-plans/guides-tv-son-ce-videoprojecteur-xiwbsy-google-tv-performant-temporairement-moins-220-amazon-11311/)

### Inferences
- Ordre conseillé : 1) rafraîchir l'installation à moindre coût (rideaux, toile, placement sans trapèze, câble jack vers barre de son) ; 2) boîtier Google TV externe (60 à 119 €) ; 3) seulement ensuite, remplacer le projecteur. Un boîtier à 60 à 90 € règle déjà Netflix/Prime et l'Assistant ; un nouveau projecteur règle en plus la luminosité et le 1080p natif.
- Si remplacement : préférer une marque qui publie une valeur ANSI vérifiée par un test indépendant (Les Numériques, ProjectorCentral) ; se méfier des « 4K » et des milliers de « lumens » sur des appareils à moins de 200 €.
- Un nouveau projecteur Google TV certifié rendrait l'assistant maison plus simple à brancher (Android complet, ADB) mais imposerait de recompiler/porter le serveur si l'architecture change (64 bits). Non sourcé.
- Signal fort pour remplacer : la famille regarde souvent de jour, ou l'image fait moins de 80 pouces nette après réglages.

### Gaps
- Pas de mesure indépendante de luminosité (Les Numériques, ProjectorCentral) pour les modèles cités ; pas de prix stables de décembre 2026.
- Pas consulté avsforum, Reddit r/projectors, homecinema-fr ni Les Numériques directement (limite d'appels).
