# Mesures

Chiffres relevés pendant le développement. Retour au [README](../README.md).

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
