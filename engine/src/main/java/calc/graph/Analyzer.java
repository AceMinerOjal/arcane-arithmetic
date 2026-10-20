package calc.graph;

import java.util.ArrayList;
import java.util.List;

/**
 * Numeric curve analysis (guide section 7): roots, y-intercept, local extrema
 * and pairwise intersections, found by scanning the window and refining.
 */
public final class Analyzer {

    private Analyzer() {
    }

    public record Point(double x, double y) {
    }

    public record Extremum(double x, double y, boolean maximum) {
    }

    private static final int SAMPLES = 800;

    /** Coarse marching-squares grid used when tracing implicit curves for intersections. */
    private static final int CURVE_GRID = 160;
    private static final int CURVE_DEPTH = 3;

    /** x values in the window where f(x) = 0. */
    public static List<Double> roots(Expression f, GraphWindow w) {
        List<Double> out = new ArrayList<>();
        double step = w.xRange() / SAMPLES;
        double px = w.xMin;
        double pv = f.at("X", px);
        for (int i = 1; i <= SAMPLES; i++) {
            double x = w.xMin + w.xRange() * i / SAMPLES;
            double v = f.at("X", x);
            if (!Double.isNaN(pv) && !Double.isNaN(v)) {
                if (v == 0) {
                    addUnique(out, x, step);
                } else if (pv * v < 0) {
                    double r = bisect(f, px, x);
                    if (isRoot(f.at("X", r), pv, v)) {
                        addUnique(out, r, step);
                    }
                }
            }
            px = x;
            pv = v;
        }
        return out;
    }

    /**
     * Distinguishes a genuine sign-change root from a vertical asymptote. At a
     * pole the bisection walks toward where |f| explodes, so the value at the
     * refined point is not small relative to the bracketing samples.
     */
    private static boolean isRoot(double value, double pv, double v) {
        if (!Double.isFinite(value)) {
            return false;
        }
        double scale = Math.max(1.0, Math.max(Math.abs(pv), Math.abs(v)));
        return Math.abs(value) <= 1e-6 * scale;
    }

    public static double yIntercept(Expression f) {
        return f.at("X", 0);
    }

    /** Local minima/maxima of y = f(x) in the window. */
    public static List<Extremum> extrema(Expression f, GraphWindow w) {
        List<Extremum> out = new ArrayList<>();
        double h = w.xRange() / SAMPLES * 0.5;
        double step = w.xRange() / SAMPLES;
        int prevSign = 0;
        double prevX = Double.NaN;
        for (int i = 0; i <= SAMPLES; i++) {
            double x = w.xMin + w.xRange() * i / SAMPLES;
            double slope = f.at("X", x + h) - f.at("X", x - h);
            if (Double.isNaN(slope) || slope == 0) {
                continue; // skip undefined/zero slope so a peak exactly on a sample is caught
            }
            int sign = slope > 0 ? 1 : -1;
            if (prevSign != 0 && sign != prevSign) {
                boolean max = sign < 0;
                double rx = refineExtremum(f, prevX, x, max);
                double ry = f.at("X", rx);
                boolean dup = false;
                for (Extremum e : out) {
                    if (Math.abs(e.x() - rx) < step * 4) {
                        dup = true;
                        break;
                    }
                }
                if (!dup && !Double.isNaN(ry)) {
                    out.add(new Extremum(rx, ry, max));
                }
            }
            prevSign = sign;
            prevX = x;
        }
        return out;
    }

    /** x values where f(x) = g(x). */
    public static List<Double> intersections(Expression f, Expression g, GraphWindow w) {
        List<Double> out = new ArrayList<>();
        double step = w.xRange() / SAMPLES;
        double px = w.xMin;
        double pv = f.at("X", px) - g.at("X", px);
        for (int i = 1; i <= SAMPLES; i++) {
            double x = w.xMin + w.xRange() * i / SAMPLES;
            double v = f.at("X", x) - g.at("X", x);
            if (!Double.isNaN(pv) && !Double.isNaN(v)) {
                if (v == 0) {
                    addUnique(out, x, step);
                } else if (pv * v < 0) {
                    double r = bisectDiff(f, g, px, x);
                    if (isRoot(f.at("X", r) - g.at("X", r), pv, v)) {
                        addUnique(out, r, step);
                    }
                }
            }
            px = x;
            pv = v;
        }
        return out;
    }

    /**
     * x values where an implicit curve {@code g(x,y) = 0} meets the x-axis
     * (i.e. the roots of {@code g(x, 0)}), in the window.
     */
    public static List<Double> implicitRootsOnAxisX(Expression g, GraphWindow w) {
        List<Double> out = new ArrayList<>();
        double step = w.xRange() / SAMPLES;
        double px = w.xMin;
        double pv = g.at("X", px, "Y", 0.0);
        for (int i = 1; i <= SAMPLES; i++) {
            double x = w.xMin + w.xRange() * i / SAMPLES;
            double v = g.at("X", x, "Y", 0.0);
            if (!Double.isNaN(pv) && !Double.isNaN(v)) {
                if (v == 0) {
                    addUnique(out, x, step);
                } else if (pv * v < 0) {
                    double r = bisectAxis(g, px, x, true);
                    if (isRoot(g.at("X", r, "Y", 0.0), pv, v)) {
                        addUnique(out, r, step);
                    }
                }
            }
            px = x;
            pv = v;
        }
        return out;
    }

