# Homelab services for a family whose main screen is an Android projector (late 2026)

Scope reminder: Metronic Vizyo projector (AOSP Android 11, not Google-certified, 32-bit, 932 MB RAM, 720p, Wi-Fi). Windows 11 PC on LAN runs Ollama (qwen3.5:4b). Custom voice assistant: phone app -> server on projector -> local LLM. Student budget. Legal content only. No music services.

Research done 2026-12-04. About 18 tool calls. Items marked "(unverified)" or placed in Inferences come from general knowledge or reasoning, not from a fetched source.

## 1. Media servers: Jellyfin vs Plex vs Emby vs Kodi-only; clients on 32-bit Android 11; transcoding; legal sources

### Takeaway
Jellyfin is the best fit: free, no account, and its official Android TV client still ships 32-bit (armeabi-v7a) builds with a minimum of Android 6, so it runs on the Vizyo today. Plex now puts remote streaming behind a paywall, and Kodi 22 is still beta; Kodi 21.x armv7 is the safe "Kodi-only" fallback.

### Cited Findings
- Jellyfin for Android TV 0.20 was released on 10 November 2026. Minimum Android raised to Android 6; 0.19.x is the last series for Android 5/5.1. The team warns that "Android 7 or newer" is planned for an upcoming release. — [Jellyfin blog, Android TV v0.20.0](https://jellyfin.org/posts/androidtv-v0.20.0)
- Jellyfin Android TV 0.20 features: redesigned settings, more accurate playback-capability detection with manual overrides (HDR, audio passthrough, H.264/H.265 level limits), TrickPlay thumbnails no longer experimental, libass subtitle rendering, option to always burn in subtitles when transcoding, optional Android TV home-screen recommendations, remote-based photo navigation and adjustable slideshow speed. External players supported with special handling for VLC, MPV, MX Player, Vimu. — [Jellyfin blog](https://jellyfin.org/posts/androidtv-v0.20.0)
- IzzyOnDroid lists Jellyfin Android TV 0.20.0 with MinVer 6.0 and ABIs including armeabi-v7a; F-Droid main repo still listed 0.19.9 (arm64-v8a, armeabi-v7a, x86, x86_64; Android 5.0+). Sideloading via F-Droid works on non-Google-certified AOSP devices. — [IzzyOnDroid](https://apt.izzysoft.de/ftp/repo/fdroid/index/apk/org.jellyfin.androidtv?repo=main); [F-Droid](https://f-droid.org/en/packages/org.jellyfin.androidtv); [GitHub jellyfin-androidtv](https://github.com/jellyfin/jellyfin-androidtv)
- Plex: since 29 April 2025, remote streaming of personal media requires a Plex Pass or a "Remote Watch Pass" (server owner with Plex Pass can share remote access for free). Plex Pass went from $4.99 to $6.99/month and $39.99 to $69.99/year; lifetime from $119.99 to $249.99. The one-time mobile unlock fee was removed. — [Plex blog, Important 2025 Plex updates](https://plex.tv/blog/important-2025-plex-updates/); [Android Authority](https://www.androidauthority.com/plex-price-hike-3536765/)
- Plex Remote Watch Pass rises 50% from 1 June 2026: $1.99 to $2.99/month, $19.99 to $29.99/year (reported by press, not confirmed on plex.tv in my search). — [Android Authority](https://www.androidauthority.com/plex-remote-watch-pass-price-increase-3663060/)
- Kodi 22 "Piers": Alpha 1 changelog states minimum Android is now 7.0; armv7 (32-bit) and arm64 APKs are still published; Beta 1 released 28 June 2026; Kodi 21.3 "Omega" is described as the safer choice, stable 22 not confirmed. — [androidpctv Kodi v22 Alpha1](https://androidpctv.com/kodi-v22-piers-alpha1/); [androidpctv Beta 2](https://androidpctv.com/kodi-22-piers-beta2/); [MIT Kodi mirror armv7 snapshots](https://mirrors.mit.edu/kodi/snapshots/android/arm)
- Kodi Piers add-on repository still carries android-armv7 builds (e.g. screensaver, PVR add-ons). — [MIT mirror, Piers armv7 add-ons](https://mirrors.mit.edu/kodi/addons/piers/screensaver.pyro+android-armv7)

### Inferences
- Projector (Android 11) is above every minimum found: Jellyfin AndroidTV (Android 6, future Android 7), Kodi 22 (Android 7). The real constraint is 932 MB RAM and a weak 32-bit SoC, not the Android version.
- Transcoding for 720p: best plan is to avoid transcoding. Store or convert files as H.264 (AVC) 720p/1080p with AAC stereo audio and SRT subtitles; the projector can direct-play these. Burned-in ASS subtitles or HEVC/10-bit files may force server transcoding. A recent Intel CPU (N100 Quick Sync) or the existing PC GPU can transcode one 720p stream easily (unverified, general knowledge).
- Emby: not researched in this pass; it is a paid-tier (Emby Premiere) closed-source fork ancestor of Jellyfin. Low priority for a free-software student budget.
- Plex for this family: local-only use is still free, but the Plex account requirement and paywalled remote streaming make Jellyfin the cleaner choice. Plex's Android TV client minimum Android version and 32-bit support were not checked.
- Projector presentation: Jellyfin Android TV app on the projector (D-pad UI). Phones use the Jellyfin mobile app or browser. The user's voice assistant can call the Jellyfin REST API (search item, start playback on a session, seek, pause) the same way it drives YouTube today. This is a strong integration hook (Jellyfin "remote control" sessions API, unverified detail).
- Legal content ideas: own family videos, ripped DVDs the family owns (private copy; French law on bypassing DRM is a grey zone, not researched), public-domain films (Internet Archive, unverified), Arte/France TV downloads only where the service allows offline/download (not verified).

### Gaps
- No source found on Jellyfin Android TV RAM usage on sub-1 GB devices; test on the Vizyo itself.
- Plex Android TV client minimum Android / 32-bit status in 2026 not checked.
- Emby 2026 pricing and Android client status not researched.
- No source checked on legality of ripping DVDs in France (CSS circumvention) or on Arte/France TV download terms; the report writer should flag this as "verify".
- Hardware transcoding benchmarks (N100 Quick Sync streams) not fetched.

## 2. Family photos: Immich and showing photos/memories on the projector

### Takeaway
Immich (now v3.x) is a mature self-hosted Google Photos with memories, a new memories page (v3.2) and birthday memories (v3.3). There is no official Immich Android TV app; the realistic projector routes are Immich Kiosk (browser slideshow URL), an unofficial Immich screensaver app for Android TV, or Jellyfin/Kodi photo libraries.

### Cited Findings
- Immich official requirements: minimum 6 GB RAM and 2 CPU cores; 8 GB and 4 cores recommended; 4 GB systems can run with machine learning disabled. The ML container on amd64 needs x86-64-v2 (docs say "since v3"; a third-party guide says v2.6 — sources conflict). — [Immich docs, requirements](https://docs.immich.app/installation/requirements); [ZimaSpace guide](https://shop.zimaspace.com/pages/immich-hardware-requirements)
- Third-party guide suggests running the ML container on another machine on the network if the server is small (Immich supports a remote ML URL). — [ZimaSpace guide](https://shop.zimaspace.com/pages/immich-hardware-requirements)
- Release timeline: v2.5.0 (27 Jan 2026) web slideshow loop option; v2.6.0 (19 Mar 2026) cast videos loop automatically; v3.0.0 (1 Jul 2026) slideshow on mobile; v3.2.0 (Sep 2026) memories page with favourite memories that never get deleted; v3.3.0 (Oct 2026) birthday memories; v3.4.0 (10 Nov 2026) JPEG XL support, tags on mobile. — [Immich v2.5.0](https://immich.app/blog/v2.5.0-release); [v2.6.0](https://immich.app/blog/v2.6.0-release); [v3.0.0](https://immich.app/blog/v3.0.0-release); [v3.2.0](https://immich.app/blog/v3.2.0-release); [v3.3.0](https://immich.app/blog/v3.3.0-release); [Releasebot](https://releasebot.io/updates/immich)
- No official Android TV client: a feature request discussion exists for a dedicated TV app. — [Immich discussion #13748](https://github.com/immich-app/immich/discussions/13748)
- Immich Kiosk: "Highly configurable slideshows for displaying Immich assets on browsers and devices", not affiliated with Immich, ships Dockerfile and docker-compose; docs at docs.immichkiosk.app. — [GitHub immich-kiosk](https://github.com/damongolding/immich-kiosk)
- "immich-slideshow-old-devices" project exists for older devices. — [GitHub damarte/immich-slideshow-old-devices](https://github.com/damarte/immich-slideshow-old-devices)
- Notebookcheck describes an unofficial Immich Android TV app that installs a native Immich screensaver and triggers whatever app is open; also lists Carousel as a general Android TV screensaver. — [Notebookcheck, 3 free ways to turn Android TV into a photo frame](https://www.notebookcheck.net/3-free-ways-to-turn-your-Android-TV-or-tablet-into-a-digital-photo-frame-without-Google-Photos.1083592.0.html); [Carousel screensaver](https://carousel-screensaver.web.app/)
- Jellyfin Android TV 0.20 can browse photos with remote navigation and adjustable slideshow speed. — [Jellyfin blog](https://jellyfin.org/posts/androidtv-v0.20.0)
- Apple TV clients exist (ImmichTV, Immich Viewer) but not relevant to Android. — [ImmichTV App Store](https://apps.apple.com/app/id6743646520)

### Inferences
- Immich needs 6-8 GB RAM, so it cannot live on the projector and is a poor fit for a 2-4 GB Pi. Host it on the Windows PC or an N100 box; point ML at the Windows PC if the box is small.
- Google Cast from Immich likely will not work on the Vizyo: AOSP and not Google-certified usually means no Chromecast receiver (unverified; test).
- Best "ambient mode": Immich Kiosk URL opened full screen in a lightweight browser or WebView on the projector, launched by the voice assistant ("montre les souvenirs"). The user's own Android server app could host a WebView pointed at the Kiosk URL. Browser performance on 932 MB RAM is a risk; the old-devices slideshow project is a fallback.
- Memories on the projector: Kiosk can likely filter by album/memories (not verified on docs). An Immich shared album "Projecteur" curated by parents is a simple, privacy-safe source.

### Gaps
- Immich Kiosk feature list (memories mode, clock, weather, Home Assistant iframe) not verified; docs.immichkiosk.app not fetched.
- Name and APK source of the unofficial Immich Android TV screensaver app not identified; minimum Android/32-bit unknown.
- Whether the Vizyo can act as a Cast receiver not verified.
- Alternatives (PhotoPrism, Ente self-hosted) not researched.

## 3. Home Assistant: what it adds, and its local Assist voice pipeline

### Takeaway
Home Assistant (HA) adds scenes ("mode cinéma"), smart plug control of projector power, presence and notifications, plus a mature fully local voice stack (Speech-to-Phrase or Whisper for STT, Piper for TTS, wake words, satellites) that supports French. It can complement the custom assistant (HA as the home-automation backend and voice satellite layer) rather than replace the projector-specific control the user already built.

### Cited Findings
- Fully local voice: install Speech-to-Phrase or Whisper for speech-to-text and Piper for text-to-speech, then select them in the voice assistant settings. — [HA docs, Set up a fully local voice assistant](https://www.home-assistant.io/voice_control/voice_remote_local_assistant/)
- Speech-to-Phrase launched (Voice chapter 9, Feb 2025) with English, French, German, Dutch, Spanish, Italian; it supports only a subset of Assist commands and trades flexibility for speed. — [HA blog, Voice chapter 9](https://www.home-assistant.io/blog/2025/02/13/voice-chapter-9-speech-to-phrase/); [GitHub OHF-Voice/speech-to-phrase](https://github.com/OHF-Voice/speech-to-phrase)
- Voice chapter 11 (HA 2025.10): each satellite can use up to 2 wake words, each with its own pipeline (e.g. a French pipeline on one wake word); Whisper is "more powerful" with sizes of varying hardware needs; Assist is designed to run fast and offline on hardware such as a Raspberry Pi 4; local LLMs through Ollama are possible but need "pricey hardware and energy"; streaming TTS cut response start from over 5 s to about 0.5 s; Assist supports relative and absolute TV volume ("set TV volume to 50%"); "Ask Question" action announces a message on a satellite and matches the reply. — [HA blog, Voice chapter 11](https://www.home-assistant.io/blog/2025/10/22/voice-chapter-11)
- Home Assistant Voice Preview Edition (ESP32-S3-based satellite) MSRP $59/€59; Domadoo (France) lists €59 incl. tax; other retailers listed up to ~€97-109. Requires a Home Assistant server. — [HA blog, Voice PE launch](https://home-assistant.io/blog/2024/12/19/voice-preview-edition-the-era-of-open-voice); [Domadoo](https://www.domadoo.fr/en/smart-home-hub/7558-nabu-casa-home-assistant-voice-preview-edition-0860011789727.html)
- Community thread on self-hosted Whisper performance in French exists; results for French were not well documented. — [HA community, Whisper performances for French](https://community.home-assistant.io/t/whisper-performances-in-self-hosted-for-french/568755)
- HA on Windows: officially supported via Home Assistant OS in a VM on VirtualBox, VMware Workstation or Hyper-V; minimum 2 GB RAM and 2 vCPUs. The page does not mention WSL or Docker. — [HA docs, Windows installation](https://www.home-assistant.io/installation/windows)
- Local AI voice stacks wiring Whisper + Piper + Ollama together are documented by the community in 2026. — [DEV Community, Local AI voice assistant stack 2026](https://dev.to/kunal_d6a8fea2309e1571ee7/local-ai-voice-assistant-stack-2026-whisper-piper-ollama-wired-together-572l)

### Inferences
- Integration plan that keeps the user's work: expose the projector server's commands to HA (REST commands or a small custom integration / MQTT), so HA scenes and Assist can call "volume", "play YouTube", "sleep timer". Conversely, the custom assistant can call HA's REST/WebSocket API for lights and plugs. HA's Ollama integration can point at the existing Windows Ollama (qwen3.5:4b) as the conversation agent (feature exists in HA, details not fetched).
- "Mode cinéma" scene: smart plug turns projector on (only if the projector boots on power restore — test), lights dim via Zigbee/Wi-Fi bulbs, Jellyfin starts. A Zigbee USB dongle (~20-35 €, unverified) plus cheap Zigbee plugs is the usual local path.
- Notifications on screen: HA can push to the projector via the user's own server app (HTTP endpoint that shows a toast/overlay), since the Vizyo likely cannot use "Notifications for Android TV" from the Play Store (no Play Store; unverified).
- Dashboard on projector: HA web dashboard in a WebView is possible, but 932 MB RAM may struggle; phones are a better HA dashboard surface.
- Voice: Speech-to-Phrase in French is cheap enough for a Pi; Whisper in French needs a medium/large model for good accuracy and is better run on the Windows PC GPU (inference; French accuracy of small Whisper models is a known weak point).
- Voice PE at €59 gives a far-field mic + wake word in the living room, solving the "phone must be in hand" limitation of the current assistant.

### Gaps
- Exact French Piper voice names/quality not verified in this pass.
- microWakeWord custom French wake words: not verified.
- Whether HA's Docker (Container) install on Windows Docker Desktop is supported and what it lacks (apps/add-ons) not confirmed from docs.
- Projector power-on-after-power-loss behaviour unknown; needs a physical test.

## 4. Network services: Pi-hole / AdGuard Home, Tailscale/WireGuard, Uptime Kuma, dashboards

### Takeaway
A DNS filter (Pi-hole or AdGuard Home) is cheap and useful for family filtering and generic ad/tracker blocking, but it cannot block YouTube ads, because those come from the same domains as the videos. Tailscale's free Personal plan (6 users, unlimited devices, non-commercial) is enough for family remote access to Jellyfin/Immich/HA.

### Cited Findings
- DNS filters only see domain names and can block or allow a domain, nothing in between; YouTube ads and videos share hostnames, so blocking ads would break playback. — [Pi-hole discourse, YouTube ads getting through](https://discourse.pi-hole.net/t/youtube-ads-getting-through-pihole-any-advances-in-100-blocking-without-also-blocking-youtube-videos/60951); [Pi-hole discourse, So YouTube ads can't really be blocked](https://discourse.pi-hole.net/t/so-youtube-ads-cant-really-be-blocked-properly-with-pi-hole/34986)
- AdGuard Home has the same limitation; the issue reporter recommends uBlock Origin for remaining ads; Pi-hole and AdGuard Home generally use the same block lists. — [AdGuard Home issue #6943](https://www.github.com/AdguardTeam/AdGuardHome/issues/6943); [GL.iNet forum](https://forum.gl-inet.com/t/block-youtube-ads/17531)
- Browser blockers like uBlock Origin can block YouTube ads only in a browser with the extension; smart TV apps are not covered. — [Pi-hole discourse](https://discourse.pi-hole.net/t/so-youtube-ads-cant-really-be-blocked-properly-with-pi-hole/34986)
- Tailscale Personal plan (pricing v4, April 2026): free, up to 6 users per tailnet, unlimited user devices on every plan, non-commercial use only; pricing page lists up to 3 ACL groups and 50 tagged resources. — [Tailscale blog, pricing v4](https://tailscale.com/blog/pricing-v4); [Tailscale pricing FAQ](https://tailscale.com/kb/1251/pricing-faq); [Tailscale pricing](https://tailscale.com/pricing/)

### Inferences
- What DNS filtering can do for the family: block ad/tracker domains in apps and browsers, block adult/gambling categories (AdGuard Home has built-in parental control and safe-search enforcement; Pi-hole uses lists), per-device rules. It cannot block YouTube ads, in-app ads served from first-party domains, or content inside allowed sites; DNS-over-HTTPS in apps can bypass it.
- The projector's YouTube path: ad-free playback would need an alternative client (e.g. SmartTube, unverified compatibility with 32-bit Android 11) rather than DNS blocking. Note this as a separate decision with its own ToS considerations.
- AdGuard Home is a single binary (runs on Windows, Pi, N100); Pi-hole v6 runs on Linux/Docker. Both need near-zero resources (a Pi Zero 2 W class device is enough; unverified).
- Tailscale on the projector: the Tailscale Android app needs Google Play or F-Droid and Android VPN API; it is not needed on the projector, only on the server and family phones. WireGuard directly needs a public IP/port forward; French ISP boxes (Freebox, Livebox) often allow it but CGNAT on some 4G/5G boxes would block it (unverified).
- Uptime Kuma (status checks + notifications) and Homepage/Homarr (dashboard of all services) are lightweight Docker containers; useful once there are 4+ services. Not researched in this pass.

### Gaps
- Uptime Kuma, Homepage, Homarr 2026 versions and resource use not researched.
- Pi-hole v6 / AdGuard Home 2026 release status not checked.
- No source checked on SmartTube or other YouTube clients for 32-bit Android 11.

## 5. Backup and storage: NAS vs USB disk on a mini PC, 3-2-1 for family photos

### Takeaway
No sources were fetched for this question in this pass. The guidance below is general practice and must be treated as unverified.

### Cited Findings
- Immich's ML can be offloaded and the server needs 6-8 GB RAM, which shapes where photo storage lives (server with attached disk). — [Immich docs, requirements](https://docs.immich.app/installation/requirements)
- SSD (NAND) prices rose 55-60% quarter-on-quarter in Q1 2026, per one analysis, which raises storage costs. — [StarryHope, DRAM price spike reshaping home lab](https://www.starryhope.com/minipcs/dram-price-spike-mini-pc-raspberry-pi-2026/)

### Inferences
- For a student family: a single USB 3 HDD on the N100 box or the Windows PC holds the media and photo library (copy 1 + 2 = live data + nightly local backup to a second USB disk), plus one off-site copy (an encrypted cloud bucket, or a disk at a grandparent's house, synced via Tailscale). That meets 3-2-1 without a NAS.
- A dedicated NAS (Synology/TrueNAS box) is overkill at this stage; RAID is not backup.
- Immich needs the database dump backed up as well as the photo folder (Immich docs cover this; not fetched).
- Tools to name in the report (unverified versions): restic or Borg/Borgmatic, Kopia, Duplicati, rclone.

### Gaps
- No euro prices fetched for HDDs, cloud storage (e.g. Backblaze B2, Hetzner Storage Box), or NAS units.
- Immich backup documentation not fetched.

## 6. Hosting choice: existing Windows PC vs Raspberry Pi 5 vs N100 mini PC

### Takeaway
The RAM shortage of 2026 has erased the Pi's price advantage: a Pi 5 8 GB is about $180 and 16 GB $385, while N100 mini PCs with 16 GB sell around $240-270. An N100 box (6-12 W idle) is the best always-on host for Jellyfin + Immich + HA + AdGuard; the Windows PC should stay the "on-demand" AI box (Ollama, Whisper), not the 24/7 server.

### Cited Findings
- Raspberry Pi price rises: Feb 2026 (Pi 5 8 GB $125, 16 GB $205); Oct 2026 Pi 5 2 GB to $77.50, Phoronix reporting 4 GB $110, 8 GB $180, 16 GB $305; Nov 2026 Pi 5 16 GB to $385. Raspberry Pi calls hikes temporary but memory makers expect tight supply until 2028-2030. One Tom's Hardware table conflicts ($220 for 16 GB in Oct 2026). — [Raspberry Pi news](https://raspberrypi.com/news/more-memory-driven-price-rises); [Phoronix 2 GB $77.50](https://www.phoronix.com/news/Raspberry-Pi-5-2GB-Price-77.50); [Phoronix 16 GB $385](https://phoronix.com/news/Raspberry-Pi-5-16GB-385); [TechRadar](https://www.techradar.com/pro/raspberry-pi-5-price-hike-means-the-16gb-model-now-costs-three-times-what-it-did-at-launch-and-of-course-the-global-ram-shortage-is-to-blame); [Tom's Hardware](https://www.tomshardware.com/raspberry-pi/component-shortages-drive-raspberry-pi-prices-up-by-up-to-23-percent-escalating-lpddr4-lpddr5-costs-trigger-the-third-price-hike-of-the-year)
- N100 16 GB/512 GB mini PC: $159 in March 2025, $246.99 in January 2026; April 2026 estimate $240-270; N150 16 GB/512 GB listings in Nov 2026 ranged $280.79-$549.99; an N100 8 GB/256 GB model at $199.99. — [StarryHope, DRAM price spike](https://www.starryhope.com/minipcs/dram-price-spike-mini-pc-raspberry-pi-2026/); [Jeff Geerling, Raspberry Pi is cheaper than a Mini PC again](https://www.jeffgeerling.com/blog/2026/raspberry-pi-cheaper-than-mini-pc/); [Tom's Hardware, Pi and mini PC prices hit parity](https://www.tomshardware.com/raspberry-pi/raspberry-pi-and-mini-pc-home-lab-prices-hit-parity-as-dram-costs-skyrocket-price-hikes-force-hobbyists-to-weigh-up-performance-versus-power-consumption)
- N100 idle power: actively cooled systems about 6-12 W idle; ServeTheHome measured 10.5-12 W idle on a fanless N100/N200 appliance and noted some 1-litre business PCs idle under 8 W (e.g. HP Elite Mini 600 G9). — [StarryHope N100 comparison](https://www.starryhope.com/minipcs/processor/intel-processor-n100/); [ServeTheHome](https://servethehome.com/fanless-intel-n100-firewall-and-virtualization-appliance-review/4)
- Jeff Geerling: the idle difference between N100 and Pi 5 is "maybe $10-20/year" of electricity. — [Jeff Geerling, Is an Intel N100 a better value than a Raspberry Pi?](https://jeffgeerling.com/blog/2025/intel-n100-better-value-raspberry-pi)
- Raspberry Pi 5 idle: 1.8 W (official PSU, early test); 2 GB D0 board 2.4 W vs 4/8 GB C1 boards 3.3/3.2 W; shutdown draw ~1.2 W by default, ~0.01 W with POWER_OFF_ON_HALT=1. — [Jeff Geerling, 2 GB Pi 5 30% idle savings](https://www.jeffgeerling.com/blog/2024/new-2gb-pi-5-has-33-smaller-die-30-idle-power-savings/); [Jeff Geerling, reducing Pi 5 power 140x](https://www.jeffgeerling.com/blog/2023/reducing-raspberry-pi-5s-power-consumption-140x/)
- Home Assistant on Windows runs as HA OS in a Hyper-V/VirtualBox/VMware VM (2 GB RAM, 2 vCPU minimum). — [HA docs, Windows](https://www.home-assistant.io/installation/windows)

### Inferences
- Running cost estimate (assumption: about 0.20 €/kWh in France, not sourced): N100 at 10 W 24/7 = 87.6 kWh/year ≈ 17-18 €/year; Pi 5 at 3 W ≈ 26 kWh ≈ 5 €/year; a desktop PC idling at 50-80 W 24/7 (unverified typical figure) ≈ 440-700 kWh ≈ 90-140 €/year. The Windows PC as a 24/7 server costs more per year than an N100 box costs to run, and adds Windows Update reboots and sleep issues.
- Pi 5 4 GB (~$110) cannot run Immich with ML comfortably (6 GB minimum) and has no hardware video encoder for Jellyfin transcoding (unverified for Pi 5; Pi 5 dropped the H.264 hardware encoder). N100 has Quick Sync. So for this family stack, N100 16 GB > Pi 5.
- Used 1-litre business mini PCs (HP Elite Mini/ProDesk Mini, Lenovo Tiny, Dell Micro with 8th-10th gen i5) are a common cheaper alternative on Leboncoin/back-market in France (price not sourced); idle often under 10 W per ServeTheHome's remark.
- Suggested split: N100 or used Tiny PC (Debian/Ubuntu + Docker, or Proxmox) runs AdGuard Home, Jellyfin, Immich (ML remote to the Windows PC GPU when on), HA (VM or container), Tailscale, Uptime Kuma, Homepage. Windows PC keeps Ollama, Whisper, image generation, started on demand (Wake-on-LAN from HA or the voice assistant).

### Gaps
- No euro prices found for N100 or Pi 5 in late 2026; only USD. European retailer prices must be checked.
- French electricity tariff for late 2026 not sourced.
- Used 1-litre PC prices in France not sourced.

## 7. Local AI extras for the family

### Takeaway
Only lightly researched in this pass. The existing Ollama PC can serve as the conversation agent for Home Assistant Assist and the custom assistant; local LLM use needs "pricey hardware and energy" per HA, so keep it on the on-demand PC.

### Cited Findings
- HA supports local LLMs through systems like Ollama as a conversation agent, with the caveat of pricey hardware and energy. — [HA blog, Voice chapter 11](https://www.home-assistant.io/blog/2025/10/22/voice-chapter-11)
- Community guides wire Whisper (STT), Piper (TTS) and Ollama into a local voice stack in 2026. — [DEV Community 2026 stack](https://dev.to/kunal_d6a8fea2309e1571ee7/local-ai-voice-assistant-stack-2026-whisper-piper-ollama-wired-together-572l)
- Mini PCs for local LLMs are also hit by the 2026 DRAM crisis. — [StarryHope, best mini PCs for local LLMs 2026](https://www.starryhope.com/ai/best-mini-pcs-local-llms-2026/)
- Jellyfin Android TV 0.20 renders ASS/SSA and SRT subtitles (libass) and can burn subtitles in when transcoding, so generated subtitle files can be shown on the projector. — [Jellyfin blog](https://jellyfin.org/posts/androidtv-v0.20.0)

### Inferences
- Subtitles for films: run Whisper (faster-whisper / whisper.cpp, or a Jellyfin subtitle-generation plugin if one exists — unverified) on the Windows PC GPU to create French .srt files next to the video files; Jellyfin picks them up. Useful for family videos and foreign public-domain films. Translation of subtitles can use the local LLM.
- Family "ask anything in French": Open WebUI in front of Ollama gives a ChatGPT-like web page for phones (not researched; well known). Recipes: Mealie or Tandoor (self-hosted recipe managers, not researched) could be read out on the projector.
- Documents: Paperless-ngx for scanned family paperwork (not researched).
- Image generation (ComfyUI / Stable Diffusion) only on the PC GPU; not relevant for the projector except as a fun kids' feature.
- A 4B model is weak for open questions in French; HA intents + Speech-to-Phrase for fixed commands, LLM only as fallback, is the robust design.

### Gaps
- Jellyfin Whisper subtitle plugins, Bazarr alternatives (Bazarr itself is fine with legal content), Open WebUI, Mealie, Paperless-ngx not researched in this pass.
- Windows PC GPU model unknown, so Whisper/image-generation speed cannot be estimated.
- No source on qwen3.5:4b French quality.
