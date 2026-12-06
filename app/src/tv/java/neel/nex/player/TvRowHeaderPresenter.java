package neel.nex.player;

import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.RowHeaderPresenter;

/**
 * TV home row headers ("Video", "Browsing", "Other") — v1-tv3.
 *
 * Leanback's default header text is a faint grey that is barely readable
 * on the light theme (photo 8319: "Video" is almost invisible next to
 * the cards). This keeps Leanback's own header layout and selection
 * behaviour and only brightens the text: full-contrast nex_text, 18sp,
 * bold — so the row names are always legible in light and dark.
 *
 * The title TextView is found by walking the header view (no reliance
 * on Leanback's internal R ids or field names).
 */
public class TvRowHeaderPresenter extends RowHeaderPresenter {

    @Override public void onBindViewHolder(Presenter.ViewHolder viewHolder, Object item) {
        super.onBindViewHolder(viewHolder, item);
        TextView title = findTitle(viewHolder.view);
        if (title != null) {
            title.setTextColor(ContextCompat.getColor(
                    viewHolder.view.getContext(), R.color.nex_text));
            title.setTextSize(18);
            title.setTypeface(null, Typeface.BOLD);
        }
    }

    /** The header view is either the title TextView itself or a small
     *  layout containing it — find it either way. */
    private static TextView findTitle(View v) {
        if (v instanceof TextView) return (TextView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView t = findTitle(g.getChildAt(i));
                if (t != null) return t;
            }
        }
        return null;
    }
}
