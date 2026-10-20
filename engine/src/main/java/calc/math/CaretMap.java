package calc.math;

/**
 * Maps source string indices to caret positions for a laid-out {@link Box} tree.
 * {@link MathLayout} stamps every box it can with the source range it came from
 * (via {@link MathNode.Span}); this walks the tree once and records, for each
 * source index, the caret x, baseline and vertical extent (all in pixels,
 * relative to the box's own origin at the left baseline). Indices with no glyph
 * of their own borrow the nearest one, so the caret never disappears.
 *
 * <p>Kept in the engine so the mapping can be unit-tested with plain metrics.
 */
public final class CaretMap implements CaretPositions {

    private final float[] x;
    private final float[] baseline;
    private final float[] ascent;
    private final float[] descent;

    private CaretMap(float[] x, float[] baseline, float[] ascent, float[] descent) {
        this.x = x;
        this.baseline = baseline;
        this.ascent = ascent;
        this.descent = descent;
    }

    /** Builds the caret map for {@code root}, covering source indices {@code [0, sourceLen]}. */
    public static CaretMap of(Box root, int sourceLen, Metrics m) {
        int cap = Math.max(1, sourceLen + 1);
        float[] x = new float[cap];
        float[] b = new float[cap];
        float[] a = new float[cap];
        float[] d = new float[cap];
        java.util.Arrays.fill(x, Float.NaN);
        if (root != null) {
            place(root, 0, 0, m, x, b, a, d);
        }
        fillGaps(x, b, a, d);
        return new CaretMap(x, b, a, d);
    }

    /** Number of covered positions (sourceLen + 1). */
    public int length() {
        return x.length;
    }

    /** Caret x for index {@code i}, or {@link Float#NaN} when out of range. */
    public float x(int i) {
        return i < 0 || i >= x.length ? Float.NaN : x[i];
    }

    /** Baseline y for index {@code i} (relative to the box baseline), or NaN. */
    public float baseline(int i) {
        return i < 0 || i >= baseline.length ? Float.NaN : baseline[i];
    }

    /** Height above the baseline at index {@code i}, or NaN. */
    public float ascent(int i) {
        return i < 0 || i >= ascent.length ? Float.NaN : ascent[i];
    }

    /** Depth below the baseline at index {@code i}, or NaN. */
    public float descent(int i) {
        return i < 0 || i >= descent.length ? Float.NaN : descent[i];
    }

    private static void place(Box box, double x, double baseline, Metrics m,
                              float[] cx, float[] cb, float[] ca, float[] cd) {
        if (box.kind == Box.Kind.GLYPH && box.start >= 0) {
            int len = box.glyph.length();
            for (int k = 0; k <= len; k++) {
                double px = x + (len == 0 ? 0 : m.width(box.glyph.substring(0, k), box.size));
                set(cx, cb, ca, cd, box.start + k, px, baseline, box.height, box.depth);
            }
        } else if (box.kind != Box.Kind.GLYPH && box.start >= 0) {
            // Containers, rules, delimiters and radical signs cover their whole
            // span: their start sits at the left edge, their end past the right
            // edge. Set before the children so a narrower glyph wins on overlap.
            set(cx, cb, ca, cd, box.start, x, baseline, box.height, box.depth);
            if (box.end >= 0) {
                set(cx, cb, ca, cd, box.end, x + box.width, baseline, box.height, box.depth);
            }
        }
        for (Box c : box.children) {
            place(c, x + c.x, baseline - c.y, m, cx, cb, ca, cd);
        }
    }

    private static void set(float[] cx, float[] cb, float[] ca, float[] cd,
                            int i, double px, double baseline, double ascent, double descent) {
        if (i < 0 || i >= cx.length) {
            return;
        }
        cx[i] = (float) px;
        cb[i] = (float) baseline;
        ca[i] = (float) ascent;
        cd[i] = (float) descent;
    }

    private static void fillGaps(float[] x, float[] b, float[] a, float[] d) {
        for (int i = 1; i < x.length; i++) {
            if (Float.isNaN(x[i])) {
                x[i] = x[i - 1];
                b[i] = b[i - 1];
                a[i] = a[i - 1];
                d[i] = d[i - 1];
            }
        }
        for (int i = x.length - 2; i >= 0; i--) {
            if (Float.isNaN(x[i])) {
                x[i] = x[i + 1];
                b[i] = b[i + 1];
                a[i] = a[i + 1];
                d[i] = d[i + 1];
            }
        }
    }
}
