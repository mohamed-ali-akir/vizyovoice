# Rapport d'évaluation des interpréteurs

Généré par `./gradlew :eval:run` à partir de `eval/utterances.csv` (50 phrases).
Contexte : toutes les applis installées, macros « mode film » et « je vais dormir ». Une phrase est réussie si la liste de commandes obtenue est identique à l'attendue (ordre compris) ; pour une phrase hors sujet, si l'interpréteur ne comprend pas ou ne renvoie aucune commande.

## Récapitulatif

| Interpréteur | Précision | Réussites | Latence moyenne | Latence p95 |
|---|---:|---:|---:|---:|
| Règles (hors ligne) | 80,0 % | 40/50 | 0,102 ms | 0,198 ms |
| Ollama qwen2.5:3b seul | 70,0 % | 35/50 | 250,032 ms | 459,176 ms |
| Ollama qwen2.5:3b puis règles | 74,0 % | 37/50 | 258,039 ms | 453,727 ms |
| Ollama qwen3.5:4b seul | 90,0 % | 45/50 | 622,964 ms | 990,892 ms |
| Ollama qwen3.5:4b puis règles | 90,0 % | 45/50 | 628,025 ms | 1020,161 ms |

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

## Échecs — Ollama qwen2.5:3b seul

| Phrase | Attendu | Obtenu |
|---|---|---|
| monte le son | adjust_volume:+10 | adjust_volume:+20 |
| plus fort | adjust_volume:+10 | adjust_volume:+20 |
| coupe le son | set_volume:0 | media:PAUSE |
| recherche recette de crêpes | search:YOUTUBE:recette de crêpes | search:KODI:recette crêpes |
| pause | media:PAUSE | non compris |
| mets le son à 30 et lance netflix | set_volume:30 \| launch_app:NETFLIX | adjust_volume:+30 \| launch_app:NETFLIX |
| baisse le son et mets pause | adjust_volume:-10 \| media:PAUSE | adjust_volume:-20 \| media:PAUSE |
| ouvre youtube et cherche comptines pour enfants | launch_app:YOUTUBE \| search:YOUTUBE:comptines pour enfants | indisponible (unknown tool or bad arguments: search) |
| j'entends rien | adjust_volume:+10 | non compris |
| mets-moi un peu de musique sur youtube | search:YOUTUBE:musique | launch_app:YOUTUBE |
| c'est trop fort | adjust_volume:-10 | non compris |
| on se regarde des vidéos de chats | search:YOUTUBE:vidéos de chats | non compris |
| arrête la télé dans une heure et demie | sleep_timer:90 | sleep_timer:105 |
| j'ai pas compris ce qu'il a dit | media:SEEK_BACK | show_message:Je suis désolé, je ne comprends pas ce que vous voulez que je fasse. Pourriez-vous préciser votre demande s'il vous plaît? |
| on reprend | media:PLAY | non compris |

## Échecs — Ollama qwen2.5:3b puis règles

| Phrase | Attendu | Obtenu |
|---|---|---|
| monte le son | adjust_volume:+10 | adjust_volume:+20 |
| plus fort | adjust_volume:+10 | adjust_volume:+20 |
| coupe le son | set_volume:0 | media:PAUSE |
| recherche recette de crêpes | search:YOUTUBE:recette de crêpes | search:KODI:recette crêpes |
| mets le son à 30 et lance netflix | set_volume:30 \| launch_app:NETFLIX | adjust_volume:+30 \| launch_app:NETFLIX |
| baisse le son et mets pause | adjust_volume:-10 \| media:PAUSE | adjust_volume:-20 \| media:PAUSE |
| j'entends rien | adjust_volume:+10 | non compris |
| mets-moi un peu de musique sur youtube | search:YOUTUBE:musique | launch_app:YOUTUBE |
| c'est trop fort | adjust_volume:-10 | non compris |
| on se regarde des vidéos de chats | search:YOUTUBE:vidéos de chats | non compris |
| arrête la télé dans une heure et demie | sleep_timer:90 | sleep_timer:105 |
| j'ai pas compris ce qu'il a dit | media:SEEK_BACK | show_message:Je suis désolé, je ne comprends pas ce que vous voulez que je fasse. Pourriez-vous préciser votre demande s'il vous plaît? |
| on reprend | media:PLAY | non compris |

## Échecs — Ollama qwen3.5:4b seul

| Phrase | Attendu | Obtenu |
|---|---|---|
| coupe le son | set_volume:0 | adjust_volume:-30 |
| mets le volume à soixante | set_volume:60 | set_volume:70 |
| j'entends rien | adjust_volume:+10 | adjust_volume:+30 |
| mets-moi un peu de musique sur youtube | search:YOUTUBE:musique | launch_app:YOUTUBE \| search:YOUTUBE:musique |
| on se regarde des vidéos de chats | search:YOUTUBE:vidéos de chats | launch_app:YOUTUBE \| search:YOUTUBE:vidéos de chats |

## Échecs — Ollama qwen3.5:4b puis règles

| Phrase | Attendu | Obtenu |
|---|---|---|
| coupe le son | set_volume:0 | adjust_volume:-30 |
| mets le volume à soixante | set_volume:60 | set_volume:70 |
| j'entends rien | adjust_volume:+10 | adjust_volume:+30 |
| mets-moi un peu de musique sur youtube | search:YOUTUBE:musique | launch_app:YOUTUBE \| search:YOUTUBE:musique |
| on se regarde des vidéos de chats | search:YOUTUBE:vidéos de chats | launch_app:YOUTUBE \| search:YOUTUBE:vidéos de chats |
