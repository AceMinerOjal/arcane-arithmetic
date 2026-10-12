package calc.engine;

/**
 * Floating-point number. The default carrier for non-exact results.
 * Never holds NaN or non-finite values: creators route through
 * {@link Numbers#checked(double)} which raises a Math ERROR.
 */
public final class Decimal implements Number {

    public static final Decimal ZERO = new Decimal(0.0);
    public static final Decimal ONE = new Decimal(1.0);

    private final double value;

    public Decimal(double value) {
        this.value = value;
    }

    public double value() {
        return value;
    }

    @Override public Number add(Number o) {
        return o instanceof Complex ? Complex.of(this).add(o) : Numbers.checked(value + o.toDecimal());
    }
    @Override public Number sub(Number o) {
        return o instanceof Complex ? Complex.of(this).sub(o) : Numbers.checked(value - o.toDecimal());
    }
    @Override public Number mul(Number o) {
        return o instanceof Complex ? Complex.of(this).mul(o) : Numbers.checked(value * o.toDecimal());
    }
    @Override public Number div(Number o) {
        return o instanceof Complex ? Complex.of(this).div(o) : Numbers.checked(value / o.toDecimal());
    }
    @Override public Number pow(Number o) {
        return o instanceof Complex ? Complex.of(this).pow(o) : Numbers.checked(Math.pow(value, o.toDecimal()));
    }
    @Override public Number neg() { return Numbers.checked(-value); }

    @Override public double toDecimal() { return value; }
    @Override public boolean isExact() { return false; }
    @Override public boolean isZero() { return value == 0.0; }
    @Override public int signum() { return (int) Math.signum(value); }

    @Override
    public String toDisplayString() {
        if (value == Math.floor(value) && Math.abs(value) < 1e15) {
            return Long.toString((long) value);
        }
        return Double.toString(value);
    }

    @Override public boolean equals(Object o) {
        return o instanceof Decimal d && Double.compare(value, d.value) == 0;
    }

    @Override public int hashCode() { return Double.hashCode(value); }

    @Override public String toString() { return Double.toString(value); }
}