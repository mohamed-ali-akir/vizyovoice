# "Wow" and quality-of-life features for a home projector + home-made French voice assistant (VizyoVoice), late 2026

Setup recap used for feasibility judgements: Metronic Vizyo projector (AOSP Android 11, not Google-certified, 32-bit, 932 MB RAM, 720p, Wi-Fi), VizyoVoice = phone app (French STT) -> Ktor server on the projector -> Ollama qwen3.5:4b on a Windows PC, offline French rules fallback. Household avoids music/instruments: every sound proposed below is voice (TTS / recitation / adhan by voice) or silence; no chimes, jingles or background music.

Research note: ~18 tool calls. Commercial-product facts come from vendor pages and tech press; DIY facts mostly from GitHub and the Home Assistant community forum (community reports, not official docs). Anything not backed by a fetched source is in "Inferences" or "Gaps".

## 1. Ambient / idle-screen features (photos with dates/places, clock, weather, calendar, news, "on this day")

### Takeaway
Commercial players (Google TV, Fire TV/Echo Show, Alexa Photo Frame) all converge on the same idle-screen recipe: personal photo slideshow + glanceable time/weather/news + AI art. A DIY clone is realistic: self-hosted Immich provides the photos and an "On this day" memories feed, and an existing open-source Immich Android TV client already works as a screensaver; VizyoVoice only needs to add the overlay (clock, weather, prayer times) and voice commands ("montre les photos de l'été 2019").

