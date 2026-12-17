package calc.engine;

import calc.engine.ast.Node;
import calc.engine.ast.Var;

import java.util.List;

/**
 * Lazy special forms used by COMPUTE/SOLVE (guide section 2.4):
 * <pre>
 *   sum(expr, var, from, to)       Σ   (index loop, bound var substituted)
 *   prod(expr, var, from, to)      Π   (index loop, bound var substituted)
 *   integral(expr, var, a, b)      ∫   (adaptive Gauss-Legendre)
 *   deriv(expr, var, at)           d/dx (central difference + Richardson)
 *   solve(expr, var, guess)        expr = 0 via Newton with bisection fallback
 * </pre>
 * The bound variable is saved and restored so live previews have no side effects.
 */
public final class SpecialForms {

    /** Upper bound on sum/prod terms so a runaway range can never hang the app. */
    private static final long MAX_ITERATIONS = 10_000_000L;

    /** Function-evaluation budget for one adaptive integral. */
    private static final int MAX_INTEGRAL_EVALS = 200_000;

    private SpecialForms() {}

    @FunctionalInterface
    private interface Fn {
        double at(double x);
    }

    public static Number eval(String name, List<Node> args, Environment env) {
        return switch (name.toLowerCase(java.util.Locale.ROOT)) {
            case "sum" -> iterate(args, env, true);
            case "prod" -> iterate(args, env, false);
            case "integral" -> integral(args, env);
            case "deriv" -> derivative(args, env);
            case "solve" -> solve(args, env);
            default -> throw new CalcException(CalcException.Kind.SYNTAX, "Syntax ERROR");
        };
    }

    private static Number iterate(List<Node> args, Environment env, boolean sum) {
        if (args.size() != 4) {
            throw new CalcException(CalcException.Kind.ARGUMENT, "Argument ERROR");
        }
        String var = varName(args.get(1));
        long from = intValue(args.get(2).eval(env));
        long to = intValue(args.get(3).eval(env));
        if (to < from) {
            return sum ? Rational.ofLong(0) : Rational.ofLong(1);
        }
        if (to - from >= MAX_ITERATIONS) {
            throw new CalcException(CalcException.Kind.TIMEOUT, "Time Out");
        }
        Number acc = sum ? Rational.ofLong(0) : Rational.ofLong(1);
        Number saved = env.peek(var);
        try {
            for (long k = from; k <= to; k++) {
                env.set(var, Rational.ofLong(k));
                Number term = args.get(0).eval(env);
                acc = sum ? acc.add(term) : acc.mul(term);
            }
        } finally {
            restore(env, var, saved);
        }
        return acc;
    }

    private static Number integral(List<Node> args, Environment env) {
        if (args.size() != 4) {
            throw new CalcException(CalcException.Kind.ARGUMENT, "Argument ERROR");
        }
        String var = varName(args.get(1));
        double a = args.get(2).eval(env).toDecimal();
        double b = args.get(3).eval(env).toDecimal();
        Fn raw = binder(env, var, args.get(0));
        int[] evals = {0};
        Fn f = x -> {
            if (++evals[0] > MAX_INTEGRAL_EVALS) {
                throw new CalcException(CalcException.Kind.TIMEOUT, "Time Out");
            }
            return raw.at(x);
        };
        double result = integrate(f, a, b);
        if (Double.isNaN(result) || Double.isInfinite(result)) {
            throw new CalcException(CalcException.Kind.TIMEOUT, "Time Out");
        }
        return Numbers.checked(result);
    }

    private static Number derivative(List<Node> args, Environment env) {
        if (args.size() != 2 && args.size() != 3) {
            throw new CalcException(CalcException.Kind.ARGUMENT, "Argument ERROR");
        }
        String var = varName(args.get(1));
        Fn f = binder(env, var, args.get(0));

        // A derivative with only expr,var is a display/symbolic form and has
        // no unique numerical result. A 3-arg derivative evaluates at point.
        if (args.size() == 2) {
            throw new CalcException(CalcException.Kind.ARGUMENT,
                    "Argument ERROR: derivative needs a point");
        }

        double x = args.get(2).eval(env).toDecimal();
        double h = Math.max(1e-7 * (1.0 + Math.abs(x)), 1e-7);
        double d1 = (f.at(x + h) - f.at(x - h)) / (2 * h);
        double h2 = h / 2;
        double d2 = (f.at(x + h2) - f.at(x - h2)) / (2 * h2);
        double richardson = (4 * d2 - d1) / 3.0;
        if (!Double.isFinite(richardson)) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        java.math.BigDecimal clean = new java.math.BigDecimal(Double.toString(richardson))
                .round(new java.math.MathContext(10));
        return Numbers.checked(clean.doubleValue());
    }

