package neel.nex.player;

import android.content.Context;
import android.content.Intent;

/**
 * TV flavor: the app's home is the Leanback TvHomeActivity.
 * (The phone flavor's HomeRouter returns HomeActivity instead.)
 */
public final class HomeRouter {
    private HomeRouter() {}

    public static Intent homeIntent(Context ctx) {
        return new Intent(ctx, TvHomeActivity.class);
    }
}
