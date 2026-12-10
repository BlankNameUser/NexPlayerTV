# NexPlayerTV

NexPlayer for Google TV — a personal VLC-based video player for Android TV,
focused on playing movies and series from an SMB share. It does the SMB part
well — auto-discovery on the LAN, browsing with real libVLC, saved logins —
instead of the fancy extras other players pile on.

This is a personal project, so it may not meet everyone's requirements.

NexPlayerTV auto-discovers the server on your Wi-Fi, signs in once, remembers
the login (encrypted in the Android Keystore), and plays everything with real
VLC codecs — 1080p series, 4K HDR movies — through a clean Leanback home
screen made for the TV. It copies fast too: the SMBJ copy engine moves files
with 16 parallel workers and multi-credit large requests. Plug in a USB
drive and a USB storage card appears too — unplug it and it's gone.

Package: `neel.nex.player` · Current version: **4.0.0** (Dec 2026,
versionCode 38) · Latest published release is v3.5.5 (49.1 MB, SHA-256
`7c3d1bc90a9e82d9d351bf44eb3af5ba3774ef365c0eda880989661485ec7963`) —
the 4.0.0 source is on `main`, a 4.0.0 release is not published yet.

This is the TV variant. The same project also has a phone flavor, but this
repo is the TV source — the phone source lives in the separate NexPlayer repo.

## What's new since v1.1

- **Install APKs from the share (v1.2–v1.7)** — tap an APK in any SMB folder
  and it downloads and installs/updates it, with on-screen error details if
  it fails. v1.7 fixed the real cause of the early failures: the SMB library
  was being started on the UI thread (`NetworkOnMainThreadException`), so it
  now starts on a background thread using the TV's own LAN address.
- **Up-next + subtitle memory (v1.3)** — an Up-next chip on the next episode,
  and subtitle choices remembered per folder.
- **Smaller, denser home (v1.8–v1.9)** — home cards ~30% smaller so three
  episode rows fit on one screen, and the favorites popup redesigned. v1.9
  fixed the v1.8 regressions: favorite rows are focusable again, and the
  corners are redrawn anti-aliased at native size instead of distorted.
- **USB/OTG storage (v2.0)** — a USB storage card appears on Home only while
  a drive is plugged in, ported from original VLC's `ExternalMonitor`.
  Browse and play from the drive like any other folder.
- **Permissions & setup wizard (v2.0)** — Settings has a wizard to manage
  storage, SMB User Mode and USB permissions, so the setup can be changed
  later instead of being fixed at first run.
- **v2.1 / v2.2** — version-only bumps, no other changes.
- **Delete, copy & multi-select (v2.3–v2.5)** — delete files and folders
  (long-press OK), copy files and folders between Internal, SMB and OTG
  with the fast parallel engine, TV-style multi-select with Select all.
- **Audio player (v2.3)** — songs open in a proper audio player with a
  queue; no background play.
- **Dimm theme (v2.4–v2.5.1)** — a warm theme replacing the broken dark
  mode: coral pink, warm ivory, cream, muted sage, warm charcoal text,
  deep-coral focus rings. v2.5 fixed it reaching Home and the copy dialog.
- **v2.5.2** — version-only bump, no other changes.
- **v2.5.3** — 30-second history auto-save (TV only) + Up-next only
  when the episode genuinely ended.
- **v2.5.4** — the hardcoded author values are gone from the scan,
  sort, naming and setup code: scans start from the real Wi-Fi
  gateway, one shared server sort, discovered names only, no more
  `TR3000` / `sda1` guesses, share name typed once and remembered.
  (One leftover: the TV setup layout still prefills the old host —
  see CHANGELOG.)
- **v3.0** — phone 2.5.7–3.2 ported to TV, with one cut: the Favorite
  heading is a plain label (no panel opens from it) and the
  horizontal favorites row is the favorites UI — D-pad scrolling,
  sharp solid selectors. All Videos moved to Browsing as a real flat
  newest-first list with TV-keyboard search. Speed, delete and copy
  fixes ported, plus pin-order favorites.