    private static Number solve(List<Node> args, Environment env) {
        if (args.size() != 3) {
            throw new CalcException(CalcException.Kind.ARGUMENT, "Argument ERROR");
        }
        String var = varName(args.get(1));
        double guess = args.get(2).eval(env).toDecimal();
        Fn f = binder(env, var, args.get(0));
        double x = newton(f, guess);
        if (Double.isNaN(x)) {
            x = bisect(f, -1e6, 1e6);
        }
        if (Double.isNaN(x)) {
            throw new CalcException(CalcException.Kind.TIMEOUT, "Time Out");
        }
        return Numbers.checked(x);
    }

    private static double newton(Fn f, double x) {
        double h = 1e-7;
        for (int i = 0; i < 100; i++) {
            double fx = f.at(x);
            if (Math.abs(fx) < 1e-12) {
                return x;
            }
            double dfx = (f.at(x + h) - f.at(x - h)) / (2 * h);
            if (dfx == 0.0 || Double.isNaN(dfx)) {
                break;
            }
            double next = x - fx / dfx;
            if (Double.isNaN(next) || Double.isInfinite(next)) {
                break;
            }
            if (Math.abs(next - x) < 1e-14 * (1 + Math.abs(x))) {
                return next;
            }
            x = next;
        }
        return Math.abs(f.at(x)) < 1e-9 ? x : Double.NaN;
    }

    private static double bisect(Fn f, double lo, double hi) {
        if (brackets(f, lo, hi)) {
            return bisectBetween(f, lo, hi);
        }
        // Newton failed to converge; widen the search outward in increasing
        // radius until a sign change brackets a root. Bounded so it always ends.
        final int samples = 4000;
        for (double r : new double[] {10.0, 1e3, 1e6}) {
            double prevX = -r;
            double prevF = f.at(prevX);
            for (int i = 1; i <= samples; i++) {
                double x = -r + 2 * r * i / samples;
                double fx = f.at(x);
                if (!Double.isNaN(prevF) && !Double.isNaN(fx)) {
                    if (prevF == 0.0) {
                        return prevX;
                    }
                    if (prevF * fx < 0) {
                        return bisectBetween(f, prevX, x);
                    }
                }
                prevX = x;
                prevF = fx;
            }
        }
        return Double.NaN;
    }

    /** True when {@code [lo, hi]} contains a sign change (or an exact endpoint root). */
    private static boolean brackets(Fn f, double lo, double hi) {
        double flo = f.at(lo);
        double fhi = f.at(hi);
        return !Double.isNaN(flo) && !Double.isNaN(fhi)
                && (flo == 0.0 || fhi == 0.0 || flo * fhi < 0);
    }

    private static double bisectBetween(Fn f, double lo, double hi) {
        double flo = f.at(lo);
        double fhi = f.at(hi);
        if (flo == 0.0) {
            return lo;
        }
        if (fhi == 0.0) {
            return hi;
        }
        for (int i = 0; i < 200; i++) {
            double mid = (lo + hi) / 2;
            if (mid == lo || mid == hi) {
                return mid; // exhausted double precision
            }
            double fm = f.at(mid);
            if (fm == 0.0 || Math.abs(hi - lo) < 1e-15 * (1 + Math.abs(mid))) {
                return mid;
            }
            if (flo * fm < 0) {
                hi = mid;
                fhi = fm;
            } else {
                lo = mid;
                flo = fm;
            }
        }
        return (lo + hi) / 2;
    }

    // ---------------------------------------------------------- quadrature

    /** Accepted when the 3-point and 5-point Gauss rules agree to this much. */
    private static final double INTEGRAL_EPS = 1e-10;

