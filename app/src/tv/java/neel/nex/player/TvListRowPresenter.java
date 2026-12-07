package neel.nex.player;

import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.ShadowOverlayHelper;

/**
 * TV home row presenter — v1.0-tv5.
 *
 * Two Leanback 1.0.0 defaults broke the Home polish, both proven by
 * decompiling the AAR (leanback-1.0.0, javap on the shipped classes):
 *
 * 1) SQUARE-ISH OUTER AROUND THE SELECTED CARD (the author's confirmed
 *    diagnosis, 7 Dec 2026: "when selected, it gets squareish outer,
 *    and selected bar/thing corners stays rounds"). The row wraps every
 *    card in a ShadowOverlayContainer whose dynamic elevation shadow
 *    outline uses the radius from ShadowOverlayHelper.Options. The
 *    default ListRowPresenter.createShadowOverlayOptions() returns
 *    Options.DEFAULT, whose roundedCornerRadius is 0, so
 *    ShadowOverlayHelper falls back to Leanback's own
 *    lb_rounded_rect_corner_radius = 2dp — while our card is 18dp.
 *    The shadow around the focused card is therefore drawn with a
 *    nearly-square 2dp outline, choking the 18dp-rounded card. This
 *    subclass overrides createShadowOverlayOptions() to return the
 *    card's real 18dp radius (in px), so the shadow outline follows
 *    the card's exact rounded shape, inside and outside.
 *
 * 2) DARK GREY ROWS (Video row white, Browsing row dark grey, Other
 *    row white again). ListRowPresenter.applySelectLevelToChild paints
 *    the ColorOverlayDimmer's dark colour over every card of a row
 *    that is not selected — needsDefaultListSelectEffect() is
 *    isUsingDefaultListSelectEffect() (returns true) AND
 *    getSelectEffectEnabled(). setSelectEffectEnabled(false) turns
 *    the whole select effect off, so no row is ever dimmed and all
 *    rows use the same card colour in light and dark mode.
 *
 * Focus zoom stays NONE (tv3): focus is shown by the blue ring only.
 * Child rounded corners are enabled explicitly (the default is true,
 * but the shadow container only clips to the radius when this is on).
 */
public class TvListRowPresenter extends ListRowPresenter {

    private final int roundedCornerRadiusPx;

    /** @param roundedCornerRadiusPx the card's corner radius in px
     *  (18dp — must match tv_card's radius, else the shadow outline
     *  and the card disagree again). */
    public TvListRowPresenter(int roundedCornerRadiusPx) {
        super(0); // FOCUS_ZOOM_FACTOR_NONE — no scaling, ring only
        this.roundedCornerRadiusPx = roundedCornerRadiusPx;
    }

    @Override
    protected ShadowOverlayHelper.Options createShadowOverlayOptions() {
        return new ShadowOverlayHelper.Options()
                .roundedCornerRadius(roundedCornerRadiusPx);
    }
}
