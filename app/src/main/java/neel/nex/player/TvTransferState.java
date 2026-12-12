package neel.nex.player;

import android.content.Context;
import android.widget.Toast;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/** TV transfer bookkeeping without a background service.
 *  Copies stay foreground/dialog-driven on TV; this only tracks
 *  in-flight URIs so rename/delete/move cannot race a transfer,
 *  plus the shared cancel flag used by the copy dialog. */
final class TvTransferState {
    private static final Set<String> IN_FLIGHT =
            Collections.synchronizedSet(new HashSet<>());
    private static final AtomicBoolean CANCEL = new AtomicBoolean(false);
    private static volatile String currentFile;

    private TvTransferState() {}

    static void registerInFlight(Collection<String> uris) {
        if (uris != null) IN_FLIGHT.addAll(uris);
    }
    static void registerInFlight(String uri) {
        if (uri != null) IN_FLIGHT.add(uri);
    }
    static void unregisterInFlight(Collection<String> uris) {
        if (uris != null) IN_FLIGHT.removeAll(uris);
    }
    static void unregisterInFlight(String uri) {
        if (uri != null) IN_FLIGHT.remove(uri);
    }
    static boolean isInFlight(String uri) {
        return uri != null && IN_FLIGHT.contains(uri);
    }
    static void notifyResult(Context ctx, String title, String text) {
        if (ctx == null) return;
        String msg = text == null || text.isEmpty() ? title : text;
        if (msg != null && !msg.isEmpty()) {
            Toast.makeText(ctx.getApplicationContext(), msg, Toast.LENGTH_LONG).show();
        }
    }
    static void begin(Context ctx) { CANCEL.set(false); }
    static void end(Context ctx) { currentFile = null; }
    static void setCurrentFile(String name) { currentFile = name; }
    static String currentFile() { return currentFile; }
    static void updateProgress(Context ctx, long done, long total) {}
    static boolean isCancelRequested() { return CANCEL.get(); }
    static void requestCancel() { CANCEL.set(true); }
}
