package neel.nex.player;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

/** TV sleep timer: custom whole minutes (1-1440), remaining time on
 *  the pill, change/cancel in the dialog. Expiry is a clean stop
 *  through the callback (position saved by the activity). No
 *  service, no notification: the timer lives with the audio page. */
final class TvAudioSleep {
    interface Callback { void onSleepExpired(); }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TextView pill;
    private final Callback callback;
    private long deadlineMs = 0L;
    private AlertDialog dialog;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (deadlineMs <= 0L) return;
            if (SystemClock.elapsedRealtime() >= deadlineMs) {
                deadlineMs = 0L;
                updatePill();
                callback.onSleepExpired();
                return;
            }
            updatePill();
            handler.postDelayed(this, 1000L);
        }
    };

    TvAudioSleep(TextView pill, Callback callback) {
        this.pill = pill;
        this.callback = callback;
        updatePill();
    }

    long remainingMs() {
        if (deadlineMs <= 0L) return 0L;
        return Math.max(0L, deadlineMs - SystemClock.elapsedRealtime());
    }

    void cancel() {
        deadlineMs = 0L;
        handler.removeCallbacks(tick);
        updatePill();
    }

    void destroy() {
        handler.removeCallbacks(tick);
        if (dialog != null) { dialog.dismiss(); dialog = null; }
    }

    void updatePill() {
        if (pill == null) return;
        long remaining = remainingMs();
        boolean active = remaining > 0L;
        String text = active ? formatRemaining(remaining)
                : pill.getContext().getString(R.string.audio_sleep);
        if (!text.equals(pill.getText() == null ? null : pill.getText().toString())) {
            pill.setText(text);
        }
        pill.setSelected(active);
        pill.setContentDescription(active
                ? pill.getContext().getString(R.string.audio_sleep_desc_on,
                        (int) Math.ceil(remaining / 60000.0))
                : pill.getContext().getString(R.string.audio_sleep_desc_off));
    }

    static String formatRemaining(long remainingMs) {
        long totalSeconds = (remainingMs + 999L) / 1000L;
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        if (minutes >= 60L) {
            return String.format(java.util.Locale.US, "%d:%02d:%02d",
                    minutes / 60L, minutes % 60L, seconds);
        }
        return String.format(java.util.Locale.US, "%d:%02d", minutes, seconds);
    }

    void showDialog(final Activity activity) {
        if (activity.isFinishing() || dialog != null) return;
        final EditText input = new EditText(activity);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setHint(R.string.audio_sleep_hint);
        input.setSingleLine(true);
        input.setGravity(Gravity.CENTER);
        input.setTextSize(20f);
        long remaining = remainingMs();
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(R.string.audio_sleep_timer)
                .setMessage(remaining > 0L
                        ? activity.getString(R.string.audio_sleep_message_active,
                                (int) Math.ceil(remaining / 60000.0))
                        : activity.getString(R.string.audio_sleep_message))
                .setView(input)
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton(android.R.string.cancel, null);
        if (remaining > 0L) {
            builder.setNeutralButton(R.string.audio_sleep_turn_off,
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int which) {
                            cancel();
                        }
                    });
        }
        final AlertDialog shown = builder.create();
        dialog = shown;
        shown.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) {
                if (dialog == shown) dialog = null;
            }
        });
        shown.show();
        shown.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(
                new android.view.View.OnClickListener() {
                    @Override public void onClick(android.view.View v) {
                        applyInput(shown, input);
                    }
                });
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId,
                                                    android.view.KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    applyInput(shown, input);
                    return true;
                }
                return false;
            }
        });
        input.requestFocus();
        if (shown.getWindow() != null) {
            shown.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
    }

    private void applyInput(AlertDialog shown, EditText input) {
        String text = input.getText() == null ? "" : input.getText().toString().trim();
        long minutes;
        try {
            minutes = Long.parseLong(text);
        } catch (Exception e) {
            input.setError(input.getContext().getString(R.string.audio_sleep_invalid));
            input.requestFocus();
            return;
        }
        if (minutes < 1L || minutes > 1440L) {
            input.setError(input.getContext().getString(R.string.audio_sleep_invalid));
            input.requestFocus();
            return;
        }
        deadlineMs = SystemClock.elapsedRealtime() + minutes * 60000L;
        handler.removeCallbacks(tick);
        handler.post(tick);
        updatePill();
        shown.dismiss();
    }
}
