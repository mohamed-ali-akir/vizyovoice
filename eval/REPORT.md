# Rapport d'évaluation des interpréteurs

Généré par `./gradlew :eval:run` à partir de `eval/utterances.csv` (54 phrases).
Contexte : toutes les applis installées, macros « mode film » et « je vais dormir ». Une phrase est réussie si la liste de commandes obtenue est identique à l'attendue (ordre compris) ; pour une phrase hors sujet, si l'interpréteur ne comprend pas ou ne renvoie aucune commande.

## Récapitulatif

| Interpréteur | Précision | Réussites | Latence moyenne | Latence p95 |
|---|---:|---:|---:|---:|
| Règles (hors ligne) | 81,5 % | 44/54 | 0,075 ms | 0,126 ms |
| Ollama qwen2.5:3b seul | 66,7 % | 36/54 | 350,015 ms | 633,419 ms |
| Ollama qwen2.5:3b puis règles | 70,4 % | 38/54 | 349,567 ms | 658,123 ms |
| Ollama qwen3.5:4b seul | 90,7 % | 49/54 | 934,595 ms | 1465,411 ms |
| Ollama qwen3.5:4b puis règles | 90,7 % | 49/54 | 935,968 ms | 1451,608 ms |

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
| pause | media:PAUSE | non compris |
| mets pause | media:PAUSE | non compris |
| mets le son à 30 et lance netflix | set_volume:30 \| launch_app:NETFLIX | adjust_volume:+30 \| launch_app:NETFLIX |
| baisse le son et mets pause | adjust_volume:-10 \| media:PAUSE | adjust_volume:-20 \| media:PAUSE |
| ouvre youtube et cherche comptines pour enfants | launch_app:YOUTUBE \| search:YOUTUBE:comptines pour enfants | search:YOUTUBE:comptines enfants |
| j'entends rien | adjust_volume:+10 | non compris |
| c'est trop fort | adjust_volume:-10 | non compris |
| on se regarde des vidéos de chats | search:YOUTUBE:vidéos de chats | search:YOUTUBE:chats |
| arrête la télé dans une heure et demie | sleep_timer:90 | sleep_timer:105 |
| j'ai pas compris ce qu'il a dit | media:SEEK_BACK | show_message:Je suis désolé, je ne comprends pas ce que vous voulez dire. Pourriez-vous préciser votre demande s'il vous plaît? |
| on reprend | media:PLAY | non compris |
| lance la dernière vidéo de MrBeast | play_latest:MrBeast | play_latest:true |
| mets la nouvelle vidéo de Squeezie | play_latest:Squeezie | search:YOUTUBE:Squeezie new video |
| mets une vidéo de chats | play_video:chats | search:YOUTUBE:mots-cles chats |
| lance une vidéo de recette de crêpes sur youtube | play_video:recette de crêpes | play_video:recette crêpes |

## Échecs — Ollama qwen2.5:3b puis règles

| Phrase | Attendu | Obtenu |
|---|---|---|
| monte le son | adjust_volume:+10 | adjust_volume:+20 |
| plus fort | adjust_volume:+10 | adjust_volume:+20 |
| coupe le son | set_volume:0 | media:PAUSE |
| mets le son à 30 et lance netflix | set_volume:30 \| launch_app:NETFLIX | adjust_volume:+30 \| launch_app:NETFLIX |
| baisse le son et mets pause | adjust_volume:-10 \| media:PAUSE | adjust_volume:-20 \| media:PAUSE |
| ouvre youtube et cherche comptines pour enfants | launch_app:YOUTUBE \| search:YOUTUBE:comptines pour enfants | search:YOUTUBE:comptines enfants |
| j'entends rien | adjust_volume:+10 | non compris |
| c'est trop fort | adjust_volume:-10 | non compris |
| on se regarde des vidéos de chats | search:YOUTUBE:vidéos de chats | search:YOUTUBE:chats |
| arrête la télé dans une heure et demie | sleep_timer:90 | sleep_timer:105 |
| j'ai pas compris ce qu'il a dit | media:SEEK_BACK | show_message:Je suis désolé, je ne comprends pas ce que vous voulez dire. Pourriez-vous préciser votre demande s'il vous plaît? |
| on reprend | media:PLAY | non compris |
| lance la dernière vidéo de MrBeast | play_latest:MrBeast | play_latest:true |
| mets la nouvelle vidéo de Squeezie | play_latest:Squeezie | search:YOUTUBE:Squeezie new video |
| mets une vidéo de chats | play_video:chats | search:YOUTUBE:mots-cles chats |
| lance une vidéo de recette de crêpes sur youtube | play_video:recette de crêpes | play_video:recette crêpes |

## Échecs — Ollama qwen3.5:4b seul

| Phrase | Attendu | Obtenu |
|---|---|---|
| mets le volume à soixante | set_volume:60 | set_volume:70 |
| j'entends rien | adjust_volume:+10 | set_volume:100 |
| j'ai pas compris ce qu'il a dit | media:SEEK_BACK | show_message:Je ne comprends pas ce qu'il a dit. Pouvez-vous répéter ou expliquer ? |
| on reprend | media:PLAY | run_macro:mode film |
| appelle maman | none | show_message:appelle maman |

## Échecs — Ollama qwen3.5:4b puis règles

| Phrase | Attendu | Obtenu |
|---|---|---|
| mets le volume à soixante | set_volume:60 | set_volume:70 |
| j'entends rien | adjust_volume:+10 | set_volume:100 |
| j'ai pas compris ce qu'il a dit | media:SEEK_BACK | show_message:Je ne comprends pas ce qu'il a dit. Pouvez-vous répéter ou expliquer ? |
| on reprend | media:PLAY | run_macro:mode film |
| appelle maman | none | show_message:appelle maman |
