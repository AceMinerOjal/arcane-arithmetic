package calc.graph;

import calc.engine.Angles;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns expressions into drawable geometry (guide section 7). Everything is in
 * world coordinates; the UI only scales to pixels. Polylines are broken across
 * asymptotes and undefined points so the renderer never draws a false bridge.
 *
 * <p>Sampling strategy models GeoGebra's Euclidian plot package {@code
 * CurveSegmentPlotter}/{@code CurveSegmentInfo} (Gillam bisection): a curve is
 * sub-divided until BOTH the segment's screen-space distance and its bend angle
 * are small, every parameter value is evaluated once (points are carried down
 * the recursion instead of being recomputed), and segments that lie entirely
 * off-screen use a relaxed bend so no work is wasted there. Implicit curves use
 * hierarchical marching squares: a coarse grid is evaluated once, then only the
 * cells the contour actually crosses are sub-divided to pixel scale.
 */
public final class Sampler {

    private Sampler() {
    }

    /** A polyline in world coordinates. */
    public record Segment(double[] xs, double[] ys) {
        public int size() {
            return xs.length;
        }
    }

    /** An implicit contour plus the filled-region polygons, from one grid. */
    public record Sample(List<Segment> segments, List<Segment> fill) {
    }

    private static final String XVAR = "X";
    private static final String YVAR = "Y";

    // Sampling thresholds modelled on GeoGebra's CurveSegmentPlotter (Gillam)
    // and CurveSegmentInfo: subdivide a parameter cell until its bend is below
    // MAX_BEND and its on-screen extent fits in MAX_PIXEL_DISTANCE pixels.
    private static final int MIN_SAMPLE = 80;
    private static final double MAX_BEND = Math.tan(Math.toRadians(10));
    private static final double MAX_BEND_OFF_SCREEN = Math.tan(Math.toRadians(45));
    private static final int MAX_PIXEL_DISTANCE = 10;
    private static final double MIN_PIXEL_CHORD = 0.25;
    private static final int MAX_DEPTH = 16;

    /** Default implicit subdivision depth for the plain {@link #implicit} API. */
    private static final int DEFAULT_DEPTH = 3;

    /**
     * y = f(x), sampled per pixel column. The polyline is broken when a point
     * lies more than a viewport height outside the window, or when the value
     * jumps by more than two viewport heights between consecutive columns. Both
     * catch vertical asymptotes (including even-power poles such as
     * {@code 1/(x-3)^2} where the sign never changes) without affecting smooth
     * curves, whose neighbouring columns differ by far less than a viewport.
     */
    public static List<Segment> function(Expression f, GraphWindow w, int width) {
        return functionBand(f, w, width, 0, width);
    }

    /**
     * {@link #function} restricted to pixel columns {@code [c0, c1]} inclusive.
     * Tiles share their boundary column (both evaluate it), so the merged
     * polyline is the full-column polyline with the seam column duplicated — the
     * renderer's decimation drops the zero-length seam segment.
     */
    public static List<Segment> functionBand(Expression f, GraphWindow w, int width,
                                             int c0, int c1) {
        List<Segment> out = new ArrayList<>();
        List<Double> xs = new ArrayList<>();
        List<Double> ys = new ArrayList<>();
        double jump = Math.abs(w.yRange()) * 2 + 1e-9;
        // A point more than a full viewport height outside can never be seen, so
        // (as GeoGebra does for off-screen segments) end the polyline there:
        // opposite sides of a pole are never joined, and long off-screen climbs
        // are not emitted point by point.
        double farLow = w.yMin - Math.abs(w.yRange());
        double farHigh = w.yMax + Math.abs(w.yRange());
        double lastY = Double.NaN;
        for (int i = c0; i <= c1; i++) {
            double x = w.pxToX(i + 0.5, width);
            double y = f.at(XVAR, x);
            boolean finite = !Double.isNaN(y) && !Double.isInfinite(y);
            if (!finite) {
                flush(out, xs, ys);
                lastY = Double.NaN;
                continue;
            }
            if (y < farLow || y > farHigh) {
                // Keep the last reachable point so the line still meets the edge,
                // then break; isolated far points are dropped by flush().
                if (!Double.isNaN(lastY)) {
                    xs.add(x);
                    ys.add(y);
                }
                flush(out, xs, ys);
                lastY = Double.NaN;
                continue;
            }
            if (!Double.isNaN(lastY) && Math.abs(y - lastY) > jump) {
                // Asymptote between two on-screen values: restart past the pole.
                flush(out, xs, ys);
                lastY = Double.NaN;
                continue;
            }
            xs.add(x);
            ys.add(y);
            lastY = y;
        }
        flush(out, xs, ys);
        return out;
    }

