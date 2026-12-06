package neel.nex.player;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;

import androidx.fragment.app.FragmentActivity;

/**
 * TV launcher activity — the Leanback entry point (CATEGORY_LEANBACK_LAUNCHER).
 * Hosts TvHomeFragment.
 *
 * v1-tv1 LAUNCH BUG (fixed in tv2): this class extended AppCompatActivity
 * while using Theme.NexPlayer.Tv, whose parent is Theme.Leanback — a
 * PLATFORM theme (Theme.Leanback -> Theme.LeanbackBase ->
 * android:Theme.Holo.NoActionBar), NOT an AppCompat theme. Leanback's
 * values.xml defines no windowActionBar at all, so
 * AppCompatDelegateImpl.ensureSubDecor() threw IllegalStateException
 * ("You need to use a Theme.AppCompat theme (or descendant) with this
 * activity") from setContentView() — before a single pixel was drawn.
 * On the TV that looked like: tap the icon -> nothing; Settings -> Open
 * -> black screen ~1s -> back to the launcher. Every launch, 100%.
 * Leanback activities must be plain FragmentActivity (the Leanback
 * sample pattern) with Theme.Leanback — that is what this is now.
 *
 * A plain FragmentActivity has no AppCompat night-mode delegate, so the
 * saved white/dark theme would stop applying to the TV home (it would
 * follow the TV's system uiMode instead). attachBaseContext wraps the
 * base context with a Configuration whose night flag matches the saved
 * pref, so values-night colours still follow Settings on this screen.
 *
 * First-run routing: the Leanback launcher bypasses MainActivity, so a
 * fresh TV install would skip Welcome -> Permissions -> SMB setup
 * entirely and land on the home with nothing configured. Route to
 * WelcomeActivity here when first-run is not done; the flow ends with
 * SmbSetupActivity CONTINUE -> HomeRouter -> this activity.
 */
public class TvHomeActivity extends FragmentActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        Prefs prefs = new Prefs(newBase);
        Configuration config = new Configuration(newBase.getResources().getConfiguration());
        int night = prefs.isDark() ? Configuration.UI_MODE_NIGHT_YES
                : Configuration.UI_MODE_NIGHT_NO;
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | night;
        super.attachBaseContext(newBase.createConfigurationContext(config));
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!new Prefs(this).isFirstRunDone()) {
            startActivity(new Intent(this, WelcomeActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_tv_home);
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.tvHomeContainer, new TvHomeFragment())
                    .commit();
        }
    }
}
