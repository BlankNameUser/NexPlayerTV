# NexPlayerTV

NexPlayer for Google TV — a personal VLC-based video player for Android TV,
focused on playing movies and series from an SMB share. It does the SMB part
well — auto-discovery on the LAN, browsing with real libVLC, saved logins —
instead of the fancy extras other players pile on.

This is a personal project, so it may not meet everyone's requirements.

NexPlayerTV auto-discovers the server on your Wi-Fi, signs in once, remembers
the login, and plays everything with real VLC codecs — 1080p series, 4K HDR
movies — through a clean Leanback home screen made for the TV.

Package: `neel.nex.player` · Current version: **1.1** (Dec 2026,
versionCode 9) · TV v1.0 release APK was 47.9 MB, SHA-256
`8e381c558647b8ae79cab9ebbfdade03cf0c80f473fcc9ef7880951daddcd671`

This is the TV variant. The same project also has a phone flavor, but this
repo is the TV source — the phone source lives in the separate NexPlayer repo.

v1.1 is a version-only change over v1.0: versionName 1.1, versionCode 9
(9 is above the phone-final 1.0's code 8, so 1.1 installs over it).
About now shows just "NexPlayer 1.1" — the stale "(phone test build)"
suffix is gone — and the TV home About card shows "v1.1".

## Features

- **Leanback TV home** — Favorite + All Videos rows, Browsing, Other, D-pad
  navigation with a focus ring that follows the card's rounded corners.
- **D-pad player** — OK play/pause, Left/Right ±10s, Menu for
  subtitles/audio/layout panels, focusable seek bar (±3 min with Left/Right).
- **SMB, the VLC way** — server discovery on the LAN, share/folder browsing
  with libVLC (`ParseNetwork | DoInteract`), the native VLC login dialog,
  credentials stored in the libVLC keystore. Saved logins are reused silently.
- **Favorites** — star any folder to pin it on Home.
- **Smart resume & next episode** — playback resumes at the exact second you
  stopped (unless you're in the last 3 minutes), opening a folder lands on
  the next unwatched episode, and each folder has its own Last-played tab.
- **Resolution badges** — every video shows its resolution (4K / 1080p /
  720p / SD) by the shorter side, from parsed video-track metadata.
  No thumbnails are generated over SMB.
- **VLC-faithful decoding** — per-file hardware decoding, VLC's deblocking
  (`avcodec-skiploopfilter`), skip-frame/idct off, `audio-resampler soxr`,
  network caching tuned for SMB (5000 ms).
- **Streams deleted** — network streams are removed entirely, it doesn't
  work and isn't needed.

## Tech

- Engine: prebuilt libVLC **3.6.5** AAR (`org.videolan.android:libvlc-all:3.6.5`, VLC 3.0.22) — real VLC codecs, all formats kept.
- SMB discovery: JCIFS-ng 2.1.10 (discovery only); browsing is libVLC.
- TV: Leanback 1.0.0. Language: Java · AGP 8.5.2 · compileSdk / targetSdk 34 · minSdk 21.
- Tested on a 4K Android TV.

## Troubleshooting

- **No sound?** Go to Settings → Audio output and change it to **OpenSL ES**.

## Build

Requirements: JDK 17, Android SDK with platform 34 + build-tools 34.0.0,
Gradle 8.14.1.

```bash
./restore-assets.sh   # decodes the binary assets (icons, TV banner, nine-patches, Gradle wrapper)
./gradlew assembleTvRelease
# APK: app/build/outputs/apk/tv/release/app-tv-release.apk
./gradlew assembleTvDebug   # debug TV build
```

`local.properties` (with `sdk.dir`) is intentionally not in the repo — create it
or set `ANDROID_HOME`. The release keystore is not in the repo either; without
it the release build stays unsigned. The Gradle wrapper jar is restored by
the script above.

## Layout

```
app/src/main/java/neel/nex/player/   # activities, SMB client, player, adapters
app/src/main/res/                    # shared layouts, themes, drawables
app/src/tv/java/neel/nex/player/     # TV-only: Leanback home, presenters
app/src/tv/res/                      # TV-only layouts, banner, nine-patch focus assets
app/src/phone/                       # phone flavor (kept in the project, not the TV focus here)
docs/NEXPLAYER_SPEC.md               # full spec + v1–v17 / tv1–tv6 build/test history
docs/FINAL_BUILD.md                  # v1.0 final build notes (decoding, optimizations, signing)
binary-assets/                       # binary files, base64-encoded (see below)
```

## Why the binary assets are base64

This backup was pushed through the GitHub API, which only carries UTF-8 text,
so the binary files (launcher PNGs, TV banner, nine-patch PNGs, Gradle wrapper
jar) are stored base64-encoded under `binary-assets/` with `restore-assets.sh`
to decode them back. Nothing else is encoded — all source is plain text.

## License

GPLv2 — NexPlayer is built on VLC. See `LICENSE`.
