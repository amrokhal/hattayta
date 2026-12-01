# ختيتها وين — Wain Hattayta

[![Android CI](https://github.com/amrokhal/hattayta/actions/workflows/android.yml/badge.svg)](https://github.com/amrokhal/hattayta/actions/workflows/android.yml)
[![License: Apache-2.0](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)

سجّل مكان حاجتك… ولقاها وقت ما تحتاجها.

صوّر الحاجة وانت بتحطّها. بعد شهور، اسأل *«وين الشاحن؟»* وتجيك الإجابة: **غرفة النوم، درج التسريحة**.

كل حاجة بتفضل على التلفون. ما في حساب، ما في سيرفر، وما في صلاحية `INTERNET` أصلاً، فالتطبيق ما بيقدر يفتح أي اتصال شبكي. نسخة قوقل درايف الاحتياطية مطفية لبيانات التطبيق؛ النقل لتلفون جديد بيتم مباشرة من تلفون لتلفون (أندرويد 12+) أو بملف نسخة احتياطية مشفّر.

Snap a photo when you put something away. Months later, ask *"وين الشاحن؟"* ("where's the charger?") and get the answer: **غرفة النوم، درج التسريحة**.

Everything stays on the phone. There's no account, no server, and no `INTERNET` permission, so the app can't open a network connection at all. Android's Google Drive backup is switched off for the app's data too; moving to a new phone works by direct phone-to-phone transfer (Android 12+) or an encrypted backup file.

<details><summary>How that's enforced, and what still talks to Google</summary>

- **ML Kit's libraries ask for `INTERNET`** (to upload usage statistics to Google). The app strips it from the built app, CI fails if any APK contains it again, and the release workflow refuses to publish one. CI also runs ML Kit offline on an emulator and forces its upload jobs, to prove that just fails quietly.
- **Gemini Nano isn't part of the app.** It's run by **AICore**, a Google system app on supported phones. If you agree to the download, the app asks AICore to fetch the model; AICore does the download itself. Photos are passed to AICore on the phone for recognition, never to the network by the app. What AICore does is up to Google: they describe it as on-device processing inside Android's Private Compute Core.
- `ACCESS_NETWORK_STATE` is still present (added by ML Kit): it can only tell whether the phone is online, and Android 14+ requires it for the background jobs ML Kit schedules.
</details>

## Install

Download the latest `wainhattayta-x.y.z.apk` from [**Releases**](https://github.com/amrokhal/hattayta/releases) and open it on your phone. Android will ask you to allow *Install unknown apps* for your browser or file manager. Requires Android 8.0 or newer.

- **Updates:** the app has no internet permission, so it can't check for updates itself. Add `https://github.com/amrokhal/hattayta` to [Obtainium](https://github.com/ImranR98/Obtainium) to get them automatically.
- **Check it's genuine:** every release lists the APK's SHA-256 and the signing certificate's fingerprint. Check a downloaded APK with `apksigner verify --print-certs wainhattayta-x.y.z.apk` (Android SDK build-tools) or the [AppVerifier](https://github.com/soupslurpr/AppVerifier) app. Android itself refuses an update signed with a different certificate.
- **Signing:** v1.0.0 is signed with the **debug key** (direct install only, no Google Play). If a later release switches to a dedicated key, uninstall this one first — Android refuses to update across different signing keys. See [RELEASING.md](RELEASING.md).
- **Brazil, Indonesia, Singapore, Thailand:** since 30 Sept 2026 Android requires apps from developers registered with Google. This app isn't registered yet, so there you'll need Android's *advanced flow* for unverified apps (or `adb install`). Google plans to extend this worldwide in 2027.

## How it works

1. **Capture (under 3 s).** Long-press the app icon and choose **سجّل حاجة**, and the camera opens directly. Take the photo, pick a recent place chip, and tap **احفظ مكان الحاجة**. Optionally add a second photo of **where it is** (the shelf, the box); search answers then show it next to the place. Tap any photo to see it full screen: pinch to zoom, double-tap to zoom in on a spot. If you save something with the same name as an item you already have, the app says where the other one is and offers to open it instead. To tell someone where something is, open it and tap **Share**: "جواز السفر ← الدرج العلوي" as text, or with its photos, through Android's share sheet (nothing is sent unless you pick an app).
2. **Voice notes.** On the item form, record a voice note ("الجواز في الدرج الأزرق") and play it back later from the item. Recordings stay on the phone, in private app storage. Speaking the *name* or the *search* works too when the phone has an Arabic speech recognizer — the app checks, and says so honestly when there is none, instead of uploading your voice anywhere.
3. **On-device AI tags the photo while you type.** Gemini Nano (multimodal, through the ML Kit GenAI Prompt API) names the object and adds synonyms as tags, for example *passport → document, travel, id*. Phones without Nano fall back to ML Kit's bundled image-labeling model. Nano is a large download, so the app asks once, at the first photo; if you say no it keeps using the image labels, and you can still turn Nano on later from the edit screen.
4. **Ask in plain words — in Arabic.** Search understands «وين الشاحن؟»، «وين حطيت شاحن التلفون؟»، «فتش لي عن الشاحن» — filler words are ignored, and plurals, spelling variants (أ/إ/آ، ى/ي، ة/ه) and synonyms (تلفون/موبايل/هاتف، مفاتيح/مفتاح، هدوم/ملابس، دولاب/خزانة) all match. The best match is shown as a big answer card. Search also looks inside descriptions, places, and voice-note transcripts when they exist.
5. **Categories and favorites.** Items can belong to a category (مستندات، مفاتيح، إلكترونيات، ملابس، أدوات…) — pick one on the form, or filter by it from the home screen. Star an item from its card to find it under **المفضلة**.
6. **History.** Every add, edit, move and delete is recorded, with the old and new place for moves. **⋮ › السجل** shows it all, newest first, with Arabic dates.
7. **Lending.** Enter who borrowed an item, then switch the **الكل ▾** chip to **المُعارة** to see everything that's out.
8. **Sorting.** The sort button next to the filters orders the grid by recently changed (default), recently added, name or place; your choice is remembered. Search results always stay in best-match order.
9. **Browse by place.** The **الأماكن** chip lists every place A–Z with its item count and newest photo ("garage" and "Garage" count as one). Tap one to see only what's there; search, *المُعارة*, sorting and batch mode work inside it. Tap the place chip or press Back to see everything again. Tap ✎ (or long-press) a place to rename it, e.g. to fix a typo; renaming it to another place's name merges the two.
10. **Batch mode.** Long-press a card to select it, tap others to add them, then **نقل إلى…** a new place (in one step, e.g. when you empty a box) or *Delete selected*; *Select all* and *Mark as returned* are under ⋮. Deleting asks for confirmation first, then shows *Undo* for about 10 seconds; nothing is removed until it goes away.
11. **"Still there?" check-ins.** Items nobody has changed or confirmed for a year (lent items excepted) are offered on a Home card. **Review** goes through them one by one: *Still there*, *Moved…* (pick the new place) or *Gone* (deleted after a confirmation, with Undo). *Later* hides the card for a month.
12. **Home-screen widget.** Add the widget to your home screen: a search box (tap → the app, search field focused), a microphone (tap → the app listening right away; hidden when the phone has no speech recognizer), and an add button (tap → camera capture). It shows Arabic even on a phone set to another language.
13. **App lock (optional).** **⋮ › قفل التطبيق** asks for your fingerprint, face or the phone's screen lock when the app opens, and again after you've been away for a minute or more. The app never sees or stores a PIN; Android handles it. While it's on, the app switcher shows a blank card instead of your stash (Android 13+). Turning it on or off asks to unlock too.
14. **Encrypted backup.** **⋮ › نسخة احتياطية…** saves everything — items, photos, voice notes, categories, history and recent searches — into one password-protected `.wain` file, wherever you choose in the system file picker (Downloads, a USB stick, a cloud drive app). **⋮ › استعادة…** merges a backup back in: new items are added, nothing already on the phone is changed or deleted, and restoring the same file twice is harmless. A forgotten password **can't be recovered**. A card on the home screen suggests a backup once the stash is worth keeping (5+ items, or a week after the first) and again when the last backup is 30+ days old and something changed; **Later** hides it for a week.

## Honest notes (where this build differs from the original plan)

- **Preferences use SharedPreferences, not DataStore.** Functionally the same here (settings, sort order, check-in snooze); the name in the code is the only difference.
- **Voice-note transcripts are not available.** Android's `SpeechRecognizer` only hears the live microphone — it cannot transcribe a saved audio file. So voice search and voice input work live (when the phone has an Arabic recognizer), but a recorded note keeps its audio only and its transcript stays empty. Nothing is ever uploaded to make recognition work.
- **AI-suggested tags are English words** (passport → document, travel, id). Arabic search works on names, places, notes and transcripts; tags are an extra English-language signal.
- **The widget is a classic `AppWidgetProvider` + `RemoteViews`, not Glance.** Same shortcuts, fewer dependencies.

## Stack

| Area | Choice |
|---|---|
| Build | AGP 9.5.3 with **built-in Kotlin** (no `kotlin-android` plugin), Gradle 9.6.1, version catalog, Kotlin 2.4.21, KSP2 |
| UI | Jetpack Compose (BOM 2026.11.01), Material 3, Tajawal font, Arabic forced with RTL, edge-to-edge, state-based `TextFieldState` text fields |
| Navigation | **Navigation 3** 1.2.0: back stack is a list of `@Serializable NavKey`s you own; ViewModels scoped per entry via `lifecycle-viewmodel-navigation3`; predictive back is built in |
| Storage | **Room 3.0.3** (`androidx.room3`, suspend/Flow-only DAOs) with `BundledSQLiteDriver` |
| Camera | CameraX 1.7.0 with the Compose-native `CameraXViewfinder` (no `AndroidView`) |
| AI | ML Kit **GenAI Prompt API** (Gemini Nano via AICore), plus ML Kit Image Labeling fallback |
| Images | Coil 3 |
| Widget | Classic `AppWidgetProvider` + `RemoteViews` (no Glance) |

## Project layout

```
app/src/main/java/com/wainhattayta/app/
├── WainHattaytaApp.kt       Application + tiny manual DI container
├── MainActivity.kt          edge-to-edge, handles the capture shortcut + widget actions
├── data/                    Room 3 entity/DAO/DB, repository, private photo/voice stores
├── ai/                      SmartTagger → GeminiNanoTagger, falling back to MlKitLabelTagger
├── search/                  ArabicText (normalization) + ItemSearch (synonyms, ranking)
├── ui/
│   ├── WainHattaytaNavigation.kt  Navigation 3 routes + NavDisplay
│   ├── home/                search bar, answer card, photo grid, filters, backup menu
│   ├── capture/             CameraX viewfinder + shutter
│   ├── edit/                new/edit form, AI suggestions, recent-place chips, voice notes
│   ├── history/             activity history screen
│   └── widget/              home-screen widget provider
└── data/backup/             encrypted .wain backups (format 3)
```

## Backup file format (`.wain`)

An encrypted ZIP: `manifest.json` (items, categories, history, recent searches, with explicit stable JSON keys) plus `photos/*.jpg` and `voice/*.m4a`.

- Format 3 adds voice notes, categories, history and recent searches to the format-2 layout. Older files (format 1–2) still restore; the new fields default to empty.
- Key: PBKDF2-HMAC-SHA256, 600 000 iterations, random 16-byte salt per file.
- Encryption: AES-256-GCM in 1 MiB segments (the STREAM construction, as in Tink's `AesGcmHkdfStreaming`), so photos are never all held in memory. Each segment's nonce encodes its index and a last-segment flag, and the header is authenticated with every segment, so reordered, swapped, cut-off or edited files are rejected.
- Restore only touches the database after the whole file has been decrypted and authenticated into a private staging folder. Items are merged (same creation time + name = already on the phone); history and search rows are skipped when an identical one is already there.
- Code: `data/backup/` (`BackupCrypto`, `BackupArchive`, `BackupMerge`, `BackupManager`), unit-tested in `app/src/test/.../backup/`.

## Run it

1. Open the folder in the latest stable Android Studio and let Gradle sync.
2. Run on a device. The camera works on emulators, but Gemini Nano needs a supported phone (Pixel 9/10, Galaxy S24+ and others). On other devices the app automatically uses ML Kit labels.
3. Run `./gradlew test` for the unit tests (search, tags, backup format, reminders, …).
4. After any build, commit new files in `app/schemas/` if Room exports them. (Schema export is currently off — see `WainHattaytaDatabase` — so there is nothing to commit today; turn it back on when a migration is needed.)

### Releases
Pushing a tag like `v1.0.0` builds a debug-signed APK and publishes it as a GitHub Release; see [RELEASING.md](RELEASING.md).

### CI
Every pull request and push to `main` runs **Android CI** (`.github/workflows/android.yml`): debug and release builds, unit tests, lint, a check that no APK requests `INTERNET`, and on-device smoke + offline tests on an emulator. Each run attaches the debug APK (*Summary → Artifacts*) for installing on a phone with `adb install -r app-debug.apk`, plus test and lint reports.

### Notes and caveats
- The ML Kit GenAI Prompt API is in **beta**, so its API can change.
- If a Compose library asks for a newer `compileSdk` minor version (37.1), bump it in `app/build.gradle.kts`.

## QA: the 8 scenarios from the spec

| # | Scenario | Covered by |
|---|---|---|
| 1 | Add item persists across restart | Room storage; CI smoke test relaunches the app after killing it |
| 2 | Photo persists | Archive round-trip test (photo bytes survive backup write/read) |
| 3 | Voice record / save / reopen / play | Device check (MediaRecorder/MediaPlayer need a phone) |
| 4 | Smart search «وين الشاحن؟» finds «شاحن الموبايل» | `ItemSearchTest`: 11 Arabic cases |
| 5 | Location change preserves history | `HistoryRecordingTest` (on-device, runs in CI) |
| 6 | Backup / restore round-trip with media | `BackupArchiveTest`: format-3 round trip (photos + voice + categories + history + searches); format 2 still decodes |
| 7 | Widget shortcuts work | Device check (launcher + RemoteViews need a phone) |
| 8 | Airplane-mode full functionality | `OfflineMlKitTest` (CI, emulator, no INTERNET permission); CI refuses any APK with the permission |

## Languages

Arabic (forced — the interface is Arabic regardless of the phone's language) with an English base file. To add a language: copy `app/src/main/res/values/strings.xml` to `values-<code>/strings.xml`, translate it, and add the language to `TranslationsTest` with its plural forms. The test (and CI) fails on missing strings, mismatched placeholders or missing plural forms.

## Contributing

Issues and pull requests are welcome. Every PR is built and tested by **Android CI**; please make sure its check is green. Dependency updates arrive weekly as grouped Dependabot PRs.

Found a security problem? Please report it privately; see [SECURITY.md](SECURITY.md).

## License

Copyright 2026 foxsoft2005 (original Stash) and contributors

Licensed under the [Apache License, Version 2.0](LICENSE). You may use, modify and distribute this code, including commercially, as long as you keep the license and copyright notices and state your changes. It comes with no warranty.