- **v3.0.1** — All Videos header search + grid buttons no longer
  touch (8dp gap); "Scan network for servers" row removed from
  Local Network; About now says Dimm theme in Settings.
- **v3.3** — SMB server/share rows get the same 8dp gap as folder
  rows.
- **v3.3.1** — selection actions (Select all / Delete / Copy) moved
  from the top bar to a side panel that appears only while selecting;
  D-pad Right jumps onto it, Left returns to the list.
- **v3.3.2** — side-panel focus rings recoloured to the theme focus
  colour (blue in White, deep coral in Dimm), with a new Dimm danger
  focused asset.
- **v3.3.3** — the 3.3.2 ring fix corrected: Delete's ring in Dimm was
  still blue (main theme, not the TV one), now deep coral like the
  others; and the ring is drawn around the fill, so the pill is
  pixel-identical focused and unfocused — only the ring appears.
- **v3.5.4** — phone 3.4–3.5.4 ported to TV: saved SMB logins encrypted
  in the Android Keystore, SMB2/3 by default (up to SMB 3.1.1) with
  Prefer SMB 1 kept as an escape hatch, the SMBJ copy engine
  (smbj 0.14.0, signing off, SMB 2.1, 16 workers x 512 KB both ways)
  with jcifs fallback, minSdk 23. Hotfix (code 36): SMBJ copy handles
  share DELETE and the thumbnail stream always closes, so a copied
  file can be deleted while a handle is open. Phone-only on purpose:
  no background TransferService, no audio service — TV copies run in
  the foreground. TV speeds with the new engine have not been measured
  yet (the phone hit 63–66 MB/s stable both ways on the same router).
- **v3.5.5** — phone 3.5.5 ported to TV: the watch history is capped at
  1,000 entries (oldest pruned on save) and backed up before every save
  (`history_json_bak`), so one corrupt history can no longer wipe every
  resume position. Delete hotfix carried over; nothing else changed.
