package neel.nex.player;

import android.app.Activity;
import android.app.ProgressDialog;
import android.content.Context;
import android.util.TypedValue;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

/** v2.4-tv: the Dimm theme helper.
 *
 *  Dimm replaces the non-working dark option on TV.
 *  v2.5.1-tv: palette reworked — background is warm ivory #F4EFE8,
 *  surfaces cream #E5D9CC, primary accent coral pink #EA9897,
 *  secondary accent muted sage #A3A88B, text warm charcoal #403A35,
 *  focus outline deep coral #BD6868. White stays the default; dark
 *  mode is unchanged (night resources still resolve through the
 *  DayNight parent).
 *
 *  How it is applied: every activity calls ThemeHelper.apply(this)
 *  after super.onCreate() and before setContentView(). The Dimm
 *  theme is set on the activity, so every layout inflated from it
 *  (and every dialog built from it) resolves the ?attr/nex* values
 *  from the Dimm theme. The video player keeps its own black theme
 *  and never calls apply().
 *
 *  Two theme families, because the home is a plain FragmentActivity
 *  on the Leanback parent — an AppCompat theme there would crash it
 *  (the v1-tv1 bug, in reverse): AppCompatActivity gets
 *  Theme.NexPlayer.Dimm, anything else gets Theme.NexPlayer.Tv.Dimm.
 *  resolveColor/resolveDrawable let code read the same ?attr/ values
 *  that layouts use, so code-built views match. drawableName lets
 *  name-based lookups (SmbSetupActivity swaps backgrounds by name)
 *  find the _dimm nine-patches. */
public final class ThemeHelper {
    private ThemeHelper() {}

    public static boolean isDimm(Context ctx) {
        return "dimm".equals(new Prefs(ctx).theme());
    }

    public static void apply(Activity activity) {
        if (!isDimm(activity)) return;
        if (activity instanceof AppCompatActivity) {
            activity.setTheme(R.style.Theme_NexPlayer_Dimm);
        } else {
            activity.setTheme(R.style.Theme_NexPlayer_Tv_Dimm);
        }
    }

    /** Resolve a theme attribute colour (e.g. R.attr.nexText). */
    public static int resolveColor(Context ctx, int attr) {
        TypedValue tv = new TypedValue();
        ctx.getTheme().resolveAttribute(attr, tv, true);
        return tv.data;
    }

    /** Resolve a theme attribute drawable, falling back to fallbackRes. */
    public static int resolveDrawable(Context ctx, int attr, int fallbackRes) {
        TypedValue tv = new TypedValue();
        if (ctx.getTheme().resolveAttribute(attr, tv, true) && tv.resourceId != 0) {
            return tv.resourceId;
        }
        return fallbackRes;
    }

    /** For name-based drawable lookups: the Dimm variant of a base
     *  name (tv_card -> tv_card_dimm), if it exists; the base name
     *  otherwise. Verifies existence so a missing variant can never
     *  resolve to 0. */
    public static String drawableName(Context ctx, String base) {
        if (!isDimm(ctx)) return base;
        String dimm = base + "_dimm";
        int id = ctx.getResources().getIdentifier(dimm, "drawable", ctx.getPackageName());
        return id != 0 ? dimm : base;
    }

    /** v2.5-tv: framework ProgressDialogs (android.app) ignore the
     *  AppCompat colorBackgroundFloating that our AlertDialogs
     *  follow — they resolve their theme from
     *  android:alertDialogTheme, which our themes do not define, so
     *  they fall back to the platform default and stay WHITE in
     *  Dimm (Neel's video: the copy % dialog never went pink).
     *  Tint the shown dialog's window with the theme card — the
     *  rounded nine-patch, white in White, cream #E5D9CC in Dimm — so
     *  it follows the active theme like the rest of the UI. The
     *  dialog's own text stays the platform dark text, which
     *  reads on both. Call AFTER show(): getWindow() is null
     *  before. The fallback is 0 (not R.drawable.tv_card — that
     *  nine-patch is TV-only, and this is shared main code). */
    public static void themeProgressDialog(Activity activity, ProgressDialog dialog) {
        if (activity == null || dialog == null) return;
        android.view.Window w = dialog.getWindow();
        if (w == null) return;
        int res = resolveDrawable(activity, R.attr.card, 0);
        if (res == 0) return;
        android.graphics.drawable.Drawable d = ContextCompat.getDrawable(activity, res);
        if (d != null) w.setBackgroundDrawable(d);
    }
}
