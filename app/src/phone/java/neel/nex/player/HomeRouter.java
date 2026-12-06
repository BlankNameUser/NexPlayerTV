package neel.nex.player;

import android.content.Context;
import android.content.Intent;

/**
 * Phone flavor: the app's home is HomeActivity.
 * (The TV flavor's HomeRouter returns TvHomeActivity instead.)
 */
public final class HomeRouter {
    private HomeRouter() {}

    public static Intent homeIntent(Context ctx) {
        return new Intent(ctx, HomeActivity.class);
    }
}
