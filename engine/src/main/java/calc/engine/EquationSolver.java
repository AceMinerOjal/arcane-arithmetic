package calc.engine;

import java.util.function.DoubleUnaryOperator;

/**
 * Equation solving utilities (guide 5.8): simultaneous linear systems by exact
 * Gauss-Jordan, polynomial roots (closed form for quadratics, Durand-Kerner for
 * cubic/quartic and beyond), quadratic inequalities and a numeric Newton solver
 * with a bisection fallback.
 */
public final class EquationSolver {

    public enum Relation {
        LT("<"), LE("\u2264"), GT(">"), GE("\u2265");

        private final String symbol;

        Relation(String symbol) { this.symbol = symbol; }

        public String symbol() { return symbol; }
    }

    private EquationSolver() {}

    /**
     * Solves {@code A x = b} for a square system; returns the exact solution
     * vector. Throws on no unique solution.
     */
    public static Rational[] solveLinear(Rational[][] a, Rational[] b) {
        int n = a.length;
        if (b.length != n) {
            throw new CalcException(CalcException.Kind.DIMENSION, "Dimension ERROR");
        }
        Matrix aug = new Matrix(n, n + 1);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                aug.set(i, j, a[i][j]);
            }
            aug.set(i, n, b[i]);
        }
        Matrix r = aug.rref();
        Rational[] x = new Rational[n];
        for (int i = 0; i < n; i++) {
            boolean allZero = true;
            for (int j = 0; j < n; j++) {
                if (!r.at(i, j).isZero()) {
                    allZero = false;
                    break;
                }
            }
            if (allZero) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            x[i] = r.at(i, n);
        }
        return x;
    }

    /** Roots of a polynomial, {@code c[i]} the coefficient of {@code x^i} (real). */
    public static Complex[] polynomialRoots(double[] c) {
        int n = c.length - 1;
        while (n > 0 && c[n] == 0.0) {
            n--;
        }
        if (n <= 0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        double[] p = java.util.Arrays.copyOf(c, n + 1);
        // Normalize leading coefficient to 1.
        double lead = p[n];
        for (int i = 0; i <= n; i++) {
            p[i] /= lead;
        }
        if (n == 1) {
            return new Complex[] { new Complex(-p[0], 0.0) };
        }
        if (n == 2) {
            return quadraticRoots(p[2], p[1], p[0]);
        }
        return durandKerner(p, n);
    }

    private static Complex[] quadraticRoots(double a, double b, double c) {
        double disc = b * b - 4 * a * c;
        if (disc >= 0) {
            // Stable form: the -b +/- sqrt(disc) branch cancels, so compute
            // q = -1/2 (b + sign(b) sqrt(disc)) once and use q/a and c/q.
            double s = Math.sqrt(disc);
            double q = -0.5 * (b + Math.copySign(s, b));
            double r1 = q / a;
            double r2 = (q == 0.0) ? 0.0 : c / q;
            return new Complex[] { new Complex(r1, 0.0), new Complex(r2, 0.0) };
        }
        double s = Math.sqrt(-disc);
        return new Complex[] {
                new Complex(-b / (2 * a), s / (2 * a)),
                new Complex(-b / (2 * a), -s / (2 * a)) };
    }

    private static Complex[] durandKerner(double[] p, int n) {
        Complex[] roots = new Complex[n];
        Complex seed = new Complex(0.4, 0.9);
        Complex cur = new Complex(1.0, 0.0);
        for (int i = 0; i < n; i++) {
            roots[i] = cur;
            cur = (Complex) cur.mul(seed);
        }
        for (int iter = 0; iter < 500; iter++) {
            double maxDelta = 0.0;
            for (int i = 0; i < n; i++) {
                Complex num = evalPoly(p, n, roots[i]);
                Complex den = new Complex(1.0, 0.0);
                for (int j = 0; j < n; j++) {
                    if (j != i) {
                        den = (Complex) den.mul((Complex) roots[i].sub(roots[j]));
                    }
                }
                if (den.isZero()) {
                    continue;
                }
                Complex delta = (Complex) num.div(den);
                roots[i] = (Complex) roots[i].sub(delta);
                maxDelta = Math.max(maxDelta, delta.modulus());
            }
            if (maxDelta < 1e-14) {
                break;
            }
        }
        return roots;
    }

    private static Complex evalPoly(double[] p, int n, Complex x) {
        Complex acc = new Complex(0.0, 0.0);
        for (int i = n; i >= 0; i--) {
            acc = (Complex) acc.mul(x).add(new Complex(p[i], 0.0));
        }
        return acc;
    }

    /** Vertex (turning point) of {@code a x^2 + b x + c} as {@code {x, y}}. */
    public static double[] vertex(double a, double b, double c) {
        double x = -b / (2 * a);
        return new double[] { x, a * x * x + b * x + c };
    }

    /**
     * Solves a quadratic (or degenerate linear) inequality {@code a x^2 + b x + c
     * rel 0} and returns a human-readable solution set.
     */
    public static String solveQuadraticInequality(double a, double b, double c, Relation rel) {
        boolean wantPositive = rel == Relation.GT || rel == Relation.GE;
        boolean inclusive = rel == Relation.GE || rel == Relation.LE;
        if (a == 0.0) {
            return linearInequality(b, c, rel);
        }
        double disc = b * b - 4 * a * c;
        if (disc < 0) {
            boolean holdsEverywhere = (a > 0) == wantPositive;
            return holdsEverywhere ? "all real numbers" : "no solution";
        }
        String le = inclusive ? "\u2264" : "<";
        String ge = inclusive ? "\u2265" : ">";
        if (disc == 0) {
            double r = -b / (2 * a);
            String rs = fmt(r);
            if ((a > 0) == wantPositive) {
                // Quadratics with a double root are 0 at the root only.
                return inclusive ? "all real numbers" : "x \u2260 " + rs;
            }
            return inclusive ? "x = " + rs : "no solution";
        }
        double s = Math.sqrt(disc);
        double r1 = (-b - s) / (2 * a);
        double r2 = (-b + s) / (2 * a);
        double lo = Math.min(r1, r2);
        double hi = Math.max(r1, r2);
        String los = fmt(lo);
        String his = fmt(hi);
        if ((a > 0) == wantPositive) {
            return "x " + le + " " + los + " or x " + ge + " " + his;
        }
        return los + " " + le + " x " + le + " " + his;
    }

    private static String linearInequality(double b, double c, Relation rel) {
        if (b == 0.0) {
            boolean holds = switch (rel) {
                case LT, LE -> c < 0 || (rel == Relation.LE && c == 0);
                case GT, GE -> c > 0 || (rel == Relation.GE && c == 0);
            };
            return holds ? "all real numbers" : "no solution";
        }
        double r = -c / b;
        boolean flip = b < 0;
        boolean greater = rel == Relation.GT || rel == Relation.GE;
        if (flip) {
            greater = !greater;
        }
        boolean inclusive = rel == Relation.GE || rel == Relation.LE;
        String op = greater ? (inclusive ? "\u2265" : ">") : (inclusive ? "\u2264" : "<");
        return "x " + op + " " + fmt(r);
    }

    /** Newton iteration with a bisection fallback; returns the numeric root. */
    public static double numericSolve(DoubleUnaryOperator f, double guess) {
        double x = guess;
        for (int i = 0; i < 100; i++) {
            double fx = f.applyAsDouble(x);
            if (Math.abs(fx) < 1e-13) {
                return x;
            }
            double h = 1e-6 * Math.max(1.0, Math.abs(x));
            double d = (f.applyAsDouble(x + h) - f.applyAsDouble(x - h)) / (2 * h);
            if (d == 0.0 || !Double.isFinite(d)) {
                break;
            }
            double nx = x - fx / d;
            if (!Double.isFinite(nx)) {
                break;
            }
            if (Math.abs(nx - x) < 1e-14) {
                return nx;
            }
            x = nx;
        }
        // Fallback: scan for a sign change and bisect.
        double step = 0.5;
        double prevX = -50.0;
        double prevF = f.applyAsDouble(prevX);
        for (double t = -50.0 + step; t <= 50.0; t += step) {
            double ft = f.applyAsDouble(t);
            if (prevF == 0.0) {
                return prevX;
            }
            if (Double.isFinite(ft) && prevF * ft < 0) {
                return bisect(f, prevX, t);
            }
            prevX = t;
            prevF = ft;
        }
        throw new CalcException(CalcException.Kind.VARIABLE, "Variable ERROR");
    }

    private static double bisect(DoubleUnaryOperator f, double lo, double hi) {
        double flo = f.applyAsDouble(lo);
        for (int i = 0; i < 200; i++) {
            double mid = 0.5 * (lo + hi);
            double fm = f.applyAsDouble(mid);
            if (Math.abs(fm) < 1e-14 || hi - lo < 1e-14) {
                return mid;
            }
            if (flo * fm < 0) {
                hi = mid;
            } else {
                lo = mid;
                flo = fm;
            }
        }
        return 0.5 * (lo + hi);
    }

    private static String fmt(double v) {
        if (v == Math.rint(v) && Math.abs(v) < 1e15) {
            return Long.toString((long) Math.rint(v));
        }
        return Formatter.format(v, 0, Formatter.Mode.DECIMAL);
    }
}
