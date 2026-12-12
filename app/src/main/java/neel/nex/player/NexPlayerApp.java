package neel.nex.player;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

/** TV themes are White and Dimm only; night mode stays off. */
public class NexPlayerApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        // The verbose libVLC log can hold smb://user:password@
        // play URIs — never keep it once verbose logging is off.
        // Stale legacy shared-log copies never survive a restart
        // by more than an hour either.
        try {
            if (!new Prefs(this).verboseLogs()) {
                Prefs.deleteVlcLog(this);
            } else {
                java.io.File[] copies =
                        new java.io.File(getCacheDir(), "shared-log").listFiles();
                long cutoff = System.currentTimeMillis() - 60L * 60L * 1000L;
                if (copies != null) for (java.io.File c : copies) {
                    if (c.isFile() && c.lastModified() < cutoff) c.delete();
                }
            }
        } catch (Exception ignored) {}
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
    }
}