- **v4.0.0** — phone 4.0/4.0.1 ported to TV: [Chitrarthrai](https://github.com/chitrarthrai)'s
  VideoIndex (MediaStore All Videos), SecretStore (Keystore AES-GCM login
  sealing, JSON server store), NexLog, three new settings, and the
  security-review fixes, plus the god-activity split adapted for TV
  (`BrowserActivity` 2,825 → 1,578 lines). Same screen, same behaviour —
  and the TV's Local Network list stayed intact through the migration.

## Features

- **Leanback TV home** — Favorite + All Videos rows, Browsing, Other, D-pad
  navigation with a focus ring that follows the card's rounded corners.
- **All Videos, indexed** — the local All Videos list comes from the
  MediaStore catalogue (`VideoIndex`, by
  [Chitrarthrai](https://github.com/chitrarthrai)), so videos in deeper
  folders that the old folder walk never reached now show up.
- **D-pad player** — OK play/pause, Left/Right ±10s, Menu for
  subtitles/audio/layout panels, focusable seek bar (±3 min with Left/Right).
- **SMB, the VLC way** — server discovery on the LAN, share/folder browsing
  with libVLC (`ParseNetwork | DoInteract`), the native VLC login dialog,
  credentials sealed with a Keystore AES-256-GCM key (`SecretStore`, by
  [Chitrarthrai](https://github.com/chitrarthrai)) and stored as JSON
  entries, excluded from backup and device transfer, and SMB2/3 by
  default (up to SMB 3.1.1) with a *Prefer SMB 1* toggle kept as an escape
  hatch for old SMB1-only servers. Saved logins are reused silently.
- **USB storage** — plug in a USB/OTG drive and a card appears on Home;
  browse and play from it like any other folder. Unplug it and it's gone.
- **Install APKs from the share** — tap an APK in an SMB folder to download
  and install/update it, with on-screen error details if it fails.
- **Audio player** — songs open in a proper player with a queue; no
  background play.
- **Copy & delete files** — delete files and folders, copy between
  Internal, SMB and OTG with the fast SMBJ parallel engine (16 workers,
  multi-credit large requests, jcifs fallback), with multi-select and
  Select all.
- **Dimm theme** — a warm theme (coral, ivory, cream, sage) that replaces
  dark mode on TV.
- **Setup wizard** — a permissions & setup wizard in Settings (storage, SMB
  User Mode, USB) so the setup can be changed later — plus the new settings:
  verbose / debug logs, playback history on/off, and show videos in
  `.nomedia` folders.
- **Favorites** — star any folder to pin it on Home.
- **Smart resume & next episode** — playback resumes at the exact second you
  stopped (unless you're in the last 3 minutes), opening a folder lands on
  the next unwatched episode, and each folder has its own Last-played tab.
  The history is capped at 1,000 entries (oldest pruned on save) and backed
  up before every save, so one corrupt history can no longer wipe every
  resume position.
- **Up-next & subtitle memory** — an Up-next chip on the next episode, and
  subtitle choices remembered per folder.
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
- SMB discovery: JCIFS-ng 2.1.10 (discovery only); browsing is libVLC; copy engine is SMBJ 0.14.0 with jcifs fallback.
- TV: Leanback 1.0.0. Language: Java · AGP 8.5.2 · compileSdk / targetSdk 34 · minSdk 23.
- Tested on a 4K Android TV.

## Troubleshooting

- **No sound?** Go to Settings → Audio output and change it to **OpenSL ES**.
- **USB drive not showing?** The USB card only appears while a drive is
  plugged in and readable — unplug it and the card goes away.
- **APK won't install from the share?** The app asks for the install
  permission when needed; if the download fails, the on-screen Details
  show the exact error.

## Build

Requirements: JDK 17, Android SDK with platform 34 + build-tools 34.0.0,
Gradle 8.14.1.

```bash
chmod +x gradlew restore-assets.sh   # fresh clones: GitHub stores these without the executable bit
./restore-assets.sh   # decodes the binary assets (icons, TV banner, nine-patches, Gradle wrapper)
./gradlew assembleTvRelease
# APK: app/build/outputs/apk/tv/release/app-tv-release.apk
./gradlew assembleTvDebug   # debug TV build
```

`local.properties` (with `sdk.dir`) is intentionally not in the repo — create it
or set `ANDROID_HOME`. The release keystore is not in the repo either; without
it the release build stays unsigned. So a build from this repo is functionally
identical to the released APK but unsigned — it cannot install over the
released APK without uninstalling first (different signature), and it reports
the version on `main` (currently 4.0.0), not the version of the attached
release APK. The Gradle wrapper jar is restored by the script above.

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

## Credits

- **[Chitrarthrai](https://github.com/chitrarthrai)** — collaborator since
  Dec 2026. What he implemented:
  - **VideoIndex** — local All Videos through the MediaStore catalogue, so
    videos in deeper folders show up.
  - **SecretStore** — saved SMB passwords sealed with a Keystore AES-256-GCM
    key (his own rewrite of the earlier encrypted-prefs encryption), with
    servers stored as JSON entries in `nexplayer_logins.xml`, excluded from
    backup and device transfer.
  - **NexLog** — the app's own logging.
  - **Three new settings** — verbose / debug logs, playback history on/off,
    show videos in `.nomedia` folders.
  - **Security review** (`docs/SECURITY_REVIEW_3.4.md`) and its fixes — copy
    path-traversal checks, no plain-text SMB passwords, hashed password
    fingerprint in diagnostics, `vlc.log` cleanup, private APK staging, no
    symlink following.
  - **The JSON saved-server store + migration** — logins carried over from
    the 3.4–3.5.5 encrypted file, the pre-3.4 plain prefs, and the
    unreleased feature-branch store.

  What we changed on top of his work (4.0.0): the god-activity split
  adapted for TV (`BrowserActivity` 2,825 → 1,578 lines, with `ItemSource`,
  `SelectionManager`, `SearchFilter` and `PlaybackLauncher` as own classes,
  keeping the TV side-panel selection, Dimm tint and TV audio path), and
  the 4.0.1 migration fix that reads the released encrypted logins first
  so the Local Network list stays intact.

Built on [VideoLAN](https://www.videolan.org/)'s libVLC and the VLC for Android
open-source project.

## License

GPLv2 — NexPlayer is built on VLC. See `LICENSE`.
