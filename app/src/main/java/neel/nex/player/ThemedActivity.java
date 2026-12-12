package neel.nex.player;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

/** Base for themed TV screens: White or Dimm. */
public abstract class ThemedActivity extends AppCompatActivity {
    private String createdTheme;

    // 4.5.7 ghost fix: the old focus "glide" scaled the newly focused
    // view 0.985 -> 1.015 while the previous row shrank back to 1.0.
    // Full-width Settings/About rows therefore grew past their card
    // edges and over their neighbours, and the moving scaled text
    // read as doubled/ghosted rows during D-pad movement (video
    // 979c7314). Focus movement is now the selector's own clean
    // background crossfade only — no scale, no overlap, text never
    // moves. Do not re-add a scale-settle here.
    @Override protected void onCreate(Bundle savedInstanceState) {
        createdTheme = new Prefs(this).theme();
        Themes.applyNightMode(createdTheme);
        Themes.applyTo(this, createdTheme);
        super.onCreate(savedInstanceState);
    }

    @Override protected void onResume() {
        super.onResume();
        String now = new Prefs(this).theme();
        if (createdTheme != null && !createdTheme.equals(now)) {
            createdTheme = now;
            recreate();
        }
    }

    protected void onThemeChosen(String theme) {
        new Prefs(this).setTheme(theme);
        Themes.applyNightMode(theme);
        if (!theme.equals(createdTheme)) {
            createdTheme = theme;
            recreate();
        }
    }
}