### Cited Findings
- Google TV's improved Ambient screensaver can generate custom screensaver art from a text prompt and point at Google Photos; an April 2026 update added "Dynamic Slideshows" with animated layouts, frames and colour treatments for any Google Photos collection — [Google blog / press roundup via search](https://blog.google/products-and-platforms/platforms/google-tv/enjoy-new-ways-to-create-search-and-stream-on-google-tv/); [TechCrunch, Apr 2026](https://techcrunch.com/2026/04/29/more-gemini-features-are-coming-to-google-tv/)
- A Google user survey described an Ambient screensaver showing time, weather and news headlines when a viewer gets closer; no release window confirmed (survey, not shipped) — [TechRadar](https://www.techradar.com/televisions/google-tvs-gemini-live-support-and-other-updates-seemingly-confirmed-by-new-user-survey-heres-what-to-expect); earlier "news overview replaces screensaver" test seen in Jan 2025 — [GoogleWatchBlog](https://www.googlewatchblog.de/2025/01/google-tv-neue-ambient-funktion-zeigt-sich-bei-ersten-nutzern-nachrichtenueberblick-ersetzt-screensaver/)
- Gemini on Google TV features require Android TV OS 14+ and internet; rolled out first on select TCL models and Google TV Streamer — [Google CES 2026 post](https://blog.google/products/google-tv/ces-2026/) (so the Vizyo, AOSP Android 11, will never get them natively)
- Gemini can adjust picture settings on Google TV by voice — [Engadget](https://engadget.com/2192907/gemini-can-now-adjust-your-picture-settings-on-google-tv)
- Amazon (Oct 2026): Alexa Photo Frame (10-inch) auto-syncs Amazon Photos and "picks the best shots"; Echo Show 16 gets three "Screen Styles": Smart Home, Family Organizer, Photos — [TechCrunch, 28 Oct 2026](https://techcrunch.com/2026/10/28/amazon-debuts-the-alexa-photo-frame-and-echo-time-smart-clock-plus-other-upgraded-devices/); [Thurrott](https://www.thurrott.com/amazon/343313/amazons-announces-echo-show-16-echo-time-smart-clock-and-alexa-photo-frame)
- Fire TV Ambient Experience includes AI Art (US rollout) — [About Amazon](https://aboutamazon.com/news/devices/alexa-keeps-getting-smarter)
- Immich "Memories" shows photos taken on the same calendar date in past years ("On this day") — [PixelUnion blog, May 2026](https://pixelunion.eu/blog/2026/05/immich-memories/)
- giejay/Immich-Android-TV (open source): can be set as the Android TV screensaver with configurable albums and interval (enabling via ADB per FAQ), slideshow of photos and videos, transitions, EXIF data display, portrait screensaver view, login by API key or by phone via a companion project, 4K thumbnails instead of full images "to speed up loading", album lazy loading — [GitHub README](https://github.com/giejay/Immich-Android-TV)
- Its v5.2.0 release added an "on-this-day memories row with autoplay slider and detail overlay", a timeline home screen and a year scrubber — [newreleases.io v5.2.0](https://newreleases.io/project/github/giejay/Immich-Android-TV/release/v5.2.0)
- Apple TV equivalent: "Immich Viewer" (tvOS) shows Immich memories on the Apple TV Top Shelf — [App Store](https://apps.apple.com/us/app/immich-viewer/id6757225201)
- Freebox Pop/Ultra: no source found for a photo-slideshow screensaver; Freebox Ultra exposes photos/videos on its NVMe disk via Freebox Files (file access, not ambient slideshow) — [UniversFreebox](https://www.universfreebox.com/?p=593620); [KultureGeek](https://kulturegeek.fr/news-304068/apercu-freebox-ultra-air-jamais)
- MagicMirror² community has a prayer-times module (MMM-PrayerTime) and "MyPrayerTimes" using the Aladhan API — [MagicMirror forum](https://forum.magicmirror.builders/topic/2040/mmm-prayertime/27?page=3)

### Inferences
- Feature idea A1 "Cadre photo familial": Immich on the Windows PC (Docker) + Immich-Android-TV as Daydream screensaver. Experience: projector idles into family photos instead of a black/blue "no signal" screen. Parents care: zero effort, it "lives" in the room. Feasibility: medium; 932 MB RAM and 720p mean thumbnails (not originals) are the right choice, which the app already does. Unknown whether its APK ships a 32-bit (armeabi-v7a) build — check before investing (see Gaps).
- A2 "Montre les photos de l'été 2019 / de Mamie / à la mer": Immich has date filters, people (face recognition) and CLIP smart search on the server; VizyoVoice can map the utterance to an Immich search API call and push results to a slideshow activity it owns. This is the strongest "wow" demo because it replicates Google Photos-on-TV with local AI. (Immich search capabilities are from general knowledge of the project, not fetched this session — verify the API endpoint names.)
- A3 Ambient overlay (own Leanback/WebView activity, MagicMirror-style): big clock, date in Gregorian + Hijri, next prayer countdown, weather (e.g. Open-Meteo, no key), 3 headlines read from RSS (France Info/Le Monde), "il y a 5 ans aujourd'hui" photo. Cheapest path: a single local HTML page rendered by a WebView, data fetched by the Ktor server. MagicMirror² modules can be reused as design reference.
- A4 "AI art" screensaver (Google TV/Fire TV feature) is replicable with a PC image model, but low priority: 720p projector, and household may prefer calligraphy/landscapes; parents care more about their own photos.
- A5 Voice picture control ("plus lumineux", "mode nuit") mirrors Gemini picture settings; only feasible if the Vizyo exposes brightness/picture mode via Android settings or key events — unverified.

### Gaps
- Whether Immich-Android-TV runs on 32-bit Android 11 with <1 GB RAM (minSdk/ABI not stated on the README).
- Whether Immich-Android-TV screensaver shows date/place overlays and a clock (README does not say; only "EXIF data display").
- No confirmed Freebox/Orange photo screensaver found.

## 2. Communication: big-screen video calls, phone-to-screen photo/message, intercom/announcements

### Takeaway
Big-screen video calling is the most emotionally impactful feature for parents ("appelle tonton en vidéo") but the hardest on this hardware: Google Meet on Android TV was discontinued in 2025, no official Jitsi or WhatsApp TV app exists, and USB webcams on Android TV are hit-and-miss. Sending a photo/message from a phone to the screen and house announcements are easy wins with the existing Ktor server.

### Cited Findings
- Google's support page states that beginning early 2025, Google Meet calls on Android TV are no longer available (a current page also still describes 1:1/group calls — conflicting versions) — [Google support](https://support.google.com/androidtv/answer/10079968?hl=en); [Google Meet support](https://support.google.com/meet/answer/13420160)
- Android TV video calling needs a USB camera plugged in; a built-in camera is not required if one is connected — [Google support](https://support.google.com/androidtv/answer/10079968?hl=en)
- Jitsi Meet Android SDK embeds the full Jitsi Meet experience in your own app; requires Android 7.0 (API 24)+ — [Jitsi handbook](https://jitsi.github.io/handbook/docs/dev-guide/dev-guide-android-sdk)
- A 2021 academic paper built an Android TV video-conferencing app on the Jitsi Meet API — [SciTePress paper](https://scitepress.org/PublishedPapers/2021/107898/pdf/index.html)
- Jami on Android TV with a USB camera: users report video stops after ~20 min (Camera API issue) and a USB webcam mic producing only digital noise on a Philips TV — [Jami forum (video)](https://forum.jami.net/t/jami-on-android-tv-usb-camera-stops-video-after-20-mins-camera-api-issue/4934); [Jami forum (mic)](https://forum.jami.net/t/android-tv-usb-webcam-microphone-produces-only-digital-noise-philips-tv-papalook-pa452/5765)
- Sony support: a video chat app may not recognise a USB camera on Google TV; fix is force-stop — [Sony support](https://www.sony.ca/en/electronics/support/televisions-projectors-lcd-tvs-android-/kd-65x85j/articles/00276235)
- TrueConf offers a native Android TV video-conferencing app — [TrueConf blog](https://trueconf.com/blog/reviews-comparisons/video-conferencing-smart-tv)
- Amazon: Echo Show "Top Connections" widget starts a call or Drop In with a single tap; the camera-less Echo Studio pairs with Fire TV to show the caller's video — [About Amazon India](https://www.aboutamazon.in/news/devices/new-amazon-devices-and-features); [TechCrunch Oct 2026](https://techcrunch.com/2026/10/28/amazon-debuts-the-alexa-photo-frame-and-echo-time-smart-clock-plus-other-upgraded-devices/)
- Home Assistant "Notifications for Android TV / Fire TV" integration shows notifications (with images) on the TV regardless of which app is running — [HA docs](https://www.home-assistant.io/integrations/nfandroidtv/)
- PiPup (Android TV popup app) and a maintained 2026 fork with HA integration supporting popups, TTS, buttons and screen control — [HA forum fork thread](https://community.home-assistant.io/t/pipup-fork-home-assistant-integration-popups-tts-buttons-screen-control-on-android-tv-fire-tv/1022171); [PiPup guide](https://community.home-assistant.io/t/a-short-guide-for-setting-up-tv-pip-notifications-with-pipup/537084)

### Inferences
- C1 "Appelle tonton" (best-effort): the most reliable path is NOT running the call on the projector. Run the call on a phone/PC (WhatsApp/Meet/Jitsi in browser) and cast/mirror to the projector, or use a cheap USB webcam + Jitsi web in a Chromium-based browser on the projector if it sees the UVC camera. Voice command opens a pre-made Jitsi room URL (e.g. meet.jit.si/famille-xyz) and sends the same link to the relative by SMS/WhatsApp from the phone app. Feasibility: medium-low on 932 MB RAM (WebRTC in a WebView/browser is heavy); test with a UVC webcam before promising it. Parents care: by far the most valued feature ("voir les petits-enfants en grand").
- C2 "Envoie sur la télé": share-sheet target in the VizyoVoice phone app -> POST photo/video/text to Ktor -> fullscreen display with sender name ("Photo de Yasmine"). Experience matches Echo Show/Photo Frame sharing. Feasibility: high (Ktor + an image viewer activity already plausible). Extend to relatives outside the house via a Telegram bot or a small web upload page behind Tailscale.
- C3 Annonces / intercom: "Dis à tout le monde que le repas est prêt" -> Piper TTS on projector speaker + overlay; phone-to-projector push-to-talk. Echo "Announcements"/Drop In equivalent. Feasibility: high. Use voice only, no chime prefix.
- C4 Incoming-call/message banner: mirror phone notifications (who is calling) on screen, like Fire TV/Echo; needs a NotificationListenerService on the phone app. Feasibility: high.

### Gaps
- Whether the Vizyo's AOSP build exposes USB UVC webcams to apps (Camera2 external camera support) — must be tested physically.
- No source found for WhatsApp or official Jitsi apps on Android TV.
- Jitsi SDK 32-bit ABI support and RAM footprint on <1 GB devices not verified.

## 3. Voice assistant upgrades: wake word, far-field mics, French TTS, general Q&A, multi-user, "what's on tonight"

### Takeaway
The Home Assistant voice ecosystem (Wyoming, openWakeWord/microWakeWord, Piper, Voice Preview Edition, Android satellites) gives everything needed for hands-free "Hé Vizyo" without the phone, in French; VizyoVoice can either become a Home Assistant conversation agent or reuse the same components (openWakeWord + Piper) directly. French custom wake words are possible via a documented Colab training guide; far-field pickup of the cheap devices is a known weak point.

### Cited Findings
- HA Voice Chapter 11 (Oct 2025): multilingual assistants, different wake words per language (e.g. "Okay Nabu" English pipeline, "Hey Jarvis" French); Voice Preview Edition named the easiest start — [HA blog](https://www.home-assistant.io/blog/2025/10/22/voice-chapter-11)
- Porcupine (v1) engine in HA supports 29 wake words across English, French, Spanish, German — [HA wake word docs](https://home-assistant.io/voice_control/about_wake_word)
- Community guide: train a custom French wake word with openWakeWord using a Piper French voice in Google Colab, exported as .tflite — [HA forum guide](https://community.home-assistant.io/t/guide-train-a-custom-french-wake-word-for-home-assistant-with-openwakeword-colab/943111)
- A 2026 community project offers multilingual offline wake words via Wyoming — [HA forum](https://community.home-assistant.io/t/multilingual-offline-wake-words-for-home-assistant-via-wyoming/1021719)
- Speech-to-Phrase supports French, runs on Raspberry Pi 4 / HA Green (fast fixed-phrase recognition) — [HA Voice chapter 10](https://home-assistant.io/blog/2025/06/25/voice-chapter-10); [Voice chapter 9](https://www.home-assistant.io/blog/2025/02/13/voice-chapter-9-speech-to-phrase/)
- Voice Preview Edition owner reports "hey jarvis" only picked up within about 1 m (weak mic complaint) — [HA forum](https://community.home-assistant.io/t/home-assistant-voice-preview-edition-weak-mic/814551)
- Old phone/tablet as satellite: (1) Termux + wyoming-satellite + openWakeWord guide (users report it works, but ~1.5 GB install and ping-timeout issues); (2) "Ava" — experimental Android voice assistant using the ESPHome protocol, Android 8+, local microWakeWord wake word and stop word, meant for wall panels; (3) HA Companion App for Android supports on-device microWakeWord ("Hey Nabu", "Hey Jarvis", "Hey Mycroft") even when the phone is locked — [HA forum Termux guide](https://community.home-assistant.io/t/how-to-run-wyoming-satellite-and-openwakeword-on-android/777571); [Ava GitHub](https://github.com/dcdc9952/Ava); [HA wake word docs](https://www.home-assistant.io/voice_control/about_wake_word)
- Piper French voices: siwis (female, CC BY 4.0), upmc (female), tom (male, medium ~63.5 MB), mls, gilles; "medium/high" = model size not quality; licenses differ per voice — [rhasspy/piper-voices](https://huggingface.co/rhasspy/piper-voices/tree/main/fr/fr_FR/tom/medium); [Piper siwis model card](https://huggingface.co/Trelis/piper-fr-fr-siwis-medium); [micdrop Piper doc](https://micdrop.dev/docs/ai-integration/provided-integrations/piper)
- Google TV/Gemini benchmark: Gemini Live conversational assistant on TV, requires Android TV 14+ — [TechCrunch CES 2026](https://www.techcrunch.com/2026/01/05/google-previews-new-gemini-features-for-tv-at-ces-2026/); [Android Central](https://www.androidcentral.com/apps-software/android-os/gemini-set-to-transform-your-google-tv)
- Freebox Ultra/Pop: Alexa / Google Assistant pairing lets users change channel and volume by voice on the Player (low-detail sources) — [Journal du Freenaute](https://www.journaldufreenaute.fr/freebox-ultra-assistants-vocaux/)

### Inferences
- V1 "Hé Vizyo" hands-free: train a French openWakeWord model with the Colab guide (Piper-generated samples), run detection on (a) a dedicated old Android phone left near the sofa running the VizyoVoice app in a foreground service, or (b) an ESP32-S3 box / Voice PE as a Wyoming/ESPHome satellite that forwards audio to the PC. Feasibility: medium. Running openWakeWord on the projector itself (932 MB, 32-bit) is risky; prefer the satellite. A fallback is a built-in Porcupine French keyword or "Hey Jarvis" while the custom model is trained.
- V2 Spoken answers: Piper fr_FR (siwis or tom) on the PC, stream WAV to the Ktor server, play on projector speaker; subtitle the answer in the overlay for hard-of-hearing parents. Feasibility: high. Pick per-voice licence carefully if the project is published.
- V3 General questions with the local LLM ("c'est quoi la capitale du Maroc", "combien de temps pour cuire un tajine"): route non-command intents to qwen3.5:4b with a short-answer system prompt in French; read the answer with Piper + show it on screen. Add a "no data" guard for live facts (scores, news) unless a tool fetches them.
- V4 "Qu'est-ce qu'il y a ce soir à la télé ?": fetch a French XMLTV guide (e.g. community XMLTV feeds) on the PC, let the LLM summarise "ce soir 21h". Also "nouvel épisode de [chaîne YouTube]" which VizyoVoice already partly does. Feasibility: medium (data source must be checked).
- V5 Multi-user voices: speaker identification (e.g. embeddings from a small speaker-verification model on the PC) to personalise ("Papa" -> his YouTube channels, larger text). Low priority; Echo/Google voice match is the precedent but not cited here.
- V6 Fast offline path: Speech-to-Phrase-style fixed-phrase grammar for top 30 commands ("pause", "plus fort") so they work even when the PC/LLM is off — matches the existing rules fallback and HA's design rationale.

### Gaps
- No reliable listening comparison of Piper French voices found; listen to samples.
- No measured far-field range numbers for ESP32-S3-BOX-3 vs Voice PE in French; only one anecdotal "~1 m" report.
- Ava project's maintenance status in late 2026 not checked.

## 4. Accessibility for older parents: subtitles, automatic subtitles/translation, simple remote, find my remote, routines, doorbell/camera PiP

### Takeaway
Easy, high-value items: an ultra-simple phone remote (big buttons), voice routines at fixed times, and doorbell/camera popups on screen (proven HA + PiPup/Notifications-for-Android-TV pattern). Hard items: real-time Whisper subtitles over any app (system audio capture on Android TV is restricted; no mature project found) and "find my remote" (needs a remote with a speaker, like the Google TV Streamer's).

### Cited Findings
- Google TV Streamer "Find My Remote": a button on the back of the Streamer, or "Hey Google, where's my remote?", or Google Home app makes the paired Voice Remote play a sound for 30 s through the remote's speaker; Bluetooth LE, reliable in the same room only — [Google support](https://support.google.com/chromecast/answer/15322770); [9to5Google](https://9to5google.com/how-to-find-google-tv-remote/); [Giga.de](https://www.giga.de/entertainment/ein-knopfdruck-genuegt-google-versteckt-in-seiner-fernbedienung-ein-praktisches-feature--01M48BSXBR6B8RS5BJYR6QG7N3); Android 14 for TV introduced Find My Remote — [TechRadar](https://www.techradar.com/televisions/streaming-devices/never-lose-your-remote-again-google-tv-introduces-a-new-find-my-remote-feature-in-android-14-for-tv)
- Doorbell on TV: WebRTC Camera + PiPup shows a low-latency live doorbell feed in a PiP popup on Android TV; one user found delay too long and reverted to a still image on motion ("much faster") — [HA forum integration thread](https://community.home-assistant.io/t/integration-android-tv-live-cam-video-streams-in-a-picture-in-picture-triggered-by-motion-detection-aka-video-doorbell/339759); write-up — [Sean Blanchfield blog](https://raw.githubusercontent.com/seanblanchfield/blog/main/current/_posts/2022-03-28-realtime-pip-cameras-on-tv-with-home-assistant.md)
- HA Notifications for Android TV doc includes a doorbell automation example; notifications display over any app — [HA docs](https://www.home-assistant.io/integrations/nfandroidtv/)
- Live subtitles: LiveTranscribe-Android (open source) offers streaming captions and translation in a floating overlay on top of any app (engine and TV compatibility not stated) — [project page](https://chartmann1590.github.io/LiveTranscribe-Android/); KanTV uses whisper.cpp for real-time English subtitles on online TV and recommends a powerful phone — [GitHub kantv](https://github.com/zhouwg/kantv); a Vosk-powered Android live subtitle app translates via ML Kit — [ecosyste.ms](https://awesome.ecosyste.ms/projects/github.com%2Fbotbahlul%2Fvosk-powered-live-subtitle); WhisperLive (Collabora) is a pip-installable real-time Whisper server — [README](https://raw.githubusercontent.com/collabora/WhisperLive/HEAD/README.md); OpenSubs Firefox add-on transcribes tab audio with local Whisper — [Mozilla add-ons](https://addons.mozilla.org/en-US/firefox/addon/opensubs/)
- A Reddit user reported finding nothing that overlays AI subtitles onto a smart TV screen — [Reddit mirror r/JTV](https://nyc1.lr.ggtyler.dev/r/JTV/comments/1gre6rb/is_there_an_ai_subtitle_generating_app_that_will)

### Inferences
- X1 "Télécommande Papa": second screen in the phone app with 6 huge buttons (Pause, Volume +/-, Retour, YouTube, Prière) and one big mic button; optional "mode simple" toggled by voice. Feasibility: very high, uses existing endpoints.
- X2 "Où est la télécommande ?": the Vizyo remote is almost certainly IR without a speaker (assumption), so true Find My Remote is not replicable. Alternatives: make the phone app the backup remote, or stick a cheap BLE tag on the remote. A spoken "Je suis là" from a BLE tag is not standard; keep it voice-only if the tag allows custom sound. Low priority.
- X3 Subtitles: Kodi and SmartTube already allow subtitle size settings; VizyoVoice can expose "sous-titres plus grands" by changing those app settings (via accessibility service) rather than building new rendering. Automatic Whisper subtitles: feasible only for content VizyoVoice controls: e.g. for a YouTube/local file, have the PC download audio (yt-dlp) and run Whisper/WhisperLive to produce an SRT, then play in Kodi with that SRT; real-time capture of Netflix audio from the projector is not realistic (Android TV audio capture restrictions noted by search summary, DRM). Translation Arabic<->French of a relative's YouTube video would be a strong demo.
- X4 Routines at fixed times: "tous les soirs à 22h30 baisse le volume et dis bonne nuit", "le matin affiche la météo + horaires de prière". Implement as cron on the Ktor server; mirrors Alexa/Google routines. Feasibility: high (macros already exist).
- X5 Doorbell/camera PiP: if the family has an IP camera/doorbell (RTSP), go2rtc on the PC -> snapshot or MJPEG -> VizyoVoice overlay "Quelqu'un sonne" with a still image (faster than live per forum report), plus spoken announcement. Feasibility: high for snapshot, medium for live.
- X6 Medicine/appointment reminders by voice on the big screen ("Maman, médicament de 20h") — classic eldercare feature; spoken, no chime.

### Gaps
- No confirmed open-source tool that overlays live Whisper subtitles over arbitrary apps on Android TV.
- Whether the Vizyo remote is IR or Bluetooth not verified.

## 5. Religious/cultural features for a Muslim family (voice only)

### Takeaway
All building blocks exist and are free: Aladhan API (no key, includes the UOIF France method and Hijri calendar), QuranEnc (Hamidullah French translation per verse + audio), alquran.cloud and Quran.com API (recitation audio). A prayer-time ambient bar, spoken reminders, adhan by voice (no instruments), Quran recitation with Arabic text + French translation on screen, and a Ramadan iftar countdown are all high-feasibility, high-emotion features. Caution: an existing MagicMirror module plays the adhan by default and had issues (playing at sunrise), so make every audio cue explicit and opt-in.

### Cited Findings
- Aladhan API: base `https://api.aladhan.com/v1/`, e.g. `timingsByCity?city=...&country=...&method=...`; supports coordinates/addresses; no API key/registration required; serves very high daily request volumes — [islamic.network API](https://islamic.network/api/); [Aladhan about](https://aladhan.com/about); [Postman docs](https://documenter.gw.postman.com/view/metadata/2sB3BEoqSD)
- Aladhan calculation methods include "Union Organization islamic de France" (UOIF), Diyanet (Turkey), Algeria, Tunisia, Morocco, Muslim World League, plus custom method ID 99 via `methodSettings`; method IDs listed at `api.aladhan.com/v1/methods`; the site also has an Islamic Calendar (Hijri) API page — [Aladhan calculation methods](https://aladhan.com/calculation-methods)
- Quran.com API v4 (secondhand example): `GET https://api.quran.com/api/v4/chapter_recitations/{reciter_id}/{chapter_number}` returns per-surah MP3 via `audio_url` — [alihmada/Islamic-APIs](https://github.com/alihmada/Islamic-APIs)
- QuranEnc API hosts Muhammad Hamidullah's French translation (key `french_hameedullah`, revised by Rowwad Translation Center) with per-sura and per-aya endpoints returning sura, aya, translation, footnotes; per-aya audio served as static MP3s — [QuranEnc API (fr)](https://quranenc.com/fr/home/api); [QuranEnc browse](https://quranenc.com/de/browse/french_hameedullah/1)
- alquran.cloud lists verse-by-verse audio editions filterable by language, including French — [alquran.cloud API](https://alquran.cloud/api)
- MagicMirror MMM-PrayerTime: plays adhan by default (`playAdzan: []` disables); users reported adhan playing at sunrise, last ~10 s cut, black screen during adhan; feature requests for iqama times; alternative "MyPrayerTimes" module uses Aladhan — [MagicMirror forum thread](https://forum.magicmirror.builders/topic/2040/mmm-prayertime/27?page=3); [forum post](https://forum.magicmirror.builders/post/30701)
- Rust "ramadan-cli" project uses the Aladhan API for prayer/iftar times (prior art for countdowns) — [docs.rs ramadhan-cli](https://docs.rs/ramadhan-cli-rust/0.1.0/src/ramadan_cli/api.rs.html); [mintlify ramadan-cli](https://www.mintlify.com/ahmadawais/ramadan-cli/api/prayer-times)

### Inferences
- R1 Prayer bar on the ambient screen and as a small overlay during videos ("Asr dans 12 min"), Gregorian + Hijri date. Data cached daily from Aladhan (method UOIF or the family's mosque method; let parents choose, since French mosques differ — assumption). Feasibility: very high.
- R2 "C'est l'heure de la prière ?" / "Quand est le Maghrib ?": answered by rules, no LLM needed -> instant, reliable demo. Spoken with Piper.
- R3 Prayer reminder: at adhan time auto-pause the video, show the prayer name fullscreen, play an adhan recording (voice only) or a spoken reminder, then offer resume. Opt-in per prayer; skip Fajr volume or make it quiet; never auto-play at sunrise (bug seen in MMM-PrayerTime). Parents care: the projector "respects" prayer times rather than competing with them.
- R4 "Lis la sourate Al-Kahf" (Fridays) / "Récite Yassine": stream recitation MP3 (Quran.com / alquran.cloud by reciter), display Arabic text + Hamidullah French translation verse by verse (QuranEnc). Verse-synced highlighting needs verse timestamps; using per-verse audio files (alquran.cloud verse-by-verse editions) sidesteps the need for timestamps. Feasibility: high.
- R5 Ramadan mode: fullscreen iftar countdown ("Maghrib dans 00:14:32"), suhoor reminder, daily dua/hadith card, night-of-the-month counter; automatic from the Hijri calendar. Strong seasonal "wow".
- R6 Friday reminder for Al-Kahf and Jumu'ah time; Eid greeting card with family photos from Immich.
- R7 Ambient "verset du jour" card (Arabic + French) instead of news headlines for parents who prefer it.

### Gaps
- Official Quran.com/Quran Foundation API docs (auth requirements in 2026, verse timestamp endpoint) not fetched; verify at api-docs.quran.foundation / docs.quran.com.
- Licence/terms for redistributing recitation audio and Hamidullah translation in a published app not checked.
- Aladhan numeric ID for UOIF not shown on the fetched page (call `/v1/methods`).

## 6. Showcase moments that reliably impress

### Takeaway
The demos that land are ones combining personal data + big screen + voice answer in under ~3 s: photos by date/person, prayer time answer, a video call that "just opens", a photo sent from a phone appearing instantly, and the LLM summarising something on screen. Each should have a deterministic (non-LLM) fast path to avoid failing in front of parents.

### Cited Findings
- Vendors themselves lead with these moments: Google TV pushes AI-generated screensavers and Google Photos "Dynamic Slideshows" plus Gemini answering questions about what is on screen — [Google blog](https://blog.google/products-and-platforms/platforms/google-tv/enjoy-new-ways-to-create-search-and-stream-on-google-tv/); [9to5Google Oct 2026](https://9to5google.com/2026/10/19/google-tv-new-features-october-2026/); [Android Authority Oct 2026](https://www.androidauthority.com/google-tv-october-2026-feature-roundup-3725361/)
- Amazon's 2026 lineup leads with photo display (auto "best shots"), family organiser screens and one-tap calling of top contacts — [TechCrunch Oct 2026](https://techcrunch.com/2026/10/28/amazon-debuts-the-alexa-photo-frame-and-echo-time-smart-clock-plus-other-upgraded-devices/); [About Amazon India](https://www.aboutamazon.in/news/devices/new-amazon-devices-and-features)
- Home Assistant user report: carrying an Android phone satellite with a custom wake word around the house issuing commands — [HA forum](https://community.home-assistant.io/t/how-to-run-wyoming-satellite-and-openwakeword-on-android/777571)

### Inferences (ranked demo script)
1. "Montre les photos de l'été 2019" / "les photos avec Mamie" -> Immich slideshow (A2). Highest wow-per-effort once Immich is indexed.
2. "C'est quand la prière ?" -> spoken + on-screen answer in <1 s (R2).
3. "Envoie cette photo sur la télé" from a phone, appears instantly with sender name (C2).
4. "Mets la dernière vidéo de [chaîne]" and "avance de 5 minutes" (already built — keep in demo).
5. "Résume-moi ce film" -> LLM summary from TMDB/Wikipedia text fetched by the PC (local LLM cannot know plot otherwise), read aloud; or "résume cette vidéo YouTube" via its auto-captions -> LLM. Feasibility medium; precedent: Gemini on Google TV answering about content (cited above).
6. "Il y a 5 ans aujourd'hui" photo card on wake (Immich memories).
7. "Appelle tonton" -> opens Jitsi room on screen + sends him the link (C1), only after hardware testing.
8. "Bonne nuit" macro: lowers volume, shows clock, sleep timer, spoken "Bonne nuit" (existing macros).

### Gaps
- No published usability study of which smart-TV features parents/elderly value most was found; ranking is judgement.

## 7. Kids/family features: parental controls, screen-time limits, educational content

### Takeaway
Little fresh research was gathered on this item within the call budget; the recommendations below rely on VizyoVoice's existing control of app launching and the sleep timer, which already make screen-time limits cheap to build server-side.

### Cited Findings
- Amazon's 2026 Echo Show 16 "Family Organizer" screen style signals vendors' focus on family scheduling on shared screens — [Thurrott](https://www.thurrott.com/amazon/343313/amazons-announces-echo-show-16-echo-time-smart-clock-and-alexa-photo-frame)
- SmartTube (ad-free YouTube client already used) and Kodi are the playback layer; no new source fetched on their parental features.

### Inferences
- K1 Screen-time budget per profile: Ktor tracks minutes in YouTube/SmartTube for "mode enfant"; at limit, spoken warning 5 min before, then standby via the existing sleep timer. Parents approve extensions from their phone.
- K2 Whitelisted channels: in "mode enfant", YouTube voice search only plays from an allow-list of channels (e.g. Islamic cartoons, science, Arabic learning), avoiding the open YouTube feed; reuses the "latest video of a channel" feature. Respect the no-music rule: filter channels with nasheed-with-instruments/music.
- K3 Bedtime routine: fixed-time macro locks launching of streaming apps after 21:00 except Quran/stories.
- K4 Educational "wow": "Explique-moi les volcans" -> LLM answer read aloud + on-screen bullet points + one YouTube result; Arabic letter/word of the day on the ambient screen.
- K5 Family calendar/to-do on ambient screen (Family Organizer equivalent) from a shared Google/Nextcloud calendar ICS.

### Gaps
- No search done on Android TV open-source parental-control apps or Google Family Link behaviour on non-certified AOSP devices.
- No source checked for kid-safe, music-free YouTube channel lists in French.
