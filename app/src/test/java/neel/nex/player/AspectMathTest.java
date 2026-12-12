package neel.nex.player;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** TV aspect geometry on a 1920x1080 (16:9) panel. The Fill cases
 *  pin the 4.5.6 bug: plain cover math made Fill the identity for
 *  16:9 content on a 16:9 panel, so nothing visibly changed. */
public class AspectMathTest {

    private static final int PW = 1920;
    private static final int PH = 1080;

    @Test public void fitIsParentRectLetterboxedNatively() {
        assertArrayEquals(new int[]{1920, 1080},
                AspectMath.rect(PW, PH, 239f / 100f, AspectMath.MODE_FIT));
        assertArrayEquals(new int[]{1920, 1080},
                AspectMath.rect(PW, PH, 4f / 3f, AspectMath.MODE_FIT));
        assertArrayEquals(new int[]{1920, 1080},
                AspectMath.rect(PW, PH, 16f / 9f, AspectMath.MODE_FIT));
    }

    @Test public void fillCropZoomsEvenMatchingAspect() {
        // 16:9 on 16:9: cover == parent, minimum zoom applies:
        // 2400x1350 centred, cropping 240px per side, 135 top/bottom.
        assertArrayEquals(new int[]{2400, 1350},
                AspectMath.rect(PW, PH, 16f / 9f, AspectMath.MODE_FILL));
        // Unknown aspect falls back to parent aspect: still zooms.
        assertArrayEquals(new int[]{2400, 1350},
                AspectMath.rect(PW, PH, 0f, AspectMath.MODE_FILL));
    }

    @Test public void fillCoversWiderAndNarrowerContent() {
        // 2.39:1: cover 2581x1080 (overflow 1.345 > 1.25, no extra
        // zoom), cropping ~330px per side.
        assertArrayEquals(new int[]{2581, 1080},
                AspectMath.rect(PW, PH, 239f / 100f, AspectMath.MODE_FILL));
        // 4:3: cover 1920x1440, cropping 180px top and bottom.
        assertArrayEquals(new int[]{1920, 1440},
                AspectMath.rect(PW, PH, 4f / 3f, AspectMath.MODE_FILL));
        // 1.85:1: cover overflow is only 1.041, so the minimum
        // zoom lifts it to a clearly visible 2400x1297 crop.
        assertArrayEquals(new int[]{2400, 1297},
                AspectMath.rect(PW, PH, 185f / 100f, AspectMath.MODE_FILL));
    }

    @Test public void sixteenNineIsLargestFrameInsideParent() {
        assertArrayEquals(new int[]{1920, 1080},
                AspectMath.rect(PW, PH, 239f / 100f, AspectMath.MODE_16_9));
        assertArrayEquals(new int[]{1920, 1080},
                AspectMath.rect(PW, PH, 4f / 3f, AspectMath.MODE_16_9));
        // Wider-than-16:9 parent: height-bound.
        assertArrayEquals(new int[]{1920, 1080},
                AspectMath.rect(2560, 1080, 4f / 3f, AspectMath.MODE_16_9));
        // Narrower parent: width-bound.
        assertArrayEquals(new int[]{1280, 720},
                AspectMath.rect(1280, 1024, 239f / 100f, AspectMath.MODE_16_9));
    }

    @Test public void fillZoomTopsCropUpToMinimum() {
        // Matched aspect: native cover is identity, zoom does it all.
        assertEquals(1.25f, AspectMath.fillZoom(PW, PH, 16f / 9f), 0.0001f);
        assertEquals(1.25f, AspectMath.fillZoom(PW, PH, 0f), 0.0001f);
        // 1.85:1 overflow 1.041 -> zoom tops total crop to 1.25.
        assertEquals(1.25f / (1.85f / (16f / 9f)),
                AspectMath.fillZoom(PW, PH, 1.85f), 0.0001f);
        // Already overflowing past the minimum: native cover only.
        assertEquals(1f, AspectMath.fillZoom(PW, PH, 2.39f), 0f);
        assertEquals(1f, AspectMath.fillZoom(PW, PH, 4f / 3f), 0f);
        assertEquals(1f, AspectMath.fillZoom(0, PH, 16f / 9f), 0f);
    }

    @Test public void displayAspectHonoursSarAndUnknowns() {
        assertEquals(16f / 9f, AspectMath.displayAspect(1920, 1080, 1, 1), 0.0001f);
        // Anamorphic 720x576 SAR 64:45 displays as 16:9.
        assertEquals(16f / 9f, AspectMath.displayAspect(720, 576, 64, 45), 0.0001f);
        assertEquals(0f, AspectMath.displayAspect(0, 1080, 1, 1), 0f);
        assertEquals(0f, AspectMath.displayAspect(1920, 0, 1, 1), 0f);
    }
}
