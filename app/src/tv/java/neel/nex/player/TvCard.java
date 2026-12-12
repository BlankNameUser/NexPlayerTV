package neel.nex.player;

/**
 * One card on the TV home screen — title, one-line subtitle, icon,
 * and the action that runs when the user presses OK on it.
 */
public class TvCard {
    public final String title;
    public String subtitle;
    public final int iconRes;
    public final Runnable action;
    public boolean badge = false;

    public TvCard(String title, String subtitle, int iconRes, Runnable action) {
        this.title = title;
        this.subtitle = subtitle;
        this.iconRes = iconRes;
        this.action = action;
    }
}
