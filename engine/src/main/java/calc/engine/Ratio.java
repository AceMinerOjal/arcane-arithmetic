package calc.engine;

import java.math.BigInteger;

/**
 * RATIO mode (guide 5.11): solves a proportion {@code a:b = c:d} when exactly one
 * of the four terms is unknown, and reduces ratios to lowest terms.
 */
public final class Ratio {

    private Ratio() {}

    /** Reduces {@code a:b} to lowest terms, e.g. {@code 6:4 -> 3:2}. */
    public static String simplify(long a, long b) {
        if (b == 0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        BigInteger na = BigInteger.valueOf(a);
        BigInteger nb = BigInteger.valueOf(b);
        BigInteger g = na.gcd(nb);
        if (g.signum() == 0) {
            g = BigInteger.ONE;
        }
        return na.divide(g) + ":" + nb.divide(g);
    }

    /**
     * Solves for the {@code missing}-th term (0-based: a,b,c,d) of
     * {@code a:b = c:d}; the corresponding argument is ignored.
     */
    public static String solve(double a, double b, double c, double d, int missing) {
        Rational x = switch (missing) {
            case 0 -> (Rational) Rational.of(b).mul(Rational.of(c)).div(Rational.of(d));
            case 1 -> (Rational) Rational.of(a).mul(Rational.of(d)).div(Rational.of(c));
            case 2 -> (Rational) Rational.of(a).mul(Rational.of(d)).div(Rational.of(b));
            case 3 -> (Rational) Rational.of(b).mul(Rational.of(c)).div(Rational.of(a));
            default -> throw new CalcException(CalcException.Kind.ARGUMENT, "Argument ERROR");
        };
        return x.toDisplayString();
    }
}
