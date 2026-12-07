package neel.nex.player;

import android.app.Dialog;
import android.content.BroadcastReceiver;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Environment;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.leanback.app.BrowseSupportFragment;
import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.HeaderItem;
import androidx.leanback.widget.ListRow;
import androidx.leanback.widget.OnItemViewClickedListener;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.Row;
import androidx.leanback.widget.RowPresenter;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * TV home — Leanback BrowseSupportFragment, D-pad only.
 *
 * Rows (same content as the phone Home, v15+):
 *   Video    — Favorite first, All Videos second (same order, same meaning)
 *   Browsing — Internal memory, Local Network, Add a new server
 *   Other    — Settings, About
 * v1.0-tv5: Streams is GONE (the author, 7 Dec 2026 — "delete that totally,
 * it doesn't work, nor i need either"). StreamsActivity is deleted too,
 * so there is no orphaned route to it.
 *
 * Every card is reachable by D-pad (arrows + OK + Back); the focused card
 * always shows a blue ring (tv_card_bg). Click actions reuse the exact
 * same intents as HomeActivity — the browsing, SMB setup, player and
 * Settings screens are the shared ones, so nothing about SMB, favorites,
 * resume or badges is reimplemented here.
 * TV stays clean: no frost, no blur — the page is the flat nex_bg surface.
 */
public class TvHomeFragment extends BrowseSupportFragment {

    // Leanback 1.0.0 API note (verified by decompiling the AAR):
    // there is NO setFocusZoomFactor() and NO FocusZoom constants
    // class in 1.0.0 — the zoom factor is constructor-only, and the
    // no-arg constructor passes 2 (MEDIUM). TvListRowPresenter passes
    // 0 = NONE (no scaling), which is what the rows use (tv3).
    private Prefs prefs;
    private ArrayObjectAdapter videoRowAdapter;
    private ArrayObjectAdapter browseAdapter;
    private TvCard favoriteCard;
    private TvCard allVideosCard;
    /** v2.0: USB volumes currently shown as cards, by mount path —
     *  the Browsing row is only rebuilt when this set actually
     *  changes, so Leanback keeps the D-pad focus where it was. */
    private List<String> usbCardPaths = new ArrayList<>();
    /** v2.0: USB mount/unmount monitor (VLC ExternalMonitor
     *  pattern: register on start, unregister on stop). */
    private BroadcastReceiver usbReceiver;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(requireContext());
        setTitle("NexPlayer");
        // v1-tv4 (photo 8335): the Leanback title was barely visible —
        // its colour is lb_browse_title_color #EEEEEE, made for a DARK
        // background, so on our light page it was a ghost. The text
        // colour is now nex_title_brand (slightly visible, not loud)
        // via the browseTitleTextStyle override in Theme.NexPlayer.Tv,
        // and the icon sits BEFORE the word: setBadgeDrawable is the
        // Leanback-native way — the badge ImageView is 60dp tall and
        // the title text is 44sp, so brand_badge.png carries the glyph
        // at 73% of its canvas, rendering ~44dp: text and icon similar,
        // one cohesive mark. The glyph is transparent, so it blends
        // into the page (no card, no shadow).
        setBadgeDrawable(ContextCompat.getDrawable(requireContext(),
                R.drawable.brand_badge));
        setBrandColor(ThemeHelper.resolveColor(requireContext(), R.attr.nexBlueDark));
        setHeadersState(HEADERS_ENABLED);
        setHeadersTransitionOnBackEnabled(true);

        TvCardPresenter presenter = new TvCardPresenter();

        // v1-tv5 (the author's confirmed diagnosis, 7 Dec 2026): the selected
        // card got a SQUARE-ISH OUTER while its own corners stayed
        // round, and unselected rows went DARK GREY. Both are Leanback
        // 1.0.0 defaults, fixed in TvListRowPresenter: the shadow
        // outline now uses the card's real 18dp radius (was Leanback's
        // 2dp default), and the row select effect (the dim overlay that
        // darkened whole rows) is OFF, so every row keeps the same card
        // colour. Focus zoom stays NONE (tv3) — ring only.
        int radiusPx = (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 18,
                requireContext().getResources().getDisplayMetrics());
        TvListRowPresenter rowPresenter = new TvListRowPresenter(radiusPx);
        rowPresenter.setSelectEffectEnabled(false);
        rowPresenter.enableChildRoundedCorners(true);
        rowPresenter.setHeaderPresenter(new TvRowHeaderPresenter());

        // --- Video row: Favorite first, All Videos second (phone v15) ---
        videoRowAdapter = new ArrayObjectAdapter(presenter);
        favoriteCard = new TvCard("Favorite", "No favourites yet", R.drawable.ic_star,
                new Runnable() {
                    @Override public void run() { openFavoriteCard(); }
                });
        allVideosCard = new TvCard("All Videos", "…", R.drawable.ic_video,
                new Runnable() {
                    @Override public void run() { openInternal(); }
                });
        videoRowAdapter.add(favoriteCard);
        videoRowAdapter.add(allVideosCard);

        // --- Browsing row ---
        browseAdapter = new ArrayObjectAdapter(presenter);
        browseAdapter.add(new TvCard("Internal memory", "Videos on this TV",
                R.drawable.ic_folder, new Runnable() {
                    @Override public void run() { openInternal(); }
                }));
        browseAdapter.add(new TvCard("Local Network", "SMB servers on your network",
                R.drawable.ic_server, new Runnable() {
                    @Override public void run() { openLocal(); }
                }));
        browseAdapter.add(new TvCard("Add a new server", "Set up SMB User Mode",
                R.drawable.ic_add, new Runnable() {
                    @Override public void run() {
                        startActivity(new Intent(requireContext(), SmbSetupActivity.class));
                    }
                }));
        // v2.0: the USB storage card is added by refreshUsbCard()
        // (onResume + on mount/unmount) — only while a USB/OTG
        // volume is connected. No volume, no card.

        // --- Other row ---
        ArrayObjectAdapter otherAdapter = new ArrayObjectAdapter(presenter);
        otherAdapter.add(new TvCard("Settings", "Playback, audio, theme",
                R.drawable.ic_settings, new Runnable() {
                    @Override public void run() {
                        startActivity(new Intent(requireContext(), SettingsActivity.class));
                    }
                }));
        otherAdapter.add(new TvCard("About", "v" + BuildConfig.VERSION_NAME,
                R.drawable.ic_info, new Runnable() {
                    @Override public void run() {
                        startActivity(new Intent(requireContext(), AboutActivity.class));
                    }
                }));

        ArrayObjectAdapter rowsAdapter = new ArrayObjectAdapter(rowPresenter);
        rowsAdapter.add(new ListRow(new HeaderItem(0, "Video"), videoRowAdapter));
        rowsAdapter.add(new ListRow(new HeaderItem(1, "Browsing"), browseAdapter));
        rowsAdapter.add(new ListRow(new HeaderItem(2, "Other"), otherAdapter));
        setAdapter(rowsAdapter);

        setOnItemViewClickedListener(new OnItemViewClickedListener() {
            @Override public void onItemClicked(Presenter.ViewHolder itemViewHolder, Object item,
                                                RowPresenter.ViewHolder rowViewHolder, Row row) {
                if (item instanceof TvCard && ((TvCard) item).action != null) {
                    ((TvCard) item).action.run();
                }
            }
        });
    }

    @Override public void onStart() {
        super.onStart();
        // v2.0: live USB card — plug a drive in and the card appears,
        // unplug it and the card goes away (VLC ExternalMonitor
        // lifecycle: register on start, unregister on stop).
        usbReceiver = UsbStorageMonitor.register(requireContext(),
                new UsbStorageMonitor.Listener() {
                    @Override public void onVolumesChanged(
                            List<UsbStorageMonitor.UsbVolume> volumes) {
                        refreshUsbCard();
                    }
                });
    }

    @Override public void onStop() {
        super.onStop();
        UsbStorageMonitor.unregister(requireContext(), usbReceiver);
        usbReceiver = null;
    }

    @Override public void onResume() {
        super.onResume();
        refreshFavoriteSubtitle();
        refreshUsbCard();
        countVideos();
    }

    /** v2.0: rebuild the Browsing row with one "USB storage" card
     *  per mounted removable volume — and NO card at all when no
     *  USB/OTG volume is connected. Only rebuilds when the set of
     *  mount paths actually changed, so the D-pad focus is not
     *  disturbed by a no-op refresh on every resume. */
    private void refreshUsbCard() {
        if (!isAdded() || browseAdapter == null) return;
        List<UsbStorageMonitor.UsbVolume> vols =
                UsbStorageMonitor.listVolumes(requireContext());
        List<String> paths = new ArrayList<>();
        for (UsbStorageMonitor.UsbVolume v : vols) paths.add(v.path);
        if (paths.equals(usbCardPaths)) return;
        usbCardPaths = paths;
        browseAdapter.clear();
        browseAdapter.add(new TvCard("Internal memory", "Videos on this TV",
                R.drawable.ic_folder, new Runnable() {
                    @Override public void run() { openInternal(); }
                }));
        browseAdapter.add(new TvCard("Local Network", "SMB servers on your network",
                R.drawable.ic_server, new Runnable() {
                    @Override public void run() { openLocal(); }
                }));
        browseAdapter.add(new TvCard("Add a new server", "Set up SMB User Mode",
                R.drawable.ic_add, new Runnable() {
                    @Override public void run() {
                        startActivity(new Intent(requireContext(), SmbSetupActivity.class));
                    }
                }));
        for (final UsbStorageMonitor.UsbVolume v : vols) {
            browseAdapter.add(new TvCard("USB storage", v.label,
                    R.drawable.ic_usb, new Runnable() {
                        @Override public void run() { openUsb(v); }
                    }));
        }
    }

    /** v2.0: open a USB volume in the same folder browser as
     *  Internal memory (MODE_INTERNAL on a file path) — same
     *  listing, badges, resume, favourites and player. */
    private void openUsb(UsbStorageMonitor.UsbVolume vol) {
        Intent i = new Intent(requireContext(), BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_INTERNAL);
        i.putExtra(BrowserActivity.EXTRA_URI, vol.path);
        i.putExtra(BrowserActivity.EXTRA_TITLE, vol.label);
        startActivity(i);
    }

    private void openInternal() {
        Intent i = new Intent(requireContext(), BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_INTERNAL);
        i.putExtra(BrowserActivity.EXTRA_URI,
                Environment.getExternalStorageDirectory().getAbsolutePath());
        i.putExtra(BrowserActivity.EXTRA_TITLE, "Internal memory");
        startActivity(i);
    }

    private void openLocal() {
        Intent i = new Intent(requireContext(), BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_LOCAL);
        i.putExtra(BrowserActivity.EXTRA_TITLE, "Local Network");
        startActivity(i);
    }

    /** Same Favorite subtitle as the phone Home (v15/v16): pinned count +
     *  first pinned item's shortened name, or "No favourites yet". */
    private void refreshFavoriteSubtitle() {
        Set<String> favs = prefs.favorites();
        if (favs.isEmpty()) {
            favoriteCard.subtitle = "No favourites yet";
        } else {
            String first = null;
            for (String f : favs) {
                String[] parts = f.split("\\|", 2);
                first = parts.length > 0 ? parts[0] : f;
                break;
            }
            String shortFirst = MediaItem.shortName(first);
            favoriteCard.subtitle = favs.size() == 1
                    ? shortFirst : favs.size() + " favourites • " + shortFirst;
        }
        if (videoRowAdapter != null) videoRowAdapter.notifyItemRangeChanged(0, 1);
    }

    /** Tap the Favorite card: no favourites -> hint toast; one -> open it;
     *  several -> pick from a list. (Same flow as HomeActivity.openFavoriteCard.)
     *  v1.8: the chooser is no longer the grey AlertDialog list — it is a
     *  custom Dialog that looks like the rest of NexPlayer (white tv_card,
     *  blue star title, tv_card_bg rows with the blue focus ring, blue
     *  primary CANCEL). Behaviour is identical: same list, tap opens,
     *  CANCEL / Back dismisses.
     *  v1.9: the v1.8 rows were a ListView and could never be reached by
     *  D-pad (only CANCEL was selectable) — the rows are now real
     *  focusable views with an explicit focus chain (see below). */
    private void openFavoriteCard() {
        Set<String> favs = prefs.favorites();
        if (favs.isEmpty()) {
            Toast.makeText(requireContext(),
                    "No favourites yet — press the star on a folder to pin it",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        final List<String> entries = new ArrayList<>(favs);
        if (entries.size() == 1) {
            openFavorite(entries.get(0));
            return;
        }
        final String[] names = new String[entries.size()];
        for (int i = 0; i < entries.size(); i++) {
            names[i] = MediaItem.shortName(entries.get(i).split("\\|", 2)[0]);
        }
        final Dialog dialog = new Dialog(requireContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_favorites);
        dialog.setCancelable(true);
        if (dialog.getWindow() != null) {
            // Transparent window so the dialog's own rounded white card
            // is the visible shape — no grey system frame behind it.
            dialog.getWindow().setBackgroundDrawable(
                    new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        // v1.9: rows are real focusable views in a LinearLayout, NOT a
        // ListView (v1.8 regression: ListView selection sets
        // state_selected, tv_card_bg only answers state_focused, and
        // focus never landed on a row — only CANCEL was reachable).
        // Explicit focus chain: row -> row -> CANCEL; first row takes
        // focus when the dialog opens; OK on a row opens it.
        LinearLayout list = dialog.findViewById(R.id.favList);
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        View firstRow = null;
        View prevRow = null;
        for (int i = 0; i < names.length; i++) {
            final int position = i;
            TextView row = (TextView) inflater.inflate(
                    R.layout.dialog_favorite_row, list, false);
            row.setText(names[i]);
            row.setId(View.generateViewId());
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    dialog.dismiss();
                    openFavorite(entries.get(position));
                }
            });
            if (prevRow != null) {
                prevRow.setNextFocusDownId(row.getId());
                row.setNextFocusUpId(prevRow.getId());
            } else {
                firstRow = row;
            }
            list.addView(row);
            prevRow = row;
        }
        Button cancel = dialog.findViewById(R.id.favCancel);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        if (prevRow != null) {
            prevRow.setNextFocusDownId(cancel.getId());
            cancel.setNextFocusUpId(prevRow.getId());
        }
        dialog.show();
        // D-pad lands on the first favourite straight away.
        if (firstRow != null) {
            final View row0 = firstRow;
            row0.post(new Runnable() {
                @Override public void run() { row0.requestFocus(); }
            });
        }
    }

    private void openFavorite(String entry) {
        String[] parts = entry.split("\\|", 2);
        String label = parts.length > 0 ? parts[0] : entry;
        String uri = parts.length > 1 ? parts[1] : "";
        Intent i = new Intent(requireContext(), BrowserActivity.class);
        if (uri.startsWith("smb://")) {
            i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_SMB);
            String host = SmbClient.hostOf(uri);
            for (String s : prefs.servers()) {
                String[] p = s.split("\\|", -1);
                if (p.length >= 4 && p[0].equals(host)) {
                    i.putExtra(BrowserActivity.EXTRA_SMB_USER, p[2]);
                    i.putExtra(BrowserActivity.EXTRA_SMB_PASS, p[3]);
                }
            }
        } else {
            i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_INTERNAL);
        }
        i.putExtra(BrowserActivity.EXTRA_URI, uri);
        i.putExtra(BrowserActivity.EXTRA_TITLE, label);
        startActivity(i);
    }

    /** Same capped recursive count as HomeActivity (depth 4, max 2000 files),
     *  on a background thread — the TV's storage is small, this is cheap. */
    private void countVideos() {
        new Thread(new Runnable() {
            @Override public void run() {
                final int[] count = {0};
                countRecursive(Environment.getExternalStorageDirectory(), count, 0);
                if (!isAdded()) return;
                requireActivity().runOnUiThread(new Runnable() {
                    @Override public void run() {
                        allVideosCard.subtitle = count[0] + " videos";
                        if (videoRowAdapter != null) {
                            videoRowAdapter.notifyItemRangeChanged(1, 1);
                        }
                    }
                });
            }
        }).start();
    }

    private void countRecursive(File dir, int[] count, int depth) {
        if (dir == null || depth > 4 || count[0] > 2000) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (count[0] > 2000) return;
            if (f.isDirectory()) {
                if (!f.getName().startsWith(".")) countRecursive(f, count, depth + 1);
            } else {
                MediaItem m = new MediaItem(f.getName(), f.getAbsolutePath(), false, false, 0);
                if (m.isVideo()) count[0]++;
            }
        }
    }
}
