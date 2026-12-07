# NexPlayerTV Changelog

Full history of the TV builds, v1.0 to v2.2. TV only — the phone flavor
stays at 1.1 (versionCode 9) throughout; phone v2.0 is deferred.

**This release — v2.0** (versionCode 18): the attached APK is the v2.0 TV
build, release-signed with the same key as v1.0, so it installs over v1.0
as an update.

- File: `nexplayer-2.0-tv-release.apk` — 50,331,196 bytes (48.0 MB)
- SHA-256: `fe234bf50ee965e974e5d3d5ef943c7ebe1dfad3c5cd4ff1fc4232c7ee520538`
- Package: `neel.nex.player` · minSdk 21 · targetSdk 34
- Source on `main` is now v2.2 (versionCode 20) — v2.1 and v2.2 are
  version-only bumps with no code changes, so this v2.0 APK is the
  latest build.

Install note: installs over v1.0–v1.9 (same key, higher versionCode).
If a debug build is installed, uninstall it first (signature change —
saved SMB login, favorites and history are lost on uninstall; sign in
again once). Play Protect may show "App scan recommended" once for the
signing key — tap "Scan app", or install via ADB. Restart the TV once
if the old banner still shows.

---

## v2.2 — version-only bump (source, no build)

- TV flavor: versionName `2.2`, versionCode **20** (above 2.1 code 19).
- No code changes, no new APK. About / Home About row / TV About card
  read the version dynamically, so a future 2.2 build shows "NexPlayer
  2.2" / "v2.2" on its own. Phone flavor untouched at 1.1 / code 9.

## v2.1 — version-only bump (source, no build)

- TV flavor: versionName `2.1`, versionCode **19** (above 2.0 code 18).
- No code changes, no new APK. Phone flavor untouched at 1.1 / code 9.

## v2.0 — USB/OTG storage card + Permissions & setup wizard

APK: `nexplayer-2.0-tv-release.apk` — 48.0 MB, versionCode **18**,
SHA-256 `fe234bf50ee965e974e5d3d5ef943c7ebe1dfad3c5cd4ff1fc4232c7ee520538`.
Confirmed working on the 4K Android TV.

### Added — USB/OTG storage card (ported from original VLC)

- A "USB storage" card appears on Home (Browsing row) **only while a
  USB/OTG drive is plugged in and mounted** — plug it in, the card pops
  up with no restart needed; unplug it and the card disappears. The
  card never appears for internal storage or SMB, only real removable
  volumes.
- Ported from original VLC (`ExternalMonitor` — mount/unmount/eject
  broadcasts plus USB attach/detach, with a `/storage` fallback scan).
  Volumes are listed via `StorageManager` (removable + mounted +
  readable), labelled with the drive's own name.
- Tapping the card browses the drive like any other folder — same
  listing, same resolution badges, same resume / favorites / Up-next
  behaviour, same player and VLC decoding.
- Unplug safety: if you are browsing a USB folder and the drive is
  removed, the app shows "USB storage removed" and goes back Home —
  no crash, no stuck screen.
- APK install from local files: APKs in USB/internal folders are now
  listed too, and tapping one installs it the same way as from SMB
  (confirm dialog, install-unknown-apps gate, download-to-Downloads,
  real error messages) — no login, no SMB involved.

### Added — Permissions & setup wizard (Settings)

- Settings has a new "Permissions & setup" entry opening a 3-step
  wizard: **1. Storage** (live all-files / media access state, grant
  from here), **2. SMB User Mode** (saved servers, open the existing
  SMB setup to change the login), **3. USB / OTG** (attached devices
  and mounted volumes, live refresh, and what to do when a drive is
  attached but not mounted). D-pad usable throughout.
- The wizard reuses the existing screens and flows — nothing rebuilt.
  Leaving it never wipes or resets anything; a step only changes when
  you act on it.
- The monitor, wizard and local-APK code live in shared source, so the
  phone build reuses them later — only the phone Home wiring for the
  USB card is still to do.

### Not changed

Home cards stay 196×126dp, 3 file rows per screen, redesigned favorites
popup with focusable rows, SMB browsing/auth/saved login, media listing
and order, resolution badges, badges-only, favorites, resume, APK
install from SMB, Up-next prompt + per-folder subtitle memory +
Up-next chip, Downloads fix, diagnostics, background JCIFS
construction, anti-aliased corners, player, subtitles/audio, themes,
focus/selection. Streams stays deleted. Phone flavor untouched.

