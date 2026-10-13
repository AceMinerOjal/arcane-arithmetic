package calc.engine;

/**
 * A literal carrying the degree sign ({@code °}). Trig functions interpret it
 * directly as a degree measure whatever the active angle unit; arithmetic
 * degrades it to radians first. (Full DMS second/minute handling lands in M4.)
 */
public final class DegreeMarked implements Number {

    private final Number degrees;

    public DegreeMarked(Number degrees) {
        this.degrees = degrees;
    }

    public Number degreesValue() {
        return degrees;
    }

    public Number toRadians() {
        return new Decimal(degrees.toDecimal() * Math.PI / 180.0);
    }

    @Override public Number add(Number o) { return toRadians().add(o); }
    @Override public Number sub(Number o) { return toRadians().sub(o); }
    @Override public Number mul(Number o) { return toRadians().mul(o); }
    @Override public Number div(Number o) { return toRadians().div(o); }
    @Override public Number pow(Number o) { return toRadians().pow(o); }
    @Override public Number neg() { return new DegreeMarked(degrees.neg()); }

    @Override public double toDecimal() {
        if (degrees instanceof Complex) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        return toRadians().toDecimal();
    }
    @Override public boolean isExact() { return false; }
    @Override public boolean isZero() { return degrees.isZero(); }
    @Override public int signum() { return degrees.signum(); }

    @Override public String toDisplayString() { return degrees.toDisplayString() + "°"; }

    @Override public String toString() { return toDisplayString(); }

    @Override public boolean equals(Object o) {
        if (!(o instanceof DegreeMarked d)) {
            return false;
        }
        return degrees.toDecimal() == d.degrees.toDecimal();
    }

    @Override public int hashCode() {
        return Double.hashCode(degrees.toDecimal());
    }
}
