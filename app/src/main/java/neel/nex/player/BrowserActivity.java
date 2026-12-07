package neel.nex.player;

import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.Toast;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Folder browser — internal storage, Local Network (SMB servers/shares) and
 * SMB shares. List + grid views, local thumbnails, next-episode
 * auto-highlight, pin-to-home favourites. v8: the blurred glimpse header
 * is DELETED (it was a 140dp band that showed a black cached frame —
 * "why does it exist?" — it served no purpose the list itself does not).
 */
public class BrowserActivity extends AppCompatActivity {
    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_URI = "uri";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_SMB_USER = "smb_user";
    public static final String EXTRA_SMB_PASS = "smb_pass";

    public static final int MODE_INTERNAL = 0;
    public static final int MODE_LOCAL = 1;
    public static final int MODE_SMB = 2;

    private int mode;
    private String currentUri;
    private String smbUser = "", smbPass = "";
    /** v1.4: APK tapped while no login was on file for its server —
     *  the sign-in dialog is showing; when it closes, install this
     *  APK with the login just typed instead of reloading the list. */
    private MediaItem pendingApkItem = null;
    private MediaAdapter adapter;
    private ThumbnailLoader thumbs;
    private HistoryStore history;
    private final SmbClient smb = new SmbClient();
    private RecyclerView listView;
    private TextView emptyView;
    private boolean showingShares = false;
    /** True while the current share listing is a guest-first attempt —
     *  an auth failure on it means "ask for credentials", not "give up". */
    private boolean guestFirstAttempt = false;
    private String sharesHost = "";
    /** Only auto-prompt for credentials once per server, so a wrong password cannot loop dialogs. */
    private boolean credPromptShown = false;
    /** v11: explicit "Sign in" action on the error screen (fix 1). */
    private android.widget.Button btnSignIn;
    /** v13: "Details" button — shows the full diagnostics wall in a
     *  dialog (with Copy) instead of dumping it on screen. */
    private android.widget.Button btnDetails;
    /** v13: full diagnostics text for the last failed listing, shown
     *  only behind the Details button — never on screen by default. */
    private String lastErrorDetails;
    /** v11: true while a listing is running — progress posts go to the empty view only then. */
    private boolean loading = false;
    /** v1-tv3 (TV only): the "Last played" chip (null on the phone —
     *  the view exists only in the TV browser layout). */
    private View lastPlayedChip;
    /** v1-tv3: the item the chip currently points at, if any. */
    private MediaItem lastPlayedItem;
    /** v1.3 (TV only): URI of the video just opened in the player.
     *  When the user comes back to this folder, the next episode in
     *  this folder is offered once (see maybeShowUpNext). Cleared the
     *  first time the reloaded list is shown after the return — so the
     *  offer appears at most once per return, and never when a folder
     *  is simply opened. Set only for videos (never APKs/audio). */
    private String returningFromPlayerUri = null;
    /** v2.0: USB mount/unmount monitor — if the volume this folder
     *  lives on is unplugged, go back Home instead of showing a
     *  dead folder. Registered in onResume, unregistered in onPause. */
    private BroadcastReceiver usbReceiver;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_browser);
        Intent intent = getIntent();
        mode = intent.getIntExtra(EXTRA_MODE, MODE_INTERNAL);
        currentUri = intent.getStringExtra(EXTRA_URI);
        String title = intent.getStringExtra(EXTRA_TITLE);
        smbUser = intent.getStringExtra(EXTRA_SMB_USER);
        smbPass = intent.getStringExtra(EXTRA_SMB_PASS);
        if (smbUser == null) smbUser = "";
        if (smbPass == null) smbPass = "";

        ((TextView) findViewById(R.id.tvTitle)).setText(title == null ? "" : title);
        listView = findViewById(R.id.mediaList);
        emptyView = findViewById(R.id.emptyView);

        history = new HistoryStore(this);
        thumbs = new ThumbnailLoader(this);
        adapter = new MediaAdapter(history, thumbs, new MediaAdapter.Listener() {
            @Override public void onClick(MediaItem item) { onItemClick(item); }
            @Override public void onLongClick(MediaItem item) { onItemLongClick(item); }
        });
        adapter.setSmbCreds(smbUser, smbPass);
        listView.setLayoutManager(new LinearLayoutManager(this));
        listView.setAdapter(adapter);
        // v1-tv3 (TV only): the list must never animate its rows while
        // the user navigates — the DefaultItemAnimator's change
        // animations (rebinds from the async badge/resolution updates)
        // are what made rows ghost and overlap on TV. No animator, and
        // a fixed size so the list never re-measures mid-navigation.
        if (TvUtil.isTelevision(this)) {
            listView.setItemAnimator(null);
            listView.setHasFixedSize(true);
        }
        // v1-tv3 (TV only): the "Last played" chip. Tapping it resumes
        // that episode (same path as tapping its row).
        lastPlayedChip = findViewById(R.id.lastPlayedChip);
        if (lastPlayedChip != null) {
            lastPlayedChip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (lastPlayedItem != null) onItemClick(lastPlayedItem);
                }
            });
        }
        btnSignIn = findViewById(R.id.btnSignIn);
        if (btnSignIn != null) {
            // v1.0-tv6 (Bug 1): key icon + "SIGN IN" as one centred unit
            // (was drawableStart: icon pinned to the far left edge).
            TvUtil.setKeyIconText(btnSignIn);
            btnSignIn.setVisibility(View.GONE);
            btnSignIn.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    // v15: sharesHost is empty when we are inside a
                    // folder (not at a server root) — fall back to the
                    // current folder's host, or the button does nothing.
                    String host = !sharesHost.isEmpty()
                            ? sharesHost : SmbClient.hostOf(currentUri);
                    if (host != null && !host.isEmpty()) askCredentialsForServer(host);
                }
            });
        }
        btnDetails = findViewById(R.id.btnDetails);
        if (btnDetails != null) {
            btnDetails.setVisibility(View.GONE);
            btnDetails.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (lastErrorDetails == null || lastErrorDetails.isEmpty()) return;
                    new AlertDialog.Builder(BrowserActivity.this)
                            .setTitle(R.string.browser_details_title)
                            .setMessage(lastErrorDetails)
                            .setPositiveButton(android.R.string.ok, null)
                            .setNeutralButton(R.string.browser_details_copy,
                                    new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int which) {
                                    ClipboardManager cm = (ClipboardManager)
                                            getSystemService(Context.CLIPBOARD_SERVICE);
                                    if (cm != null) cm.setPrimaryClip(
                                            ClipData.newPlainText("NexPlayer diagnostics",
                                                    lastErrorDetails));
                                    Toast.makeText(BrowserActivity.this,
                                            R.string.browser_details_copied,
                                            Toast.LENGTH_SHORT).show();
                                }
                            })
                            .show();
                }
            });
        }
        // v11 fix 5c: live progress while a listing runs.
        smb.setProgressListener(new SmbClient.ProgressListener() {
            @Override public void onProgress(final String step) {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (loading && emptyView != null) {
                            emptyView.setVisibility(View.VISIBLE);
                            emptyView.setText(step);
                        }
                    }
                });
            }
        });

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.btnViewMode).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleViewMode(); }
        });
        findViewById(R.id.btnPin).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { togglePin(); }
        });
        updatePinButton();
        load();
    }

    /** v1.4: result of the storage-permission ask from the APK
     *  install flow (Android 8 and below only — Android 10+ needs no
     *  storage permission for its own Downloads file). Granted: the
     *  download continues into the public Downloads folder. Denied:
     *  the download still goes ahead into the app-private Downloads
     *  dir, which needs no permission at all. */
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                                    int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        ApkInstaller.onStoragePermissionResult(this, requestCode, grantResults);
    }

    @Override protected void onResume() {
        super.onResume();
        // v15: the adapter's SMB credentials go stale after a sign-in
        // in this activity (askCredentialsForServer updates the
        // fields but the adapter kept the onCreate values — thumbnails
        // then loaded as guest and failed). Re-sync on every resume.
        syncAdapterCreds();
        updatePinButton();
        // Refresh badges (watched/resume) after coming back from the player.
        load();
        // v2.0: watch for the USB volume vanishing under this folder.
        usbReceiver = UsbStorageMonitor.register(this, new UsbStorageMonitor.Listener() {
            @Override public void onVolumesChanged(List<UsbStorageMonitor.UsbVolume> volumes) {
                onUsbVolumesChanged();
            }
        });
    }

    @Override protected void onPause() {
        super.onPause();
        UsbStorageMonitor.unregister(this, usbReceiver);
        usbReceiver = null;
    }

    /** v2.0: if this folder lives on a USB volume that was just
     *  unplugged, go back Home safely — no crash, no stuck screen.
     *  Internal storage (the primary shared storage dir) never
     *  triggers this, and SMB folders are untouched (mode check). */
    private void onUsbVolumesChanged() {
        if (mode != MODE_INTERNAL || currentUri == null || isFinishing()) return;
        File cur = new File(currentUri);
        if (!cur.getAbsolutePath().startsWith("/storage/")) return;
        try {
            File primary = Environment.getExternalStorageDirectory();
            if (cur.getCanonicalPath().startsWith(primary.getCanonicalPath())) return;
        } catch (Exception ignored) {}
        if (!cur.exists()) {
            Toast.makeText(this, "USB storage removed", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    /** v15: push the activity's current SMB credentials into the
     *  adapter, so thumbnails load with the login the user just
     *  signed in with — not the empty values from onCreate. */
    private void syncAdapterCreds() {
        if (adapter != null) adapter.setSmbCreds(smbUser, smbPass);
    }

    private void toggleViewMode() {
        if (adapter.getMode() == MediaAdapter.MODE_LIST) {
            adapter.setMode(MediaAdapter.MODE_GRID);
            listView.setLayoutManager(new GridLayoutManager(this, 2));
            ((android.widget.ImageButton) findViewById(R.id.btnViewMode)).setImageResource(R.drawable.ic_list);
        } else {
            adapter.setMode(MediaAdapter.MODE_LIST);
            listView.setLayoutManager(new LinearLayoutManager(this));
            ((android.widget.ImageButton) findViewById(R.id.btnViewMode)).setImageResource(R.drawable.ic_grid);
        }
    }

    private void togglePin() {
        if (currentUri == null) return;
        Prefs prefs = new Prefs(this);
        Set<String> favs = prefs.favorites();
        String title = ((TextView) findViewById(R.id.tvTitle)).getText().toString();
        String entry = title + "|" + currentUri;
        boolean added;
        if (favs.contains(entry)) {
            favs.remove(entry);
            added = false;
        } else {
            favs.add(entry);
            added = true;
        }
        prefs.setFavorites(favs);
        updatePinButton();
        // v15: the star used to toggle SILENTLY — no animation, no
        // toast, and the icon never changed, so nobody could tell
        // whether the pin applied or reverted. Now: a pop animation
        // on the star + a toast, ONLY for favourite add/remove.
        android.view.View star = findViewById(R.id.btnPin);
        if (star != null) {
            android.view.animation.ScaleAnimation pop = new android.view.animation.ScaleAnimation(
                    1f, 1.35f, 1f, 1.35f,
                    android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f,
                    android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f);
            pop.setDuration(140);
            pop.setRepeatMode(android.view.animation.Animation.REVERSE);
            pop.setRepeatCount(1);
            star.startAnimation(pop);
        }
        Toast.makeText(this,
                added ? "Added to favorites" : "Removed from favorites",
                Toast.LENGTH_SHORT).show();
    }

    /** v15: the star shows its state — filled blue when this folder
     *  is pinned, outline when it is not. (ic_star was always the
     *  filled blue star, so pinned and unpinned looked identical.) */
    private void updatePinButton() {
        android.widget.ImageButton star = findViewById(R.id.btnPin);
        if (star == null || currentUri == null) return;
        String title = ((TextView) findViewById(R.id.tvTitle)).getText().toString();
        boolean pinned = new Prefs(this).favorites().contains(title + "|" + currentUri);
        star.setImageResource(pinned ? R.drawable.ic_star : R.drawable.ic_star_outline);
        star.setContentDescription(pinned ? "Remove from favorites" : "Pin to home");
    }

    private void onItemLongClick(MediaItem item) {
        // v12: long-press a server row in Local Network to forget its
        // saved login (or sign in as a different user).
        if (mode == MODE_LOCAL && !showingShares && item.uri != null
                && item.uri.startsWith("smb://") && SmbClient.isServerRoot(item.uri)) {
            final String host = SmbClient.hostOf(item.uri);
            String[] saved = new Prefs(this).credsFor(host);
            if (saved == null) { askCredentialsForServer(host); return; }
            new AlertDialog.Builder(this)
                    .setTitle("Saved login")
                    .setMessage("Saved login for " + host + ".")
                    .setPositiveButton("Forget login", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int which) {
                            new Prefs(BrowserActivity.this).removeServer(host);
                            load();
                        }
                    })
                    .setNegativeButton("Sign in as different user", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int which) {
                            askCredentialsForServer(host);
                        }
                    })
                    .setNeutralButton("Cancel", null)
                    .show();
            return;
        }
        if (!item.isDirectory) return;
        Prefs prefs = new Prefs(this);
        Set<String> favs = prefs.favorites();
        String entry = item.name + "|" + item.uri;
        boolean added;
        if (favs.contains(entry)) {
            favs.remove(entry);
            added = false;
        } else {
            favs.add(entry);
            added = true;
        }
        prefs.setFavorites(favs);
        // v15: same feedback as the star button — a toast, ONLY for
        // favourite add/remove.
        Toast.makeText(this,
                added ? "Added to favorites" : "Removed from favorites",
                Toast.LENGTH_SHORT).show();
    }

    private void onItemClick(MediaItem item) {
        if ("nexplayer://scan".equals(item.uri)) {
            startActivity(new Intent(this, SmbSetupActivity.class));
            return;
        }
        if (mode == MODE_LOCAL && showingShares) {
            // Tapped a share -> open it as an SMB folder.
            Intent i = new Intent(this, BrowserActivity.class);
            i.putExtra(EXTRA_MODE, MODE_SMB);
            i.putExtra(EXTRA_URI, item.uri);
            i.putExtra(EXTRA_TITLE, item.name);
            i.putExtra(EXTRA_SMB_USER, smbUser);
            i.putExtra(EXTRA_SMB_PASS, smbPass);
            startActivity(i);
            return;
        }
        if (mode == MODE_LOCAL && !showingShares) {
            // Tapped a server -> show its shares in this list.
            // v3: if no credentials are saved for this server, ASK for
            // them first. v2 silently tried guest here, the router
            // rejected it, and the share list came back empty with no
            // explanation — that is the "user/pass doesn't work" path
            // when opening Local Network from Home.
            sharesHost = SmbClient.hostOf(item.uri);
            String[] saved = new Prefs(this).credsFor(sharesHost);
            boolean haveSaved = saved != null;
            if (haveSaved) { smbUser = saved[0]; smbPass = saved[1]; }
            if (!haveSaved) {
                // v8 guest-first (like VLC): no saved login does NOT mean
                // "ask immediately". Try GUEST in the background first —
                // if the server allows it, its shares appear with no
                // sign-in dialog at all. Only a guest auth failure brings
                // up the dialog (in loadShares()).
                credPromptShown = false;
                guestFirstAttempt = true;
                smbUser = "";
                smbPass = "";
                showingShares = true;
                ((TextView) findViewById(R.id.tvTitle)).setText("Shares on " + sharesHost);
                loadShares(sharesHost);
                return;
            }
            credPromptShown = false;
            showingShares = true;
            ((TextView) findViewById(R.id.tvTitle)).setText("Shares on " + sharesHost);
            loadShares(sharesHost);
            return;
        }
        if (item.isDirectory) {
            Intent i = new Intent(this, BrowserActivity.class);
            i.putExtra(EXTRA_MODE, mode);
            i.putExtra(EXTRA_URI, item.uri);
            i.putExtra(EXTRA_TITLE, item.name);
            i.putExtra(EXTRA_SMB_USER, smbUser);
            i.putExtra(EXTRA_SMB_PASS, smbPass);
            startActivity(i);
            return;
        }
        if (item.isApk()) {
            // v1.2: an .apk row is NEVER played — it opens the
            // install flow (confirm dialog -> download -> system
            // installer).
            // v2.0: APKs now also appear in LOCAL folders (internal
            // storage and USB volumes) — for those there is no server
            // and no login at all, so the SMB credential dance below
            // is skipped entirely and ApkInstaller copies the local
            // file straight to Downloads instead of JCIFS.
            if (item.isSmb) {
                // v1.4: the login that makes BROWSING work is not always
                // in smbUser/smbPass — libVLC keeps a successful login in
                // its own keystore (VlcSmb postLogin store=true), so a
                // folder opened through it browses fine while these fields
                // are still empty, and the JCIFS download then fails as
                // guest ("Size: Unknown", then "Could not download").
                // Resolve the saved login for this host first; if there
                // is none on file at all, ASK to sign in BEFORE any
                // download is attempted — never fail with a generic toast.
                if (smbUser == null || smbUser.isEmpty()) {
                    String[] saved = new Prefs(this).credsFor(SmbClient.hostOf(item.uri));
                    if (saved != null) {
                        smbUser = saved[0];
                        smbPass = saved[1];
                        syncAdapterCreds();
                    }
                }
                if (smbUser == null || smbUser.isEmpty()) {
                    pendingApkItem = item;
                    askCredentialsForServer(SmbClient.hostOf(item.uri));
                    return;
                }
            }
            ApkInstaller.promptInstall(this, item, smbUser, smbPass, smb);
            return;
        }
        if (item.isMedia()) {
            // v1.3 (TV only): remember which video was opened, so the
            // folder can offer the NEXT episode when the player closes
            // and the user comes back here. Videos only — an APK never
            // reaches the player, and audio never gets the offer.
            if (item.isVideo()) returningFromPlayerUri = item.uri;
            String playUri = item.isSmb ? SmbClient.playUri(item.uri, smbUser, smbPass) : item.uri;
            Intent i = new Intent(this, PlayerActivity.class);
            i.putExtra(PlayerActivity.EXTRA_URI, playUri);
            i.putExtra(PlayerActivity.EXTRA_TITLE, item.name);
            // v7: the player used to do a full SMB folder listing on
            // the UI thread in onCreate to find external subtitles —
            // seconds of network I/O blocking the main thread at the
            // exact moment playback should start (black 0:00 screen).
            // This activity ALREADY listed this folder (adapter items),
            // so pass the matching subtitle files along and the player
            // attaches only those, with no network call of its own.
            i.putStringArrayListExtra(PlayerActivity.EXTRA_SUBTITLES, collectSubtitles(item));
            i.putExtra(PlayerActivity.EXTRA_SMB_USER, smbUser);
            i.putExtra(PlayerActivity.EXTRA_SMB_PASS, smbPass);
            // v8: playback must use the same engine that browsed
            // successfully — SMB1 (libdsm) if that is what listed the
            // folder, SMB2 (libsmb2) otherwise.
            i.putExtra(PlayerActivity.EXTRA_SMB_FORCE_V1, "smb1".equals(smb.lastEngine()));
            // v9: playback must use the SMB domain that browsed
            // successfully (WORKGROUP / server hostname), if any.
            i.putExtra(PlayerActivity.EXTRA_SMB_DOMAIN, smb.lastDomain());
            // v1.3 (TV only): the folder this video was opened from —
            // the player keys its per-folder subtitle memory by it.
            i.putExtra(PlayerActivity.EXTRA_FOLDER_URI, currentUri);
            startActivity(i);
        }
    }

    /** External subtitle files in the current folder whose name starts
     *  with the video's base name (e.g. "Monster E01.srt" for
     *  "Monster E01.mkv"). Uses the folder listing this activity
     *  already has — no network call. Returns URIs the player can
     *  attach as slaves (credentials stripped for SMB; the player
     *  passes them via --smb-user/--smb-pwd). */
    private ArrayList<String> collectSubtitles(MediaItem video) {
        ArrayList<String> out = new ArrayList<>();
        try {
            String base = video.name;
            int dot = base.lastIndexOf('.');
            if (dot > 0) base = base.substring(0, dot);
            for (MediaItem it : adapter.getItems()) {
                if (it.isDirectory || !isSubtitle(it.name)) continue;
                if (!it.name.startsWith(base)) continue;
                out.add(it.isSmb ? SmbClient.playUri(it.uri, smbUser, smbPass) : it.uri);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static boolean isSubtitle(String name) {
        String n = name.toLowerCase(java.util.Locale.US);
        return n.endsWith(".srt") || n.endsWith(".ass") || n.endsWith(".ssa") || n.endsWith(".vtt");
    }

    private void load() {
        loading = true;
        if (btnSignIn != null) btnSignIn.setVisibility(View.GONE);
        new Thread(new Runnable() {
            @Override public void run() {
                // v12 safety net: never let a listing failure crash the app.
                // (Non-final locals: a blank final assigned in try
                // cannot also be assigned in catch — javac rejects
                // it as "might already have been assigned".)
                List<MediaItem> items;
                String err;
                String diag;
                try {
                    items = loadItems();
                    err = smb.lastError();
                    diag = smb.lastDiagnostics();
                } catch (Throwable t) {
                    items = new ArrayList<>();
                    err = "Something went wrong — please try again.";
                    diag = "unexpected error: " + String.valueOf(t.getMessage());
                }
                final List<MediaItem> fItems = items;
                final String fErr = err;
                final String fDiag = diag;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        loading = false;
                        adapter.setItems(fItems);
                        emptyView.setVisibility(fItems.isEmpty() ? View.VISIBLE : View.GONE);
                        if (fItems.isEmpty()) {
                            // v15 fix 4: a guest folder browse that
                            // COMPLETES with zero items and NO error is
                            // not "empty" — the server lists its shares
                            // to guests but will not show a share's
                            // contents without a login. Dead-ending on
                            // "Nothing here yet" with no prompt is the
                            // bug the author hit in v14 (tap the USB share as guest ->
                            // empty, never asked, had to find the
                            // manual form himself). Treat it as "needs
                            // credentials": offer sign-in right here,
                            // once per visit.
                            boolean guestEmpty = mode == MODE_SMB
                                    && (smbUser == null || smbUser.isEmpty())
                                    && smb.lastNeedsCredentials();
                            if (fErr != null && !fErr.isEmpty()) {
                                // v13: SHORT error on screen; the full
                                // diagnostics wall lives behind Details.
                                showListingError(fErr, fDiag, mode == MODE_SMB);
                                // v11 fix 1: a failed SMB listing that needs
                                // credentials gets an explicit "Sign in"
                                // button (the diagnostics for a manual
                                // CONNECT live here, in this empty view —
                                // not on the setup screen, whose guest
                                // diagnostics are stale by then).
                                if (mode == MODE_SMB && btnSignIn != null) {
                                    btnSignIn.setVisibility(View.VISIBLE);
                                }
                                // v12: a server-root listing that failed for
                                // credentials must OFFER sign-in by itself —
                                // the manual CONNECT flow lands here. Once
                                // per visit, so it can never loop.
                                if (mode == MODE_SMB && !credPromptShown
                                        && (smb.lastNeedsCredentials()
                                                || fErr.toLowerCase().contains("denied"))) {
                                    credPromptShown = true;
                                    askCredentialsForServer(SmbClient.hostOf(currentUri));
                                }
                            } else if (guestEmpty) {
                                emptyView.setText("Sign in to see this folder — guests can list the server but not open its shares.");
                                if (btnSignIn != null) btnSignIn.setVisibility(View.VISIBLE);
                                if (btnDetails != null) btnDetails.setVisibility(View.GONE);
                                if (!credPromptShown) {
                                    credPromptShown = true;
                                    askCredentialsForServer(SmbClient.hostOf(currentUri));
                                }
                            } else {
                                emptyView.setText("Nothing here yet");
                            }
                        }
                        int next = adapter.getNextIndex();
                        if (next >= 0) {
                            // Badge in the list already marks it "Up next" —
                            // no toast: it used to overlap the player controls.
                            listView.scrollToPosition(next);
                        }
                        updateLastPlayedChip();
                        // v1.3 (TV only): offer the next episode after
                        // coming back from the player — once per return.
                        maybeShowUpNext();
                        // v1-tv3 (TV): after a (re)load the RecyclerView
                        // has no focused child — D-pad arrows do nothing
                        // and the user cannot tell where they are (the
                        // tv2 video opens on a list with NO focus
                        // indicator at all). Land focus on the Up-next
                        // row (or the first row) whenever nothing in
                        // this activity has focus — first open, and
                        // coming back from the player. Never yank focus
                        // away from a header button the user is using.
                        if (TvUtil.isTelevision(BrowserActivity.this)
                                && getCurrentFocus() == null) {
                            final int target = next >= 0 ? next : 0;
                            listView.post(new Runnable() {
                                @Override public void run() {
                                    if (getCurrentFocus() != null) return;
                                    androidx.recyclerview.widget.RecyclerView.LayoutManager lm =
                                            listView.getLayoutManager();
                                    View row = lm == null ? null
                                            : lm.findViewByPosition(target);
                                    if (row != null) row.requestFocus();
                                    else listView.requestFocus();
                                }
                            });
                        }
                    }
                });
            }
        }).start();
    }

    /** v1.3 (TV only): the next VIDEO in this folder's existing order
     *  after the given item — same folder only, never another folder.
     *  Used by the Up-next prompt and the Up-next chip. Returns null
     *  when there is no next video (last episode, or one-video folder).
     *  Generic: derived from the actual folder contents at runtime —
     *  no folder name, episode number or count is assumed. */
    private static MediaItem nextVideoAfter(List<MediaItem> items, MediaItem item) {
        if (items == null || item == null) return null;
        int at = -1;
        for (int i = 0; i < items.size(); i++) {
            MediaItem it = items.get(i);
            if (!it.isDirectory && it.isVideo() && item.uri.equals(it.uri)) {
                at = i;
                break;
            }
        }
        if (at < 0) return null;
        for (int i = at + 1; i < items.size(); i++) {
            MediaItem it = items.get(i);
            if (!it.isDirectory && it.isVideo()) return it;
        }
        return null;
    }

    /** v1-tv3 (TV only): show the "Last played" chip when this folder
     *  has a last-played episode, hide it otherwise. The chip view
     *  exists only in the TV layout — on the phone this is a no-op.
     *  v1.3: when the last-played episode is WATCHED, the chip points
     *  at the NEXT episode instead and says "Up next" — tapping it
     *  plays that next episode. When the last episode was only
     *  stopped part-way (not watched), the chip keeps saying
     *  "Last played" and resumes it. When the watched episode is
     *  the last one in the folder there is no next episode, so the
     *  chip stays "Last played" on it. */
    private void updateLastPlayedChip() {
        if (lastPlayedChip == null) return;
        MediaItem last = history.lastPlayed(adapter.getItems());
        if (last == null) {
            lastPlayedItem = null;
            lastPlayedChip.setVisibility(View.GONE);
            return;
        }
        MediaItem target = last;
        boolean upNext = false;
        if (history.isWatched(last.uri)) {
            MediaItem next = nextVideoAfter(adapter.getItems(), last);
            if (next != null) {
                target = next;
                upNext = true;
            }
        }
        lastPlayedItem = target;
        TextView prefix = findViewById(R.id.lastPlayedLabel);
        if (prefix != null) {
            prefix.setText(upNext ? R.string.up_next_title : R.string.chip_last_played);
        }
        lastPlayedChip.setContentDescription(upNext
                ? "Up next episode — tap to play"
                : "Last played episode — tap to resume");
        TextView label = findViewById(R.id.lastPlayedText);
        if (label != null) label.setText(lastPlayedLabel(target));
        lastPlayedChip.setVisibility(View.VISIBLE);
    }

    /** Chip label: short name + the episode token, so the episode
     *  number is always visible ("Example Show S01E06"). shortName()
     *  alone drops the episode token; displayName() keeps the whole
     *  release string. Movies (no episode token) show just the short
     *  name. */
    private static String lastPlayedLabel(MediaItem item) {
        String shortName = MediaItem.shortName(item.name);
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?i)\\bS\\d+E\\d+\\b|\\bE\\d+\\b")
                .matcher(item.displayName());
        if (m.find()) {
            String ep = m.group().toUpperCase(java.util.Locale.US);
            if (!shortName.toUpperCase(java.util.Locale.US).contains(ep)) {
                return shortName + " " + ep;
            }
        }
        return shortName;
    }

    /** v1.3 (TV only): "Up next" offer after the player closes.
     *  Runs on the UI thread, once per return, after the folder list
     *  has reloaded (so the order is the folder's real order). The
     *  next episode is the next VIDEO in this folder's existing order
     *  after the one just played — same folder only, never another
     *  folder, and never an APK / audio / subfolder. No next video
     *  (last episode, or a one-video folder) -> no offer at all.
     *  The flag is cleared here whatever happens, so a second load
     *  (rotation, coming back from a subfolder) never re-shows it.
     *  Phone: the flag is cleared and nothing is shown — the offer
     *  is TV-only, and the phone flow is untouched. */
    private void maybeShowUpNext() {
        String playedUri = returningFromPlayerUri;
        returningFromPlayerUri = null;
        if (!TvUtil.isTelevision(this)) return;
        if (playedUri == null) return;
        List<MediaItem> items = adapter.getItems();
        MediaItem played = null;
        for (MediaItem it : items) {
            if (!it.isDirectory && it.isVideo() && playedUri.equals(it.uri)) {
                played = it;
                break;
            }
        }
        if (played == null) return;
        MediaItem next = nextVideoAfter(items, played);
        if (next == null) return;
        showUpNextDialog(next);
    }

    /** v1.3 (TV only): the "Up next" prompt itself. An offer, never
     *  auto-play: "Play next" opens the next episode in the player,
     *  "Stay here" (or Back) dismisses and leaves the user in the
     *  folder — never kicks them out to Home. Default focus is on
     *  "Play next"; Left/Right moves between the two choices.
     *  The buttons are real image assets, not XML shapes: "Play
     *  next" is the blue 18dp pill (btn_tv_primary), "Stay here"
     *  the rounded card (tv_card) — both with the tv5+ 3dp focus
     *  ring inside the same outline. The ring is swapped explicitly
     *  on focus change (tv6 lesson: the selector alone is not
     *  trusted to switch visibly at runtime), resolved by name so
     *  the phone flavor — where these TV-only drawables do not
     *  exist — still compiles (falls back to the shared assets). */
    private void showUpNextDialog(final MediaItem next) {
        final float d = getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (28 * d);
        root.setPadding(pad, (int) (24 * d), pad, (int) (20 * d));
        TextView title = new TextView(this);
        title.setText(R.string.up_next_title);
        title.setTextSize(22);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(getResources().getColor(R.color.nex_text));
        root.addView(title);
        TextView ep = new TextView(this);
        ep.setText(lastPlayedLabel(next));
        ep.setTextSize(18);
        ep.setTextColor(getResources().getColor(R.color.nex_text));
        LinearLayout.LayoutParams epLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        epLp.topMargin = (int) (10 * d);
        root.addView(ep, epLp);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = (int) (24 * d);
        root.addView(row, rowLp);
        final Button btnPlay = new Button(this);
        btnPlay.setText(R.string.up_next_play);
        btnPlay.setTextSize(18);
        btnPlay.setTextColor(android.graphics.Color.WHITE);
        btnPlay.setMinHeight((int) (56 * d));
        btnPlay.setPadding((int) (28 * d), 0, (int) (28 * d), 0);
        wireUpNextButton(btnPlay, "btn_tv_primary_focused", "btn_tv_primary",
                R.drawable.btn_primary);
        final Button btnStay = new Button(this);
        btnStay.setText(R.string.up_next_stay);
        btnStay.setTextSize(18);
        btnStay.setTextColor(getResources().getColor(R.color.nex_text));
        btnStay.setMinHeight((int) (56 * d));
        btnStay.setPadding((int) (28 * d), 0, (int) (28 * d), 0);
        wireUpNextButton(btnStay, "tv_card_focused", "tv_card",
                R.drawable.card_bg);
        // D-pad Left/Right between the two choices, deterministically
        // (geometric focus search alone is not trusted on TV).
        btnPlay.setId(View.generateViewId());
        btnStay.setId(View.generateViewId());
        btnPlay.setNextFocusRightId(btnStay.getId());
        btnStay.setNextFocusLeftId(btnPlay.getId());
        LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        LinearLayout.LayoutParams stayLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        stayLp.leftMargin = (int) (12 * d);
        row.addView(btnPlay, playLp);
        row.addView(btnStay, stayLp);
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(root)
                .setCancelable(true)
                .create();
        btnPlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                onItemClick(next);
            }
        });
        btnStay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
            }
        });
        // Back (or tapping outside) dismisses — the user stays in the
        // folder, exactly where they were. Nothing else to do.
        dialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override public void onCancel(DialogInterface d) { }
        });
        dialog.show();
        // Default focus on "Play next".
        btnPlay.post(new Runnable() {
            @Override public void run() { btnPlay.requestFocus(); }
        });
    }

    /** Wire a v1.3 Up-next button to its TV image assets with an
     *  explicit focus swap (see showUpNextDialog). If the TV-only
     *  assets are absent (phone flavor), fall back to the shared
     *  drawable, which is a selector and handles focus itself. */
    private void wireUpNextButton(final Button b, String focusedName,
                                  String unfocusedName, int fallbackRes) {
        final int focusedId = getResources().getIdentifier(
                focusedName, "drawable", getPackageName());
        final int unfocusedId = getResources().getIdentifier(
                unfocusedName, "drawable", getPackageName());
        if (focusedId == 0 || unfocusedId == 0) {
            b.setBackgroundResource(fallbackRes);
            return;
        }
        b.setBackgroundResource(unfocusedId);
        b.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                v.setBackgroundResource(hasFocus ? focusedId : unfocusedId);
            }
        });
    }

    /** Ask for a server's username/password, then list its shares with them. */
    private void askCredentialsForServer(final String host) {
        sharesHost = host;
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 24);
        final EditText etUser = new EditText(this);
        etUser.setHint("Username");
        // v1-tv4 (TV keyboard, photo 8334): Enter must act as NEXT, not
        // a newline. The fields were multi-line by default, so the TV
        // on-screen keyboard's return key inserted a new line instead
        // of moving on. Username Enter -> Password field.
        etUser.setSingleLine(true);
        etUser.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        final EditText etPass = new EditText(this);
        etPass.setHint("Password");
        etPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        // Password Enter -> Connect (via the editor-action listener
        // below, which clicks the dialog's positive button).
        etPass.setSingleLine(true);
        etPass.setImeOptions(EditorInfo.IME_ACTION_DONE);
        // v9: "Show password" toggle + hint — the router password
        // contains : % ) characters that are easy to mistype blind, and
        // a single wrong character is an "Access denied" with no other
        // clue. The password is still read untrimmed (see below).
        final CheckBox cbShow = new CheckBox(this);
        cbShow.setText("Show password");
        cbShow.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                int sel = etPass.getSelectionEnd();
                etPass.setInputType(InputType.TYPE_CLASS_TEXT | (isChecked
                        ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                        : InputType.TYPE_TEXT_VARIATION_PASSWORD));
                etPass.setSelection(Math.max(0, Math.min(sel, etPass.getText().length())));
            }
        });
        TextView hint = new TextView(this);
        // v1-tv4: generic wording — the old hint named "your router's
        // USB Sharing panel", which is specific to the author's router and
        // means nothing for any other server.
        hint.setText("Type it exactly — passwords are case-sensitive.");
        hint.setTextSize(13);
        layout.addView(etUser);
        layout.addView(etPass);
        layout.addView(cbShow);
        layout.addView(hint);
        // v1-tv4: generic wording — "(your router has a fixed one)"
        // is specific to the author's router; other servers have no fixed
        // router username, so the dialog must not say that.
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Sign in to " + host)
                .setMessage("This server needs a username and password.")
                .setView(layout)
                .setPositiveButton("Connect", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        smbUser = etUser.getText().toString().trim();
                        smbPass = etPass.getText().toString(); // never trim a password
                        // v12: remember the login NOW (see SmbSetupActivity).
                        if (!smbUser.isEmpty()) {
                            new Prefs(BrowserActivity.this).saveServer(host, "", smbUser, smbPass);
                        }
                        openAfterSignIn(host);
                    }
                })
                .setNegativeButton("Guest", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        smbUser = "";
                        smbPass = "";
                        openAfterSignIn(host);
                    }
                })
                .show();
        // v1-tv4: Password Enter -> Connect. The editor-action listener
        // clicks the dialog's positive button, running exactly the
        // same code as tapping CONNECT.
        etPass.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                            && event.getAction() == KeyEvent.ACTION_DOWN)) {
                    android.widget.Button positive =
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE);
                    if (positive != null) positive.performClick();
                    return true;
                }
                return false;
            }
        });
        // v1-tv4: keep the dialog usable with the keyboard open — the
        // on-screen keyboard used to COVER the GUEST/CONNECT buttons
        // (photo 8328). Anchor the dialog to the top of the screen and
        // let the window pan, so the buttons stay above the keyboard.
        android.view.Window win = dialog.getWindow();
        if (win != null) {
            win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);
            WindowManager.LayoutParams lp = win.getAttributes();
            lp.gravity = Gravity.TOP;
            lp.y = (int) (24 * getResources().getDisplayMetrics().density);
            win.setAttributes(lp);
        }
    }

    /** After sign-in (or Guest): open the server's shares when we are
     *  at a server root, otherwise retry the current folder with the
     *  new login. v12: the manual CONNECT flow lands in load() on a
     *  server root and must reach loadShares(), not just sit on an
     *  empty browser. */
    private void openAfterSignIn(String host) {
        // v15: the adapter still holds the onCreate credentials —
        // re-sync now, or thumbnails in the reloaded folder load as
        // guest and fail even though the user just signed in.
        syncAdapterCreds();
        // v1.4: an APK was tapped with no login on file — the dialog
        // above just supplied one (or Guest). Carry on with the
        // install now, with the login just typed; the folder is
        // already showing, so no list reload is needed.
        if (pendingApkItem != null) {
            MediaItem apk = pendingApkItem;
            pendingApkItem = null;
            ApkInstaller.promptInstall(this, apk, smbUser, smbPass, smb);
            return;
        }
        if (!sharesHost.isEmpty() || SmbClient.isServerRoot(currentUri)) {
            showingShares = true;
            ((TextView) findViewById(R.id.tvTitle)).setText("Shares on " + host);
            loadShares(host);
        } else {
            load();
        }
    }

    private void loadShares(final String host) {
        loading = true;
        if (btnSignIn != null) btnSignIn.setVisibility(View.GONE);
        new Thread(new Runnable() {
            @Override public void run() {
                // v12 safety net: never let a listing failure crash the app.
                // (Non-final locals — see load() above for why.)
                List<String> shares;
                String err;
                String diag;
                try {
                    shares = smb.listShares(BrowserActivity.this, host, smbUser, smbPass);
                    err = smb.lastError();
                    diag = smb.lastDiagnostics();
                } catch (Throwable t) {
                    shares = new ArrayList<>();
                    err = "Something went wrong — please try again.";
                    diag = "unexpected error: " + String.valueOf(t.getMessage());
                }
                final List<String> fShares = shares;
                final String fErr = err;
                final String fDiag = diag;
                final List<MediaItem> items = new ArrayList<>();
                for (String s : fShares) {
                    items.add(new MediaItem(s, "smb://" + host + "/" + s + "/", true, true, 0));
                }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        loading = false;
                        adapter.setItems(items);
                        updateLastPlayedChip(); // shares are folders — hides the chip
                        emptyView.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
                        if (!items.isEmpty()) {
                            // v5: credentials proved good — save them now.
                            // (Guest success saves nothing — saveServer
                            // skips empty usernames.)
                            guestFirstAttempt = false;
                            new Prefs(BrowserActivity.this).saveServer(host, "", smbUser, smbPass);
                        }
                        if (items.isEmpty() && fErr != null && !fErr.isEmpty()) {
                            // v13: SHORT error on screen; the full
                            // diagnostics wall lives behind Details.
                            showListingError(fErr, fDiag, false);
                            // v11 fix 1: same bridge flaw as setup —
                            // the old gate only prompted on "denied",
                            // but a guest attempt that got an empty
                            // list ends in "Connected … did not list
                            // any shares", so no dialog ever appeared.
                            // Now ANY failure where credentials were
                            // not yet tried offers sign-in, and the
                            // "Sign in" button stays visible for a
                            // retry after the dialog is dismissed.
                            boolean credsTried = smbUser != null && !smbUser.isEmpty();
                            boolean needsCreds = smb.lastNeedsCredentials()
                                    || guestFirstAttempt || !credsTried
                                    || fErr.toLowerCase().contains("denied");
                            if (btnSignIn != null) btnSignIn.setVisibility(View.VISIBLE); // any failed listing: Sign in is always offered (v11 fix 1)
                            if (needsCreds && !credPromptShown) {
                                credPromptShown = true;
                                if (guestFirstAttempt) {
                                    guestFirstAttempt = false;
                                } else if (smb.lastProvenAuthFailure()) {
                                    // v13: only a PROVEN credential
                                    // rejection wipes a saved login —
                                    // an "empty" listing or "share not
                                    // found" must never do it (the v12
                                    // recording showed the saved login
                                    // vanishing after a failed folder
                                    // open that was not an auth failure).
                                    new Prefs(BrowserActivity.this).removeServer(host);
                                }
                                askCredentialsForServer(host);
                            }
                        } else {
                            emptyView.setText("Nothing here yet");
                        }
                    }
                });
            }
        }).start();
    }

    /** v13: show a SHORT error in the empty view; the full diagnostics
     *  wall is stored for the Details button — never dumped on screen
     *  (the user asked for simple, not huge long lines). Call on the
     *  UI thread. */
    private void showListingError(String shortText, String details, boolean showSignInHint) {
        lastErrorDetails = details;
        String text = shortText;
        if (showSignInHint) text += "\nTap SIGN IN to retry.";
        emptyView.setText(text);
        if (btnDetails != null) {
            btnDetails.setVisibility(
                    details != null && !details.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    private List<MediaItem> loadItems() {
        List<MediaItem> out = new ArrayList<>();
        if (mode == MODE_LOCAL && !showingShares) {
            out.add(new MediaItem("Scan network for servers", "nexplayer://scan", true, true, 0));
            Set<String> servers = new Prefs(this).servers();
            for (String s : servers) {
                String[] p = s.split("\\|", -1);
                String host = p[0];
                // v3: show the hostname the server emits (a Windows PC /
                // the home router), not a bare IP, when one is known.
                String label = SmbClient.displayNameFor(host);
                if (!label.equals(host)) label = label + " (" + host + ")";
                out.add(new MediaItem(label, "smb://" + host + "/", true, true, 0));
            }
            return out;
        }
        if (mode == MODE_SMB) {
            // libVLC first (same engine as stock VLC), JCIFS fallback.
            // A server-root URI (smb://host/) returns its shares here.
            out.addAll(smb.listFiles(BrowserActivity.this, currentUri, smbUser, smbPass));
        } else {
            File dir = new File(currentUri == null ? "/" : currentUri);
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f.getName().startsWith(".")) continue;
                    boolean isDir = f.isDirectory();
                    MediaItem m = new MediaItem(f.getName(), f.getAbsolutePath(), isDir, false, isDir ? 0 : f.length());
                    // v2.0: .apk files are listed in local folders too
                    // (internal storage AND USB volumes) so they can be
                    // installed with the v1.2 flow — tapping one never
                    // plays it (see onItemClick).
                    if (isDir || m.isMedia() || m.isApk()) out.add(m);
                }
            }
        }
        sortItems(out);
        return out;
    }

    /** Folders first, then files — both in natural (episode-aware) order. */
    private static void sortItems(List<MediaItem> items) {
        Collections.sort(items, new Comparator<MediaItem>() {
            @Override public int compare(MediaItem a, MediaItem b) {
                if (a.isDirectory != b.isDirectory) return a.isDirectory ? -1 : 1;
                return naturalCompare(a.name, b.name);
            }
        });
    }

    /** Compare strings with digit runs compared numerically (E2 < E10). */
    static int naturalCompare(String a, String b) {
        int i = 0, j = 0;
        while (i < a.length() && j < b.length()) {
            char ca = a.charAt(i), cb = b.charAt(j);
            if (Character.isDigit(ca) && Character.isDigit(cb)) {
                int si = i, sj = j;
                while (i < a.length() && Character.isDigit(a.charAt(i))) i++;
                while (j < b.length() && Character.isDigit(b.charAt(j))) j++;
                long na = Long.parseLong(a.substring(si, i));
                long nb = Long.parseLong(b.substring(sj, j));
                if (na != nb) return Long.compare(na, nb);
            } else {
                if (ca != cb) return Character.toLowerCase(ca) - Character.toLowerCase(cb);
                i++;
                j++;
            }
        }
        return (a.length() - i) - (b.length() - j);
    }
}
