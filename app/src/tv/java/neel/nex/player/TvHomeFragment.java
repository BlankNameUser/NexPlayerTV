package neel.nex.player;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.util.TypedValue;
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
 * v1.0-tv5: Streams is GONE (Neel, 7 Dec 2026 — "delete that totally,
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
    private TvCard favoriteCard;
    private TvCard allVideosCard;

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
        setBrandColor(ContextCompat.getColor(requireContext(), R.color.nex_blue));
        setHeadersState(HEADERS_ENABLED);
        setHeadersTransitionOnBackEnabled(true);

        TvCardPresenter presenter = new TvCardPresenter();

        // v1-tv5 (Neel's confirmed diagnosis, 7 Dec 2026): the selected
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
        ArrayObjectAdapter browseAdapter = new ArrayObjectAdapter(presenter);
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

    @Override public void onResume() {
        super.onResume();
        refreshFavoriteSubtitle();
        countVideos();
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
     *  several -> pick from a list. (Same flow as HomeActivity.openFavoriteCard;
     *  AlertDialog lists are D-pad navigable, so this works on TV as-is.) */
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
        String[] names = new String[entries.size()];
        for (int i = 0; i < entries.size(); i++) {
            names[i] = MediaItem.shortName(entries.get(i).split("\\|", 2)[0]);
        }
        new android.app.AlertDialog.Builder(requireContext())
                .setTitle("Favorites")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        openFavorite(entries.get(which));
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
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
