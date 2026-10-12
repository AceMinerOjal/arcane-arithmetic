package calc.engine;

/**
 * Shared number factories and helpers. Central gate for turning an invalid
 * double (NaN / non-finite) into a Math ERROR, mirroring the 991EX.
 */
public final class Numbers {

    private Numbers() {}

    public static Decimal checked(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        return new Decimal(v);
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