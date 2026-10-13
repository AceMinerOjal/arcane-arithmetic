package calc.graph;

import java.util.List;

/**
 * Converts sampled world-space polylines into clipped, decimated screen-space
 * polylines, writing them to a {@link Sink}. The UI feeds these straight into a
 * single reusable canvas path, so the renderer issues one draw call per series
 * instead of one per sampled segment.
 *
 * <p>Sampling lives in {@link Sampler}; this class only handles the screen-space
 * concerns, modelled on GeoGebra's plot pipeline: the viewport clip with a small
 * margin mirrors {@code GeneralPathClipped}/{@code ClipAlgoSutherlandHodogman}
 * (which exist to keep path coordinates bounded and avoid float overflow), and
 * the point decimation mirrors
 * {@code GeneralPathClippedForCurvePlotter.MIN_PIXEL_DISTANCE}. Pure Java so the
 * clipping and decimation rules are unit-testable without Android.
 */
public final class PlotPath {

    /** Points closer than this to the previous point are dropped (pixels). */
    public static final double MIN_PIXEL_DISTANCE = 0.5;

    /** Clip margin outside the viewport (GeoGebra {@code VIEWPORT_CLIP_MARGIN_PX}). */
    public static final int VIEWPORT_CLIP_MARGIN_PX = 10;

    private PlotPath() {
    }

    /** Receives clipped screen-space polyline vertices, in draw order. */
    public interface Sink {
        void moveTo(double x, double y);

        void lineTo(double x, double y);
    }

    /**
     * Appends every segment of {@code segments} to {@code sink} as clipped,
     * decimated screen-space polylines. Points that project outside the viewport
     * (plus {@link #VIEWPORT_CLIP_MARGIN_PX}) are clipped at the border, and the
     * polyline is broken where it leaves the viewport entirely, so no false
     * bridge is drawn across the edge.
     */
    public static void build(List<Sampler.Segment> segments, GraphWindow w,
                             int width, int height, Sink sink) {
        if (segments == null || sink == null || width <= 0 || height <= 0) {
            return;
        }
        double left = -VIEWPORT_CLIP_MARGIN_PX;
        double right = width + VIEWPORT_CLIP_MARGIN_PX;
        double top = -VIEWPORT_CLIP_MARGIN_PX;
        double bottom = height + VIEWPORT_CLIP_MARGIN_PX;
        double[] out = new double[4];
        double[] t = new double[2];
        for (Sampler.Segment s : segments) {
            buildOne(s, w, width, height, left, right, top, bottom, sink, out, t);
        }
    }

    private static void buildOne(Sampler.Segment s, GraphWindow w, int width, int height,
                                 double left, double right, double top, double bottom,
                                 Sink sink, double[] out, double[] t) {
        if (s == null || s.size() < 2) {
            return;
        }
        double[] xs = s.xs();
        double[] ys = s.ys();
        // penX/penY is where the path pen last stopped (NaN while the pen is up);
        // prevX/prevY is the previous sample in screen space, used to clip each
        // edge so the on-plane part of an off-screen excursion is still drawn.
        double penX = Double.NaN;
        double penY = Double.NaN;
        double prevX = Double.NaN;
        double prevY = Double.NaN;
        final double min2 = MIN_PIXEL_DISTANCE * MIN_PIXEL_DISTANCE;
        for (int i = 0; i < s.size(); i++) {
            double px = w.xToPx(xs[i], width);
            double py = w.yToPx(ys[i], height);
            if (!finite(px) || !finite(py)) {
                penX = Double.NaN;
                penY = Double.NaN;
                prevX = Double.NaN;
                prevY = Double.NaN;
                continue;
            }
            if (Double.isNaN(prevX)) {
                // First drawable point of this run.
                if (inside(px, py, left, right, top, bottom)) {
                    sink.moveTo(px, py);
                    penX = px;
                    penY = py;
                }
                prevX = px;
                prevY = py;
                continue;
            }
            if (!clip(prevX, prevY, px, py, left, right, top, bottom, out, t)) {
                // Whole edge off-screen: the curve is broken here.
                penX = Double.NaN;
                penY = Double.NaN;
            } else if (!Double.isNaN(penX) && inside(prevX, prevY, left, right, top, bottom)) {
                // Continuous with the current subpath (the previous sample was
                // on-screen); the pen may have skipped samples, but the straight
                // line is still the same curve.
                if (farEnough(penX, penY, out[2], out[3], min2)) {
                    sink.lineTo(out[2], out[3]);
                    penX = out[2];
                    penY = out[3];
                }
            } else {
                // Re-entering the viewport, or the first edge that touches it:
                // start a fresh subpath at the entry point.
                sink.moveTo(out[0], out[1]);
                penX = out[0];
                penY = out[1];
                if (farEnough(penX, penY, out[2], out[3], min2)) {
                    sink.lineTo(out[2], out[3]);
                    penX = out[2];
                    penY = out[3];
                }
            }
            prevX = px;
            prevY = py;
        }
    }

    /** True when {@code (x,y)} is at least {@code min2} squared pixels from {@code (ax,ay)}. */
    private static boolean farEnough(double ax, double ay, double x, double y, double min2) {
        double dx = x - ax;
        double dy = y - ay;
        return dx * dx + dy * dy >= min2;
    }

    private static boolean inside(double x, double y,
                                  double left, double right, double top, double bottom) {
        return x >= left && x <= right && y >= top && y <= bottom;
    }

    /**
     * Liang-Barsky clip of the segment {@code a -> b} against the viewport
     * rectangle. On success writes {@code [ax, ay, bx, by]} into {@code out} and
     * returns true; the scratch arrays are reused across calls.
     */
    private static boolean clip(double ax, double ay, double bx, double by,
                                double left, double right, double top, double bottom,
                                double[] out, double[] t) {
        double dx = bx - ax;
        double dy = by - ay;
        t[0] = 0.0;
        t[1] = 1.0;
        if (!clipTest(-dx, ax - left, t)) {
            return false;
        }
        if (!clipTest(dx, right - ax, t)) {
            return false;
        }
        if (!clipTest(-dy, ay - top, t)) {
            return false;
        }
        if (!clipTest(dy, bottom - ay, t)) {
            return false;
        }
        out[0] = ax + t[0] * dx;
        out[1] = ay + t[0] * dy;
        out[2] = ax + t[1] * dx;
        out[3] = ay + t[1] * dy;
        return true;
    }

    private static boolean clipTest(double p, double q, double[] t) {
        if (p == 0.0) {
            // Parallel to this edge: inside only if it starts inside.
            return q >= 0.0;
        }
        double r = q / p;
        if (p < 0.0) {
            if (r > t[1]) {
                return false;
            }
            if (r > t[0]) {
                t[0] = r;
            }
        } else {
            if (r < t[0]) {
                return false;
            }
            if (r < t[1]) {
                t[1] = r;
            }
        }
        return true;
    }

    private static boolean finite(double v) {
        return !Double.isNaN(v) && !Double.isInfinite(v);
    }
}