## v1.9 — fixed the v1.8 regressions

APK: `nexplayer-1.9-tv-release.apk` — 47.9 MB, versionCode **17**,
SHA-256 `12c5a19ce1cff5b91d26ce30500dbcf3fd470da345914152bb3386bf9cf4a2c7`.

### Fixed — Favorites popup: only CANCEL was selectable (v1.8 regression)

- The v1.8 popup used a `ListView` whose rows only answer
  `state_focused`, while list selection sets `state_selected` — so the
  rows never showed a focus ring and the D-pad could only ever reach
  CANCEL.
- Fixed: the rows are now real focusable views in a plain layout, with
  an explicit focus chain — Down moves through every favorite row to
  CANCEL, Up moves back, the first row takes focus when the popup
  opens, and OK on a row opens that folder. Behaviour otherwise
  identical.

### Fixed — corners distorted everywhere; clean and sharp now

- Root cause, measured: the nine-patch corner assets were drawn with
  no anti-aliasing — hard 1px staircases on every arc edge. At the
  smaller v1.8 card size the staircase read as wavy, distorted
  corners on every card, row and button.
- Fixed: **every TV nine-patch asset redrawn at 4× supersample, then
  downscaled to native size with LANCZOS** — real anti-aliased arc
  edges. The output assets stay at their exact native size (**0%
  upscale**, inside the 5–7% cap); the supersampled drawing is what
  makes the edges clean and sharp.
- Card assets now render 1:1 at the v1.8 size (392×252px native for
  196×126dp @2x) with **zero** stretch compression in their main use.
  Same colours, same 18dp radius, same 6px ring / 2px hairline, same
  concentric-corner rule. All asset self-checks passed (anti-aliased
  edges present in every rounded corner, stroke thickness, stretch
  zones only on straight middles).
- The v1.8 sizes are unchanged (home cards 196×126dp, file rows 104dp,
  3 per screen).

### Not changed

No behaviour changes: home cards stay ~30% smaller, 3 file rows per
screen, the redesigned favorites popup look, SMB, badges, favorites,
resume, APK install, Up-next + subtitle memory + chip, Downloads fix,
diagnostics, background JCIFS construction, player, themes, focus
elsewhere. Streams stays deleted.

## v1.8 — cosmetic: smaller home, denser rows, redesigned favorites popup

APK: `nexplayer-1.8-tv-release.apk` — 47.9 MB, versionCode **16**,
SHA-256 `ed704ede21e1f4c7e684f974500fdff79230f1d8228e37d59670d296f92ca3c3`.

### Changed — home cards ~30% smaller

- Home cards 280×180dp → **196×126dp** (exactly 70% linear), with
  icon, padding and text scaled to match so nothing is cramped or
  clipped. Same layout, same order, same rows, same D-pad focus.
  Corner radius stays asset-defined (18dp), so inside/outside corners
  stay concentric.

### Changed — folder rows smaller, 3 per screen

- File rows 134dp → **104dp** tall (smaller thumbnails, tighter
  padding, slightly smaller text), so 3 episodes fit on one screen
  instead of 2. Badges and the Up-next chip stay fully visible.
  Grid mode scaled to match. Same list, same order, same tap /
  long-press behaviour.

### Changed — favorites popup redesigned

- The old flat grey system dialog is gone. New custom dialog: white
  rounded card using the same nine-patch asset as the home cards,
  blue star + "Favorites" title, rows with the same 3dp blue focus
  ring as every card/button, and CANCEL as a proper blue primary pill.
  Same behaviour: same list, tap opens the favorite, CANCEL / Back
  dismisses. Every visible surface reuses a designed image asset —
  no XML shapes.

### Not changed

Cosmetic only — no behaviour changes at all. Phone flavor untouched.

## v1.7 — the real fix: APK install from SMB finally works

APK: `nexplayer-1.7-tv-release.apk` — 47.9 MB, versionCode **15**,
SHA-256 `b0c9223491261e36727a40dfaeaf63f5f402a9369f64eef19db6f2c092617098`.
Confirmed on the TV: the APK now downloads and installs/updates
successfully from SMB.

