package neel.nex.player;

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

/**
 * TV home — Leanback BrowseSupportFragment, D-pad only.
 *
 * Rows (TV layout kept; phone sections fitted as Leanback rows):
 *   Continue watching — in-progress videos, newest first.
 *   Favorite — pinned folders in pin order, a horizontally
 *     scrolling row (hidden when nothing is pinned — no
 *     placeholder). The heading is a plain label: Neel cut the
 *     phone's heading-click-opens-panel on TV, so it opens nothing.
 *   Browsing — Internal memory, Local Network, Add a new server,
 *     All Videos (moved here from the old Video row, 2.5.8), USB
 *   Browsing row's All Videos opens the real flat list, not the
 *     internal folder.
 *   Recently added — newest local videos.
 *   Other    — Settings, About (red dot when an update waits)
 * The old "Video" row is gone (its two cards moved out).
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
public class TvHomeFragment extends TvHomeActionsChunk {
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

        // --- Favorite row (v3.0-tv, phone 2.5.8 home rework): the
        // pinned folders, in pin order, as a horizontally scrolling
        // row of the same TvCards. The row is built by
        // refreshFavoriteRow() (onResume) and hidden entirely when
        // nothing is pinned — no placeholder, no empty row. The
        // heading is a plain label (Leanback headers have no click
        // path here): Neel cut the phone's heading-click-opens-panel
        // on TV, so nothing is wired to it. Cards keep their current
        // look; the selector is the same 18dp ring as every other
        // row (TvListRowPresenter), corners sharp and solid.
        favRowAdapter = new ArrayObjectAdapter(presenter);
        favRow = new ListRow(new HeaderItem(0, "Favorite"), favRowAdapter);
        continueRowAdapter = new ArrayObjectAdapter(presenter);
        continueRow = new ListRow(new HeaderItem(3, "Continue watching"),
                continueRowAdapter);
        recentRowAdapter = new ArrayObjectAdapter(presenter);
        recentRow = new ListRow(new HeaderItem(4, "Recently added"),
                recentRowAdapter);

        // --- All Videos (v3.0-tv, phone 2.5.8): moved from the old
        // Video row into the Browsing row's empty slot (index 3),
        // next to Add server. Same card, same count subtitle.
        // Opens the REAL flat list (MODE_ALL_VIDEOS), not the
        // internal folder.
        allVideosCard = new TvCard("All Videos", "…", R.drawable.ic_video,
                new Runnable() {
                    @Override public void run() { openAllVideos(); }
                });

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
        browseAdapter.add(allVideosCard);
        // v2.0: the USB storage card is added by refreshUsbCard()
        // (onResume + on mount/unmount) — only while a USB/OTG
        // volume is connected. No volume, no card.

        // --- Other row ---
        otherAdapter = new ArrayObjectAdapter(presenter);
        settingsCard = new TvCard("Settings", "Playback, audio, theme",
                R.drawable.ic_settings, new Runnable() {
                    @Override public void run() {
                        startActivity(new Intent(requireContext(), SettingsActivity.class));
                    }
                });
        aboutCard = new TvCard("About", "v" + BuildConfig.VERSION_NAME,
                R.drawable.ic_info, new Runnable() {
                    @Override public void run() {
                        startActivity(new Intent(requireContext(), AboutActivity.class));
                    }
                });
        otherAdapter.add(settingsCard);
        otherAdapter.add(aboutCard);

        rowsAdapter = new ArrayObjectAdapter(rowPresenter);
        // v3.0-tv: the Favorite row is added by refreshFavoriteRow()
        // (onResume) only when something is pinned — never an empty row.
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

}
