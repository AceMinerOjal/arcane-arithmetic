package calc.graph;

import calc.engine.Angles;
import calc.engine.Environment;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns expressions into drawable geometry (guide section 7). Everything is in
 * world coordinates; the UI only scales to pixels. Polylines are broken across
 * asymptotes and undefined points so the renderer never draws a false bridge.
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

    private static final String XVAR = "X";
    private static final String YVAR = "Y";

    // Sampling thresholds modelled on GeoGebra's CurveSegmentPlotter (Gillam):
    // subdivide a parameter cell until its midpoint bend is below MAX_BEND.
    private static final int MIN_SAMPLE = 80;
    private static final double MAX_BEND = Math.tan(Math.toRadians(10));
    private static final int MAX_DEPTH = 16;

    /** y = f(x), sampled per pixel column. */
    public static List<Segment> function(Expression f, GraphWindow w, int width) {
        List<Segment> out = new ArrayList<>();
        List<Double> xs = new ArrayList<>();
        List<Double> ys = new ArrayList<>();
        double jump = Math.abs(w.yRange()) * 2 + 1e-9;
        double lastY = Double.NaN;
        for (int i = 0; i <= width; i++) {
            double x = w.pxToX(i + 0.5, width);
            double y = f.at(XVAR, x);
            boolean finite = !Double.isNaN(y);
            if (finite && !Double.isNaN(lastY) && lastY * y < 0 && Math.abs(y - lastY) > jump) {
                flush(out, xs, ys);
                lastY = Double.NaN;
                continue;
            }
            if (!finite) {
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
        return adaptive(t -> {
            double x = fx.at("T", t);
            double y = fy.at("T", t);
            if (Double.isNaN(x) || Double.isNaN(y)) {
                return null;
            }
            return new double[]{x, y};
        }, tMin, tMax, w, width, height);
    }

    /** r = f(theta) in polar form for the current angle unit, adaptively sub-sampled. */
    public static List<Segment> polar(Expression fr, Angles.Unit unit,
                                      double thMin, double thMax,
                                      GraphWindow w, int width, int height) {
        return adaptive(t -> {
            double r = fr.at("\u03b8", t);
            if (Double.isNaN(r)) {
                return null;
            }
            double a = Angles.toRadians(t, unit);
            return new double[]{r * Math.cos(a), r * Math.sin(a)};
        }, thMin, thMax, w, width, height);
    }

    private interface Curve2D {
        /** World coordinates {x, y}, or null when the curve is undefined at t. */
        double[] at(double t);
    }

    private static List<Segment> adaptive(Curve2D c, double tMin, double tMax,
                                          GraphWindow w, int width, int height) {
        List<Segment> out = new ArrayList<>();
        List<Double> xs = new ArrayList<>();
        List<Double> ys = new ArrayList<>();
        int min = Math.max(MIN_SAMPLE, width / 6);
        double step = (tMax - tMin) / min;
        double tL = tMin;
        for (int i = 0; i < min; i++) {
            double tR = (i == min - 1) ? tMax : tMin + (i + 1) * step;
            if (xs.isEmpty()) {
                double[] l = eval(c, tL, w, width, height);
                if (l == null) {
                    tL = tR;
                    continue;
                }
                xs.add(l[0]);
                ys.add(l[1]);
            }
            double[] r = eval(c, tR, w, width, height);
            if (r == null) {
                flush(out, xs, ys);
            } else {
                process(c, tL, tR, 0, w, width, height, xs, ys, out);
            }
            tL = tR;
        }
        flush(out, xs, ys);
        return out;
    }

    private static void process(Curve2D c, double tL, double tR, int depth,
                                GraphWindow w, int width, int height,
                                List<Double> xs, List<Double> ys, List<Segment> out) {
        double[] m = eval(c, (tL + tR) / 2, w, width, height);
        if (m == null) {
            flush(out, xs, ys);
            return;
        }
        double[] l = eval(c, tL, w, width, height);
        double[] r = eval(c, tR, w, width, height);
        if (r == null || l == null) {
            flush(out, xs, ys);
            return;
        }
        if (depth >= MAX_DEPTH || straight(l[2], l[3], m[2], m[3], r[2], r[3])) {
            xs.add(r[0]);
            ys.add(r[1]);
            return;
        }
        process(c, tL, (tL + tR) / 2, depth + 1, w, width, height, xs, ys, out);
        process(c, (tL + tR) / 2, tR, depth + 1, w, width, height, xs, ys, out);
    }

    private static boolean straight(double lx, double ly, double mx, double my,
                                    double rx, double ry) {
        double ux = rx - lx;
        double uy = ry - ly;
        double vx = mx - lx;
        double vy = my - ly;
        double len2 = ux * ux + uy * uy;
        return Math.abs(ux * vy - uy * vx) <= MAX_BEND * len2 || len2 < 0.25;
    }

    private static double[] eval(Curve2D c, double t, GraphWindow w, int width, int height) {
        double[] p = c.at(t);
        if (p == null) {
            return null;
        }
        return new double[]{p[0], p[1], w.xToPx(p[0], width), w.yToPx(p[1], height)};
    }

    /** Zero contour of g(x, y) by marching squares over a grid. */
    public static List<Segment> implicit(Expression g, GraphWindow w, int gw, int gh) {
        double[][] v = new double[gh + 1][gw + 1];
        double[] xs = new double[gw + 1];
        double[] ys = new double[gh + 1];
        for (int i = 0; i <= gw; i++) {
            xs[i] = w.xMin + w.xRange() * i / gw;
        }
        for (int j = 0; j <= gh; j++) {
            ys[j] = w.yMin + w.yRange() * j / gh;
        }
        for (int j = 0; j <= gh; j++) {
            for (int i = 0; i <= gw; i++) {
                v[j][i] = g.at(XVAR, xs[i], YVAR, ys[j]);
            }
        }
        List<Segment> out = new ArrayList<>();
        for (int j = 0; j < gh; j++) {
            for (int i = 0; i < gw; i++) {
                cell(out, xs[i], xs[i + 1], ys[j], ys[j + 1],
                        v[j][i], v[j][i + 1], v[j + 1][i], v[j + 1][i + 1]);
            }
        }
        return out;
    }

    private static void cell(List<Segment> out, double x0, double x1, double y0, double y1,
                             double vTL, double vTR, double vBL, double vBR) {
        boolean tl = vTL > 0;
        boolean tr = vTR > 0;
        boolean bl = vBL > 0;
        boolean br = vBR > 0;
        List<double[]> pts = new ArrayList<>();
        // Bottom edge (BL-BR, y = y1), Left (TL-BL), Top (TL-TR, y = y0), Right (TR-BR).
        if (bl != br) {
            pts.add(new double[]{lerp(x0, x1, vBL, vBR), y1});
        }
        if (tl != bl) {
            pts.add(new double[]{x0, lerp(y0, y1, vTL, vBL)});
        }
        if (tl != tr) {
            pts.add(new double[]{lerp(x0, x1, vTL, vTR), y0});
        }
        if (tr != br) {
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
     * Boolean grid marking where g &gt; 0 (shadePositive) or g &lt; 0 holds.
     * Used to fill an inequality's solution region.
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