    /** (x(t), y(t)) for t in [tMin, tMax], adaptively sub-sampled. */
    public static List<Segment> parametric(Expression fx, Expression fy,
                                           double tMin, double tMax,
                                           GraphWindow w, int width, int height) {
        return parametricBand(fx, fy, tMin, tMax, w, width, height, minSamplesFor(width));
    }

    /**
     * {@link #parametric} over {@code [t0, t1]} with an explicit minimum chord
     * count, so parameter-range tiles share one consistent sampling density.
     */
    public static List<Segment> parametricBand(Expression fx, Expression fy,
                                               double t0, double t1,
                                               GraphWindow w, int width, int height,
                                               int minSamples) {
        return adaptiveRange(t -> {
            double x = fx.at("T", t);
            double y = fy.at("T", t);
            if (Double.isNaN(x) || Double.isNaN(y)) {
                return null;
            }
            return new double[]{x, y};
        }, t0, t1, minSamples, w, width, height);
    }

    /** r = f(theta) in polar form for the current angle unit, adaptively sub-sampled. */
    public static List<Segment> polar(Expression fr, Angles.Unit unit,
                                      double thMin, double thMax,
                                      GraphWindow w, int width, int height) {
        return polarBand(fr, unit, thMin, thMax, w, width, height, minSamplesFor(width));
    }

    /** {@link #polar} over {@code [t0, t1]} with an explicit minimum chord count. */
    public static List<Segment> polarBand(Expression fr, Angles.Unit unit,
                                          double t0, double t1,
                                          GraphWindow w, int width, int height,
                                          int minSamples) {
        return adaptiveRange(t -> {
            double r = fr.at("\u03b8", t);
            if (Double.isNaN(r)) {
                return null;
            }
            double a = Angles.toRadians(t, unit);
            return new double[]{r * Math.cos(a), r * Math.sin(a)};
        }, t0, t1, minSamples, w, width, height);
    }

    /** Minimum initial chords for curve sampling at a given pixel width. */
    public static int minSamplesFor(int width) {
        return Math.max(MIN_SAMPLE, width / 6);
    }

    private interface Curve2D {
        /** World coordinates {x, y}, or null when the curve is undefined at t. */
        double[] at(double t);
    }

    /** An evaluated curve point: world coords plus the pixel projection. */
    private record Point(double x, double y, double px, double py) {
    }

    private static final class Item {
        final double tL;
        final Point l;
        final double tR;
        final Point r;
        final int depth;

        Item(double tL, Point l, double tR, Point r, int depth) {
            this.tL = tL;
            this.l = l;
            this.tR = tR;
            this.r = r;
            this.depth = depth;
        }
    }

    private static List<Segment> adaptiveRange(Curve2D c, double tMin, double tMax,
                                               int minSamples,
                                               GraphWindow w, int width, int height) {
        List<Segment> out = new ArrayList<>();
        List<Double> xs = new ArrayList<>();
        List<Double> ys = new ArrayList<>();
        int min = Math.max(2, minSamples);
        double step = (tMax - tMin) / min;
        double tL = tMin;
        Point left = eval(c, tL, w, width, height);
        for (int i = 0; i < min; i++) {
            double tR = (i == min - 1) ? tMax : tMin + (i + 1) * step;
            if (left == null) {
                left = eval(c, tL, w, width, height);
                if (left == null) {
                    tL = tR;
                    continue;
                }
            }
            if (xs.isEmpty()) {
                xs.add(left.x);
                ys.add(left.y);
            }
            Point right = eval(c, tR, w, width, height);
            if (right == null) {
                flush(out, xs, ys);
            } else {
                refine(c, tL, left, tR, right, w, width, height, xs, ys, out);
            }
            tL = tR;
            left = right;
        }
        flush(out, xs, ys);
        return out;
    }

