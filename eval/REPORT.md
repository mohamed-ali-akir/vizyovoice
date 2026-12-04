# Rapport d'évaluation des interpréteurs

Généré par `./gradlew :eval:run` à partir de `eval/utterances.csv` (50 phrases).
Contexte : toutes les applis installées, macros « mode film » et « je vais dormir ». Une phrase est réussie si la liste de commandes obtenue est identique à l'attendue (ordre compris) ; pour une phrase hors sujet, si l'interpréteur ne comprend pas ou ne renvoie aucune commande.

## Récapitulatif

| Interpréteur | Précision | Réussites | Latence moyenne | Latence p95 |
|---|---:|---:|---:|---:|
| Règles (hors ligne) | 80,0 % | 40/50 | 0,094 ms | 0,140 ms |
| Ollama qwen2.5:3b seul | 68,0 % | 34/50 | 231,423 ms | 395,055 ms |
| Ollama qwen2.5:3b puis règles | 72,0 % | 36/50 | 230,738 ms | 390,333 ms |
| Ollama qwen3.5:4b seul | 90,0 % | 45/50 | 666,327 ms | 1042,220 ms |
| Ollama qwen3.5:4b puis règles | 90,0 % | 45/50 | 643,170 ms | 1050,079 ms |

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
| baisse le son et mets pause | adjust_volume:-10 \| media:PAUSE | adjust_volume:-20 \| media:PAUSE |
| ouvre youtube et cherche comptines pour enfants | launch_app:YOUTUBE \| search:YOUTUBE:comptines pour enfants | indisponible (unknown tool or bad arguments: search) |
| affiche bonne nuit | show_message:bonne nuit | show_message:Bonne nuit |
| j'entends rien | adjust_volume:+10 | show_message:Le volume est-il réglé à 0 ? Vérifions-le. |
| mets-moi un peu de musique sur youtube | search:YOUTUBE:musique | launch_app:YOUTUBE |
| c'est trop fort | adjust_volume:-10 | non compris |
| on se regarde des vidéos de chats | search:YOUTUBE:vidéos de chats | non compris |
| arrête la télé dans une heure et demie | sleep_timer:90 | sleep_timer:105 |
| j'ai pas compris ce qu'il a dit | media:SEEK_BACK | show_message:Je suis désolé, je ne comprends pas ce que vous voulez dire. Pourriez-vous reformuler ou préciser votre demande ? |
| on reprend | media:PLAY | non compris |
| raconte-moi une blague | none | run_macro:je vais dormir |

## Échecs — Ollama qwen2.5:3b puis règles

| Phrase | Attendu | Obtenu |
|---|---|---|
| monte le son | adjust_volume:+10 | adjust_volume:+20 |
| plus fort | adjust_volume:+10 | adjust_volume:+20 |
| coupe le son | set_volume:0 | media:PAUSE |
| recherche recette de crêpes | search:YOUTUBE:recette de crêpes | search:KODI:recette crêpes |
| baisse le son et mets pause | adjust_volume:-10 \| media:PAUSE | adjust_volume:-20 \| media:PAUSE |
| affiche bonne nuit | show_message:bonne nuit | show_message:Bonne nuit |
| j'entends rien | adjust_volume:+10 | show_message:Le volume est-il réglé à 0 ? Vérifions-le. |
| mets-moi un peu de musique sur youtube | search:YOUTUBE:musique | launch_app:YOUTUBE |
| c'est trop fort | adjust_volume:-10 | non compris |
| on se regarde des vidéos de chats | search:YOUTUBE:vidéos de chats | non compris |
| arrête la télé dans une heure et demie | sleep_timer:90 | sleep_timer:105 |
| j'ai pas compris ce qu'il a dit | media:SEEK_BACK | show_message:Je suis désolé, je ne comprends pas ce que vous voulez dire. Pourriez-vous reformuler ou préciser votre demande ? |
| on reprend | media:PLAY | non compris |
| raconte-moi une blague | none | run_macro:je vais dormir |

## Échecs — Ollama qwen3.5:4b seul

| Phrase | Attendu | Obtenu |
|---|---|---|
| mets le volume à soixante | set_volume:60 | set_volume:70 |
| j'entends rien | adjust_volume:+10 | adjust_volume:+30 |
| mets-moi un peu de musique sur youtube | search:YOUTUBE:musique | launch_app:YOUTUBE \| search:YOUTUBE:musique |
| on se regarde des vidéos de chats | search:YOUTUBE:vidéos de chats | launch_app:YOUTUBE \| search:YOUTUBE:chats |
| raconte-moi une blague | none | show_message:Pourquoi le mathématicien a-t-il été embauché par la banque ? Parce qu'il était bon en calcul ! (Et pour finir, pourquoi les maths sont si difficiles ? Parce qu'elles ont toujours des problèmes !) |

## Échecs — Ollama qwen3.5:4b puis règles

| Phrase | Attendu | Obtenu |
|---|---|---|
| mets le volume à soixante | set_volume:60 | set_volume:70 |
| j'entends rien | adjust_volume:+10 | adjust_volume:+30 |
| mets-moi un peu de musique sur youtube | search:YOUTUBE:musique | launch_app:YOUTUBE \| search:YOUTUBE:musique |
| on se regarde des vidéos de chats | search:YOUTUBE:vidéos de chats | launch_app:YOUTUBE \| search:YOUTUBE:chats |
| raconte-moi une blague | none | show_message:Pourquoi le mathématicien a-t-il été embauché par la banque ? Parce qu'il était bon en calcul ! (Et pour finir, pourquoi les maths sont si difficiles ? Parce qu'elles ont toujours des problèmes !) |
