# Software improvements for a low-end, non-certified Android 11 projector (Metronic Vizyo, AOSP "ADT-3", Allwinner, 32-bit, 932 MB RAM), France, late 2026

Research notes. Budget: 15 tool calls (searches + 2 page fetches). Items marked "(background knowledge, not verified this session)" come from the researcher's prior knowledge, not from a source fetched here. The report writer should treat them as lower confidence or move them to "to verify".

Device context recap (from user, not researched): AOSP Android 11 ROM reporting model "ADT-3", Allwinner SoC (com.softwinner.*), Zeasn "whale" launcher, armeabi-v7a, 932 MB RAM (~420 MB free idle), 720p, IR D-pad remote, no Play certification, no Google Assistant, aggressive background manager AWBMS, ADB over network enabled. Installed: YouTube TV, SmartTube, Netflix phone build, Prime Video living-room build, Kodi, WPS Office TV, AirScreen, pointer-mouse accessibility app, VizyoHub (foreground service).

## 1. Launchers (Projectivy, FLauncher, ATV Launcher, Wolf) and replacing the Zeasn launcher without root

### Takeaway
A no-root launcher swap is doable over ADB with `cmd package set-home-activity`, verified with `cmd package resolve-activity`, plus (if the Home key stays wired to the stock launcher) an accessibility service that intercepts Home. Projectivy has this "override launcher" accessibility feature built in. Do NOT disable the Zeasn launcher until the replacement reliably catches the Home key on this exact remote. FLauncher is the lightest, open-source option. Projectivy is the richest (big tiles, per-category rows).

