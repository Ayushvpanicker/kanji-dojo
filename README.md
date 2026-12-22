# Kanji Dojo (漢字道場)

Interactive JLPT N3 & N4 kanji vocabulary flashcard app — available as both a **Web app** (React 19 + TypeScript + Tailwind CSS v4) and a **native Android app** (Kotlin + Jetpack Compose + Material 3).

## Download & Install for Android

- **Direct APK Download**: [Download `kanji-dojo.apk`](https://github.com/Ayushvpanicker/kanji-dojo/raw/main/apk/kanji-dojo.apk) (~20.5 MB, Android 8.0+ / API 26+, v1.2.0)
- **Latest GitHub Release**: [Releases page](https://github.com/Ayushvpanicker/kanji-dojo/releases/latest)
- **Repository file**: [`apk/kanji-dojo.apk`](apk/kanji-dojo.apk)
- **SHA-256**: `87adf41bbeb03e5437c00e3a64c7522d37f3e439b90327697c7457e2242347cb`

> **Note on private repository access:** While this repository is set to **Private**, you must be signed into GitHub on your Android phone (or added as a collaborator) to download the APK. To share a public one-tap download link with anyone, switch repository visibility to **Public** under *Settings -> General -> Danger Zone*.

### Sideloading Steps (Android)

1. Tap **[Download `kanji-dojo.apk`](https://github.com/Ayushvpanicker/kanji-dojo/raw/main/apk/kanji-dojo.apk)** on your Android phone (or open [`apk/kanji-dojo.apk`](apk/kanji-dojo.apk) and tap **Download raw file**).
2. Open the downloaded `kanji-dojo.apk` from your browser downloads or **Files** app.
3. If prompted, tap **Settings** and enable **Allow from this source** (Install unknown apps) for your browser or file manager.
4. Tap **Install**, then **Open**.

*(This build is signed with the Android debug key, so Play Protect may show a standard "Unrecognized app" prompt — tap **More details -> Install anyway** if you built or downloaded it directly from this repository.)*

## Features

- **Offline N3 & N4 Dataset**: 376 N3 kanji (20 chapters), 200 N4 kanji (20 chapters), 2,456 unique vocabulary cards, 1,671 example sentences, and 539 kanji stroke-order definitions.
- **3D Spaced-Repetition Flashcards**: SM-2 scheduling (`Again` / `Hard` / `Good` / `Easy`), horizontal swipe gestures (`Prev`/`Next` unflipped, `Again`/`Good` flipped), prominent kana reading on flip, font style switching (`Mincho` / `Brush` / `Maru`), furigana toggle, starring, Undo, and Hanko stamp feedback.
- **Animated Stroke-Order Replay**: Tap any kanji chip to inspect readings, meaning, related words, and step-by-step SVG stroke playback.
- **Study Modes**:
  - **Flashcards** with Japanese pronunciation (`TextToSpeech` / Web Speech API)
  - **Sentence Forge** (fill-in-the-blank context cloze quiz)
  - **Kanji Rush** (6-pair matching sprint with `60s Blitz` combo mode & `Chill` mode)
  - **Vocab Explorer** (instant search across kanji, kana, romaji, and English)
- **Japanese Theme & Companion**: Paper & Ink light mode, Sumi dark mode, *Seigaiha* / drifting sakura backdrop, and the animated **Chibi Kitsune Sensei** (`コン先生`).

## Building Locally

### Web App

```bash
npm install
npm run dev       # local dev server
npm test          # Vitest suite
npm run build     # production build
```

### Android App

Requires **JDK 21** (or 17) and **Android SDK 36**.

```bash
cd android
./gradlew testDebugUnitTest assembleDebug
```

The generated APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`.

## Publishing a Release APK via GitHub Actions

This repo includes [`.github/workflows/android-release.yml`](.github/workflows/android-release.yml). To build and publish a downloadable GitHub Release automatically:

```bash
git tag v1.0.0
git push origin v1.0.0
```

Or run it manually from **Actions -> Build & Release Android APK -> Run workflow**.
