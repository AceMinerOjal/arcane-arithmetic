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
                    addUnique(out, bisect(f, px, x), step);
                }
            }
            px = x;
            pv = v;
        }
        return out;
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
                    addUnique(out, bisectDiff(f, g, px, x), step);
                }
            }
            px = x;
            pv = v;
        }
        return out;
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
