# NexPlayer v1.0 — FINAL release build (2026-12-07)

The final build. Not a debug build. Both flavors are version **1.0**,
versionCode **7**, signed with the new NexPlayer release key.

- TV: `~/workspace/android/tv-vlc/nexplayer-1.0-tv-release.apk`
  — 50,232,394 bytes (~47.9 MB), SHA-256
  `8e381c558647b8ae79cab9ebbfdade03cf0c80f473fcc9ef7880951daddcd671`
- Phone: `~/workspace/android/tv-vlc/nexplayer-1.0-phone-release.apk`
  — 48,960,354 bytes (~46.7 MB), SHA-256
  `c30eba4ef96ca8a79d57c490249c3ba9d5b3b14f6257f65b6242ebec87353da9`
- Build logs: `build-final-tv.log` (BUILD SUCCESSFUL in 29 s),
  `build-final-phone.log` (BUILD SUCCESSFUL in 48 s), 0 `error:` lines.
- Not tested on a real device — no device on this VM. Neel tests on
  his Haier (TV) and phone.

Everything in tv6 is in here unchanged (SIGN IN icon next to the text,
SMB setup focus that actually lands, pair with no outline trace,
Streams deleted, Home cards / buttons / row colour from tv5). The only
changes vs tv6 are the decoding additions (A), the optimizations (B),
the lint fix (C) and the release signing + version (D) below.

## A. VLC decoding bits adopted (Task A)

Reference: `~/workspace/android/vlc-android/application/resources/src/main/java/org/videolan/resources/VLCOptions.kt`
(`libOptions`, `setMediaOptions()`, `getDeblocking()`), engine
`org.videolan.android:libvlc-all:3.6.5` (VLC 3.0.22 core).
All new options were verified REGISTERED in this AAR before adding
(the v8 lesson — a malformed option makes libvlc_new return NULL):
option names occur in the arm64-v8a `libvlc.so` from the built APK:
`avcodec-skiploopfilter` x1, `avcodec-skip-frame` x1,
`avcodec-skip-idct` x1, `audio-time-stretch` x1, `audio-resampler` x2,
`soxr` present (73 refs), `mediacodec-dr` x1, `omxil-dr` x1; and
`Media.setHWDecoderEnabled(boolean, boolean)` exists in the AAR's
`classes.jar` (verified with `javap`).

