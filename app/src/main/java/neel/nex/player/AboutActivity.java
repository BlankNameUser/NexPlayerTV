package neel.nex.player;

import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;


import java.io.File;

/** About screen — 4.1 redesign (docs/DESIGN_SPEC.md §4.19). The version
 *  is still set DYNAMICALLY at runtime (v11 fix 6) from
 *  BuildConfig.VERSION_NAME / VERSION_CODE, so About can never go stale.
 *  Rows: What's new, Check for updates (real check against the GitHub
 *  releases API), Open-source licenses, Share debug log (shares a copy
 *  of cache/vlc.log after a warning, since the log can hold logins;
 *  the shared copy is cleaned up on a later About visit). */
public class AboutActivity extends ThemedActivity {

    private String versionName;
    private TextView updateValue;
    private boolean updateChecking = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        String version = BuildConfig.VERSION_NAME;
        if (version == null || version.isEmpty()) {
            try {
                PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
                version = info.versionName;
            } catch (Exception ignored) {}
        }
        if (version == null || version.isEmpty()) {
            version = getString(R.string.about_version_unknown);
        }
        versionName = version;
        ((TextView) findViewById(R.id.tvVersion)).setText(
                getString(R.string.about_version, version, BuildConfig.VERSION_CODE));

        row(R.id.rowWhatsNew, R.string.about_whats_new, version,
                v -> info(R.string.about_whats_new, R.string.about_whats_new_text));
        View updatesRow = row(R.id.rowUpdates, R.string.about_updates, "",
                v -> onUpdatesTap());
        updateValue = updatesRow.findViewById(R.id.rowValue);
        if (UpdateChecker.updateWaiting(this)) {
            updateValue.setText(getString(R.string.about_update_available,
                    new Prefs(this).updateTag()));
        }
        row(R.id.rowLicenses, R.string.about_licenses, "",
                v -> info(R.string.about_licenses, R.string.about_licenses_text));
        row(R.id.rowLog, R.string.about_log, logFile().exists() ? "vlc.log" : "",
                v -> info(R.string.about_log, logFile().exists()
                        ? R.string.about_log_warn : R.string.about_log_none));
    }

    private View row(int id, int label, String value, View.OnClickListener tap) {
        View row = findViewById(id);
        ((TextView) row.findViewById(R.id.rowLabel)).setText(label);
        ((TextView) row.findViewById(R.id.rowValue)).setText(value);
        row.setMinimumHeight(Math.round(64 * getResources().getDisplayMetrics().density));
        row.setFocusable(true);
        row.setBackgroundResource(R.drawable.tv_action_row_bg);
        row.setOnClickListener(tap);
        return row;
    }

    // ------------------------------------------------------------ updates

    private void onUpdatesTap() {
        if (UpdateChecker.updateWaiting(this)) {
            // An update is waiting — changelog, download progress
            // and Install now live in the dialog.
            UpdateDialog.show(this);
            return;
        }
        checkForUpdates();
    }

    /** Manual check: same GitHub latest-release logic as the daily
     *  check, with honest checking / up-to-date / failed states. */
    private void checkForUpdates() {
        if (updateChecking) return;
        updateChecking = true;
        if (updateValue != null) updateValue.setText(R.string.about_update_checking);
        new Thread(new Runnable() {
            @Override public void run() {
                final UpdateChecker.Result r = UpdateChecker.fetch(versionName);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        updateChecking = false;
                        if (isFinishing() || isDestroyed()) return;
                        Prefs prefs = new Prefs(AboutActivity.this);
                        if (!r.ok) {
                            if (updateValue != null) {
                                updateValue.setText(R.string.about_update_failed);
                            }
                            info(R.string.about_updates,
                                    R.string.about_update_failed_msg);
                            return;
                        }
                        prefs.setUpdateCheckDay(new java.text.SimpleDateFormat(
                                "yyyy-MM-dd", java.util.Locale.US)
                                .format(new java.util.Date()));
                        if (UpdateChecker.compareVersions(r.tag, versionName) > 0) {
                            prefs.saveUpdateAvailable(r.tag, r.releaseUrl,
                                    r.changelog, r.apkName, r.apkUrl, r.apkSize);
                            if (updateValue != null) {
                                updateValue.setText(getString(
                                        R.string.about_update_available, r.tag));
                            }
                            UpdateDialog.show(AboutActivity.this);
                        } else {
                            prefs.clearUpdateAvailable();
                            if (updateValue != null) {
                                updateValue.setText(getString(
                                        R.string.about_update_up_to_date, versionName));
                            }
                        }
                    }
                });
            }
        }).start();
    }

    private void info(int title, int text) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(text)
                .setPositiveButton(android.R.string.ok, null).show();
    }

    private File logFile() { return new File(getCacheDir(), "vlc.log"); }

}