### Cited Findings
- No-root replacement procedure tested Oct 2026 (article published 1 Nov 2026): (1) find launcher HOME component with `adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME`; (2) `adb shell cmd package set-home-activity --user 0 <pkg>/<activity>`; (3) verify with `adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME`; (4) enable a Home-key accessibility service via `settings put secure enabled_accessibility_services ...` and `settings put secure accessibility_enabled 1` (append to the existing list, do not overwrite); (5) `cmd appops set <pkg> AUTO_START allow`; (6) test with `input keyevent KEYCODE_HOME` then the physical Home key — [mustafa.net, 2026-11-01](https://mustafa.net/2026/11/01/replace-google-tv-launcher-without-root/)
- Same article: technique is the same for Projectivy, FLauncher and Wolf Launcher; some remotes send a non-standard keycode (Xiaomi sends `KEYCODE_ALL_APPS` instead of `KEYCODE_HOME`), check with `adb shell "logcat -v brief | grep -i -E 'keycode|KeyEvent'"` — [mustafa.net](https://mustafa.net/2026/11/01/replace-google-tv-launcher-without-root/)
- Same article: worked on Xiaomi Mi TV and Sony Bravia; FAILED on a Hisense Android TV 10 (Home key swallowed by the system, no reliable no-root fix, author reverted). Warning: "Don't disable the stock launcher until the above works" — otherwise the Home key goes nowhere and recovery over ADB is painful — [mustafa.net](https://mustafa.net/2026/11/01/replace-google-tv-launcher-without-root/)
- Revert: `cmd package set-home-activity --user 0 <stock pkg>/<activity>`, restore the previous accessibility list, `settings put secure accessibility_enabled 0`; factory reset also returns to stock since nothing is rooted/deleted — [mustafa.net](https://mustafa.net/2026/11/01/replace-google-tv-launcher-without-root/)
- Overwriting the existing accessibility services list disables whatever was running (relevant: the user's pointer-mouse app and possibly VizyoHub use accessibility) — [mustafa.net](https://mustafa.net/2026/11/01/replace-google-tv-launcher-without-root/)
- Projectivy: an "override launcher" option works without ADB: enable Projectivy in Accessibility settings, then select "override launcher" in Projectivy's settings; one later Reddit comment reports a system update sent Home back to the stock launcher. Root is not required. Sources are forum/blog only, no official Projectivy doc found — [search summary of gadgethacks / reddit r/Projectivy_Launcher](https://android.gadgethacks.com/how-to/best-google-tv-launcher-replacement-projectivy-setup-guide/); [r/ShieldAndroidTV](https://red.127.pp.ua/r/ShieldAndroidTV/comments/17sfi7w/projectivity_launcher_question)
- Projectivy Launcher latest listed on APKMirror: v4.54 — [APKMirror](https://apkmirror.com/apk/spocky/projectivy-launcher-android-tv)
- FLauncher: free, open-source Android TV launcher built with Flutter (by Étienne Fesser); maintained repo on GitHub (svrooij/flauncher); can fully replace the stock launcher and is meant to also open sideloaded non-TV apps — [GitHub svrooij/flauncher](https://github.com/svrooij/flauncher); [XDA](https://www.xda-developers.com/flauncher-android-tv/)
- FLauncher not found on F-Droid; F-Droid has other open-source TV launchers: "TV Launcher" (com.tvlauncher, GPL-3.0) and "Luncher" (com.luncher.launcher) — [F-Droid TV Launcher](https://f-droid.org/packages/com.tvlauncher); [IzzyOnDroid Luncher](https://apt.izzysoft.de/ftp/repo/fdroid/index/apk/com.luncher.launcher?repo=main)
- Sideloaded phone apps lack a leanback (TV) banner and often do not appear in TV launchers; "Sideload Launcher" works around this and got a v2.0 redesign after eight years — [XDA sideload guide](https://xda-developers.com/how-to-sideload-apps-android-tv/); [Digg/Sideload Launcher 2.0](https://digg.com/tech/0bea5528-9604-4343-8ba3-862d57500990)

### Inferences
- For this device: FLauncher (Flutter, minimal, no background services) is the safest RAM choice; Projectivy is heavier but offers big-tile, per-category rows and an "override" mode useful for a family/parental layout (hide apps, one row "Enfants"). (background knowledge, not verified this session: Projectivy offers hiding apps, custom categories and wallpapers; some features premium.)
- AWBMS risk: the Home-key accessibility service of the new launcher runs in the background; if AWBMS kills it, Home goes back to Zeasn. Check whether the ROM exposes an AWBMS whitelist, or test after a reboot and after a long idle.
- Accessibility list must contain both the pointer-mouse app and the launcher override (and any VizyoHub service): read it first with `adb shell settings get secure enabled_accessibility_services` and append with `:` separator.
- Keep Zeasn enabled until tested; then optionally `pm disable-user --user 0 <zeasn pkg>` (reversible with `pm enable`).
- ATV Launcher (Free/Pro, by Alexander Kozhushko) and Wolf Launcher are also options (background knowledge, not verified): Wolf is known for heavier Google-TV-like UI; ATV Launcher is light and supports big tiles. Neither was checked for 2026 status.

### Gaps
- No RAM-usage figures found for Projectivy vs FLauncher vs Wolf vs ATV Launcher on 1 GB devices.
- Unknown whether this Allwinner ROM routes the IR Home key through the normal `KEYCODE_HOME` path (the Hisense AT10 failure case shows some ROMs swallow it). Must be tested with logcat.
- No 2026 status found for ATV Launcher or Wolf Launcher.

## 2. Debloating and performance (pm disable-user / uninstall --user 0, animations, background limits, RAM monitoring) on Allwinner ROMs

### Takeaway
Prefer `pm disable-user --user 0` (fully reversible with `pm enable`) over `pm uninstall -k --user 0` (reversible with `cmd package install-existing`), change packages in small batches, record the package list and Home component first, and never touch framework, launcher, settings, update or com.softwinner.* core services. A real 2 GB Google TV saw home-screen memory drop from 192 MB to 83 MB after debloat. No source ties debloat bootloops specifically to low-RAM TV boxes, but warnings exist.

### Cited Findings
- `pm uninstall --user 0` removes an app only for the main user, not from the system partition; restore on Android 6+ with `cmd package install-existing --user <user> <package>` — [UAD-NG FAQ](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/wiki/FAQ)
- UAD-NG (Universal Android Debloater Next Generation) is a GUI debloater for ADB with a "stuck in a bootloop" FAQ section — [UAD-NG FAQ](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/wiki/FAQ)
- Safer method recommended by TV-debloat guides: `pm disable-user --user 0`, undo with `pm enable <package>`; record the package list, disabled packages, current Android user, exact Home component, firmware and settings before changing anything — [tv.cobanov.dev](https://tv.cobanov.dev/en/)
- TCL Google TV with 2 GB RAM: home-screen memory dropped from 192 MB to 83 MB after debloating — [hwbusters.com](https://hwbusters.com/software/ai-tv-debloating-tcl-98c7k-benchmarks/6/)
- Warning that unverified ADB commands (e.g. generated by AI) can irreparably damage Android TV systems — [Notebookcheck](https://www.notebookcheck.com/Projekt-tv-detox-Android-TV-mit-KI-und-ADB-von-Bloatware-befreien.1429434.0.html)
- Debloating anecdote: a phone became slower and needed service after ADB removals (weak evidence for TVs) — [PhysicsForums](https://www.physicsforums.com/insights/clearing-misconceptions-and-some-tips-on-debloating-android-phones/)

### Inferences
- Useful generic tweaks (background knowledge, not verified this session):
  - Animations: `adb shell settings put global window_animation_scale 0.5`, `transition_animation_scale 0.5`, `animator_duration_scale 0.5` (or 0 for max snappiness; 0 can break some apps' progress animations).
  - Background process limit: Developer options "Background process limit" (`adb shell settings put global ...` not reliable; use the UI). On this device AWBMS already kills background apps; adding a limit would also kill VizyoHub if not foreground. Low value, avoid.
  - RAM check: `adb shell dumpsys meminfo` (top PSS), `adb shell cat /proc/meminfo`, `adb shell top -m 10`. On-device: Developer options "Running services".
  - Candidate packages to disable on AOSP TV ROMs (verify names first with `pm list packages`): stock Zeasn app store/ads/recommendation services (only after launcher swap), unused input methods, print spooler (com.android.printspooler), sample/test apps, OEM OTA only if the vendor never ships updates (risky, prefer keep).
  - Never disable: com.android.systemui, com.android.settings, com.android.providers.*, com.android.packageinstaller / permissioncontroller, the active IME, com.softwinner.* services tied to display/HDMI/keystone/IR (Allwinner ROM-specific; unknown roles = leave enabled).
  - Kill apps the family does not use (WPS Office TV, AirScreen when not casting) because each resident app costs RAM; disabling AirScreen's auto-start is lower risk than uninstalling.
- With ~420 MB free, the main gains are: lighter launcher, fewer resident services, SmartTube over YouTube TV (one YouTube client, not two).

### Gaps
- No source on the Allwinner AWBMS (com.softwinner.*) internals, its whitelist file/setting, or safe-to-disable softwinner packages.
- No source quantifying animation-scale or background-limit gains on 1 GB devices.

## 3. Netflix / Prime Video quality on an uncertified device (Widevine L3, 480p cap) and fixes

### Takeaway
Netflix requires Widevine L1 for anything above 480p and Netflix certification on top for HD/4K; uncertified boxes with software-only Widevine L3 are capped at SD (~480p). Netflix also officially states that devices not certified by Play Protect cannot use its app. No legal software workaround exists; a certified external stick/box plugged into the projector's HDMI is the only real fix.

### Cited Findings
- Netflix needs at least Widevine L3 to play; above 480p or surround sound requires Widevine L1 — [CNX Software](https://www.cnx-software.com/2015/12/30/why-doesnt-your-android-tv-box-play-full-hd-or-4k-videos-in-netflix/?amp=1&noamp=mobile)
- Widevine L1 alone is not enough: the box must also be approved by Netflix (forum opinion) — [tecnoblog community](https://tecnoblog.net/comunidade/t/quais-sao-as-regras-para-a-netflix-certificar-tv-box/64179?tl=en)
- Software updates can downgrade Widevine (Pixel phones dropped L1 to L3 after updates) — [9to5Google](https://9to5google.com/2021/05/03/pixel-widevine-l3/); [XDA](https://www.xda-developers.com/google-pixel-face-issues-hd-netflix-playback/)
- How to check: DRM Info app shows Widevine security level; Netflix app shows detected level under App Settings > Playback Specification — [9to5Google](https://9to5google.com/2021/05/03/pixel-widevine-l3/)
- Netflix help: a device not certified by Play Protect cannot access the Netflix app; contact the manufacturer (error UI-115 context) — [Netflix help FR](https://help.netflix.com/fr/node/47985)
- French guide: non-certified Android boxes (some Formuler, Homatics) are limited to 1080p on Netflix — note this concerns boxes with L1 but no 4K certification, not this device — [m8d.io, updated 31 Aug 2026](https://m8d.io/fr/meilleur-boitier-android-tv/)
- Certified box route: certified boxes get TF1+, M6+, france.tv from the official store "in two minutes" (example: certified Xiaomi box) — [m8d.io](https://m8d.io/fr/meilleur-boitier-android-tv/)
- Selectra warns that cheap uncertified boxes can ship compromised; Google sued the operators of such a botnet on 17 July 2025, more than 10 million compromised devices, all uncertified; check the model on Google's list of certified devices — [Selectra](https://selectra.info/telecom/actualites/marche/boitier-android-tv-black-friday-play-protect)

### Inferences
- Practical check on the Vizyo: install DRM Info (sideload, e.g. from a trusted mirror) and read "Security Level". On Allwinner AOSP builds without a provisioned keybox, expect L3 (background knowledge, not verified). If L3: Netflix and Prime SD only; the Netflix phone build may also stop working any time Netflix tightens checks.
- Fix that is legal and cheap: an HDMI certified streaming device (Chromecast with Google TV successor "Google TV Streamer", Fire TV Stick, Xiaomi TV Stick/Box S 3rd gen, etc.) powered from the projector's USB if it supplies enough current. Projector native 720p means a 1080p stick is enough; 4K sticks add nothing. Also offloads RAM pressure from the 1 GB projector.
- Prime Video on L3: also SD (background knowledge, not verified this session).
- No legitimate way to "upgrade" Widevine level in software; keybox-injection tricks are not legal/ToS-compliant and are excluded.

### Gaps
- No 2026 official Netflix/Prime statement on exact SD cap numbers for L3 TV devices.
- Not verified whether the Netflix phone build on this device currently plays at all, or at what resolution.

## 4. French TV and catch-up apps on sideloaded AOSP Android TV (france.tv, Arte, TF1+, M6+, Molotov, Pluto TV, FAST channels)

### Takeaway
No official source confirms that TF1+, M6+ or france.tv TV apps work when sideloaded on uncertified boxes; Play Integrity checks can block apps on uncertified/unlocked devices and forums suggest certification is the practical requirement. Molotov (free tier ~34–40 channels incl. France 2/3/4/5, Arte, BFM TV, CNews) and Pluto TV (FAST, free with ads) exist on Android TV. Kodi add-ons offer a fallback for Arte (well maintained) and partly france.tv (stale).

### Cited Findings
- No official store on an uncertified box, so users end up searching install files elsewhere — [m8d.io](https://m8d.io/fr/meilleur-boitier-android-tv/)
- Play Integrity API can be used on Android TV; "meets-device-integrity" requires a locked bootloader and a manufacturer-certified system image, so uncertified/custom Android can fail — [Android Developers blog FR](https://developer.android.com/blog/posts/stronger-threat-detection-simpler-integration-protect-your-growth-with-the-play-integrity-api?hl=fr); [Android Developers Play Integrity improvements](https://developer.android.com/google/play/integrity/improvements?hl=fr)
- Forum: if MyTF1+ is missing from a TV's store, TF1 probably has not certified that TV (hypothesis, not a TF1 statement) — [Electroguide forum](https://www.electroguide.com/?p=251626)
- Old Dealabs threads (2017–2019) list sideloaded French TV APKs for Android TV; anecdotal and outdated; one user reported the M6 app asked for a subscription for live channels on a Mi Box — [Dealabs APK thread](https://www.dealabs.com/discussions/applications-apk-quelques-applications-apk-pour-android-tv-atv-de-tv-francaises-maj-26092018-1090244); [Dealabs M6 Mi Box](https://www.dealabs.com/discussions/regarder-m6-sur-android-tv-mi-box-s-2273132)
- Molotov free tier: about forty channels (April 2026 article) including France 2, 3, 4, 5, Arte, BFM TV, CNews; another July 2026 table says 34 channels; paid tiers (e.g. Molotov Extra) 100–150+ channels around 6.99 €/month; app v8.2.0 updated 16/07/2026 — [search summary of justgeek / gtlf / jechange / presse-citron](https://www.justgeek.fr/comment-regarder-la-tv-en-direct-gratuitement-88494/); [gtlf.fr 2026](https://gtlf.fr/streaming-gratuit-legal-france-2026/); [JeChange Molotov](https://www.jechange.fr/telecom/tv/molotov)
- Pluto TV: free, ad-funded FAST with live thematic channels plus free VOD; channel counts conflict (100+ vs 60+). "Free TV" app cited with 170 FAST channels incl. 16 TNT channels — [Korben 2026](https://korben.info/sites-streaming-gratuit-legal.html); [lebigdata Android TV](https://www.lebigdata.fr/les-meilleures-apps-pour-regarder-la-tv-sur-android-tv); conflicting figures noted in [JournalDuGeek](https://www.journaldugeek.com/dossier/10-sites-de-streaming-gratuits-et-legaux-pour-profiter-de-films-et-series/)
- Kodi add-on Arte +7 (plugin.video.arteplussept): v1.4.4 dated 27 Nov 2025 on the official Kodi mirror (also in Kodi 22 "Piers" repo); browse/watch Arte replays, live stream, search — [Kodi mirror](https://mirrors.mit.edu/kodi/addons/piers/plugin.video.arteplussept); [GitHub](https://github.com/thomas-ernest/plugin.video.arteplussept)
- Kodi add-on france.tv (plugin.video.francetv) v2.0.2, folder dated 28 Apr 2024, no 2025 update found — [Kodi mirror](https://mirrors.mit.edu/kodi/addons/matrix/plugin.video.francetv)
- Catch-Up TV & More (multi-channel French replay add-on) last pushed 4 Apr 2024, possibly stale — [ecosyste.ms](https://awesome.ecosyste.ms/projects/github.com%2FCatch-up-TV-and-More%2Fplugin.video.catchuptvandmore)
- Strong blog on French DTT 2025 and streaming apps on Android TV boxes — [Strong EU](https://www.strong-eu.com/blog/french-dtt-in-2025-new-channels-streaming-apps-smarter-viewing-with-android-tv-boxes)

### Inferences
- Test order on the Vizyo: Arte TV app and Pluto TV (generally no strict integrity checks; background knowledge) then france.tv, Molotov, TF1+, M6+. Expect TF1+/M6+ (DRM + integrity) to be the most likely to fail or be SD-only.
- Source APKs only from reputable mirrors (APKMirror verifies signatures) and only official app builds; Aurora Store (anonymous Play client) is an alternative but some apps check Play licensing (background knowledge).
- Molotov free tier is ad-supported and requires an account; ideal legal TNT live option if it runs.
- Fallback in Kodi: Arte +7 is current; france.tv add-on may be broken.
- A certified stick (section 3) solves this whole category too: TF1+, M6+, france.tv install from the Play Store.

### Gaps
- No 2026 test report of TF1+, M6+, france.tv or Molotov TV apps on uncertified AOSP Android 11 boxes.
- Samsung TV Plus is Samsung-only; whether Rakuten TV FAST / Free TV / "Plex free live TV" work on AOSP not researched.

## 5. Screen mirroring / casting receivers (AirScreen vs Miracast, Google Cast, DLNA/Kodi UPnP)

### Takeaway
AirScreen remains the all-in-one receiver (AirPlay, Google Cast, Miracast, DLNA) and its Google Cast emulation worked well in reviews even on non-Google devices. Real Google Cast is a closed protocol, so non-certified devices only get emulation. Mirroring latency is typically 180 ms (Miracast) to 400–650 ms (Cast), fine for video, poor for games. Kodi's built-in UPnP renderer is a lighter DLNA alternative.

### Cited Findings
- AirScreen supports Google Cast ("works exactly like a Chromecast"), AirPlay, Miracast and DLNA; reviewer found Google Cast "worked surprisingly well" on Fire TV; Miracast and DLNA not tested by reviewers — [AFTVnews](https://www.aftvnews.com/airscreen-turns-your-fire-tv-into-a-chromecast-with-support-for-google-cast-and-apple-airplay/)
- Cast via AirScreen gave slightly poorer quality than the source in one test — [AFTVnews](https://www.aftvnews.com/?p=28845)
- Google Cast protocol is closed; third-party receivers are reverse-engineered — [AFTVnews explainer](https://www.aftvnews.com/?p=16241)
- Latency (different product, AirServer): Google Cast ~400 ms, Miracast ~180 ms under good network — [AirServer support](https://support.airserver.com/support/solutions/articles/43000512459); Airtame reports Google Cast ~650 ms — [Airtame help](https://help.airtame.com/hc/en-us/articles/5131229897117)
- AirScreen current versions on APKMirror include 2.2.2 (ionitech) — [APKMirror](https://www.apkmirror.com/apk/ionitech/airscreen-airplay-miracast/airscreen-airplay-miracast-2-2-2-release/)

### Inferences
- AWBMS can kill AirScreen's background receiver: the phone then no longer sees the projector until AirScreen is reopened. Whitelist it if possible, or open AirScreen before casting.
- For YouTube, "Link with TV code" in SmartTube / YouTube TV is more reliable than mirroring (phone acts as remote, the TV streams directly, no latency) (background knowledge).
- Kodi: Settings > Services > UPnP/DLNA > "Allow remote control via UPnP" turns Kodi into a DLNA renderer (background knowledge); only works while Kodi runs.
- Miracast from Windows PCs (Win+K) works through AirScreen; Android phone native mirroring (Smart View on Samsung) usually uses Miracast too.

### Gaps
- No 2026 AirScreen reliability report on AOSP Allwinner devices; no AirScreen-specific latency figures; no info on AirScreen ads/premium status in 2026.

## 6. Kodi on low RAM: skins, legal add-ons, Jellyfin

### Takeaway
Stay on Estuary (default skin) and use official-repo add-ons only: Arte +7 (current, Nov 2025), YouTube (anxdpanic/MoojMidge, needs personal API keys, wiki updated April 2026), france.tv (stale 2024). Official Kodi repo now includes "Piers" (Kodi 22) folders.

### Cited Findings
- YouTube add-on (plugin.video.youtube): personal API key wiki last edited 7 Apr 2026; three ways to enter keys: Settings > API, temporary web config page served by the add-on on the Kodi device (simplest per LibreELEC forum; disable after use), or editing `userdata/addon_data/plugin.video.youtube/api_keys.json` with Kodi closed; "Daily Limit Quota Exceeded" FAQ exists — [GitHub wiki](https://github.com/anxdpanic/plugin.video.youtube/wiki/Personal-API-Keys); [Kodi wiki](https://kodi.wiki/view/Add-on:YouTube); [LibreELEC forum](https://forum.libreelec.tv/thread/27001-youtube-and-tubed-errors/?postID=183556)
- Arte +7 v1.4.4 (27 Nov 2025) in official repo, present in Omega, Nexus, Matrix and Piers folders — [Kodi mirror Piers](https://mirrors.mit.edu/kodi/addons/piers/plugin.video.arteplussept); [Omega](https://mirrors.mit.edu/kodi/addons/omega/plugin.video.arteplussept)
- Arte Mediathek (plugin.video.artemediathek) v2.0.1, April 2024 — [Kodi Omega add-on page](https://kodi.tv/addons/omega/plugin.video.artemediathek)
- Kodi wiki recommends installing add-ons via the Kodi interface (official repo) — [Kodi wiki Arte Mediathek](https://kodi.wiki/view/Add-on:Arte_Mediathek)

### Inferences
- With SmartTube installed, the Kodi YouTube add-on is redundant; skip it unless YouTube in Kodi is wanted for a unified UI.
- Low-RAM tuning (background knowledge, not verified): disable Estuary home widgets/"recently added", disable thumbnail extraction and "extract chapter thumbnails", set Settings > Player > "Adjust display refresh rate" off on a 720p projector, use `advancedsettings.xml` `<cache><memorysize>` modestly (e.g. 20–50 MB, not hundreds) on 1 GB devices.
- Legal add-ons worth adding (background knowledge): Jellyfin for Kodi or the standalone Jellyfin Android TV app if the homelab runs a Jellyfin server; PeerTube add-on; Internet Archive (public-domain films) add-ons. Excluded: any third-party "repo" with pirate content.
- Kodi 32-bit armeabi-v7a builds: check that the current Kodi release still ships 32-bit ARM APKs before upgrading (background knowledge says yes for Kodi 21; not verified for 22).

### Gaps
- No source fetched on Kodi 22 "Piers" release status or 32-bit Android support in 2026.
- No source on PeerTube/Internet Archive/Jellyfin add-on status in 2026.

## 7. Remote and controls (phone remotes, ADB remotes, HDMI-CEC, air-mice)

### Takeaway
Most phone remote apps (Google TV app, Libremote, Freebox Remote) depend on Google's "Android TV Remote Service", which certified devices ship; it is likely absent on this AOSP ROM (unverified). Remote Andy claims to need nothing installed on the TV. ADB-based remote apps work but require keeping network ADB on (security trade-off). A Bluetooth/2.4 GHz air-mouse with voice mic is the most robust fix for pointer + typing.

### Cited Findings
- Libremote works with TVs running Google's Android TV Remote Service, included in Google TV and certified Android TV — [AlternativeTo Libremote](https://alternativeto.net/software/libremote-for-android-tv/about/)
- Remote Andy: pair once on same Wi-Fi, installs nothing on the TV — [Google Play](https://play.google.com/store/apps/details?id=remoteandy.si)
- Freebox Remote (free, unofficial) supports Android TV Remote protocol v2 and a home-screen widget — [XDA](https://www.xda-developers.com/freebox-remote-universal-android-tv-remote/)
- atvremote (open source) implements protocol v1 (old Android TV Remote Control app) and v2 (Google TV app) — [GitHub drosoCode/atvremote](https://github.com/drosoCode/atvremote)
- Android TV Remote Service APK exists as a standalone download (Softpedia, netzwelt) — [Softpedia](https://mobile.softpedia.com/apk/android-tv-remote-service/); [netzwelt](https://www.netzwelt.de/download/26308-android-tv-remote-service.html)
- Some iPhone remote apps need VPN off to work — [ZEUS App Store](https://apps.apple.com/app/id6737511126)

### Inferences
- Check presence: `adb shell pm list packages | grep -i remote` (look for com.google.android.tv.remote.service). Sideloading the service onto AOSP may fail without Google Play Services (background knowledge, unverified).
- HDMI-CEC: the projector is the display; CEC matters only if a stick is plugged in (lets the stick's remote control projector power/volume if the projector supports CEC). Check Settings > HDMI CEC on the Vizyo.
- Air-mouse with voice: voice search on Android TV normally goes through Google Assistant/Google app, absent here; the mic then only works for apps that use their own speech (SmartTube uses Google speech services; may not work) or for VizyoHub if it listens to the remote's mic. Gyro pointer works anywhere (HID mouse) and replaces the pointer-mouse accessibility app. (background knowledge)
- VizyoHub itself could expose a phone web remote (keyevents via `input keyevent` from a local service) — design idea, not researched.

### Gaps
- No 2026 source confirming which phone remote apps work on AOSP ADT-3 builds without Google services.

## 8. Maintenance and security (ADB exposure, app updates, backups, sideload policy, eco settings)

### Takeaway
Keep network ADB off except during maintenance; uncertified boxes are a known botnet target (10M+ devices, Google lawsuit July 2025). Obtainium (F-Droid) can track GitHub/GitLab/Codeberg/F-Droid releases for open-source apps (SmartTube, FLauncher, Kodi via website) but its TV UX is unconfirmed. Google's developer-verification plan (announced Aug/Nov 2025) may restrict unverified sideloading on certified Android; this ROM, being uncertified, is unlikely to receive that change.

### Cited Findings
- Uncertified Android TV boxes: Google lawsuit 17 July 2025 against a botnet operator, >10 million compromised devices, all uncertified — [Selectra](https://selectra.info/telecom/actualites/marche/boitier-android-tv-black-friday-play-protect)
- Obtainium: free, open-source updater for non-Play apps; tracks GitHub, GitLab, Forgejo/Codeberg, F-Droid; checks in the background; available on F-Droid (dev.imranr.obtainium.fdroid) — [Android Authority](https://androidauthority.com/obtainium-how-to-add-update-android-apps-3677522); [F-Droid](https://f-droid.org/en/packages/dev.imranr.obtainium.fdroid/)
- No source confirms an Android TV-optimised Obtainium build — [search result set](https://www.webpronews.com/obtainium-turns-sideloading-into-a-manageable-habit-for-android-power-users/)
- Google developer verification: developers must register apps before users can install them; policy "may remove the ability to sideload unverified apps"; Google announced an advanced-user flow for unverified installs; article (21 Nov 2025) links Google blog posts of Aug and Nov 2025; no enforcement date given; TV not specifically addressed — [BGR](https://bgr.com/2028233/android-tv-apps-install-before-google-removes-sideloading)
- SmartTube is not on the Play Store because it violates YouTube's Terms of Service — [BGR](https://bgr.com/2028233/android-tv-apps-install-before-google-removes-sideloading)
- Android TV updates can break sideloaded apps without warning — [XDA](https://xda-developers.com/how-to-sideload-apps-android-tv/)
- Play Protect on Android TV (Google help) — [Google support](https://support.google.com/androidtv/answer/12188351?hl=fr)

### Inferences
- ADB hygiene (background knowledge): turn off "Network debugging"/"ADB debugging" in Developer options after maintenance, or `adb shell settings put global adb_enabled 0` (this disconnects you; re-enable from the remote). Never port-forward 5555 on the router; if keeping it on, isolate the projector on a guest/IoT VLAN. VizyoHub install flow depends on ADB, so a "maintenance window" practice fits.
- Legality: SmartTube is legal to use for an individual in France in the sense that no law targets it, but it breaches YouTube ToS (account risk is low when not logged in). Aurora Store use is a gray area under Google Play ToS (anonymous accounts). Sideloading official APKs from APKMirror is legal.
- Updates: SmartTube has its own built-in updater (background knowledge); Kodi updates manually from kodi.tv; Obtainium for GitHub-hosted apps (FLauncher, SmartTube); Aurora Store for Play-only apps (Netflix, Prime, Molotov, Pluto) — Aurora installs need the "install unknown apps" permission and may trigger Play licensing checks.
- Backups: keep a text file of `pm list packages -d` (disabled), `settings get secure enabled_accessibility_services`, Home component, launcher export (Projectivy has backup/restore of settings — background knowledge), and Kodi `userdata` folder copied over ADB (`adb pull /sdcard/Android/data/org.xbmc.kodi/files/.kodi/userdata`).
- Projector eco: no burn-in on LCD/DLP projectors, but lamp/LED life and fan noise matter: set screensaver/sleep timer (Settings > Display > Daydream, `settings put secure sleep_timeout`/`screen_off_timeout`), use the projector's "eco"/brightness mode for evening viewing. Dust filter cleaning (hardware).
- Parental: launcher-level hiding (Projectivy), SmartTube has no strong parental controls; YouTube Kids TV app is Play-only and needs Google services (likely unusable). Pluto TV/Arte have "kids" sections.

### Gaps
- No info on whether Google's developer verification will reach Android TV/AOSP builds; no 2026 enforcement date found in sources consulted.
- Obtainium usability with a D-pad not confirmed.
- No source on Metronic firmware update policy for the Vizyo.
