package calc.engine;

import java.math.BigDecimal;
import java.math.MathContext;

/**
 * Shared number factories and helpers. Central gate for turning an invalid
 * double (NaN / non-finite) into a Math ERROR, mirroring the 991EX. Computed
 * doubles are rounded to 15 significant digits, which both matches the
 * calculator's precision and removes binary noise (sin(30) -&gt; 0.5,
 * 0.1 + 0.2 -&gt; 0.3).
 */
public final class Numbers {

    private static final MathContext DISPLAY_PRECISION = new MathContext(15);

    private Numbers() {}

    public static Decimal checked(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        return new Decimal(round(v));
    }

    private static double round(double v) {
        if (v == 0.0 || Double.isNaN(v) || Double.isInfinite(v)) {
            return v;
        }
        return new BigDecimal(v).round(DISPLAY_PRECISION).doubleValue();
    }

    public static Decimal decimal(double v) {
        return checked(v);
    }

    public static Rational integer(long v) {
        return Rational.ofLong(v);
    }

    public static Rational fraction(long n, long d) {
        return Rational.of(n, d);
    }

    public static boolean isInteger(Number n) {
        if (n instanceof Rational r) {
            return r.isInteger();
        }
        double v = n.toDecimal();
        return v == Math.rint(v);
    }

    public static long longValue(Number n) {
        return (long) n.toDecimal();
    }
}