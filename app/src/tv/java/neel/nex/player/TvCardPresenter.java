package neel.nex.player;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.leanback.widget.Presenter;

/**
 * Renders a TvCard (tv_card.xml) inside a Leanback row. The card root
 * uses tv_card_bg — a plain card that gains a blue focus ring when the
 * D-pad lands on it, so focus is always visible.
 */
public class TvCardPresenter extends Presenter {

    @Override public ViewHolder onCreateViewHolder(ViewGroup parent) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.tv_card, parent, false);
        return new ViewHolder(v);
    }

    @Override public void onBindViewHolder(ViewHolder viewHolder, Object item) {
        TvCard card = (TvCard) item;
        View v = viewHolder.view;
        ((ImageView) v.findViewById(R.id.tvCardIcon)).setImageResource(card.iconRes);
        ((TextView) v.findViewById(R.id.tvCardTitle)).setText(card.title);
        ((TextView) v.findViewById(R.id.tvCardSub)).setText(card.subtitle);
    }

    @Override public void onUnbindViewHolder(ViewHolder viewHolder) {
        // Nothing to release — icons are static drawables.
    }
}
