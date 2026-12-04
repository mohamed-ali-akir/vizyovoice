# Test manuel de l'API avec `curl`

Remplacer `$HUB` par l'adresse affichée sur l'écran d'accueil de VizyoHub (ex. `192.168.1.50:8765`).
Sous PowerShell, utiliser `curl.exe` (et non l'alias `curl`).

## 0. Installation et lancement

```powershell
adb connect <IP-projecteur>:5555
adb install -r app-projector/build/outputs/apk/debug/app-projector-debug.apk
adb shell appops set dev.vizyovoice.hub SYSTEM_ALERT_WINDOW allow
adb shell am start -n dev.vizyovoice.hub/.ui.MainActivity
```

## 1. Appairage (à partir du sprint 2)

Sur le projecteur : écran d'accueil → « Appairer un téléphone » affiche un PIN à 6 chiffres (2 min).

```powershell
curl.exe -s -X POST http://$HUB/v1/pair -H "Content-Type: application/json" -d '{\"pin\":\"123456\",\"deviceName\":\"curl\"}'
# → {"token":"<64 caractères hex>"}  (garder le jeton, il n'est jamais réaffiché)
$TOKEN = "<jeton>"
```

Toutes les requêtes suivantes ajoutent `-H "Authorization: Bearer $TOKEN"`.

## 2. État

```powershell
curl.exe -s http://$HUB/v1/status -H "Authorization: Bearer $TOKEN"
# → {"version":"0.1.0","volume":40,"installedApps":["YOUTUBE","NETFLIX"],"aiOnline":true}
```

## 3. Phrase libre (IA puis règles)

```powershell
curl.exe -s -X POST http://$HUB/v1/utterances -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{\"text\":\"mets le son a 30 et lance youtube\"}'
# → {"success":true,"message":"Volume 30 %, YouTube lancé","executed":[...],"offline":false,...}
```

Attendu sur le projecteur : le volume change, YouTube s'ouvre, une bulle affiche le message.

## 4. Commande directe (sans IA)

```powershell
curl.exe -s -X POST http://$HUB/v1/commands -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{\"command\":{\"type\":\"media\",\"action\":\"PAUSE\"}}'
curl.exe -s -i -X POST http://$HUB/v1/commands -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{\"command\":{\"type\":\"set_volume\",\"level\":140}}'
# → HTTP/1.1 422 … "errorCode":"volume_out_of_range"
```

## 5. Macros

```powershell
curl.exe -s -X POST http://$HUB/v1/macros -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{\"name\":\"mode film\",\"commands\":[{\"type\":\"set_volume\",\"level\":35},{\"type\":\"launch_app\",\"app\":\"NETFLIX\"}]}'
curl.exe -s http://$HUB/v1/macros -H "Authorization: Bearer $TOKEN"
curl.exe -s -i -X DELETE "http://$HUB/v1/macros/mode%20film" -H "Authorization: Bearer $TOKEN"
```

## 6. Codes d'erreur

| Code | Cas |
| --- | --- |
| 400 | JSON invalide ou champ manquant (`bad_request`) |
| 401 | Jeton absent ou inconnu (sprint 2) |
| 403 | Adresse IP hors réseau privé (sprint 2) |
| 404 | Macro inconnue, route inconnue |
| 413 | Corps de plus de 16 Ko ou sans `Content-Length` (`payload_too_large`) |
| 422 | Commande directe ou macro refusée par le domaine (`errorCode` = règle violée) |
| 429 | Plus de 10 requêtes/s pour ce client (sprint 2) |
| 500 | Erreur inattendue du projecteur (`internal_error`, détail seulement dans le journal) |

`/v1/utterances` répond toujours 200 : la phrase a été reçue, le résultat (compris ou non) est dans `success` et `message`.
