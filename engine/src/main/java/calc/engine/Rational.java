package calc.engine;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;

/**
 * Exact fraction with a normalized BigInteger numerator/denominator
 * (sign folded onto the numerator, reduced to lowest terms). Exact path uses
 * BigInteger arithmetic; transcendental ops route through {@link #toDecimal()}.
 */
public final class Rational implements Number {

    private static final BigInteger ZERO = BigInteger.ZERO;
    private static final BigInteger ONE = BigInteger.ONE;
    private static final BigInteger MAX_EXP = BigInteger.valueOf(1_000_000);

    private final BigInteger num;
    private final BigInteger den;

    public Rational(BigInteger num, BigInteger den) {
        if (den.signum() == 0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        BigInteger g = num.gcd(den);
        boolean flip = den.signum() < 0;
        this.num = flip ? num.negate().divide(g) : num.divide(g);
        this.den = flip ? den.negate().divide(g) : den.divide(g);
    }

    public static Rational of(long num, long den) {
        return new Rational(BigInteger.valueOf(num), BigInteger.valueOf(den));
    }

    public static Rational ofLong(long num) {
        return new Rational(BigInteger.valueOf(num), ONE);
    }

    /** Exact faction from a decimal double; {@code 0.5 -> 1/2}. */
    public static Rational of(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        BigDecimal bd = new BigDecimal(Double.toString(v)).stripTrailingZeros();
        int s = bd.scale();
        BigInteger n = bd.unscaledValue();
        BigInteger d = ONE;
        if (s > 0) {
            d = BigInteger.TEN.pow(s);
        } else if (s < 0) {
            n = n.multiply(BigInteger.TEN.pow(-s));
        }
        return new Rational(n, d);
    }

    /** Views a real {@link Number} as an exact fraction (Complex not allowed). */
    public static Rational of(Number v) {
        return v instanceof Rational r ? r : of(v.toDecimal());
    }

    /** True when the fraction has a denominator of 1 and fits a {@code long}. */
    public boolean isLong() {
        return isInteger() && num.bitLength() < 63;
    }

    public long longValue() {
        return num.longValueExact();
    }

    public static Rational parse(String text) {
        int slash = text.indexOf('/');
        if (slash < 0) {
            return new Rational(new BigInteger(text), ONE);
        }
        return new Rational(new BigInteger(text.substring(0, slash)), new BigInteger(text.substring(slash + 1)));
    }

    public BigInteger numerator() { return num; }
    public BigInteger denominator() { return den; }
    public boolean isInteger() { return den.equals(ONE); }

    private static Rational r(BigInteger n, BigInteger d) {
        return new Rational(n, d);
    }

    @Override public Number add(Number o) {
        if (o instanceof Complex) {
            return Complex.of(this).add(o);
        }
        if (o instanceof Rational s) {
            return r(num.multiply(s.den).add(s.num.multiply(den)), den.multiply(s.den));
        }
        return Numbers.checked(toDecimal() + o.toDecimal());
    }

    @Override public Number sub(Number o) {
        if (o instanceof Complex) {
            return Complex.of(this).sub(o);
        }
        if (o instanceof Rational s) {
            return r(num.multiply(s.den).subtract(s.num.multiply(den)), den.multiply(s.den));
        }
        return Numbers.checked(toDecimal() - o.toDecimal());
    }

    @Override public Number mul(Number o) {
        if (o instanceof Complex) {
            return Complex.of(this).mul(o);
        }
        if (o instanceof Rational s) {
            return r(num.multiply(s.num), den.multiply(s.den));
        }
        return Numbers.checked(toDecimal() * o.toDecimal());
    }

    @Override public Number div(Number o) {
        if (o instanceof Complex) {
            return Complex.of(this).div(o);
        }
        if (o instanceof Rational s) {
            if (s.isZero()) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            return r(num.multiply(s.den), den.multiply(s.num));
        }
        double d = o.toDecimal();
        if (d == 0.0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        return Numbers.checked(toDecimal() / d);
    }

    @Override public Number pow(Number o) {
        if (o instanceof Complex) {
            return Complex.of(this).pow(o);
        }
        if (o instanceof Rational ex && ex.isInteger() && ex.num.abs().compareTo(MAX_EXP) <= 0) {
            // |exponent| <= MAX_EXP (1e6), so the cast to int below is safe.
            int e = (int) ex.num.longValueExact();
            return e >= 0
                    ? r(num.pow(e), den.pow(e))
                    : r(den.pow(-e), num.pow(-e));
        }
        return Numbers.checked(Math.pow(toDecimal(), o.toDecimal()));
    }

    @Override public Number neg() { return r(num.negate(), den); }

    @Override public double toDecimal() {
        return new BigDecimal(num).divide(new BigDecimal(den), MathContext.DECIMAL64).doubleValue();
    }

    @Override public boolean isExact() { return true; }
    @Override public boolean isZero() { return num.signum() == 0; }
    @Override public int signum() { return num.signum(); }

    @Override
    public String toDisplayString() {
        return isInteger() ? num.toString() : num + "/" + den;
    }

    @Override public boolean equals(Object o) {
        return o instanceof Rational r && num.equals(r.num) && den.equals(r.den);
    }

    @Override public int hashCode() { return num.hashCode() * 31 + den.hashCode(); }

    @Override public String toString() { return toDisplayString(); }
}