Added to `PlayerActivity.buildOptions()` (playback only — the browsing
LibVLC in `VlcSmb` is untouched; browsing decodes no frames):
1. `--avcodec-skiploopfilter <N>` — VLC's exact form (option + separate
   value argument). N comes from `deblockingValue()`, a port of VLC's
   `getDeblocking()`: ARMv6/MIPS -> 4; >2 cores AND (max freq >= 1200 MHz
   OR BogoMIPS >= 1200) -> 1; anything else or unreadable specs -> 3
   (VLC's else branch, also the fallback on any read failure).
   Specs are read from `/proc/cpuinfo` (+
   `/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq`, falling back
   to the largest `cpu MHz` line). On Neel's Haier (quad-core, >1.2 GHz)
   this returns 1 — VLC's own default for a fast device.
2. `--avcodec-skip-frame 0` and `--avcodec-skip-idct 0` — frame skip
   stays OFF, VLC's default when its frame-skip pref is off. Skipping
   frames would trade picture for CPU on a 4K TV that does not need it.
3. `--audio-time-stretch` and `--audio-resampler soxr` — VLC's forms.
4. Per-media hardware decoding in `startPlayback()`, exactly like
   VLC's `setMediaOptions()`: Full/Decoding ->
   `media.setHWDecoderEnabled(true, true)`; Disabled ->
   `(false, false)`; "auto" -> NO call (VLC leaves the defaults).
   Decoding-only also adds VLC's exact media options
   `:no-mediacodec-dr` and `:no-omxil-dr`. This is IN ADDITION to the
   global `--avcodec-hw=any`, not a replacement — VLC passes both.

KEPT exactly as they were: `--avcodec-hw=any` (Full default),
`--aout=audiotrack` default with OpenSL ES selectable,
`--network-caching` min 5000 + `--file-caching=3000` (deliberate SMB
tuning for the router's bursty USB reads — NOT dropped to VLC's lower
default), `--no-video-title-show`, `--freetype-rel-fontsize` in VLC's
exact forms (16/19/13) + bare `--freetype-bold`, SMB options as-is.
The v9 full -> minimal fallback is unchanged, and the minimal set
deliberately does NOT contain the new options — if the full set is
ever rejected, the retry is the proven v7 set.

NOT added (per brief, and per the standing no-video-filters rule):
`--video-filter`, hqdn3d, postproc, any DNR/MPEG NR, forced
deinterlace, `--vout` override, Chromecast sout options, HRTF, replay
gain, soundfont, preferred-resolution, `--audiotrack-session-id`,
`--subsdec-encoding`, `--stats`, the full freetype colour/outline/
shadow set. Nothing was left out for lack of registration — every
item in 1–3 above was proven registered; the rest were excluded by
the brief, not by doubt.

## B. Code check + safe optimizations (Task B)

### Applied
1. **HistoryStore JSON cache** (`HistoryStore.java`) — every
   `resumePosition` / `isWatched` / `nextUnwatchedIndex` call used to
   re-read the whole history JSON from SharedPreferences and re-parse
   it, and `MediaAdapter` calls both per row per bind while
   `nextUnwatchedIndex` calls `isWatched` per video — scrolling a
   74-episode folder re-parsed the full history O(n^2) times. Now the
   parsed object is cached in memory and only re-parsed when the
   stored raw string actually changed (the raw-string read is a cheap
   in-memory lookup), so a position saved by the player's own
   HistoryStore instance is visible to the browser's instance the
   moment it comes back — no stale resume/watched badges. First
   version of this cache (plain, unvalidated) would have gone stale
   across instances and was corrected to the raw-string-validated
   form before building.
2. **ThumbnailLoader: no repeat resolution parse**
   (`ThumbnailLoader.java`) — `loadBackground()` used to run a full
   libVLC parse (up to 8 s, synchronized on the single browsing
   instance) for EVERY bind of an uncached row, even when the badge
   was already known. Now the parse is skipped when the resolution is
   already in the memory cache or in the `.res` sidecar next to the
   disk-cached frame. Same label, same sidecar — only the redundant
   network parse is gone. This is also why badges were slow to appear
   (~40 s in the v16 test recording): the parses queued behind each
   other on the one browsing instance.
3. **MediaAdapter bind allocations** (`MediaAdapter.java`) — badge
   colours are now `static final int` constants instead of
   `Color.parseColor("#...")` per badged row per bind, and the click /
   long-click listeners are set once in the ViewHolder constructor
   (reading a `current` item field updated in `onBindViewHolder`)
   instead of allocating two new listeners per row per bind. Same
   callback, same item; only the allocation is gone. (The now-unused
   `android.graphics.Color` import was removed.)
4. **SMB scan thread pool 48 -> 16** (`SmbClient.java`,
   `scanServers()`) — 48 concurrent probe threads each hold a socket
   + a full thread stack; pure overhead on a 2 GB TV for a 300 ms
   probe. Worst case is unchanged in practice: 254 hosts x 300 ms /
   16 threads is ~4.8 s, inside the 12 s `awaitTermination`. Same
   hosts probed, same timeout, same result. (`scanServersQuick`
   already used min(hosts, 8) — untouched.)
5. **Dead resources removed** — 4 drawables with zero references
   anywhere (not even by name): `btn_player_pill.xml`,
   `ic_chevron.xml`, `ic_close.xml`, `thumb_placeholder.xml`
   (the last only ever mentioned in comments); 12 strings with zero
   references (`all_set_title`, `start_btn`, `section_favorites`,
   `section_audio`, `other_refresh`, `pin_favorite`,
   `unpin_favorite`, `up_next`, `resume`, `watched`, `display_list`,
   `display_grid` — the adapter uses the literals "Up next" /
   "Resume" / "Watched", not these). Verified unreferenced with grep
   over all java + xml (`R.string.*` and `@string/*` both checked).
   `ThumbnailLoader.stop()` stays — it is a deliberate documented
   no-op guard against re-adding background playback, not dead code.

### Considered and REJECTED (with reason)
- **R8 / minify / resource shrinking: REJECTED.** The libvlc-all
  3.6.5 AAR ships NO consumer ProGuard rules (AAR contains only
  R.txt, classes.jar, res, assets — no proguard.txt), and R8 could
  strip JNI-bound libvlc Java methods or break MediaPlayer callbacks.
  The size win would be tiny (the APK is ~50 MB, mostly native .so)
  and a broken final build is worse than a slightly larger one.
  `minifyEnabled false` + `shrinkResources false` are set explicitly
  in the release build type.
- **`android:largeHeap`: REJECTED.** Masks leaks instead of fixing
  them, and a 2 GB TV may not grant it; the app's real memory use is
  already bounded (8 MB thumbnail mem cache, 50 MB disk cache).
- **Changing `--network-caching` / `--file-caching`: REJECTED.** The
  5000/3000 ms values are deliberate SMB tuning for the router's
  bursty USB reads (v7); VLC's lower default would reintroduce
  stalls. Out of scope for this round.
- **Removing `ThumbnailLoader.stop()` / `header_frost.xml` /
  launcher icon PNGs: REJECTED.** `stop()` is a documented guard;
  `header_frost` is still used by the phone flavor (phone-only frost
  — the TV dex has 0 references, verified); launcher PNGs are the
  adaptive-icon foreground/background.
- **Touching UI, SMB flow/auth, saved logins, favorites, the min-side
  badge rule, Last-played, player controls/seek, themes, the sign-in
  dialog, Streams deletion, or the tv5/tv6 focus fixes: REJECTED
  across the board** — any optimization that would touch those was
  skipped, per the brief. Nothing in this list was changed.

### Reviewed, already correct (no change)
- `PlayerActivity.onDestroy()` releases player (detachViews, release)
  and LibVLC, and removes all handler callbacks; `startPlayback()`
  releases the previous player/engine before rebuilding. One LibVLC
  instance for browsing (`VlcSmb`), one per playback — no duplicates.
- Thumbnail mem cache is bounded (min(maxMemory/8, 8 MB)), disk cache
  pruned to 50 MB, frames scaled to 320 px wide before caching.
- No new services, background work, network calls, or blur anywhere.

## C. Release-lint fix (found by the release build itself)

The first `assembleTvRelease` FAILED at `lintVitalTvRelease` (debug
builds never run it): `ResourceCycle` — the TV selectors
`btn_pair_left.xml`, `btn_pair_right.xml`, `field_bg.xml` each
referenced a nine-patch PNG **of the same resource name**
(`@drawable/btn_pair_left` etc.). On the Haier the density-qualified
PNG won at runtime, so tv4–tv6 worked and the selectors were
effectively dead there; on any other density the selector would
reference itself. Fix: the three selector XMLs are DELETED. The
names `field_bg` / `btn_pair_left` / `btn_pair_right` now resolve
unambiguously to the nine-patch PNGs — exactly what the TV used at
runtime in tv4–tv6, and exactly what tv6's `wireTvFocusRing`
(`getIdentifier` by name) already targets. Layouts and the focus
swap are untouched. The other TV selectors (`btn_primary` ->
`btn_tv_primary`, `btn_white` -> `btn_tv_white`, `tv_card_bg` ->
`tv_card`) already used distinct names and were fine. Lint passes
on the release build now.

## D. Release signing (Task C)

- Keystore: `~/workspace/android/tv-vlc/release.keystore` (PKCS12,
  mode 600) — NEW key, not the debug key. Alias `nexplayer`,
  RSA 4096, self-signed, valid 2026-12-06 to 2054-04-23.
- Passwords: ONLY in `~/workspace/android/tv-vlc/release-signing.properties`
  (mode 600). Both files are gitignored (`.gitignore` in
  `~/workspace/android/tv-vlc/` and in `nexplayer/`). No password
  appears in this file, the spec, any log, or the GitHub backup.
  (PKCS12 ignores a separate key password, so keyPassword =
  storePassword in the properties file.)
- Signing: `release` signingConfig in `app/build.gradle`,
  flavor-agnostic, reads the local properties file; the build stays
  unsigned rather than failing if the file is absent.
- Certificate fingerprints (the key itself, not the passwords):
  - SHA-256: `24:65:93:78:64:64:10:61:6E:A6:37:00:69:95:A7:30:D6:18:E0:B3:87:91:18:3B:38:75:28:3A:56:BB:8F:DA`
  - SHA-1: `6F:40:58:A3:92:86:D2:75:32:73:B2:E1:77:3D:4A:B6:FD:6E:11:92`
  - DN: `CN=NexPlayer, O=NexPlayer, C=BD`
- IMPORTANT: keep this keystore safe. Every future update must be
  signed with THIS key, or Android will refuse to install it over
  v1.0 (different signature = different app). If it is lost, the
  only recovery is uninstall + reinstall (losing saved logins,
  favorites and history) under a new key.

## Verification (all done on the built release APKs)

- `apksigner verify` passes on BOTH: v1 (JAR) true, v2 true, 1
  signer, DN `CN=NexPlayer, O=NexPlayer, C=BD`, cert SHA-256
  `24659378646410616ea637006995a730d618e0b38791183b3875283a56bb8fda`
  (matches the keystore above — NOT the Android Debug key).
  (The META-INF `*.version` warnings are standard unprotected
  metadata files, not a verification problem.)
- aapt2: TV — package `neel.nex.player`, versionCode 7, versionName
  `1.0`, minSdk 21, targetSdk 34; leanback launcher
  `TvHomeActivity` (banner `res/gU.png`) + phone `MainActivity`;
  `android.software.leanback` required, touchscreen NOT required.
  Phone — same package/version, `MainActivity` launcher only, no
  leanback launcher. Banner extracted from the TV APK: 1280x720,
  corners pure white (255,255,255) — the tv3 white banner, unchanged.
- Dex (both APKs): 0 `SmbThumbnailer`, 0 `StreamsActivity`, 0
  `RenderScript`/`BlurView`/`RenderEffect`; TV dex 0 `header_frost`
  (phone dex has 1 — the phone-only frost, expected, not a TV
  violation); phone dex 0 `TvHomeActivity` (no TV code in the phone
  build). New decoding code present in both dexes:
  `setHWDecoderEnabled` (2 refs), `deblockingValue` (1),
  `avcodec-skiploopfilter`, `avcodec-skip-frame`,
  `audio-time-stretch`, `audio-resampler`, `:no-mediacodec-dr`,
  `:no-omxil-dr` all present.
- Debug APKs untouched (SHA-256 before and after):
  `nexplayer-v17-phone-debug.apk` `71186e96…`,
  `nexplayer-v6-tv-debug.apk` `8933f31f…`.
- Nothing pushed to GitHub. The repo still holds the v17 phone
  state; a fresh snapshot push (new key is NOT in the repo — the
  keystore/properties live outside the source tree) is a separate
  decision for Neel.

## Test checklist for Neel (Haier + phone)

Install with `adb install -r nexplayer-1.0-tv-release.apk` (TV) /
`nexplayer-1.0-phone-release.apk` (phone). NOTE: this is the first
release-signed build, so (a) it installs OVER the debug builds
(versionCode 7 > tv6's 7? — NO: tv6 debug was ALSO versionCode 7.
A release-signed APK with the SAME versionCode but a DIFFERENT
signature will NOT install over the debug build — Android refuses
a signature change. Uninstall the debug NexPlayer first, then
install v1.0. Saved logins / favorites / history live in app data
and will be lost on uninstall; the SMB server itself is unaffected
— just sign in again once. If Neel wants to keep his data, the
alternative is to keep using the tv6 debug build; the release build
is the final one going forward.) (b) Play Protect may show its
"App scan recommended" prompt once for the new signing key — tap
"Scan app", or install via ADB to skip it. (c) Restart the TV once
if the old banner still shows.
Then: (1) playback smooth incl. 4K HDR files, no new stutter or
frame drops vs tv6; (2) SMB browsing, saved login, auto sign-in,
CONTINUE -> Home all still work; (3) D-pad focus/seek (+-3 min on
the seek bar), subtitles/audio panels, dark theme; (4) SIGN IN icon
next to the text, SMB setup focus rings, pair corners blend with no
trace; (5) no Streams card anywhere; (6) episode badges appear
FASTER than tv6 now (no repeat parses) — check a 74-episode folder;
(7) resume / "Up next" / "Watched" badges correct after playing
and returning to the folder.