    /**
     * Iterative replacement for the Gillam recursion: the interval's endpoints
     * are already-evaluated {@link Point}s so every parameter value is evaluated
     * at most once (GeoGebra's stack also exists to avoid re-evaluation). A cell
     * is emitted when its bend is below the threshold AND its pixel extent fits
     * in MAX_PIXEL_DISTANCE; entirely off-screen cells skip the pixel check and
     * use the relaxed bend so fast-moving off-screen curve portions cost nothing.
     */
    private static void refine(Curve2D c, double tL, Point l, double tR, Point r,
                               GraphWindow w, int width, int height,
                               List<Double> xs, List<Double> ys, List<Segment> out) {
        Deque<Item> stack = new ArrayDeque<>();
        stack.push(new Item(tL, l, tR, r, 0));
        while (!stack.isEmpty()) {
            Item it = stack.pop();
            double tm = (it.tL + it.tR) / 2;
            Point m = eval(c, tm, w, width, height);
            if (m == null) {
                flush(out, xs, ys);
                continue;
            }
            if (it.depth >= MAX_DEPTH || acceptable(it.l, it.r, m, width, height)) {
                xs.add(it.r.x);
                ys.add(it.r.y);
                continue;
            }
            // push right first so the left child is processed first (in order)
            stack.push(new Item(tm, m, it.tR, it.r, it.depth + 1));
            stack.push(new Item(it.tL, it.l, tm, m, it.depth + 1));
        }
    }

    /**
     * True when the segment l→r is good enough to draw without further
     * bisection: the midpoint m stays within MAX_BEND of the chord, and the
     * chord is at most MAX_PIXEL_DISTANCE pixels (GeoGebra {@code
     * CurveSegmentInfo#isDistanceOrAngleInvalid}). Off-screen segments only have
     * to satisfy the relaxed bend.
     */
    private static boolean acceptable(Point l, Point r, Point m, int width, int height) {
        double dx = r.px - l.px;
        double dy = r.py - l.py;
        double len2 = dx * dx + dy * dy;
        if (len2 < MIN_PIXEL_CHORD) {
            return true;
        }
        boolean off = offScreen(l, r, width, height);
        double bend = off ? MAX_BEND_OFF_SCREEN : MAX_BEND;
        // sagitta: |det(chord, m - l)| / |chord|^2 <= bend
        double det = Math.abs(dx * (m.py - l.py) - dy * (m.px - l.px));
        if (det > bend * len2) {
            return false;
        }
        if (!off && (Math.abs(dx) > MAX_PIXEL_DISTANCE || Math.abs(dy) > MAX_PIXEL_DISTANCE)) {
            return false;
        }
        return true;
    }

    private static boolean offScreen(Point a, Point b, int width, int height) {
        int m = MAX_PIXEL_DISTANCE;
        boolean aOut = a.px < -m || a.px > width + m || a.py < -m || a.py > height + m;
        boolean bOut = b.px < -m || b.px > width + m || b.py < -m || b.py > height + m;
        return aOut && bOut;
    }

    private static Point eval(Curve2D c, double t, GraphWindow w, int width, int height) {
        double[] p = c.at(t);
        if (p == null) {
            return null;
        }
        return new Point(p[0], p[1], w.xToPx(p[0], width), w.yToPx(p[1], height));
    }

    /**
     * Zero contour of g(x, y) by marching squares, with adaptive subdivision of
     * the cells the contour crosses (GeoGebra's implicit plotter subdivides the
     * viewport the same way instead of evaluating a uniform fine grid). The
     * coarse grid is evaluated once; each crossing cell is refined to
     * {@code 2^depth} sub-cells, so the contour is drawn several times finer
     * than the old fixed grid while smooth regions cost nothing.
     */
    public static List<Segment> implicit(Expression g, GraphWindow w, int gw, int gh) {
        return implicit(g, w, gw, gh, DEFAULT_DEPTH);
    }

