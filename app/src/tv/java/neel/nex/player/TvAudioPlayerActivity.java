package neel.nex.player;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.interfaces.IMedia;

import java.io.File;
import java.util.ArrayList;

/**
 * v2.3-tv: the TV audio player — the phone line's audio screen
 * (AudioPlayerActivity v2.2 + AudioPlaybackService v2.3 engine
 * logic), rebuilt for TV with one deliberate difference:
 *
 *   BACKGROUND PLAY IS OUT. A TV is not a portable phone — Neel:
 *   "Audio Player will stay but background play won't, cuz it's TV
 *   not portable phone, background play isn't for TV, if the page
 *   is open, audio will play and tv won't go back to Sleep mode,
 *   and if click back, audio will stop and stay on the folder."
 *
 * So this activity owns the libVLC engine directly (v2.2-style) and
 * there is NO foreground service, NO notification, NO MediaSession
 * and NO wake lock anywhere in the TV build:
 *   - FLAG_KEEP_SCREEN_ON while the page is open: the TV must not
 *     go back to sleep mid-song.
 *   - Back STOPS the audio and returns to the folder it came from.
 *   - Leaving the page any other way (Home button, recents) pauses
 *     playback at once — nothing ever plays off-screen — and the
 *     page's own Play button resumes it if the user comes back.
 *   - Pausing is only ever done here, on this screen; there is
 *     nothing to resume from anywhere else.
 *
 * Everything else is the phone line's known-good behaviour:
 *   - Large album art parsed from the file's embedded art (VLC's
 *     media.parse() + ArtworkURL approach, downsampled to <=1024),
 *     clean placeholder when none; title / artist / album; seek bar
 *     with elapsed/total; prev / play-pause / next; track index;
 *     the folder queue (this folder's audio files, in folder order).
 *   - EndReached advances the queue; the last track ends the
 *     session and the screen closes back to the folder.
 *   - SMB retry once with the other SMB mode on EncounteredError.
 *   - Resume uses the same HistoryStore rules as video.
 *   - Audio never sets the Up-next return flag and never pollutes
 *     the Up-next chip (the browser never sets it for audio).
 *   - Audio output follows the same Settings choice as video.
 *
 * D-pad: every control is focusable with the blue focus ring —
 * Back, Prev, Play/Pause, Next, the seek bar (Left/Right seeks
 * when focused), and every queue row. Default focus is Play/Pause.
 * Landscape, like the video player.
 */
public class TvAudioPlayerActivity extends AppCompatActivity {

    public static final String EXTRA_URI = "uri";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_QUEUE_URIS = "queue_uris";
    public static final String EXTRA_QUEUE_TITLES = "queue_titles";
    public static final String EXTRA_FOLDER_URI = "folder_uri";
    public static final String EXTRA_SMB_USER = "smb_user";
    public static final String EXTRA_SMB_PASS = "smb_pass";
    public static final String EXTRA_SMB_FORCE_V1 = "smb_force_v1";
    public static final String EXTRA_SMB_DOMAIN = "smb_domain";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean userSeeking = false;
    private boolean finishingFromError = false;
    private boolean stopped = false;

    private LibVLC libVLC;
    private MediaPlayer player;
    private Prefs prefs;
    private HistoryStore history;

    private String playUri;
    private String folderUri;
    private String smbUser = "";
    private String smbPass = "";
    private String smbDomain = "";
    private boolean forceSmb1 = true;
    private boolean smbRetryDone = false;
    private String historyKey;
    private String libVlcError;

    private ArrayList<String> queueUris = new ArrayList<>();
    private ArrayList<String> queueTitles = new ArrayList<>();
    private int currentIndex = 0;

    // v2.5-tv: colours for text ON the queue cards. This activity
    // runs under Theme.NexPlayer.Player, whose nexText is WHITE
    // (text straight on the black screen) — but the queue rows are
    // LIGHT cards, so white-on-white made every non-playing title
    // invisible (only the blue playing row and the grey numbers
    // showed, Neel's photo). Resolved once from the app theme:
    // dark text in White and in Dimm. The playing row keeps
    // nexBlue from the activity theme (blue on white, mauve on
    // pink — visible on the card in both).
    private int queueTitleColor;
    private int queueIndexColor;

