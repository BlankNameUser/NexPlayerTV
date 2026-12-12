package neel.nex.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Aspect modes must be visibly distinct for non-16:9 sources on a
 *  TV screen, and the saved-log filename carries the
 *  date+time stamp. */
public class AspectMathTest {

    // 2400x1080 panel geometry (mode math is screen-size agnostic).
    private static final float SW = 2400f, SH = 1080f;

    @Test public void modesDistinctFor239Source() {
        float src = 2.39f;
        float[] fit = AspectMath.pictureSize(SW, SH, src, AspectMath.MODE_FIT);
        float[] fill = AspectMath.pictureSize(SW, SH, src, AspectMath.MODE_FILL);
        float[] s169 = AspectMath.pictureSize(SW, SH, src, AspectMath.MODE_16_9);
        // Fit: full width, bars top/bottom.
        assertEquals(SW, fit[0], 0.5f);
        assertTrue(fit[1] < SH);
        // Fill: covers, cropped sides (wider than screen).
        assertEquals(SH, fill[1], 0.5f);
        assertTrue(fill[0] > SW);
        // 16:9: full height, 16:9 width, narrower than Fit width.
        assertEquals(SH, s169[1], 0.5f);
        assertEquals(SH * 16f / 9f, s169[0], 0.5f);
        assertTrue(s169[0] < fit[0]);
    }

    @Test public void modesDistinctFor43Source() {
        float src = 4f / 3f;
        float[] fit = AspectMath.pictureSize(SW, SH, src, AspectMath.MODE_FIT);
        float[] fill = AspectMath.pictureSize(SW, SH, src, AspectMath.MODE_FILL);
        float[] s169 = AspectMath.pictureSize(SW, SH, src, AspectMath.MODE_16_9);
        assertEquals(SH * src, fit[0], 0.5f);
        assertEquals(SW, fill[0], 0.5f);
        assertTrue(fill[1] > SH); // cropped top/bottom
        assertEquals(SH * 16f / 9f, s169[0], 0.5f);
        assertTrue(fit[0] < s169[0] && s169[0] < fill[0]);
    }

    @Test public void fillZoomTopsUpMatchedAspect() {
        // 16:9 content on 16:9 screen: native cover = identity,
        // top-up must give FULL_ZOOM or Fill is a no-op (5.0.0 bug).
        assertEquals(AspectMath.FULL_ZOOM,
                AspectMath.fillZoom(1920, 1080, 16f / 9f), 0.001f);
        // Unknown aspect falls back to parent aspect -> FULL_ZOOM.
        assertEquals(AspectMath.FULL_ZOOM,
                AspectMath.fillZoom(1920, 1080, 0f), 0.001f);
        // 2.39:1 already overflows past FULL_ZOOM: no top-up.
        assertEquals(1f,
                AspectMath.fillZoom(1920, 1080, 2.39f), 0.001f);
        // 1.85:1 near-match: partial top-up, total = FULL_ZOOM.
        float z = AspectMath.fillZoom(1920, 1080, 1.85f);
        assertTrue(z > 1f && z < AspectMath.FULL_ZOOM);
    }

    @Test public void savedLogNameHasDateTimeStamp() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(2026, java.util.Calendar.DECEMBER, 13, 1, 2, 3);
        assertEquals("NexPlayer-20261213-010203.log",
                AboutActivity.savedLogName(c.getTime()));
    }
}