### Fixed — `NetworkOnMainThreadException` (the proven cause)

- The v1.6 diagnostics showed the exact exception for all three
  construction attempts: `NetworkOnMainThreadException`. JCIFS
  context construction does a network lookup
  (`InetAddress.getLocalHost()`) inside `new BaseContext(...)`, and
  Android forbids any network operation on the main thread — but the
  app built its JCIFS client in activity field initializers, which run
  on the UI thread. The exception was swallowed (v1.2–v1.5) or
  recorded (v1.6), the context stayed null, and every JCIFS call
  failed with a misleading error. It was never a login problem, never
  a network problem — the credentials were fine all along.
- Fixed: **the JCIFS context is now built on a background daemon
  worker thread** — the constructor only stores the properties and
  starts the thread, and does no network work. Every JCIFS use waits
  for the context (up to 10 s, background threads only — a main-thread
  caller never waits, so this can never freeze the app).
- Belt-and-braces: the device's own LAN IPv4 address is set as the
  JCIFS `laddr` (both `netbios.laddr` and `smb.client.laddr`), so
  construction never needs the hostname lookup at all. No IP is ever
  hardcoded — the address is enumerated from the device itself.

### Changed — diagnostics dialog trimmed

- The v1.6 dialog had grown very long (three full stack traces
  repeating). Now the dialog shows a short one-line summary per
  attempt, and the full detail goes only into the diagnostics text
  file. The dialog fits a TV screen again.

### Not changed

All v1.2–v1.6 features intact. Phone flavor untouched.

## v1.6 — found the proven root cause of the APK-install failure

APK: `nexplayer-1.6-tv-release.apk` — 47.9 MB, versionCode **14**,
SHA-256 `94849f57ed94e8a40598467bcefdcdf8fa0971b7618d15784693aef1ab1d7532`.

### Fixed — the null JCIFS context, surfaced instead of swallowed

- The v1.5 diagnostics video showed the same error on **every** step:
  `NullPointerException ... CIFSContext.getUrlHandler() on a null
  object reference`. Every JCIFS call failed identically before ever
  reaching the server, because the JCIFS context was never created —
  its construction threw, the exception was swallowed silently, and
  the context stayed null.