    /** Zero contour with an explicit subdivision depth (0 = plain grid). */
    public static List<Segment> implicit(Expression g, GraphWindow w, int gw, int gh, int depth) {
        if (gw <= 0 || gh <= 0) {
            return List.of();
        }
        double[][] v = evalGrid(g, w, gw, gh);
        return contourRange(g, w, gw, gh, v, depth, 0, gh);
    }

    /**
     * {@link #implicit(Expression, GraphWindow, int, int, int)} restricted to
     * the coarse cell rows {@code [j0, j1)}. Each band evaluates vertex rows
     * {@code [j0, j1]} so cells on either side of a seam share identical corner
     * values; cells are disjoint across bands, so concatenating bands in order
     * reproduces the single-pass contour exactly.
     */
    public static List<Segment> implicitBand(Expression g, GraphWindow w, int gw, int gh,
                                             int depth, int j0, int j1) {
        if (gw <= 0 || gh <= 0 || j1 <= j0) {
            return List.of();
        }
        double[][] v = evalGridRows(g, w, gw, gh, j0, j1);
        return contourRange(g, w, gw, gh, v, depth, j0, j1);
    }

    /**
     * One pass for inequalities: the contour and the filled-region polygons
     * derive from the same vertex grid, halving the evaluations the old
     * two-grid path performed.
     */
    public static Sample implicitAndRegion(Expression g, boolean shadePositive,
                                           GraphWindow w, int gw, int gh, int depth) {
        return implicitAndRegionBand(g, shadePositive, w, gw, gh, depth, 0, gh);
    }

    /** {@link #implicitAndRegion} over coarse cell rows {@code [j0, j1)}. */
    public static Sample implicitAndRegionBand(Expression g, boolean shadePositive,
                                               GraphWindow w, int gw, int gh, int depth,
                                               int j0, int j1) {
        if (gw <= 0 || gh <= 0 || j1 <= j0) {
            return new Sample(List.of(), List.of());
        }
        double[][] v = evalGridRows(g, w, gw, gh, j0, j1);
        List<Segment> segs = contourRange(g, w, gw, gh, v, depth, j0, j1);
        List<Segment> fill = regionPolygons(v, w, gw, gh, j0, j1, shadePositive);
        return new Sample(segs, fill);
    }

    private static double[][] evalGrid(Expression g, GraphWindow w, int gw, int gh) {
        return evalGridRows(g, w, gw, gh, 0, gh);
    }

    /** Coarse vertex rows {@code [j0, j1]} of {@code implicit}'s grid. */
    private static double[][] evalGridRows(Expression g, GraphWindow w, int gw, int gh,
                                           int j0, int j1) {
        double[][] v = new double[gh + 1][gw + 1];
        for (int j = j0; j <= j1; j++) {
            double y = w.yMin + w.yRange() * j / gh;
            for (int i = 0; i <= gw; i++) {
                double x = w.xMin + w.xRange() * i / gw;
                v[j][i] = g.at(XVAR, x, YVAR, y);
            }
        }
        return v;
    }

