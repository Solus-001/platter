<div align="center">

# PLATTER

### Drop the Needle. Own Your Music.
**A 32-Bit HD Pixel Vinyl Player for Android — Powered by 15 Handcrafted Ghostty & Signature Themes.**

[![Android 11–16](https://img.shields.io/badge/Android-11--16%20(API%2030--36)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Solus-001/platter/releases/latest)
[![15 Handcrafted Themes](https://img.shields.io/badge/Themes-15%20Handcrafted%20Palettes-CBA6F7?style=for-the-badge&logo=windowsterminal&logoColor=1E1E2E)](#15-handcrafted-ghostty--signature-themes)
[![Hi-Bit Pixel UI](https://img.shields.io/badge/UI-32--Bit%20HD%20Pixel%20Art-FAB387?style=for-the-badge)](#tactile-high-bit-pixel-turntable)
[![100% Local Audio](https://img.shields.io/badge/Playback-100%25%20Local%20Only-A6E3A1?style=for-the-badge)](#privacy-first--local-audio-only)
[![Kotlin + Compose](https://img.shields.io/badge/Kotlin-Jetpack%20Compose%20%2B%20Media3-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](#tech-stack)
[![Download APK](https://img.shields.io/badge/Download-Platter%20v1.1.0%20APK-E07A2E?style=for-the-badge&logo=github&logoColor=white)](https://github.com/Solus-001/platter/releases/latest)

**No streaming subscriptions. No algorithms. No clutter.**  
Just your local FLAC, WAV, AAC, and MP3 crates spinning on a razor-sharp tactile pixel turntable crafted with **Pixelify Sans**, **Silkscreen**, ordered Bayer dithering, and **Braun × Teenage Engineering** restraint.

</div>

---

<table>
  <tr>
    <td width="25%" align="center">
      <img src="docs/screenshots/turntable-mocha.png" alt="Platter Turntable Deck in Catppuccin Mocha" width="100%" /><br/>
      <sub><b>Catppuccin Mocha</b> · Turntable</sub>
    </td>
    <td width="25%" align="center">
      <img src="docs/screenshots/turntable-gruvbox-light.png" alt="Platter Turntable Deck in Gruvbox Light" width="100%" /><br/>
      <sub><b>Gruvbox Light</b> · Walnut Deck</sub>
    </td>
    <td width="25%" align="center">
      <img src="docs/screenshots/crates-tokyo-night.png" alt="Platter Crates Library in Tokyo Night" width="100%" /><br/>
      <sub><b>Tokyo Night</b> · Crate Digging</sub>
    </td>
    <td width="25%" align="center">
      <img src="docs/screenshots/stats-gruvbox-dark.png" alt="Platter Listening Stats in Gruvbox Dark" width="100%" /><br/>
      <sub><b>Gruvbox Dark</b> · Listening Stats</sub>
    </td>
  </tr>
</table>

---

## Why Platter?

Most local music players look like cluttered spreadsheets. Most pretty players are locked behind streaming walls.  
**Platter** was built as **Solus D. Monkey's first mobile app** to make playing the music *you already own* feel like opening a fresh pressing, dropping the needle, and watching the room light up.

### Tactile High-Bit Pixel Turntable
- **Real turntable kinematics**: Smooth motor-inertia platter rotation, articulated S-curve tonearm tracking from outer lead-in (`22°`) to run-out groove (`44°`), glowing stylus tip LED, and optional platter **strobe speed dots**.
- **Touch the wax**: Drag circularly on the spinning vinyl to **scratch & cue-scrub** with crisp haptic ticks, or tap/drag directly along the groove to drop the needle anywhere on the record.
- **33⅓ / 45 RPM & Pitch Fader**: Authentic speed switching plus a tactile `-8%` to `+8%` pitch slider powered by Media3 `PlaybackParameters`.
- **5 Collectible Vinyl Pressings**: *Classic Black*, *Translucent Amber*, *Album Splatter* (seamless 360° color splatter sampled from the cover!), *Cream Marble*, and *Midnight Blue*.
- **4 Machined Plinth Finishes**: *Dynamic Surface*, *Brushed Graphite*, *Warm Walnut*, and *Silver Aluminum* with laser-engraved `PLTR-01` chassis detail.
- **Tap-to-Artist Playlists (`PLAY` & `SHUFFLE`)**: Tap the Track Title or Artist on the turntable deck (or sleeve header) to open the artist's albums, crates, and full tracklist — each with **separate `PLAY` and `SHUFFLE` buttons** so you choose ordered spins or instant shuffle every time.
- **Home Screen Pixel Vinyl Widget**: Add **Platter Pixel Deck** (4×2 resizable, Android 11–16) to your launcher for a live theme-matched pixel turntable with album-art center label and **Prev / Play-Pause / Next** controls right from your home screen.
- **Effortless Deck Gestures**:
  - **Swipe Down** → Collapse the turntable back to your crates
  - **Swipe Up** → Flip the jacket to clean, full-sleeve synced lyrics
  - **Swipe Up (bottom-right corner)** → Open *Up Next on the Platter* queue from either view
- **Crisp Fine-Grained Pixel Engine**: Every icon (46 custom 16×16 pixel icons), stepped `2dp` bevel border, switch, slider, waveform scrubber, cover label, and typeface (**Pixelify Sans** + **Silkscreen**) is rendered sharp with `FilterQuality.None` and a 24 MB thread-safe LRU cache. Switch between **Hi-Bit 64**, **Crisp 48**, **Ultra 96**, or **Smooth** anytime.

---

### 15 Handcrafted Ghostty & Signature Themes
Forget bland defaults. Pick from a collector's shelf of **13 authentic Ghostty terminal palettes + 2 bespoke signature pressings (`Ash Mono` & `Coffee Paper`)** — plus **Album Art Adaptive** and **System Dynamic** — and watch every vinyl bevel, chart, lyric highlight, and button transform instantly:

| Dark Pressings | | Light Pressings | Adaptive |
| :--- | :--- | :--- | :--- |
| **Catppuccin Mocha** *(default)* | **Tokyo Night Storm** | **Coffee Paper** *(aged parchment)* | **Album Art Adaptive** |
| **Catppuccin Macchiato** | **Rosé Pine** | **Catppuccin Latte** | **System Dynamic** *(Android 12+)* |
| **Catppuccin Frappé** | **Kanagawa** | **Gruvbox Light** | |
| **Gruvbox Dark** | **Nord** · **Everforest** | | |
| **Tokyo Night** | **Dracula** · **Ash Mono** | | |

<table>
  <tr>
    <td width="50%" align="center">
      <img src="docs/screenshots/turntable-ash-mono.png" alt="Platter Turntable Deck in Ash Mono" width="66%" /><br/>
      <sub><b>Ash Mono</b> · Grayish-Ash Monochrome Dark</sub>
    </td>
    <td width="50%" align="center">
      <img src="docs/screenshots/turntable-coffee-paper.png" alt="Platter Turntable Deck in Coffee Paper" width="66%" /><br/>
      <sub><b>Coffee Paper</b> · Aged Coffee-Stained Parchment</sub>
    </td>
  </tr>
</table>

---

### Synced Lyrics & Automatic Missing Cover Art
- **Smart On-Phone Lyrics Lookup**: Automatically checks in priority order:
  1. Locally saved downloaded lyrics (`filesDir/lyrics_cache/`)
  2. Sibling `.lrc` / `.txt` files next to your audio (`song.lrc`, `Lyrics/`, `/storage/emulated/0/Lyrics/`)
  3. **Embedded tags** read safely under Scoped Storage (FLAC Vorbis `LYRICS`/`SYNCEDLYRICS`, MP3 ID3v2 `USLT`, MP4/M4A `©lyr`)
- **Clean Full-Sleeve Experience**: Flip the sleeve and *just read the lyrics* — zero telemetry clutter competing with the verses.
- **Offline-Forever Online Fallback**: If a local song has no lyrics, Platter searches **LRCLIB** (falling back to **lyrics.ovh**), downloads the `.lrc` / `.txt`, and saves it permanently on-device so future spins work 100% offline. Supports both synced tap-to-seek lyrics and clean unsynced verses!
- **Automatic Missing Album Covers**: When local tracks lack embedded/MediaStore artwork, Platter fetches crisp cover art from iTunes Search (with MusicBrainz / Cover Art Archive fallback), caches it locally on-device, and automatically extracts palette swatches for dynamic theming and peeking vinyl sleeves.

---

### Deep On-Device Listening Stats
Every real spin is logged **locally in Room** (never leaves your phone!) and transformed into an expressive pixel analytics dashboard:
- **Hero Bento Grid**: Total listening time & spins, Today's listening time & daily average, Longest & current streak (days), and Longest continuous sitting (duration, track count & date — automatically merges sessions with ≤15 min gaps).
- **Listening Rhythm**: Most active day of the week, peak time window (`Late Night · 10 PM`), pixel-stepped **7-day Mon–Sun bar chart**, and **24-hour activity histogram**.
- **Rankings & Discovery**: *Most Listened-To Songs*, *New Favorite Songs*, *Favorite Music Artists*, and *Most Listened-To Genres* with proportional share bars.

---

### Hardware Audio Lab & Smart Local Crates
- **5-Band Hardware Equalizer** (`60 Hz` · `230 Hz` · `910 Hz` · `3.6 kHz` · `14 kHz`, `-12 dB` to `+12 dB`) with animated pixel-stepped frequency response curve, custom Braun/TE rectangular fader caps, **7 presets** (*Vinyl Warmth*, *Audiophile*, *Deep Bass*, *Vocal Presence*, *Late Night*, *Flat*, *Custom*), and **Sub-Bass Boost**.
- **Procedural Vinyl Surface Warmth**: Optional real-time `AudioTrack` analog warmth generator (subtle pink noise + soft dust pops + gentle motor rumble) scaled cleanly to your taste.
- **Playback Craft**: Gapless playback, adjustable crossfade (`0s–12s`), and sleep timer (`15m` / `30m` / `45m` / `60m`) with smooth 5-second fade-out.
- **Crate Digging Library**: 3D-tilted swipeable hero sleeve carousel, albums with **Side A / Side B** track splits, folders browser (built for local audiophiles!), artists, custom user crates, instant search, and **Built-In Demo Vinyl Crates** (with synthesized warm Rhodes audio) so you can test the deck before granting permissions.
- **9-Criteria Sorting**: Sort tracks, albums, artists, folders, and crates ascending or descending by **Date Added**, **Duration**, **Title**, **Artist**, **Album**, **Release Year**, **Most Played**, **Audio Quality/Bitrate**, or **File Size**.

---

<table>
  <tr>
    <td width="25%" align="center">
      <img src="docs/screenshots/lyrics-tokyo-night.png" alt="Synced Lyrics Flip in Tokyo Night" width="100%" /><br/>
      <sub><b>Tokyo Night</b> · Clean Lyrics</sub>
    </td>
    <td width="25%" align="center">
      <img src="docs/screenshots/audio-lab-mocha.png" alt="Audio Lab 5-Band EQ in Catppuccin Mocha" width="100%" /><br/>
      <sub><b>Catppuccin Mocha</b> · Audio Lab</sub>
    </td>
    <td width="25%" align="center">
      <img src="docs/screenshots/studio-themes-mocha.png" alt="Ghostty Theme Gallery in Studio" width="100%" /><br/>
      <sub><b>Ghostty Gallery</b> · Studio</sub>
    </td>
    <td width="25%" align="center">
      <img src="docs/screenshots/about-rose-pine.png" alt="About Tab in Rosé Pine" width="100%" /><br/>
      <sub><b>Rosé Pine</b> · About Platter</sub>
    </td>
  </tr>
</table>

<p align="center">
  <img src="docs/screenshots/crates-latte.png" alt="Crates Library Light in Catppuccin Latte" width="24%" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/artist-playlists-sheet.png" alt="Tap-to-Artist Playlists Sheet with Play and Shuffle buttons" width="24%" />
  &nbsp;&nbsp;
  <img src="docs/screenshots/mini-bar.png" alt="Floating Mini Turntable Bar in Mocha and Latte" width="44%" />
</p>

---

## Privacy First — Local Audio Only

> **Platter plays 100% local audio files on your device — zero audio streaming, zero accounts, zero analytics, zero ads.**
>
> `INTERNET` and `ACCESS_NETWORK_STATE` permissions are used **exclusively** to fetch missing album artwork and lyrics for your local songs (and can be toggled off anytime in **Studio → Deck & Theme**). Everything downloaded is cached permanently on your phone so your library stays fast and offline-ready.

---

## Download & Install

### Option 1 — Direct APK (`v1.1.0`)
1. Download **`Platter-v1.1.0.apk`** from the [**Latest GitHub Release**](https://github.com/Solus-001/platter/releases/latest).
2. Open it on your Android 11+ (API 30–36) phone and allow installation from your browser/files app.
3. Grant local audio permission to spin your own FLAC/MP3 crates — or tap **Spin Demo Crates** to test the turntable immediately!

### Option 2 — Install via `adb`
```bash
adb install -r Platter-v1.1.0.apk
adb shell am start -n dev.platter.vinyl/.MainActivity
```

### Option 3 — Build from Source
Requires **JDK 21** and **Android SDK 36** (`platforms;android-36`, `build-tools;36.0.0`):
```bash
git clone https://github.com/Solus-001/platter.git
cd platter
./gradlew testDebugUnitTest assembleDebug assembleRelease
```
- **Tests**: 48 unit tests across 10 suites (`ArtistPlaylistsAndWidget`, `LibrarySorter`, `ListeningStatsCalculator`, `LrcParser`, `OnlineLyricsFetcher`, `OnlineArtworkFetcher`, `TurntableMath`, `PixelArtEngine`, 15-theme WCAG contrast, and Crate logic).
- **APKs**: `app/build/outputs/apk/debug/app-debug.apk` & `app/build/outputs/apk/release/app-release.apk`.

---

## Tech Stack

| Layer | Libraries & Craft |
| :--- | :--- |
| **Language & UI** | Kotlin 2.2 · Jetpack Compose (Material 3) · `Pixelify Sans` & `Silkscreen` · Custom `PixelArtEngine` (24 MB LRU) |
| **Audio Engine** | AndroidX Media3 (`ExoPlayer` + `MediaSessionService`) · `AudioTrack` procedural crackle · `Equalizer` / `BassBoost` DSP |
| **Local Data** | Room 2.8 (crates, favorites, play history, sessions, lyrics/art caches) · DataStore Preferences · Scoped Storage `MediaStore` |
| **Artwork & Lyrics** | Coil 3 (local URI only) · AndroidX Palette · Pure-Kotlin FLAC/ID3v2/MP4 lyrics parser · LRCLIB / iTunes / MusicBrainz cache |
| **Testing** | JUnit 4 · Kotlin Coroutines Test · Robolectric 4.18 |

---

## Creator

<div align="center">

**Platter v1.1.0 — Artist Playlists & Home Screen Widget**

Made with care by **Solus D. Monkey**  
GitHub: [**@Solus-001**](https://github.com/Solus-001) · Repository: [**Solus-001/platter**](https://github.com/Solus-001/platter)

Licensed under the [MIT License](LICENSE).

</div>
