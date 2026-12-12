package neel.nex.player;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

/** TV themes are White and Dimm only; night mode stays off. */
public class NexPlayerApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
    }
}