    /**
     * Filled-region polygons for {@code shadePositive ? g > 0 : g < 0}, in world
     * coordinates, one per coarse cell of the shared grid. Each partial cell is
     * cut by the exact zero crossings on its edges, so its boundary coincides
     * with {@link #contourRange}'s segment for the same cell — the fill has no
     * staircase and follows the curve. Runs of fully-interior cells collapse to
     * a single rectangle so the polygon count stays near the region perimeter.
     */
    private static List<Segment> regionPolygons(double[][] v, GraphWindow w, int gw, int gh,
                                                int j0, int j1, boolean shadePositive) {
        List<Segment> out = new ArrayList<>();
        double cw = w.xRange() / gw;
        double ch = w.yRange() / gh;
        for (int j = j0; j < j1; j++) {
            double yb = w.yMin + ch * j;
            double yt = w.yMin + ch * (j + 1);
            int i = 0;
            while (i < gw) {
                int nIn = insideCount(v, i, j, shadePositive);
                if (nIn == 0) {
                    i++;
                    continue;
                }
                if (nIn == 4) {
                    int start = i;
                    while (i < gw && insideCount(v, i, j, shadePositive) == 4) {
                        i++;
                    }
                    double xa = w.xMin + cw * start;
                    double xb = w.xMin + cw * i;
                    out.add(new Segment(new double[]{xa, xb, xb, xa},
                            new double[]{yb, yb, yt, yt}));
                    continue;
                }
                double xl = w.xMin + cw * i;
                double xr = w.xMin + cw * (i + 1);
                // Corner ring in counter-clockwise order: bl, br, tr, tl.
                double[] cv = {v[j][i], v[j][i + 1], v[j + 1][i + 1], v[j + 1][i]};
                double[] cx = {xl, xr, xr, xl};
                double[] cy = {yb, yb, yt, yt};
                addPartialCell(out, cv, cx, cy, shadePositive);
                i++;
            }
        }
        return out;
    }

    private static int insideCount(double[][] v, int i, int j, boolean pos) {
        int n = 0;
        if (inside(v[j][i], pos)) {
            n++;
        }
        if (inside(v[j][i + 1], pos)) {
            n++;
        }
        if (inside(v[j + 1][i], pos)) {
            n++;
        }
        if (inside(v[j + 1][i + 1], pos)) {
            n++;
        }
        return n;
    }

    private static boolean inside(double value, boolean pos) {
        return !Double.isNaN(value) && (pos ? value > 0 : value < 0);
    }

    /** Clip a partially-covered cell to the {@code inside} corners. */
    private static void addPartialCell(List<Segment> out, double[] cv, double[] cx, double[] cy,
                                       boolean pos) {
        boolean[] in = {inside(cv[0], pos), inside(cv[1], pos),
                inside(cv[2], pos), inside(cv[3], pos)};
        int nIn = 0;
        for (boolean b : in) {
            if (b) {
                nIn++;
            }
        }
        if (nIn == 2 && in[0] == in[2] && in[1] == in[3]) {
            // Saddle: the two inside corners are diagonal and disconnected, so
            // each becomes its own triangle bounded by its two edge crossings.
            for (int c = 0; c < 4; c++) {
                if (in[c]) {
                    addTriangle(out, c, cv, cx, cy);
                }
            }
            return;
        }
        List<Double> px = new ArrayList<>();
        List<Double> py = new ArrayList<>();
        for (int c = 0; c < 4; c++) {
            int n = (c + 1) & 3;
            if (in[c]) {
                px.add(cx[c]);
                py.add(cy[c]);
            }
            if (in[c] != in[n]) {
                double[] p = crossing(c, n, cv, cx, cy);
                px.add(p[0]);
                py.add(p[1]);
            }
        }
        if (px.size() >= 3) {
            out.add(new Segment(toArray(px), toArray(py)));
        }
    }

    private static void addTriangle(List<Segment> out, int c, double[] cv, double[] cx,
                                    double[] cy) {
        int prev = (c + 3) & 3;
        int next = (c + 1) & 3;
        double[] p1 = crossing(prev, c, cv, cx, cy);
        double[] p2 = crossing(c, next, cv, cx, cy);
        out.add(new Segment(new double[]{cx[c], p1[0], p2[0]},
                new double[]{cy[c], p1[1], p2[1]}));
    }

    /**
     * Zero crossing on the edge from corner {@code c} to corner {@code n},
     * linearly interpolated in the field value. When an endpoint is undefined
     * the crossing collapses onto the defined end, which clips the region at
     * the domain boundary.
     */
    private static double[] crossing(int c, int n, double[] cv, double[] cx, double[] cy) {
        double a = cv[c];
        double b = cv[n];
        if (Double.isNaN(a)) {
            return new double[]{cx[n], cy[n]};
        }
        if (Double.isNaN(b) || a == b) {
            return new double[]{cx[c], cy[c]};
        }
        double t = a / (a - b);
        return new double[]{cx[c] + (cx[n] - cx[c]) * t, cy[c] + (cy[n] - cy[c]) * t};
    }