    /**
     * y values where an implicit curve {@code g(x,y) = 0} meets the y-axis
     * (i.e. the roots of {@code g(0, y)}), in the window.
     */
    public static List<Double> implicitRootsOnAxisY(Expression g, GraphWindow w) {
        List<Double> out = new ArrayList<>();
        double step = w.yRange() / SAMPLES;
        double py = w.yMin;
        double pv = g.at("X", 0.0, "Y", py);
        for (int i = 1; i <= SAMPLES; i++) {
            double y = w.yMin + w.yRange() * i / SAMPLES;
            double v = g.at("X", 0.0, "Y", y);
            if (!Double.isNaN(pv) && !Double.isNaN(v)) {
                if (v == 0) {
                    addUnique(out, y, step);
                } else if (pv * v < 0) {
                    double r = bisectAxis(g, py, y, false);
                    if (isRoot(g.at("X", 0.0, "Y", r), pv, v)) {
                        addUnique(out, r, step);
                    }
                }
            }
            py = y;
            pv = v;
        }
        return out;
    }

    /**
     * Intersection points of two implicit curves {@code g1(x,y) = 0} and
     * {@code g2(x,y) = 0}. One curve is traced with marching squares; each
     * polyline vertex is then tested against the other and sign changes are
     * refined along the segment, which finds crossings without solving the
     * system algebraically.
     */
    public static List<Point> curveIntersections(Expression g1, Expression g2, GraphWindow w) {
        List<Point> out = new ArrayList<>();
        double eps = 2.5 * Math.max(w.xRange(), w.yRange()) / CURVE_GRID;
        List<Sampler.Segment> segs = Sampler.implicit(g1, w, CURVE_GRID, CURVE_GRID, CURVE_DEPTH);
        for (Sampler.Segment s : segs) {
            double[] xs = s.xs();
            double[] ys = s.ys();
            for (int i = 1; i < xs.length; i++) {
                double x0 = xs[i - 1];
                double y0 = ys[i - 1];
                double x1 = xs[i];
                double y1 = ys[i];
                double v0 = g2.at("X", x0, "Y", y0);
                double v1 = g2.at("X", x1, "Y", y1);
                if (Double.isNaN(v0) || Double.isNaN(v1)) {
                    continue;
                }
                if (v0 == 0) {
                    addUniquePoint(out, x0, y0, eps);
                } else if (v0 * v1 < 0) {
                    double t = bisectSegment(g2, x0, y0, x1, y1);
                    addUniquePoint(out, x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, eps);
                }
            }
        }
        return out;
    }

    private static void addUniquePoint(List<Point> out, double x, double y, double eps) {
        for (Point p : out) {
            if (Math.abs(p.x() - x) < eps && Math.abs(p.y() - y) < eps) {
                return;
            }
        }
        out.add(new Point(x, y));
    }

    /** Bisects {@code g(x,0)=0} on {@code [a,b]} (or {@code g(0,y)=0} when {@code alongX}). */
    private static double bisectAxis(Expression g, double a, double b, boolean alongX) {
        double fa = alongX ? g.at("X", a, "Y", 0.0) : g.at("X", 0.0, "Y", a);
        for (int i = 0; i < 60; i++) {
            double m = (a + b) / 2;
            double fm = alongX ? g.at("X", m, "Y", 0.0) : g.at("X", 0.0, "Y", m);
            if (Double.isNaN(fm)) {
                return m;
            }
            if (fa * fm <= 0) {
                b = m;
            } else {
                a = m;
                fa = fm;
            }
        }
        return (a + b) / 2;
    }

    /** Parameter in {@code [0,1]} where {@code g2} vanishes along a segment of {@code g1}. */
    private static double bisectSegment(Expression g2, double x0, double y0, double x1, double y1) {
        double a = 0;
        double b = 1;
        double fa = g2.at("X", x0, "Y", y0);
        for (int i = 0; i < 60; i++) {
            double m = (a + b) / 2;
            double fm = g2.at("X", x0 + (x1 - x0) * m, "Y", y0 + (y1 - y0) * m);
            if (Double.isNaN(fm)) {
                return m;
            }
            if (fa * fm <= 0) {
                b = m;
            } else {
                a = m;
                fa = fm;
            }
        }
        return (a + b) / 2;
    }

    private static void addUnique(List<Double> out, double x, double eps) {
        for (double e : out) {
            if (Math.abs(e - x) < eps) {
                return;
            }
        }
        out.add(x);
    }

    private static double bisect(Expression f, double a, double b) {
        double fa = f.at("X", a);
        for (int i = 0; i < 60; i++) {
            double m = (a + b) / 2;
            double fm = f.at("X", m);
            if (Double.isNaN(fm)) {
                return m;
            }
            if (fa * fm <= 0) {
                b = m;
            } else {
                a = m;
                fa = fm;
            }
        }
        return (a + b) / 2;
    }

    private static double bisectDiff(Expression f, Expression g, double a, double b) {
        for (int i = 0; i < 60; i++) {
            double m = (a + b) / 2;
            double fm = f.at("X", m) - g.at("X", m);
            if (Double.isNaN(fm)) {
                return m;
            }
            double fa = f.at("X", a) - g.at("X", a);
            if (fa * fm <= 0) {
                b = m;
            } else {
                a = m;
            }
        }
        return (a + b) / 2;
    }

    private static double refineExtremum(Expression f, double a, double b, boolean maximum) {
        for (int i = 0; i < 60; i++) {
            double m1 = a + (b - a) / 3;
            double m2 = b - (b - a) / 3;
            double v1 = f.at("X", m1);
            double v2 = f.at("X", m2);
            boolean keepLeft = maximum ? v1 > v2 : v1 < v2;
            if (keepLeft) {
                b = m2;
            } else {
                a = m1;
            }
        }
        return (a + b) / 2;
    }
}