    /** Recursion head-room for the adaptive bisection, matching MAX_ITER. */
    private static final int INTEGRAL_MAX_DEPTH = 20;

    /** 3-point Gauss-Legendre nodes on [-1, 1] (the ± pair) and weights. */
    private static final double G3_X = Math.sqrt(3.0 / 5.0);
    private static final double G3_W = 5.0 / 9.0;
    private static final double G3_W0 = 8.0 / 9.0;

    /** 5-point Gauss-Legendre nodes on [-1, 1] (the two ± pairs) and weights. */
    private static final double G5_X1 = Math.sqrt(5.0 - 2.0 * Math.sqrt(10.0 / 7.0)) / 3.0;
    private static final double G5_X2 = Math.sqrt(5.0 + 2.0 * Math.sqrt(10.0 / 7.0)) / 3.0;
    private static final double G5_W1 = (322.0 + 13.0 * Math.sqrt(70.0)) / 900.0;
    private static final double G5_W2 = (322.0 - 13.0 * Math.sqrt(70.0)) / 900.0;
    private static final double G5_W0 = 128.0 / 225.0;

    /**
     * Definite integral by GeoGebra's adaptive Gauss-Legendre strategy
     * ({@code AlgoIntegralDefinite.doAdaptiveGaussQuad}): compare a 3-point and
     * a 5-point Gauss rule and accept their agreement, else bisect at the
     * midpoint and recurse. Reversed bounds give the negated integral.
     */
    private static double integrate(Fn f, double a, double b) {
        if (a == b) {
            return 0.0;
        }
        double sign = a < b ? 1.0 : -1.0;
        double lo = Math.min(a, b);
        double hi = Math.max(a, b);
        return sign * gaussAdaptive(f, lo, hi, INTEGRAL_MAX_DEPTH);
    }

    private static double gaussAdaptive(Fn f, double a, double b, int depth) {
        double first = gauss(f, a, b, 3);
        double second = gauss(f, a, b, 5);
        if (depth <= 0 || agree(first, second)) {
            return second;
        }
        double mid = (a + b) / 2;
        return gaussAdaptive(f, a, mid, depth - 1) + gaussAdaptive(f, mid, b, depth - 1);
    }

    /** {@code |x - y| <= eps * max(1, |x|, |y|)}, mirroring STANDARD_PRECISION. */
    private static boolean agree(double x, double y) {
        double scale = Math.max(1.0, Math.max(Math.abs(x), Math.abs(y)));
        return Math.abs(x - y) <= INTEGRAL_EPS * scale;
    }

    /** One Gauss-Legendre rule of the given order (3 or 5) over [a, b]. */
    private static double gauss(Fn f, double a, double b, int order) {
        double half = (b - a) / 2;
        double mid = (a + b) / 2;
        if (order == 3) {
            return half * (G3_W0 * f.at(mid)
                    + G3_W * (f.at(mid - half * G3_X) + f.at(mid + half * G3_X)));
        }
        return half * (G5_W0 * f.at(mid)
                + G5_W1 * (f.at(mid - half * G5_X1) + f.at(mid + half * G5_X1))
                + G5_W2 * (f.at(mid - half * G5_X2) + f.at(mid + half * G5_X2)));
    }

    private static Fn binder(Environment env, String var, Node expr) {
        return x -> {
            Number saved = env.peek(var);
            try {
                env.set(var, new Decimal(x));
                return expr.eval(env).toDecimal();
            } finally {
                restore(env, var, saved);
            }
        };
    }

    private static void restore(Environment env, String var, Number saved) {
        if (saved == null) {
            env.clearVariable(var);
        } else {
            env.set(var, saved);
        }
    }

    private static String varName(Node n) {
        if (n instanceof Var v) {
            return v.name();
        }
        throw new CalcException(CalcException.Kind.ARGUMENT, "Argument ERROR");
    }

    private static long intValue(Number n) {
        if (n instanceof Rational r && r.isInteger() && r.numerator().bitLength() <= 62) {
            return r.numerator().longValueExact();
        }
        double d = n.toDecimal();
        if (d != Math.floor(d) || Math.abs(d) > 1e15) {
            throw new CalcException(CalcException.Kind.ARGUMENT, "Argument ERROR");
        }
        return (long) d;
    }
}