    private static double[] toArray(List<Double> list) {
        double[] a = new double[list.size()];
        for (int i = 0; i < a.length; i++) {
            a[i] = list.get(i);
        }
        return a;
    }


    private static List<Segment> contourRange(Expression g, GraphWindow w, int gw, int gh,
                                              double[][] v, int depth, int j0, int j1) {
        List<Segment> out = new ArrayList<>();
        if (depth <= 0) {
            contourFromGridRange(out, w, gw, gh, v, j0, j1);
            return out;
        }
        int scale = 1 << depth;                 // fine cells per coarse cell
        int fw = gw * scale;                    // fine lattice width (index domain)
        int fh = gh * scale;
        long budget = Math.max(4096, (long) (gw + 1) * (gh + 1) * 4);
        Map<Long, Double> memo = new HashMap<>();
        long[] evals = {0};
        for (int j = j0; j < j1; j++) {
            for (int i = 0; i < gw; i++) {
                if (crossing(v[j][i], v[j][i + 1], v[j + 1][i], v[j + 1][i + 1])) {
                    refine(g, w, gw, gh, fw, fh, scale, v, memo, evals, budget,
                            i * scale, j * scale, (i + 1) * scale, (j + 1) * scale, out);
                }
            }
        }
        return out;
    }

    private static void contourFromGridRange(List<Segment> out, GraphWindow w, int gw, int gh,
                                             double[][] v, int j0, int j1) {
        for (int j = j0; j < j1; j++) {
            for (int i = 0; i < gw; i++) {
                cell(out, w.xMin + w.xRange() * i / gw, w.xMin + w.xRange() * (i + 1) / gw,
                        w.yMin + w.yRange() * j / gh, w.yMin + w.yRange() * (j + 1) / gh,
                        v[j][i], v[j][i + 1], v[j + 1][i], v[j + 1][i + 1]);
            }
        }
    }

    /**
     * Sub-divides one coarse cell down to {@code scale}×{@code scale} fine cells.
     * Vertex values are memoised by their fine-lattice position so shared edges
     * between neighbouring cells are evaluated once (mirroring the point reuse
     * in the Bernstein implicit algorithm). Cells that no longer cross the
     * contour are pruned; once the evaluation budget is spent the remaining
     * cells degrade to their current resolution rather than blocking the frame.
     */
    private static void refine(Expression g, GraphWindow w, int gw, int gh,
                               int fw, int fh, int scale, double[][] base,
                               Map<Long, Double> memo, long[] evals, long budget,
                               int ax, int ay, int bx, int by, List<Segment> out) {
        int cx = (ax + bx) >>> 1;
        int cy = (ay + by) >>> 1;
        if (cx == ax || cy == ay || evals[0] > budget) {
            leaf(g, w, gw, gh, fw, fh, scale, base, memo, evals, ax, ay, bx, by, out);
            return;
        }
        // Evaluate the new lattice vertices once; children look them up.
        double a = val(g, w, gw, gh, fw, fh, scale, base, memo, evals, ax, ay);
        double b = val(g, w, gw, gh, fw, fh, scale, base, memo, evals, bx, ay);
        double c = val(g, w, gw, gh, fw, fh, scale, base, memo, evals, ax, by);
        double d = val(g, w, gw, gh, fw, fh, scale, base, memo, evals, bx, by);
        double xm = val(g, w, gw, gh, fw, fh, scale, base, memo, evals, cx, ay);
        double xM = val(g, w, gw, gh, fw, fh, scale, base, memo, evals, cx, by);
        double yL = val(g, w, gw, gh, fw, fh, scale, base, memo, evals, ax, cy);
        double yR = val(g, w, gw, gh, fw, fh, scale, base, memo, evals, bx, cy);
        double m = val(g, w, gw, gh, fw, fh, scale, base, memo, evals, cx, cy);
        if (crossing(a, xm, yL, m)) {
            refine(g, w, gw, gh, fw, fh, scale, base, memo, evals, budget, ax, ay, cx, cy, out);
        }
        if (crossing(xm, b, m, yR)) {
            refine(g, w, gw, gh, fw, fh, scale, base, memo, evals, budget, cx, ay, bx, cy, out);
        }
        if (crossing(yL, m, c, xM)) {
            refine(g, w, gw, gh, fw, fh, scale, base, memo, evals, budget, ax, cy, cx, by, out);
        }
        if (crossing(m, yR, xM, d)) {
            refine(g, w, gw, gh, fw, fh, scale, base, memo, evals, budget, cx, cy, bx, by, out);
        }
    }