- Fixed: the construction exception is now stored, logged and shown
  in the diagnostics (instead of swallowed); construction **retries**
  with three attempts in order (full properties → minimal properties
  → jcifs-ng's standard default context), each sanity-checked, and a
  null context now produces a clear "JCIFS context could not be
  started" error instead of a misleading NPE.
- No more silent swallow left in the constructor.

### Not changed

All v1.2–v1.5 features intact. Phone flavor untouched.

## v1.5 — diagnostic build for the APK-install failure

APK: `nexplayer-1.5-tv-release.apk` — 47.9 MB, versionCode **13**,
SHA-256 `daca44031c9241d9141ffbe5c5b3ff2b928b84701744cb9de573ae7343329f16`.

### Added — on-screen diagnostics (no more blind fixes)

- v1.4 did not change the symptom, so v1.5 stopped guessing and made
  the TV **tell us what is failing, on screen**: when an APK stat or
  download fails, a D-pad-usable dialog shows the failing step, the
  exception, host/share/path, the username used and where it came
  from, whether a saved login exists, and the JCIFS config in effect.
  The confirm dialog also gains a Details button.
- Variant probing: on stat failure it tries, in order, the host
  as-listed with the login, the host replaced by its IP, and guest —
  recording each outcome. A variant that works is used for the
  download; nothing installs unless fully downloaded and validated.
- Listing diagnostics: the JCIFS folder-listing outcome is now
  recorded instead of swallowed, so the dialog shows whether JCIFS
  fails for the whole folder or only for one file.
- Same diagnostics as a file: `Downloads/NexPlayer-apk-diagnostics.txt`
  (plain text, no passwords), so it can be opened on the TV or
  photographed.

### Not changed

Everything v1.2–v1.4 added, plus all v1.0–v1.3 behaviour. The
diagnostics dialog only ever appears when an APK stat/download fails.
Phone flavor untouched.

## v1.4 — fixed the APK-install download failure + ask for any missing permission

APK: `nexplayer-1.4-tv-release.apk` — 47.9 MB, versionCode **12**,
SHA-256 `014c568180284d9eeddf5be10ca70116a59f4f3402e4a4f940c9e820beb5c992`.

### Fixed — the login was never reaching the download

- Symptom: the APK listed fine, but the confirm dialog showed
  "Size: Unknown" and the download failed. Root cause: browsing and
  downloading kept **separate logins** — libVLC's native login dialog
  stores the login in libVLC's own keystore, which nothing ever wrote
  into the app's own saved logins, so the download tried guest /
  anonymous credentials and the server refused.
- Fixed: the login is resolved before **any** download call — passed-in
  credentials first, then the saved login for that host. If no login
  is on file at all, the sign-in dialog appears **before** any
  download is attempted. The confirm dialog now shows the real size
  instead of "Unknown" whenever a saved login exists.

### Changed — download to the TV first, never install straight from SMB

- The APK is downloaded to the TV's internal storage first
  (app-private Downloads dir, no storage permission needed), validated
  there, then copied into the public Downloads folder via MediaStore
  and handed to the system installer from that copy — with the
  FileProvider staging file as fallback. The cache dir stays only as
  the last fallback.

### Added — ask for any missing permission first

- The flow now checks **every** permission its path needs, in plain
  words, before downloading: the "Install unknown apps" gate (kept
  from v1.2), and storage permission on Android 8 and below where it
  is needed. All-files access is never requested for the download —
  it does not need it.

### Added — real error messages

- Failures are now classified and named: sign-in rejected, file gone,
  permission denied, download interrupted, not a valid APK — instead
  of one generic toast for everything. Failures are also logged, and
  the user stays in the folder with no crash and no lost position.

### Not changed

SMB browsing/auth/saved login, media listing, badges, favorites,
resume, Up-next prompt + subtitle memory + chip, player, themes,
focus. Streams stays deleted. Phone flavor untouched.

## v1.3 — "Up next" prompt + per-folder subtitle memory + Up-next chip

APK: `nexplayer-1.3-tv-release.apk` — 47.9 MB, versionCode **11**,
SHA-256 `b45365084750f1b693085b516f6eb06345e1c70d835b4855188f9bb80e791102`.

### Added — "Up next" prompt when the player closes back to the folder

- After coming back from the player, an offer appears with the next
  episode's name: **Play next** (default focus) or **Stay here**.
  Back dismisses it; it never auto-plays, never fires for the last
  episode, a one-video folder, APKs or audio, and never appears when a
  folder is simply opened. Playing the next episode chains to the one
  after. TV dialog uses image assets (blue primary pill / rounded
  card) with the focus ring inside the same outline.

### Added — per-folder subtitle track memory

- When you manually pick a subtitle track in an episode, that track's
  **name** is remembered for the episode's folder — the next episodes
  in the same folder auto-select the same-named track. Per-folder and
  independent; picking "Disable track" is remembered too (later
  episodes start with subtitles off). If the stored track is missing
  in an episode, it falls back to the preferred-language default and
  the next pick becomes the new folder preference. Audio tracks
  untouched.

### Added — Last-played chip says "Up next" when watched

- If the last-played episode in a folder is finished, the chip points
  at the next episode and says "Up next" + its name; tapping it plays
  that episode. If the episode was only stopped part-way, the chip
  keeps saying "Last played" and resumes it.

### Not changed

Resume, favorites, SMB, badges, badges-only, the v1.2 APK-install
feature, player, subtitles/audio loading, themes, focus. Phone flavor
untouched at 1.1 / code 9.

## v1.2 — install APKs from the SMB share

APK: `nexplayer-1.2-tv-release.apk` — 47.9 MB, versionCode **10**,
SHA-256 `386b58f4f633d15293cfa063c8a9b0163f9a3fbae0eed9e211e1ef298f26ef63`.

### Added — APK files visible in SMB folders + install

- `.apk` files in SMB folders are listed (merged in from a folder
  listing, with their real size) with a package icon and an
  "APK • size" subtitle. Local listings still show media only, so APK
  rows only ever arise from SMB folders.
- APK rows are distinct and never playable: no video frame, no
  resolution badge, no history badge, never in All Videos / favorites
  / resume / Last-played. Tapping one opens the install flow — it
  never reaches the player.
- Install flow (user-initiated only, nothing installs silently):
  confirm dialog first (name + size); "Install unknown apps" gate
  with a plain-words explanation and Open Settings if not allowed;
  download on a background thread with a "Downloading…" dialog;
  sanity check (non-empty + readable as an APK); then the system
  installer opens via FileProvider. Any failure shows a short toast
  and stays in the folder — no crash, no lost position.
- Manifest: `REQUEST_INSTALL_PACKAGES`, FileProvider exposing **only**
  the `apk-install` cache folder — nothing else.

### Reverted — TV-only scope

- The first pass also bumped the phone flavor to 1.2/10 and built a
  phone 1.2 APK. That was reverted: the phone APK and its log were
  deleted, the phone flavor and default config went back to 1.1/9,
  and the TV release was rebuilt. v1.2 is TV only.

### Not changed

SMB browsing/auth/saved login, media listing, badges, favorites,
resume / next-episode, Last-played chip, player, subtitles/audio,
themes, focus/selection. Streams stays deleted.

## v1.1 — version-only bump

- Both flavors: versionName `1.1`, versionCode **9** (above v1.0 code 7
  and the phone-final 1.0 code 8, so 1.1 installs over either).
- About now shows just "NexPlayer 1.1" — the stale "(phone test
  build)" suffix is gone — and the TV home About card shows "v1.1".
