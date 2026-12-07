# NexPlayerTV Changelog

TV changes from v1.7 to v2.2. TV only — the phone flavor stays at 1.1
(versionCode 9) throughout; phone v2.0 is deferred. The v1.0 release has
its own changelog, and the v1.1–v1.6 builds (the APK-install diagnosis
journey) are left out here.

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
