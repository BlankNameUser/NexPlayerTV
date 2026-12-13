<p align="center">
  <img src="docs/app-icon.png" width="128" height="128" alt="NexPlayer TV icon">
</p>

# NexPlayer TV

A personal VLC-based video player for Android TV, made for playing movies
and series from an SMB share.

It finds the server on your Wi-Fi, signs in once, remembers the login
encrypted, and plays everything with real VLC codecs — 1080p series,
4K HDR movies — on a clean Leanback home screen made for the TV.

Package: `neel.nex.player` · Current version: **5.0.2** (Dec 2026,
versionCode 50) · Latest release: [v5.0.2](https://github.com/BlankNameUser/NexPlayerTV/releases/tag/v5.0.2).

The phone version lives in the separate [NexPlayer](https://github.com/BlankNameUser/NexPlayer) repo.

## What's new in 5.0.2

- Subtitles anchored inside screen during Fill/zoom.
- Skip, Hardware and Subtitle size dialogs selectable.

Full history: [CHANGELOG.md](CHANGELOG.md).

## Features

- **Leanback home** — Favorite + All Videos rows, Browsing, Other, D-pad
  navigation with a focus ring that follows the card's rounded corners.
- **All Videos, indexed** — from the MediaStore catalogue, so videos in
  deeper folders show up.
- **D-pad player** — OK play/pause, Left/Right ±10s, Menu for
  subtitles/audio/layout panels, focusable seek bar.
- **SMB, the VLC way** — LAN discovery, share/folder browsing with libVLC,
  the native VLC login dialog, logins sealed with a Keystore AES-256-GCM
  key and stored as JSON, SMB2/3 by default (up to 3.1.1) with a *Prefer
  SMB 1* toggle for old servers.
- **Smart resume** — resumes at the exact second you stopped (unless in
  the last 3 minutes), opens a folder on the next unwatched episode, and
  remembers subtitles per folder. History is capped at 1,000 entries and
  backed up, so one corrupt history can't wipe every resume position.
- **Audio & subtitle memory** — your audio and subtitle picks are
  remembered per file, by track name, so a manual pick (or "Disable
  track") survives reopening. Capped at 1,000 entries, backed up like
  History. Audio picks also carry forward across the whole folder, so
  the next episode plays the same audio without picking again.
- **Resolution badges** — 4K / 1080p / 720p / SD by the shorter side, from
  parsed video-track metadata.
- **Copy & delete** — delete files and folders, copy between Internal, SMB
  and OTG with the fast SMBJ parallel engine, multi-select with Select all.
- **USB storage** — plug in a USB/OTG drive and a card appears on Home;
  unplug it and it's gone.
- **Install APKs from the share** — tap an APK in an SMB folder to download
  and install it.
- **Audio player** — songs open in a proper player with a queue.
- **Dimm theme** — a warm theme (coral, ivory, cream, sage) that replaces
  dark mode on TV.
- **Setup wizard & settings** — permissions and SMB setup in Settings, plus
  verbose logs, history on/off, and show videos in `.nomedia` folders.
- **VLC-faithful decoding** — per-file hardware decoding, VLC's deblocking,
  network caching tuned for SMB.

## Tech

**SMB signing** — each SMB packet can carry a signature proving it
was not altered in transit. Signing costs speed, so three modes:
*Sign On* signs everything, safest and slowest. *Sign Off* signs
nothing, fastest. *Smart Sign* (default) signs browsing, login and
playback, and leaves bulk copy unsigned for full speed.

- Engine: prebuilt libVLC **3.6.5** (`org.videolan.android:libvlc-all:3.6.5`, VLC 3.0.22).
- SMB discovery: JCIFS-ng 2.1.10; browsing is libVLC; copy engine is SMBJ 0.14.0 with jcifs fallback.
- Java · AGP 8.5.2 · compileSdk / targetSdk 34 · minSdk 23 · Leanback 1.0.0.
- Tested on a 4K Android TV.

## Troubleshooting

- **No sound?** Settings → Audio output → **OpenSL ES**.
- **USB drive not showing?** The card only appears while a drive is plugged
  in and readable.
- **APK won't install from the share?** The on-screen Details show the exact
  error.

## Build

Requirements: JDK 17, Android SDK with platform 34 + build-tools 34.0.0,
Gradle 8.14.1.

```bash
./restore-assets.sh   # decodes the binary assets (icons, banner, nine-patches, wrapper)
./gradlew assembleTvRelease
# APK: app/build/outputs/apk/tv/release/app-tv-release.apk
```

`local.properties` (with `sdk.dir`) is not in the repo — create it or set
`ANDROID_HOME`. The release keystore is not in the repo, so a build from
here is unsigned and cannot install over a released APK without
uninstalling first.

Binary files (launcher PNGs, TV banner, nine-patch PNGs, Gradle wrapper jar)
are stored base64-encoded under `binary-assets/` — the GitHub API only
carries text — and `restore-assets.sh` decodes them back.

## Credits

- **[Chitrarthrai](https://github.com/chitrarthrai)** — collaborator since
  Dec 2026. He implemented VideoIndex, SecretStore, NexLog, the three new
  settings, the security review (`docs/SECURITY_REVIEW_3.4.md`) and its
  fixes (copy path-traversal checks, no plain-text SMB passwords, hashed
  password fingerprint, `vlc.log` cleanup, private APK staging, no symlink
  following), and the JSON saved-server store + migration. On top of his
  work we did the TV-adapted activity split and the migration fix that
  keeps the Local Network list intact.

Built on [VideoLAN](https://www.videolan.org/)'s libVLC and the VLC for Android
open-source project.

## License

GPLv2 — see `LICENSE`.
