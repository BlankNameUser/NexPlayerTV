package neel.nex.player;

import android.app.Activity;
import android.content.Context;
import android.content.res.TypedArray;

import androidx.appcompat.app.AppCompatDelegate;

/** TV themes: White and Dimm only. */
public final class Themes {
    public static final String WHITE = "white";
    public static final String DIMM = "dimm";

    private Themes() {}

    public static void applyNightMode(String theme) {
        int mode = AppCompatDelegate.MODE_NIGHT_NO;
        if (AppCompatDelegate.getDefaultNightMode() != mode) {
            AppCompatDelegate.setDefaultNightMode(mode);
        }
    }

    public static void applyTo(Activity a, String theme) {
        if (DIMM.equals(theme)) a.setTheme(R.style.Theme_NexPlayer_Dimm);
    }

    public static int color(Context ctx, int attr) {
        TypedArray ta = ctx.obtainStyledAttributes(new int[]{attr});
        try {
            return ta.getColor(0, 0xFF000000);
        } finally {
            ta.recycle();
        }
    }
}