    /** Emits the marching-square cell for one fine lattice square. */
    private static void leaf(Expression g, GraphWindow w, int gw, int gh,
                             int fw, int fh, int scale, double[][] base,
                             Map<Long, Double> memo, long[] evals,
                             int ax, int ay, int bx, int by, List<Segment> out) {
        double vtl = val(g, w, gw, gh, fw, fh, scale, base, memo, evals, ax, ay);
        double vtr = val(g, w, gw, gh, fw, fh, scale, base, memo, evals, bx, ay);
        double vbl = val(g, w, gw, gh, fw, fh, scale, base, memo, evals, ax, by);
        double vbr = val(g, w, gw, gh, fw, fh, scale, base, memo, evals, bx, by);
        cell(out, w.xMin + w.xRange() * ax / fw, w.xMin + w.xRange() * bx / fw,
                w.yMin + w.yRange() * ay / fh, w.yMin + w.yRange() * by / fh,
                vtl, vtr, vbl, vbr);
    }

    private static double val(Expression g, GraphWindow w, int gw, int gh,
                              int fw, int fh, int scale, double[][] base,
                              Map<Long, Double> memo, long[] evals,
                              int px, int py) {
        if (px % scale == 0 && py % scale == 0 && px / scale <= gw && py / scale <= gh) {
            return base[py / scale][px / scale];
        }
        long key = ((long) px << 32) | (py & 0xffffffffL);
        Double known = memo.get(key);
        if (known != null) {
            return known;
        }
        double x = w.xMin + w.xRange() * px / fw;
        double y = w.yMin + w.yRange() * py / fh;
        double value = g.at(XVAR, x, YVAR, y);
        evals[0]++;
        memo.put(key, value);
        return value;
    }

    /** Whether the quad contains a sign change (NaN corners count as neither). */
    private static boolean crossing(double tl, double tr, double bl, double br) {
        boolean pos = false;
        boolean neg = false;
        if (!Double.isNaN(tl)) {
            if (tl > 0) {
                pos = true;
            } else {
                neg = true;
            }
        }
        if (!Double.isNaN(tr)) {
            if (tr > 0) {
                pos = true;
            } else {
                neg = true;
            }
        }
        if (!Double.isNaN(bl)) {
            if (bl > 0) {
                pos = true;
            } else {
                neg = true;
            }
        }
        if (!Double.isNaN(br)) {
            if (br > 0) {
                pos = true;
            } else {
                neg = true;
            }
        }
        return pos && neg;
    }

