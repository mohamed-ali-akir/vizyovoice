# Rapport d'évaluation des interpréteurs

Généré par `./gradlew :eval:run` à partir de `eval/utterances.csv` (50 phrases).
Contexte : toutes les applis installées, macros « mode film » et « je vais dormir ». Une phrase est réussie si la liste de commandes obtenue est identique à l'attendue (ordre compris) ; pour une phrase hors sujet, si l'interpréteur ne comprend pas ou ne renvoie aucune commande.

## Récapitulatif

| Interpréteur | Précision | Réussites | Latence moyenne | Latence p95 |
|---|---:|---:|---:|---:|
| Règles (hors ligne) | 80,0 % | 40/50 | 0,160 ms | 0,251 ms |

## Échecs — Règles (hors ligne)

| Phrase | Attendu | Obtenu |
|---|---|---|
| j'entends rien | adjust_volume:+10 | non compris |
| mets-moi un peu de musique sur youtube | search:YOUTUBE:musique | non compris |
| c'est trop fort | adjust_volume:-10 | non compris |
| je veux regarder un film sur netflix | launch_app:NETFLIX | non compris |
| on se regarde des vidéos de chats | search:YOUTUBE:vidéos de chats | non compris |
| arrête la télé dans une heure et demie | sleep_timer:90 | non compris |
| j'ai pas compris ce qu'il a dit | media:SEEK_BACK | non compris |
| on reprend | media:PLAY | non compris |
| c'est l'heure du film | run_macro:mode film | non compris |
| monte un peu ça | adjust_volume:+10 | non compris |
