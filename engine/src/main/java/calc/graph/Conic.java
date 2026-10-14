package calc.graph;

import java.util.ArrayList;
import java.util.List;

/**
 * Analytic recognition and exact parametrisation of central conic sections,
 * mirroring GeoGebra's {@code AlgoConic}/{@code AlgoConicPart} idea: when an
 * implicit {@code lhs=rhs} is algebraically a non-degenerate circle, ellipse or
 * hyperbola, it is drawn from its closed-form parametric equation instead of
 * being traced cell by cell with marching squares. The result is a perfectly
 * smooth curve at any zoom, independent of the sampling grid.
 *
 * <p>The equation is treated as a general bivariate quadratic
 * {@code A x^2 + B x y + C y^2 + D x + E y + F = 0}. The six coefficients are
 * read off with central differences at the unit points (exact for a quadratic),
 * then the fit is verified at several off-lattice points so a non-polynomial
 * input (or any higher-degree curve) is rejected and left to
 * {@link Sampler#implicit}. Parabolas and degenerate conics are intentionally
 * not handled here; they fall back to marching squares.
 *
 * <p>Pure Java with no dependencies beyond the engine, so it is unit-testable
 * in isolation.
 */
public final class Conic {

    /** Recognised non-degenerate central conic families. */
    public enum Type { CIRCLE, ELLIPSE, HYPERBOLA }

    private static final double VERIFY_TOL = 1e-7;
    private static final double DISC_TOL = 1e-9;

    private final Type type;
    private final double cx;
    private final double cy;
    /** First orthonormal axis: the major axis for an ellipse, the transverse for a hyperbola. */
    private final double e1x;
    private final double e1y;
    /** Second orthonormal axis (e1 rotated +90°). */
    private final double e2x;
    private final double e2y;
    /** Semi-axis along e1 / e2 (circle: both equal the radius). */
    private final double ra;
    private final double rb;

    private Conic(Type type, double cx, double cy,
                  double e1x, double e1y, double e2x, double e2y,
                  double ra, double rb) {
        this.type = type;
        this.cx = cx;
        this.cy = cy;
        this.e1x = e1x;
        this.e1y = e1y;
        this.e2x = e2x;
        this.e2y = e2y;
        this.ra = ra;
        this.rb = rb;
    }

    public Type type() {
        return type;
    }

    public double centerX() {
        return cx;
    }

    public double centerY() {
        return cy;
    }

    /** Circle radius (valid for {@link Type#CIRCLE}). */
    public double radius() {
        return ra;
    }

    /**
     * Attempts to recognise {@code g = 0} as a central conic. Returns {@code null}
     * when it is not a verified quadratic, is degenerate, or is a parabola.
     * {@code g} is evaluated (never mutated elsewhere), so callers should pass a
     * worker-local {@link Expression} when used off the UI thread.
     */
    public static Conic detect(Expression g) {
        if (g == null) {
            return null;
        }
        // Central differences at the unit points recover a quadratic exactly.
        double f00 = g.at("X", 0, "Y", 0);
        double fx1 = g.at("X", 1, "Y", 0);
        double fxm = g.at("X", -1, "Y", 0);
        double fy1 = g.at("X", 0, "Y", 1);
        double fym = g.at("X", 0, "Y", -1);
        double f11 = g.at("X", 1, "Y", 1);
        if (isBad(f00) || isBad(fx1) || isBad(fxm) || isBad(fy1) || isBad(fym) || isBad(f11)) {
            return null;
        }
        double f = f00;
        double d = (fx1 - fxm) / 2;
        double e = (fy1 - fym) / 2;
        double a = (fx1 + fxm) / 2 - f;
        double c = (fy1 + fym) / 2 - f;
        double b = f11 - a - c - d - e - f;
        if (!verified(g, a, b, c, d, e, f)) {
            return null;
        }
        double quad = a * a + b * b + c * c;
        if (quad < 1e-18) {
            return null; // no quadratic part: a line, plane or constant
        }
        double disc = b * b - 4 * a * c;
        if (Math.abs(disc) <= DISC_TOL * quad) {
            return null; // parabola or parallel-line pair: leave to marching squares
        }
        if (degenerate(a, b, c, d, e, f, quad)) {
            return null;
        }
        double det = 4 * a * c - b * b; // = -disc, non-zero here
        double x0 = (-2 * c * d + b * e) / det;
        double y0 = (-2 * a * e + b * d) / det;
        double k = a * x0 * x0 + b * x0 * y0 + c * y0 * y0 + d * x0 + e * y0 + f;

        // Eigen-decomposition of the symmetric quadratic form [[a, b/2],[b/2, c]].
        double tr = a + c;
        double detq = a * c - b * b / 4;
        double root = Math.sqrt(Math.max(0, tr * tr / 4 - detq));
        double l1 = tr / 2 + root;
        double l2 = tr / 2 - root;
        double[] v1 = eigenvector(a, b, l1);
        double[] v2 = eigenvector(a, b, l2);

        if (disc < 0) {
            // Ellipse family: both eigenvalues share a sign; real iff -k/li > 0.
            double ra = -k / l1;
            double rb = -k / l2;
            if (ra <= 0 || rb <= 0) {
                return null; // imaginary (e.g. x^2+y^2 = -1) or a single point
            }
            ra = Math.sqrt(ra);
            rb = Math.sqrt(rb);
            // Circle when the form is isotropic (b = 0, a = c).
            if (Math.abs(b) <= DISC_TOL * quad && Math.abs(a - c) <= DISC_TOL * quad) {
                double r = Math.sqrt(-k / a);
                return new Conic(Type.CIRCLE, x0, y0, 1, 0, 0, 1, r, r);
            }
            return new Conic(Type.ELLIPSE, x0, y0, v1[0], v1[1], v2[0], v2[1], ra, rb);
        }
        // Hyperbola family: eigenvalues have opposite signs (disc > 0), k != 0.
        double p = -k / l1;
        double q = -k / l2;
        if (p == 0 || q == 0) {
            return null;
        }
        if (p > 0) {
            return new Conic(Type.HYPERBOLA, x0, y0, v1[0], v1[1], v2[0], v2[1],
                    Math.sqrt(p), Math.sqrt(-q));
        }
        return new Conic(Type.HYPERBOLA, x0, y0, v2[0], v2[1], v1[0], v1[1],
                Math.sqrt(q), Math.sqrt(-p));
    }

