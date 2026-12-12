package neel.nex.player;

import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;

import java.io.File;

/** Shared-storage root lookup, TV version of the phone helper. */
final class StorageRoots {
    private StorageRoots() {}

    static String primaryStorageRoot(Context ctx) {
        if (ctx != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                StorageManager sm = (StorageManager)
                        ctx.getSystemService(Context.STORAGE_SERVICE);
                if (sm != null) {
                    StorageVolume primary = sm.getPrimaryStorageVolume();
                    File dir = primary == null ? null : primary.getDirectory();
                    if (dir != null) return dir.getAbsolutePath();
                }
            } catch (Exception ignored) {}
        }
        return Environment.getExternalStorageDirectory().getAbsolutePath();
    }
}