    // Current track metadata (from the background parse; filename
    // until the parse lands).
    private String metaTitle;
    private String metaArtist;
    private String metaAlbum;
    private Bitmap metaArt;
    private int parseGen = 0;

    private boolean seekedToResume = false;

    private ImageView cover;
    private TextView tvTitle, tvArtist, tvAlbum, tvTimeCurrent, tvTimeTotal, tvTrackIndex;
    private SeekBar seekBar;
    private ImageButton btnPlayPause;
    private RecyclerView queueList;
    private QueueAdapter queueAdapter;

    private final Runnable updater = new Runnable() {
        @Override public void run() {
            if (player != null && !stopped) {
                long len = getLength();
                long t = getTime();
                if (len > 0 && !userSeeking) {
                    seekBar.setMax((int) len);
                    seekBar.setProgress((int) t);
                    tvTimeCurrent.setText(fmt(t));
                    tvTimeTotal.setText(fmt(len));
                }
                setPlayIcon(isPlaying());
            }
            handler.postDelayed(this, 500);
        }
    };

    /** v2.5.3-tv: 30 s auto-save of the audio position — same
     *  reason as the video player (a crash/power cut mid-play
     *  used to lose everything since the last event save).
     *  Saves only while actually playing; removed in onDestroy.
     *  This activity is TV-only (src/tv), so no flavour gate. */
    private static final long AUTO_SAVE_INTERVAL_MS = 30_000L;
    private final Runnable autoSaveRunnable = new Runnable() {
        @Override public void run() {
            if (isPlaying()) savePosition();
            handler.postDelayed(this, AUTO_SAVE_INTERVAL_MS);
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeHelper.apply(this);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        setContentView(R.layout.activity_tv_audio_player);
        // TV rule: while the audio page is open the TV must NOT go
        // back to sleep. The window flag (not a wake lock — a wake
        // lock would outlive the screen and is exactly the
        // background-play mechanism that is out for TV).
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        View root = findViewById(R.id.audioRoot);
        if (root != null) root.setKeepScreenOn(true);

        prefs = new Prefs(this);
        history = new HistoryStore(this);

        cover = findViewById(R.id.audioCover);
        tvTitle = findViewById(R.id.audioTitle);
        tvArtist = findViewById(R.id.audioArtist);
        tvAlbum = findViewById(R.id.audioAlbum);
        tvTimeCurrent = findViewById(R.id.audioTimeCurrent);
        tvTimeTotal = findViewById(R.id.audioTimeTotal);
        tvTrackIndex = findViewById(R.id.audioTrackIndex);
        seekBar = findViewById(R.id.audioSeekBar);
        btnPlayPause = findViewById(R.id.audioPlayPause);
        queueList = findViewById(R.id.audioQueue);

        findViewById(R.id.audioBack).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                // Same as system Back: stop and return to the folder.
                stopPlayback();
                finish();
            }
        });
        btnPlayPause.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { togglePlayPause(); }
        });
        findViewById(R.id.audioPrev).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { playPrev(); }
        });
        findViewById(R.id.audioNext).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { playNext(); }
        });
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {}
            @Override public void onStartTrackingTouch(SeekBar sb) { userSeeking = true; }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                userSeeking = false;
                seekTo(sb.getProgress());
            }
        });

        queueAdapter = new QueueAdapter();
        queueList.setLayoutManager(new LinearLayoutManager(this));
        queueList.setAdapter(queueAdapter);

        // v2.5-tv: card-text colours for the queue rows (see the
        // field comment — the Player theme's nexText is white, the
        // rows are light cards). Resolved from the app theme, not
        // this activity's Player theme.
        Context cardCtx = new ContextThemeWrapper(this,
                ThemeHelper.isDimm(this) ? R.style.Theme_NexPlayer_Dimm
                                          : R.style.Theme_NexPlayer);
        queueTitleColor = ThemeHelper.resolveColor(cardCtx, R.attr.nexText);
        queueIndexColor = ThemeHelper.resolveColor(cardCtx, R.attr.nexTextSecondary);

        // Explicit D-pad focus chain (geometric search alone is not
        // trusted on TV): Back Down -> Prev; Prev/Play/Next Left/Right
        // between each other and Down -> seek bar; seek bar Down ->
        // queue; queue Up -> seek bar.
        findViewById(R.id.audioBack).setNextFocusDownId(R.id.audioPrev);
        findViewById(R.id.audioPrev).setNextFocusUpId(R.id.audioBack);
        findViewById(R.id.audioPrev).setNextFocusRightId(R.id.audioPlayPause);
        findViewById(R.id.audioPlayPause).setNextFocusLeftId(R.id.audioPrev);
        findViewById(R.id.audioPlayPause).setNextFocusRightId(R.id.audioNext);
        findViewById(R.id.audioNext).setNextFocusLeftId(R.id.audioPlayPause);
        findViewById(R.id.audioNext).setNextFocusUpId(R.id.audioBack);
        findViewById(R.id.audioPrev).setNextFocusDownId(R.id.audioSeekBar);
        findViewById(R.id.audioPlayPause).setNextFocusDownId(R.id.audioSeekBar);
        findViewById(R.id.audioNext).setNextFocusDownId(R.id.audioSeekBar);
        seekBar.setNextFocusUpId(R.id.audioPlayPause);
        seekBar.setNextFocusDownId(R.id.audioQueue);
        queueList.setNextFocusUpId(R.id.audioSeekBar);

        applyQueueIntent(getIntent());
        handler.post(updater);
        // v2.5.3-tv: 30 s history auto-save — see autoSaveRunnable.
        handler.postDelayed(autoSaveRunnable, AUTO_SAVE_INTERVAL_MS);
        // Default D-pad focus: Play/Pause — the control the user
        // most often wants first.
        btnPlayPause.post(new Runnable() {
            @Override public void run() { btnPlayPause.requestFocus(); }
        });
    }

    @Override public void onBackPressed() {
        // TV rule: Back STOPS the audio and returns to the folder.
        stopPlayback();
        super.onBackPressed();
    }

    @Override protected void onPause() {
        super.onPause();
        // TV rule: leaving the page any other way (Home, recents)
        // must silence the audio at once — there is no background
        // audio on TV, so nothing may keep playing off-screen.
        // This is a PAUSE, not a stop: if the user comes back to
        // this still-open page, its own Play button resumes the
        // track. (An AlertDialog shown by this activity does not
        // pause it, so the error dialog below is unaffected.)
        if (player != null && isPlaying()) {
            savePosition();
            try { player.pause(); } catch (Exception ignored) {}
            setPlayIcon(false);
        }
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(updater);
        handler.removeCallbacks(autoSaveRunnable);
        savePosition();
        releasePlayer();
    }

    // ------------------------------------------------------------ queue

    private void applyQueueIntent(android.content.Intent intent) {
        if (intent == null || !intent.hasExtra(EXTRA_URI)) {
            showErrorDialog(getString(R.string.audio_playback_error));
            return;
        }
        String uri = intent.getStringExtra(EXTRA_URI);
        String title = intent.getStringExtra(EXTRA_TITLE);
        folderUri = intent.getStringExtra(EXTRA_FOLDER_URI);
        smbUser = intent.getStringExtra(EXTRA_SMB_USER);
        smbPass = intent.getStringExtra(EXTRA_SMB_PASS);
        smbDomain = intent.getStringExtra(EXTRA_SMB_DOMAIN);
        if (smbUser == null) smbUser = "";
        if (smbPass == null) smbPass = "";
        if (smbDomain == null) smbDomain = "";
        if (folderUri == null) folderUri = "";
        if (intent.hasExtra(EXTRA_SMB_FORCE_V1)) {
            forceSmb1 = intent.getBooleanExtra(EXTRA_SMB_FORCE_V1, true);
        } else {
            forceSmb1 = prefs.preferSmb1();
        }
        ArrayList<String> uris = intent.getStringArrayListExtra(EXTRA_QUEUE_URIS);
        ArrayList<String> titles = intent.getStringArrayListExtra(EXTRA_QUEUE_TITLES);
        if (uris == null || uris.isEmpty()) {
            uris = new ArrayList<>();
            if (uri != null) uris.add(uri);
            titles = new ArrayList<>();
            if (title != null) titles.add(title);
        }
        queueUris = uris;
        queueTitles = titles == null ? new ArrayList<String>() : titles;
        int index = 0;
        if (uri != null) {
            for (int i = 0; i < queueUris.size(); i++) {
                if (SmbClient.stripCredentials(queueUris.get(i))
                        .equals(SmbClient.stripCredentials(uri))) {
                    index = i;
                    break;
                }
            }
        }
        ensureEngine();
        if (libVLC == null) {
            showErrorDialog("Could not start VLC engine: "
                    + (libVlcError == null ? "unknown error" : libVlcError));
            return;
        }
        playTrack(index);
    }

    /** Play the queue track at index: new media on the same engine. */
    public void playTrack(int index) {
        if (queueUris == null || index < 0 || index >= queueUris.size()) return;
        currentIndex = index;
        playUri = queueUris.get(index);
        historyKey = SmbClient.stripCredentials(playUri);
        smbRetryDone = false;
        seekedToResume = false;
        metaTitle = (queueTitles != null && index < queueTitles.size())
                ? queueTitles.get(index) : playUri;
        metaArtist = null;
        metaAlbum = null;
        metaArt = null;
        syncMetadata();
        if (queueAdapter != null) queueAdapter.notifyDataSetChanged();
        if (queueList != null) {
            queueList.post(new Runnable() {
                @Override public void run() {
                    queueList.scrollToPosition(currentIndex);
                }
            });
        }
        updateTrackIndex();
        if (player == null || libVLC == null) return;
        try { player.stop(); } catch (Exception ignored) {}
        Media media = new Media(libVLC, toUri(playUri));
        player.setMedia(media);
        media.release();
        player.play();
        parseMetadataAsync(playUri);
    }

    public boolean playPrev() {
        if (currentIndex <= 0) return false;
        playTrack(currentIndex - 1);
        return true;
    }

    public boolean playNext() {
        if (queueUris == null || currentIndex + 1 >= queueUris.size()) return false;
        playTrack(currentIndex + 1);
        return true;
    }

    public void togglePlayPause() {
        if (player == null) return;
        try {
            if (player.isPlaying()) player.pause();
            else player.play();
        } catch (Exception ignored) {}
        setPlayIcon(isPlaying());
    }

    /** The full stop: playback ends, position saved, engine
     *  released. Back, Home, queue end and fatal errors all come
     *  through here, so nothing is ever left playing off-screen. */
    public void stopPlayback() {
        if (stopped) return;
        stopped = true;
        savePosition();
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) {}
        }
        setPlayIcon(false);
    }

    public void seekTo(long ms) {
        if (player == null) return;
        try { player.setTime(ms); } catch (Exception ignored) {}
    }

    // ------------------------------------------------------------ engine

    private void ensureEngine() {
        if (libVLC != null && player != null) return;
        libVLC = createLibVLC(forceSmb1);
        if (libVLC == null) return;
        player = new MediaPlayer(libVLC);
        player.setEventListener(eventListener);
    }

    /** Minimal LibVLC option set — the phone v2.2 audio player's
     *  known-good set (PlayerActivity's minimal set, no video /
     *  subtitle options: this player has no video surface and no
     *  subtitles). Audio output follows the same Settings choice
     *  as video. */
    private ArrayList<String> buildOptions(boolean forceV1) {
        ArrayList<String> options = new ArrayList<>();
        options.add("--avcodec-hw=any");
        if ("opensles".equals(prefs.audioOut())) {
            options.add("--aout=opensles");
        } else {
            options.add("--aout=audiotrack");
        }
        options.add("--network-caching=5000");
        options.add("--file-caching=3000");
        options.add("--no-video-title-show");
        if (!smbUser.isEmpty()) {
            options.add("--smb-user=" + smbUser);
            options.add("--smb-pwd=" + smbPass);
        }
        if (forceV1) options.add("--smb-force-v1");
        if (smbDomain != null && !smbDomain.isEmpty()) {
            options.add("--smb-domain=" + smbDomain);
        }
        return options;
    }

    private LibVLC createLibVLC(boolean forceV1) {
        libVlcError = null;
        try {
            return new LibVLC(this, buildOptions(forceV1));
        } catch (Exception e) {
            libVlcError = e.getMessage();
            return null;
        }
    }

    /** Rebuild the engine with the other SMB mode (EncounteredError
     *  retry) and restart the current track from its saved position. */
    private void restartCurrentTrack() {
        if (player != null) {
            try { player.setEventListener(null); } catch (Exception ignored) {}
            try { player.stop(); } catch (Exception ignored) {}
            try { player.release(); } catch (Exception ignored) {}
            player = null;
        }
        if (libVLC != null) {
            try { libVLC.release(); } catch (Exception ignored) {}
            libVLC = null;
        }
        libVLC = createLibVLC(forceSmb1);
        if (libVLC == null) {
            showErrorDialog("Could not start VLC engine: "
                    + (libVlcError == null ? "unknown error" : libVlcError));
            return;
        }
        player = new MediaPlayer(libVLC);
        player.setEventListener(eventListener);
        stopped = false;
        playTrack(currentIndex);
    }

    private void releasePlayer() {
        if (player != null) {
            try { player.setEventListener(null); } catch (Exception ignored) {}
            try { player.stop(); } catch (Exception ignored) {}
            try { player.release(); } catch (Exception ignored) {}
            player = null;
        }
        if (libVLC != null) {
            try { libVLC.release(); } catch (Exception ignored) {}
            libVLC = null;
        }
    }

    /** EndReached moves to the next queue track (VLC's audio player
     *  behaviour); the last track ends the session and the screen
     *  closes back to the folder. */
    private final MediaPlayer.EventListener eventListener = new MediaPlayer.EventListener() {
        @Override public void onEvent(MediaPlayer.Event event) {
            switch (event.type) {
                case MediaPlayer.Event.Playing:
                    setPlayIcon(true);
                    if (!seekedToResume) {
                        seekedToResume = true;
                        long resume = history.resumePosition(historyKey);
                        if (resume > 0 && player != null) player.setTime(resume);
                    }
                    break;
                case MediaPlayer.Event.Paused:
                    setPlayIcon(false);
                    break;
                case MediaPlayer.Event.Stopped:
                    setPlayIcon(false);
                    break;
                case MediaPlayer.Event.EndReached:
                    savePosition();
                    if (!playNext()) {
                        stopPlayback();
                        finish();
                    }
                    break;
                case MediaPlayer.Event.EncounteredError:
                    if (!smbRetryDone && playUri != null && playUri.startsWith("smb://")) {
                        smbRetryDone = true;
                        forceSmb1 = !forceSmb1;
                        seekedToResume = false;
                        restartCurrentTrack();
                    } else {
                        showErrorDialog(getString(R.string.audio_playback_error));
                    }
                    break;
            }
        }
    };

    // ------------------------------------------------------------ metadata

    /** VLC's parsing approach (MediaParsingService: media.parse(),
     *  then the ArtworkURL meta; BitmapUtil.readCoverBitmap decodes
     *  that path with downsampling): parse on a background thread —
     *  NEVER on the UI thread, an SMB parse is network I/O — then
     *  apply title / artist / album / art. A parse that finds
     *  nothing leaves the filename + placeholder in place — never
     *  blank. */
    private void parseMetadataAsync(final String uri) {
        final int gen = ++parseGen;
        new Thread(new Runnable() {
            @Override public void run() {
                if (libVLC == null) return;
                String metaTitle = null, metaArtist = null, metaAlbum = null;
                Bitmap art = null;
                Media media = null;
                try {
                    media = new Media(libVLC, toUri(uri));
                    int flags = uri != null && uri.startsWith("smb://")
                            ? (IMedia.Parse.ParseNetwork | IMedia.Parse.FetchNetwork)
                            : IMedia.Parse.FetchLocal;
                    media.parse(flags);
                    metaTitle = media.getMeta(IMedia.Meta.Title);
                    metaArtist = media.getMeta(IMedia.Meta.Artist);
                    metaAlbum = media.getMeta(IMedia.Meta.Album);
                    String artUrl = media.getMeta(IMedia.Meta.ArtworkURL);
                    art = decodeArt(artUrl);
                } catch (Exception ignored) {
                } finally {
                    if (media != null) {
                        try { media.release(); } catch (Exception ignored) {}
                    }
                }
                final String fTitle = metaTitle;
                final String fArtist = metaArtist;
                final String fAlbum = metaAlbum;
                final Bitmap fArt = art;
                handler.post(new Runnable() {
                    @Override public void run() {
                        // A newer track started while this parse was
                        // running — its results belong to the old one.
                        if (gen != parseGen) return;
                        if (fTitle != null && !fTitle.trim().isEmpty()) {
                            TvAudioPlayerActivity.this.metaTitle = fTitle.trim();
                        }
                        TvAudioPlayerActivity.this.metaArtist = fArtist;
                        TvAudioPlayerActivity.this.metaAlbum = fAlbum;
                        TvAudioPlayerActivity.this.metaArt = fArt;
                        syncMetadata();
                    }
                });
            }
        }).start();
    }

    /** VLC's BitmapUtil.readCoverBitmap, same idea: decode the art
     *  path libVLC extracted, bounds first, downsampled so a huge
     *  embedded cover never blows up memory. Returns null for
     *  anything that is not a decodable local image file. */
    private Bitmap decodeArt(String artUrl) {
        if (artUrl == null || artUrl.isEmpty()) return null;
        try {
            String path = artUrl;
            if (path.startsWith("file://")) path = Uri.parse(path).getPath();
            if (path == null || path.startsWith("attachment://")) return null;
            File f = new File(path);
            if (!f.exists() || !f.isFile()) return null;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int sample = 1;
            while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, opts);
        } catch (Exception ignored) {
            return null;
        }
    }

    // ------------------------------------------------------------ ui

    private void syncMetadata() {
        String title = displayTitle();
        if (tvTitle != null) tvTitle.setText(title == null ? "" : title);
        if (tvArtist != null) {
            tvArtist.setText((metaArtist == null || metaArtist.trim().isEmpty())
                    ? getString(R.string.audio_unknown_artist) : metaArtist.trim());
        }
        if (tvAlbum != null) {
            tvAlbum.setText((metaAlbum == null || metaAlbum.trim().isEmpty())
                    ? getString(R.string.audio_unknown_album) : metaAlbum.trim());
        }
        if (cover != null) {
            if (metaArt != null) cover.setImageBitmap(metaArt);
            // v2.4-tv: the placeholder follows the theme (blue in
            // White, mauve in Dimm).
            else cover.setImageResource(ThemeHelper.resolveDrawable(
                    this, R.attr.albumPlaceholder, R.drawable.ic_album_placeholder));
        }
    }

    private void updateTrackIndex() {
        if (tvTrackIndex != null && queueUris != null && !queueUris.isEmpty()) {
            tvTrackIndex.setText(getString(R.string.audio_track_index,
                    currentIndex + 1, queueUris.size()));
        } else if (tvTrackIndex != null) {
            tvTrackIndex.setText("");
        }
    }

    private void setPlayIcon(boolean playing) {
        if (btnPlayPause != null) {
            btnPlayPause.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);
            btnPlayPause.setContentDescription(playing ? "Pause" : "Play");
        }
    }

    private void showErrorDialog(String message) {
        if (isFinishing() || finishingFromError) return;
        finishingFromError = true;
        new AlertDialog.Builder(this)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        stopPlayback();
                        finish();
                    }
                })
                .setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override public void onCancel(DialogInterface d) {
                        stopPlayback();
                        finish();
                    }
                })
                .show();
    }

    public boolean isPlaying() {
        try { return player != null && player.isPlaying(); } catch (Exception e) { return false; }
    }

    public long getTime() {
        try { return player == null ? 0 : player.getTime(); } catch (Exception e) { return 0; }
    }

    public long getLength() {
        try { return player == null ? 0 : player.getLength(); } catch (Exception e) { return 0; }
    }

    private String displayTitle() {
        if (metaTitle != null && !metaTitle.trim().isEmpty()) return metaTitle.trim();
        if (queueTitles != null && currentIndex < queueTitles.size()) return queueTitles.get(currentIndex);
        return playUri == null ? "" : playUri;
    }

    private void savePosition() {
        if (prefs != null && !prefs.historyEnabled()) return;
        if (player != null && historyKey != null) {
            try {
                history.savePosition(historyKey, player.getTime(), player.getLength());
            } catch (Exception ignored) {}
        }
    }

    private static String fmt(long ms) {
        long s = ms / 1000;
        if (s >= 3600) return String.format("%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60);
        return String.format("%d:%02d", s / 60, s % 60);
    }

    private Uri toUri(String uri) {
        if (uri == null) return Uri.EMPTY;
        if (uri.contains("://")) return Uri.parse(uri);
        return Uri.fromFile(new File(uri));
    }

    // ------------------------------------------------------------ queue list

    private class QueueAdapter extends RecyclerView.Adapter<QueueAdapter.QVH> {
        @Override public QVH onCreateViewHolder(ViewGroup parent, int viewType) {
            View v = getLayoutInflater().inflate(R.layout.audio_queue_row, parent, false);
            return new QVH(v);
        }

        @Override public void onBindViewHolder(QVH h, final int position) {
            String name = "";
            if (queueTitles != null && position < queueTitles.size()) {
                name = queueTitles.get(position);
            }
            h.title.setText(name);
            boolean current = position == currentIndex;
            // v2.5-tv: the playing row is NexPlayer blue; the rest
            // are dark text ON the light card — resolved from the
            // app theme (see the queueTitleColor comment), never
            // the Player theme's white nexText.
            // v2.5.1-tv: the playing row now uses nexBlueDark (deep
            // coral in Dimm) instead of nexBlue — coral pink on the
            // cream card is only ~1.6:1, too faint for the song name;
            // deep coral is ~2.8:1 bold. White keeps the same blue
            // (nexBlueDark is #0084FF there).
            h.title.setTextColor(current
                    ? ThemeHelper.resolveColor(TvAudioPlayerActivity.this, R.attr.nexBlueDark)
                    : queueTitleColor);
            h.index.setText(String.valueOf(position + 1));
            h.index.setTextColor(current
                    ? ThemeHelper.resolveColor(TvAudioPlayerActivity.this, R.attr.nexBlueDark)
                    : queueIndexColor);
            h.itemView.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (position != currentIndex) playTrack(position);
                }
            });
        }

        @Override public int getItemCount() {
            return queueUris == null ? 0 : queueUris.size();
        }

        class QVH extends RecyclerView.ViewHolder {
            final TextView title;
            final TextView index;
            QVH(View v) {
                super(v);
                title = v.findViewById(R.id.queueRowTitle);
                index = v.findViewById(R.id.queueRowIndex);
            }
        }
    }
}
