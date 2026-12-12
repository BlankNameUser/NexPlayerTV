package neel.nex.player;

import android.view.View;

/** Player lock chunk: lock/unlock, lock icon + TV hint auto-hide,
 *  and TV 3-Right-clicks-in-5 s unlock. Split from
 *  PlayerDialogsChunk to keep files chunky; key routing lives in
 *  PlayerReturnChunk.dispatchKeyEvent. */
abstract class PlayerLockChunk extends PlayerDialogsChunk {

    /** Lock the controls: hide the UI and flash the lock icon
     *  (TV: plus "Press Right 3 times to unlock" under it)
     *  briefly, then hide both. While locked, a key/tap re-shows
     *  them temporarily; controls stay hidden throughout. TV
     *  unlock is 3 fresh Right clicks within 5 s only
     *  (dispatchKeyEvent); phone tap on the icon still unlocks.
     *  Holding Right never unlocks and never seeks: repeat DOWN
     *  events are ignored, so no key-repeat can leak into the
     *  unlocked seek branch (the old hold-unlock bug). */
    protected void lock() {
        locked = true;
        resetLockClicks();
        hideControls();
        showLockTemporarily();
    }

    /** Show the lock icon (+ TV hint with click progress) for
     *  2.5 s, then auto-hide. */
    protected void showLockTemporarily() {
        if (btnLock == null) return;
        btnLock.setVisibility(View.VISIBLE);
        if (tvLockHint != null) {
            if (lockRightClicks > 0) {
                tvLockHint.setText(getString(
                        R.string.player_press_right_unlock_progress,
                        lockRightClicks));
            } else {
                tvLockHint.setText(R.string.player_press_right_unlock);
            }
            tvLockHint.setVisibility(View.VISIBLE);
        }
        handler.removeCallbacks(hideLockRunnable);
        handler.postDelayed(hideLockRunnable, 2500);
    }

    /** TV: fresh Right press while locked. First click starts
     *  the 5 s window; third click inside it unlocks. The
     *  unlocking press is swallowed until its UP (repeats
     *  included) so it can never seek. */
    protected void onLockRightClick() {
        if (!locked) return;
        long now = android.os.SystemClock.uptimeMillis();
        if (lockRightClicks == 0
                || now - lockRightWindowStart > 5000) {
            lockRightClicks = 1;
            lockRightWindowStart = now;
            handler.removeCallbacks(lockClickExpiryRunnable);
            handler.postDelayed(lockClickExpiryRunnable, 5000);
        } else {
            lockRightClicks++;
        }
        if (lockRightClicks >= 3) {
            swallowRightUntilUp = true;
            unlock();
            return;
        }
        showLockTemporarily();
    }

    /** Window expiry / lock / backgrounding: forget partial
     *  clicks. Player stays locked. */
    protected void resetLockClicks() {
        lockRightClicks = 0;
        lockRightWindowStart = 0;
        handler.removeCallbacks(lockClickExpiryRunnable);
        if (btnLock != null) {
            btnLock.setScaleX(1f);
            btnLock.setScaleY(1f);
        }
        if (tvLockHint != null && locked) {
            tvLockHint.setText(R.string.player_press_right_unlock);
        }
    }

    protected void unlock() {
        locked = false;
        resetLockClicks();
        handler.removeCallbacks(hideLockRunnable);
        if (btnLock != null) btnLock.setVisibility(View.GONE);
        if (tvLockHint != null) tvLockHint.setVisibility(View.GONE);
        showControls();
    }

}