- No functional change, no new APK built for the repo (the v1.0 APKs
  are untouched).

## v1.0 — first TV release

APK: `nexplayer-1.0-tv-release.apk` — 47.9 MB, versionCode **7**,
SHA-256 `8e381c558647b8ae79cab9ebbfdade03cf0c80f473fcc9ef7880951daddcd671`.
Release-signed with a new key (RSA 4096, valid 2026-12-06 to
2054-04-23) — every later update uses this same key.

### Added

- **Leanback TV home** — Favorite + All Videos rows, Browsing, Other,
  D-pad navigation with a focus ring that follows the card's rounded
  corners.
- **D-pad player** — OK play/pause, Left/Right ±10s, Menu for
  subtitles/audio/layout panels, focusable seek bar (±3 min).
- **SMB, the VLC way** — server discovery on the LAN, share/folder
  browsing with real libVLC, the native VLC login dialog, credentials
  stored in the libVLC keystore and reused silently.
- **Favorites** — star any folder to pin it on Home.
- **Smart resume & next episode** — resumes at the exact second you
  stopped (unless in the last 3 minutes), opening a folder lands on
  the next unwatched episode, each folder has its own Last-played tab.
- **Resolution badges** — every video shows 4K / 1080p / 720p / SD by
  the shorter side, from parsed video-track metadata. No thumbnails
  are generated over SMB.
- **VLC-faithful decoding** — per-file hardware decoding, VLC's
  deblocking (from the device's own CPU specs), skip-frame/idct off,
  `audio-resampler soxr`, network caching tuned for SMB (5000 ms).
  White theme by default, dark theme in Settings.
- **Performance work for low-end TVs** — history reads cached instead
  of re-parsed per row, no repeat resolution parses for known badges,
  fewer allocations while scrolling, SMB scan threads 48 → 16, dead
  resources removed, and a release-lint fix (three TV selector XMLs
  deleted — they referenced nine-patch PNGs of the same name).
- **Polish from TV testing (tv1–tv6)** — TV banner uses the stock icon
  with the white background expanded to the full 16:9 banner (the
  dark-banner attempt was reverted — it did not look good), welcome
  screen seamless and minimal with a compact centered CONTINUE button,
  SIGN IN button icon next to its text, SMB setup focus that actually
  lands, focus rings that blend with no outline trace.

### Removed — Streams deleted entirely

- Network streams are removed completely — it did not work and is not
  needed.

### Not added, deliberately

- No minify / resource shrinking (the libVLC AAR ships no ProGuard
  rules — R8 could strip JNI-bound methods), no `largeHeap`, no video
  filters, no Chromecast, no forced deinterlace.

---

## Troubleshooting

- **No sound?** Go to Settings → Audio output and change it to
  **OpenSL ES**.
- **USB drive not showing?** The USB card only appears while a drive
  is plugged in and readable — unplug it and the card goes away.
- **APK won't install from the share?** The app asks for the install
  permission when needed; if the download fails, the on-screen Details
  show the exact error, and the same text is saved to
  `Downloads/NexPlayer-apk-diagnostics.txt`.
