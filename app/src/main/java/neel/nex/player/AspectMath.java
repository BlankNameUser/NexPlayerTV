package neel.nex.player;

/** Pure aspect-mode geometry for the TV player (no Android types, so
 *  AspectMathTest can pin the numbers on the JVM).
 *
 *  The video layout is sized to the rect returned here and centred in
 *  the parent; the parent clips whatever overflows, so a rect larger
 *  than the parent crop-zooms symmetrically on all sides.
 *
 *   Fit  (0): the parent rect itself. Native SURFACE_BEST_FIT then
 *             letterboxes/pillarboxes the native aspect inside it.
 *   Fill (1): the smallest rect with the video's aspect that COVERS
 *             the parent (crop the overflow) — but never less than
 *             FULL_ZOOM larger than the parent in its overflowing
 *             dimension. Plain cover math is the identity when the
 *             content aspect matches the panel (16:9 on a 16:9 TV:
 *             cover == parent), which made Fill a visible no-op;
 *             the minimum zoom makes Fill crop-zoom even then, and
 *             likewise for near-matching aspects (1.85:1) whose
 *             cover overflow is only a few pixels. Content that
 *             already overflows by more (2.39:1, 4:3 on 16:9) keeps
 *             its plain cover rect — no extra zoom.
 *   16:9 (2): the largest 16:9 rect inside the parent. Native
 *             SURFACE_16_9 stretches the picture to that frame. */
final class AspectMath {

    static final int MODE_FIT = 0;
    static final int MODE_FILL = 1;
    static final int MODE_16_9 = 2;

    /** Minimum Fill overflow: the Fill rect is at least this many
     *  times the parent in its overflowing dimension (1.25 = the
     *  centred crop discards 10% of the picture on each side of
     *  that dimension for aspect-matched content). */
    static final float FULL_ZOOM = 1.25f;

    private AspectMath() {}

    /** Display aspect of a video track, honouring sample aspect
     *  ratio; 0 when the dimensions are unknown. */
    static float displayAspect(int width, int height, int sarNum, int sarDen) {
        if (width <= 0 || height <= 0) return 0f;
        float aspect = (float) width / height;
        if (sarNum > 0 && sarDen > 0) aspect *= (float) sarNum / sarDen;
        return aspect;
    }

    /** 4.5.8: uniform transform zoom for Fill. The enlarged-layout
     *  mechanism never took effect on the TV: the parent measure
     *  spec clamps the video layout back to the parent rect, so a
     *  2400x1350 layout request measured as 1920x1080 and the
     *  surface never grew (device-proven no-op). A view transform
     *  bypasses measure/layout entirely and libVLC's surface
     *  callbacks cannot reset it. Native SURFACE_FIT_SCREEN
     *  already cover-crops mismatched aspects by `overflow`; this
     *  zoom tops the total crop up to FULL_ZOOM so matched/near
     *  aspects visibly zoom-to-cover like VLC Fill. Uniform, so
     *  no distortion. Unknown aspect -> parent aspect -> FULL_ZOOM. */
    static float fillZoom(int parentW, int parentH, float videoAspect) {
        if (parentW <= 0 || parentH <= 0) return 1f;
        float parentAspect = (float) parentW / parentH;
        float aspect = videoAspect > 0f && !Float.isNaN(videoAspect)
                && !Float.isInfinite(videoAspect) ? videoAspect : parentAspect;
        float overflow = Math.max(aspect / parentAspect, parentAspect / aspect);
        return overflow >= FULL_ZOOM ? 1f : FULL_ZOOM / overflow;
    }

    /** Video-layout size {w, h} for a mode. An unknown/invalid video
     *  aspect falls back to the parent aspect: Fit and 16:9 do not
     *  need it, and Fill then still zoom-crops (cover == parent, so
     *  the minimum zoom applies) instead of silently doing nothing
     *  the way the old hardcoded 16:9 fallback did for every file
     *  whose track dimensions were not yet parsed. */
    static int[] rect(int parentW, int parentH, float videoAspect, int mode) {
        if (parentW <= 0 || parentH <= 0) return new int[]{parentW, parentH};
        if (mode == MODE_16_9) {
            if ((float) parentW / parentH > 16f / 9f) {
                return new int[]{Math.round(parentH * 16f / 9f), parentH};
            }
            return new int[]{parentW, Math.round(parentW * 9f / 16f)};
        }
        if (mode != MODE_FILL) return new int[]{parentW, parentH};
        float aspect = videoAspect > 0f && !Float.isNaN(videoAspect)
                && !Float.isInfinite(videoAspect)
                ? videoAspect : (float) parentW / parentH;
        int w;
        int h;
        if (aspect > (float) parentW / parentH) {
            h = parentH;
            w = Math.round(parentH * aspect);
        } else {
            w = parentW;
            h = Math.round(parentW / aspect);
        }
        float overflow = Math.max(w / (float) parentW, h / (float) parentH);
        if (overflow < FULL_ZOOM) {
            float zoom = FULL_ZOOM / overflow;
            w = Math.round(w * zoom);
            h = Math.round(h * zoom);
        }
        return new int[]{w, h};
    }
}
