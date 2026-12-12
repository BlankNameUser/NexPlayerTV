package neel.nex.player;

/** Pure aspect-mode geometry, unit-tested.
 *
 *  Modes (cycle order in PlayerStateChunk.ASPECTS):
 *  0 Fit  — whole picture at source aspect, fitted inside screen.
 *  1 Fill — source aspect scaled to COVER screen (overflow cropped,
 *           returned size may exceed the screen on one axis).
 *  2 16:9 — picture forced to a 16:9 display aspect (VLC aspect
 *           override), fitted inside screen. Distinct from Fit and
 *           Fill whenever the source is not already 16:9. */
final class AspectMath {
    static final int MODE_FIT = 0;
    static final int MODE_FILL = 1;
    static final int MODE_16_9 = 2;
    static final float RATIO_16_9 = 16f / 9f;

    /** Minimum Fill overflow (4.6.1 mechanism, CORE — never
     *  remove): Fill crop is at least this many times the parent
     *  in its overflowing dimension. Plain VLC cover math is the
     *  identity for aspect-matched content (16:9 on 16:9 TV), so
     *  native SURFACE_FIT_SCREEN alone is a visible no-op there;
     *  the 5.0.0 port dropped this top-up and Fill broke. */
    static final float FULL_ZOOM = 1.25f;

    /** Display aspect of a video track, SAR included; 0 unknown. */
    static float displayAspect(int width, int height,
                               int sarNum, int sarDen) {
        if (width <= 0 || height <= 0) return 0f;
        float aspect = (float) width / height;
        if (sarNum > 0 && sarDen > 0) aspect *= (float) sarNum / sarDen;
        return aspect;
    }

    /** Uniform transform top-up for Fill: native
     *  SURFACE_FIT_SCREEN already cover-crops mismatched aspects
     *  by `overflow`; this tops total crop up to FULL_ZOOM so
     *  matched/near aspects visibly zoom-to-cover. Uniform, no
     *  distortion. Unknown aspect -> parent aspect -> FULL_ZOOM. */
    static float fillZoom(int parentW, int parentH, float videoAspect) {
        if (parentW <= 0 || parentH <= 0) return 1f;
        float parentAspect = (float) parentW / parentH;
        float aspect = videoAspect > 0f && !Float.isNaN(videoAspect)
                && !Float.isInfinite(videoAspect)
                ? videoAspect : parentAspect;
        float overflow = Math.max(aspect / parentAspect,
                parentAspect / aspect);
        return overflow >= FULL_ZOOM ? 1f : FULL_ZOOM / overflow;
    }

    private AspectMath() {}

    /** Displayed picture size {width, height} for a screen of
     *  screenW x screenH and a source aspect width/height. */
    static float[] pictureSize(float screenW, float screenH,
                               float sourceAspect, int mode) {
        if (screenW <= 0 || screenH <= 0 || sourceAspect <= 0) {
            return new float[]{0f, 0f};
        }
        float aspect = mode == MODE_16_9 ? RATIO_16_9 : sourceAspect;
        float screenAspect = screenW / screenH;
        boolean widthLimited = mode == MODE_FILL
                ? aspect < screenAspect   // cover: height overflows
                : aspect > screenAspect;  // fit inside: bars top/bottom
        if (widthLimited) {
            return new float[]{screenW, screenW / aspect};
        }
        return new float[]{screenH * aspect, screenH};
    }
}
