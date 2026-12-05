# Utiliser VizyoVoice

Phrases reconnues et routes de l'API du projecteur. Retour au [README](../README.md).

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

Exemples `curl` pour chaque route : [CURL.md](CURL.md).