    /** Unit eigenvector for eigenvalue {@code l} of [[a, b/2],[b/2, c]]. */
    private static double[] eigenvector(double a, double b, double l) {
        double vx = b / 2;
        double vy = l - a;
        double n = Math.hypot(vx, vy);
        if (n < 1e-14) {
            return new double[]{1, 0};
        }
        return new double[]{vx / n, vy / n};
    }

    /** Checks that the recovered quadratic reproduces g at several off-lattice points. */
    private static boolean verified(Expression g, double a, double b, double c,
                                    double d, double e, double f) {
        double[] tx = {2, -2, 3, 0.5, -1.5, 4.25};
        double[] ty = {3, 1, -2, 0.7, 2.5, -3.5};
        for (int i = 0; i < tx.length; i++) {
            double x = tx[i];
            double y = ty[i];
            double actual = g.at("X", x, "Y", y);
            if (isBad(actual)) {
                // A domain hole outside the quadratic's domain: not a polynomial.
                return false;
            }
            double poly = a * x * x + b * x * y + c * y * y + d * x + e * y + f;
            double mag = Math.abs(a * x * x) + Math.abs(b * x * y) + Math.abs(c * y * y)
                    + Math.abs(d * x) + Math.abs(e * y) + Math.abs(f);
            if (Math.abs(poly - actual) > VERIFY_TOL * Math.max(1, mag)) {
                return false;
            }
        }
        return true;
    }

    /** True when the 3×3 conic determinant vanishes (point, line or line pair). */
    private static boolean degenerate(double a, double b, double c,
                                      double d, double e, double f, double quad) {
        double h = b / 2;
        double g = d / 2;
        double k = e / 2;
        double det3 = a * (c * f - k * k) - h * (h * f - k * g) + g * (h * k - c * g);
        double scale = quad * Math.max(1, Math.max(Math.abs(f),
                Math.max(Math.abs(d), Math.abs(e))));
        return Math.abs(det3) <= 1e-9 * scale;
    }

    private static boolean isBad(double v) {
        return Double.isNaN(v) || Double.isInfinite(v);
    }

    /**
     * Exact geometry for this conic clipped to nothing yet: a closed loop for a
     * circle/ellipse, or two unbounded branches (trimmed to the viewport extent)
     * for a hyperbola. Resolution adapts to the on-screen size so the curve looks
     * smooth without over-sampling when zoomed out.
     */
    public List<Sampler.Segment> sample(GraphWindow w, int width, int height) {
        List<Sampler.Segment> out = new ArrayList<>(2);
        if (type == Type.HYPERBOLA) {
            double extent = maxCornerDistance(w, cx, cy);
            double tMax = extent / Math.max(1e-9, rb);
            tMax = Math.min(20, asinh(tMax) + 0.5);
            int n = clamp((int) (width * 0.5), 128, 1200);
            out.add(branch(tMax, n, 1));
            out.add(branch(tMax, n, -1));
            return out;
        }
        double rPx = w.xToPx(cx + ra, width) - w.xToPx(cx, width);
        int n = clamp((int) (Math.PI * Math.abs(rPx)) + 24, 96, 2400);
        double[] xs = new double[n + 1];
        double[] ys = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            double t = 2 * Math.PI * i / n;
            double ct = Math.cos(t);
            double st = Math.sin(t);
            xs[i] = cx + e1x * ra * ct + e2x * rb * st;
            ys[i] = cy + e1y * ra * ct + e2y * rb * st;
        }
        out.add(new Sampler.Segment(xs, ys));
        return out;
    }

    /** One hyperbola branch: {@code sign = ±1} picks the side of the transverse axis. */
    private Sampler.Segment branch(double tMax, int n, int sign) {
        double[] xs = new double[n];
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) {
            double t = -tMax + 2 * tMax * i / (n - 1);
            double ch = Math.cosh(t);
            double sh = Math.sinh(t);
            xs[i] = cx + sign * e1x * ra * ch + e2x * rb * sh;
            ys[i] = cy + sign * e1y * ra * ch + e2y * rb * sh;
        }
        return new Sampler.Segment(xs, ys);
    }

    private static double asinh(double x) {
        return Math.log(x + Math.sqrt(x * x + 1));
    }

    private static double maxCornerDistance(GraphWindow w, double cx, double cy) {
        double m = 0;
        double[] xs = {w.xMin, w.xMax};
        double[] ys = {w.yMin, w.yMax};
        for (double x : xs) {
            for (double y : ys) {
                m = Math.max(m, Math.hypot(x - cx, y - cy));
            }
        }
        return m;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