    private static void cell(List<Segment> out, double x0, double x1, double y0, double y1,
                             double vTL, double vTR, double vBL, double vBR) {
        boolean tl = vTL > 0;
        boolean tr = vTR > 0;
        boolean bl = vBL > 0;
        boolean br = vBR > 0;
        // An edge only has a crossing where both endpoints are defined; a NaN
        // (outside the domain) endpoint would otherwise lerp to a NaN point.
        boolean dTL = !Double.isNaN(vTL);
        boolean dTR = !Double.isNaN(vTR);
        boolean dBL = !Double.isNaN(vBL);
        boolean dBR = !Double.isNaN(vBR);
        List<double[]> pts = new ArrayList<>();
        // Bottom edge (BL-BR, y = y1), Left (TL-BL), Top (TL-TR, y = y0), Right (TR-BR).
        if (dBL && dBR && bl != br) {
            pts.add(new double[]{lerp(x0, x1, vBL, vBR), y1});
        }
        if (dTL && dBL && tl != bl) {
            pts.add(new double[]{x0, lerp(y0, y1, vTL, vBL)});
        }
        if (dTL && dTR && tl != tr) {
            pts.add(new double[]{lerp(x0, x1, vTL, vTR), y0});
        }
        if (dTR && dBR && tr != br) {
            pts.add(new double[]{x1, lerp(y0, y1, vTR, vBR)});
        }
        if (pts.size() == 2) {
            out.add(new Segment(new double[]{pts.get(0)[0], pts.get(1)[0]},
                    new double[]{pts.get(0)[1], pts.get(1)[1]}));
        } else if (pts.size() == 4) {
            // Saddle: connect so the positive corners are enclosed (average sign).
            boolean centre = (vTL + vTR + vBL + vBR) / 4 > 0;
            int[][] pairs = centre
                    ? new int[][]{{0, 1}, {2, 3}}
                    : new int[][]{{0, 3}, {1, 2}};
            for (int[] p : pairs) {
                out.add(new Segment(new double[]{pts.get(p[0])[0], pts.get(p[1])[0]},
                        new double[]{pts.get(p[0])[1], pts.get(p[1])[1]}));
            }
        }
    }

    /**
     * Boolean grid marking where g &gt; 0 (shadePositive) or g &lt; 0 holds at
     * each cell centre. Used to fill an inequality's solution region. Graphs
     * prefer {@link #implicitAndRegion}, which shares the contour's vertex grid
     * instead of re-sampling.
     */
    public static boolean[][] region(Expression g, boolean shadePositive,
                                     GraphWindow w, int gw, int gh) {
        boolean[][] mask = new boolean[gh][gw];
        for (int j = 0; j < gh; j++) {
            double y = w.yMin + w.yRange() * (j + 0.5) / gh;
            for (int i = 0; i < gw; i++) {
                double x = w.xMin + w.xRange() * (i + 0.5) / gw;
                double val = g.at(XVAR, x, YVAR, y);
                mask[j][i] = !Double.isNaN(val) && (shadePositive ? val > 0 : val < 0);
            }
        }
        return mask;
    }

    /**
     * Run-length view of an inequality mask: merges horizontally adjacent set
     * cells so the renderer fills a handful of wide rectangles per row instead
     * of one rectangle per cell. Returns a flat array of {@code [row, i0, i1]}
     * triplets ({@code i1} inclusive); an empty array means nothing is shaded.
     */
    public static int[] regionRuns(boolean[][] mask) {
        if (mask == null || mask.length == 0 || mask[0].length == 0) {
            return new int[0];
        }
        int gh = mask.length;
        int gw = mask[0].length;
        int[] runs = new int[Math.max(16, gh * 3)];
        int count = 0;
        for (int j = 0; j < gh; j++) {
            int i = 0;
            while (i < gw) {
                if (!mask[j][i]) {
                    i++;
                    continue;
                }
                int start = i;
                while (i < gw && mask[j][i]) {
                    i++;
                }
                if (count + 3 > runs.length) {
                    runs = Arrays.copyOf(runs, runs.length * 2);
                }
                runs[count++] = j;
                runs[count++] = start;
                runs[count++] = i - 1;
            }
        }
        return Arrays.copyOf(runs, count);
    }

    private static double lerp(double a, double b, double va, double vb) {
        double denom = va - vb;
        if (denom == 0) {
            return (a + b) / 2;
        }
        return a + (b - a) * (va / denom);
    }

    private static void flush(List<Segment> out, List<Double> xs, List<Double> ys) {
        if (xs.size() >= 2) {
            double[] ax = new double[xs.size()];
            double[] ay = new double[ys.size()];
            for (int i = 0; i < xs.size(); i++) {
                ax[i] = xs.get(i);
                ay[i] = ys.get(i);
            }
            out.add(new Segment(ax, ay));
        }
        xs.clear();
        ys.clear();
    }
}