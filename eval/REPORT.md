# Rapport d'évaluation des interpréteurs

Généré par `./gradlew :eval:run` à partir de `eval/utterances.csv` (62 phrases).
Contexte : toutes les applis installées, macros « mode film » et « je vais dormir ». Une phrase est réussie si la liste de commandes obtenue est identique à l'attendue (ordre compris) ; pour une phrase hors sujet, si l'interpréteur ne comprend pas ou ne renvoie aucune commande.

## Récapitulatif

| Interpréteur | Précision | Réussites | Latence moyenne | Latence p95 |
|---|---:|---:|---:|---:|
| Règles (hors ligne) | 83,9 % | 52/62 | 0,100 ms | 0,198 ms |
| Ollama qwen2.5:3b seul | 67,7 % | 42/62 | 329,437 ms | 512,817 ms |
| Ollama qwen2.5:3b puis règles | 75,8 % | 47/62 | 325,423 ms | 515,344 ms |
| Règles exactes, puis Ollama qwen2.5:3b | 88,7 % | 55/62 | 110,231 ms | 498,065 ms |
| Ollama qwen3.5:4b seul | 88,7 % | 55/62 | 932,702 ms | 1444,247 ms |
| Ollama qwen3.5:4b puis règles | 88,7 % | 55/62 | 931,549 ms | 1461,652 ms |
| Règles exactes, puis Ollama qwen3.5:4b | 93,5 % | 58/62 | 233,222 ms | 1155,053 ms |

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
| avance | media:SEEK_FWD | non compris |
| reviens en arrière | media:SEEK_BACK | seek_by:0 |
| baisse le son et mets pause | adjust_volume:-10 \| media:PAUSE | adjust_volume:-20 \| media:PAUSE |
| pause s'il te plaît | media:PAUSE | non compris |
| j'entends rien | adjust_volume:+10 | media:PLAY |
| mets-moi un peu de musique sur youtube | search:YOUTUBE:musique | play_video:musique |
| c'est trop fort | adjust_volume:-10 | non compris |
| on se regarde des vidéos de chats | search:YOUTUBE:vidéos de chats | search:YOUTUBE:chats |
| arrête la télé dans une heure et demie | sleep_timer:90 | sleep_timer:105 |
| j'ai pas compris ce qu'il a dit | media:SEEK_BACK | show_message:Je suis désolé, je n'ai pas compris ce que vous voulez dire. Pourriez-vous préciser votre demande s'il vous plaît? |
| on reprend | media:PLAY | non compris |
| lance la dernière vidéo de MrBeast | play_latest:MrBeast | play_latest:true |
| mets la nouvelle vidéo de Squeezie | play_latest:Squeezie | search:YOUTUBE:Squeezie |
| mets une vidéo de chats | play_video:chats | play_video:cats |
| avance de 2 minutes | seek_by:+120 | non compris |

## Échecs — Ollama qwen2.5:3b puis règles

| Phrase | Attendu | Obtenu |
|---|---|---|
| monte le son | adjust_volume:+10 | adjust_volume:+20 |
| plus fort | adjust_volume:+10 | adjust_volume:+20 |
| coupe le son | set_volume:0 | media:PAUSE |
| reviens en arrière | media:SEEK_BACK | seek_by:0 |
| baisse le son et mets pause | adjust_volume:-10 \| media:PAUSE | adjust_volume:-20 \| media:PAUSE |
| j'entends rien | adjust_volume:+10 | media:PLAY |
| mets-moi un peu de musique sur youtube | search:YOUTUBE:musique | play_video:musique |
| c'est trop fort | adjust_volume:-10 | non compris |
| on se regarde des vidéos de chats | search:YOUTUBE:vidéos de chats | search:YOUTUBE:chats |
| arrête la télé dans une heure et demie | sleep_timer:90 | sleep_timer:105 |
| j'ai pas compris ce qu'il a dit | media:SEEK_BACK | show_message:Je suis désolé, je n'ai pas compris ce que vous voulez dire. Pourriez-vous préciser votre demande s'il vous plaît? |
| on reprend | media:PLAY | non compris |
| lance la dernière vidéo de MrBeast | play_latest:MrBeast | play_latest:true |
| mets la nouvelle vidéo de Squeezie | play_latest:Squeezie | search:YOUTUBE:Squeezie |
| mets une vidéo de chats | play_video:chats | play_video:cats |

## Échecs — Règles exactes, puis Ollama qwen2.5:3b

| Phrase | Attendu | Obtenu |
|---|---|---|
| j'entends rien | adjust_volume:+10 | media:PLAY |
| mets-moi un peu de musique sur youtube | search:YOUTUBE:musique | play_video:musique |
| c'est trop fort | adjust_volume:-10 | non compris |
| on se regarde des vidéos de chats | search:YOUTUBE:vidéos de chats | search:YOUTUBE:chats |
| arrête la télé dans une heure et demie | sleep_timer:90 | sleep_timer:105 |
| j'ai pas compris ce qu'il a dit | media:SEEK_BACK | show_message:Je suis désolé, je n'ai pas compris ce que vous voulez dire. Pourriez-vous préciser votre demande s'il vous plaît? |
| on reprend | media:PLAY | non compris |

## Échecs — Ollama qwen3.5:4b seul

| Phrase | Attendu | Obtenu |
|---|---|---|
| coupe le son | set_volume:0 | adjust_volume:-100 |
| mets le volume à soixante | set_volume:60 | set_volume:70 |
| j'entends rien | adjust_volume:+10 | set_volume:100 |
| mets-moi un peu de musique sur youtube | search:YOUTUBE:musique | launch_app:YOUTUBE |
| c'est trop fort | adjust_volume:-10 | adjust_volume:-20 |
| j'ai pas compris ce qu'il a dit | media:SEEK_BACK | show_message:Je ne comprends pas ce qu'il a dit. |
| lance une vidéo de recette de crêpes sur youtube | play_video:recette de crêpes | launch_app:YOUTUBE \| search:YOUTUBE:recette de crêpes |

## Échecs — Ollama qwen3.5:4b puis règles

| Phrase | Attendu | Obtenu |
|---|---|---|
| coupe le son | set_volume:0 | adjust_volume:-100 |
| mets le volume à soixante | set_volume:60 | set_volume:70 |
| j'entends rien | adjust_volume:+10 | set_volume:100 |
| mets-moi un peu de musique sur youtube | search:YOUTUBE:musique | launch_app:YOUTUBE |
| c'est trop fort | adjust_volume:-10 | adjust_volume:-20 |
| j'ai pas compris ce qu'il a dit | media:SEEK_BACK | show_message:Je ne comprends pas ce qu'il a dit. |
| lance une vidéo de recette de crêpes sur youtube | play_video:recette de crêpes | launch_app:YOUTUBE \| search:YOUTUBE:recette de crêpes |

## Échecs — Règles exactes, puis Ollama qwen3.5:4b

| Phrase | Attendu | Obtenu |
|---|---|---|
| j'entends rien | adjust_volume:+10 | set_volume:100 |
| mets-moi un peu de musique sur youtube | search:YOUTUBE:musique | launch_app:YOUTUBE |
| c'est trop fort | adjust_volume:-10 | adjust_volume:-20 |
| j'ai pas compris ce qu'il a dit | media:SEEK_BACK | show_message:Je ne comprends pas ce qu'il a dit. |
