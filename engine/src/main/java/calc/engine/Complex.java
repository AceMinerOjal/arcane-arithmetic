package calc.engine;

/**
 * Complex number (guide 5.2 / value hierarchy). Stored as a pair of doubles.
 * Participates in the {@link Number} hierarchy so COMPLEX mode can evaluate
 * ordinary expressions with the imaginary unit bound to {@code i}.
 */
public final class Complex implements Number {

    private static final double EPS = 1e-12;

    private final double re;
    private final double im;

    public Complex(double re, double im) {
        this.re = checked(re);
        this.im = checked(im);
    }

    public static final Complex I = new Complex(0.0, 1.0);

    /** Promotes a real {@link Number} to a complex with zero imaginary part. */
    public static Complex of(Number n) {
        if (n instanceof Complex c) {
            return c;
        }
        return new Complex(n.toDecimal(), 0.0);
    }

    public static Complex fromPolar(double r, double theta) {
        return new Complex(r * Math.cos(theta), r * Math.sin(theta));
    }

    private static double checked(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        return v;
    }

    public double re() { return re; }
    public double im() { return im; }
    public boolean isReal() { return im == 0.0; }
    public Complex conjugate() { return new Complex(re, -im); }
    public double modulus() { return Math.hypot(re, im); }
    public double argument() { return Math.atan2(im, re); }

    /** A real value's magnitude as a {@link Number}, keeps exactness. */
    public Number realPart() { return Numbers.checked(re); }
    public Number imaginaryPart() { return Numbers.checked(im); }

    private static boolean isInt(double v) { return Math.abs(v - Math.rint(v)) < EPS; }

    private Complex cadd(Complex o) { return new Complex(re + o.re, im + o.im); }
    private Complex csub(Complex o) { return new Complex(re - o.re, im - o.im); }
    private Complex cmul(Complex o) {
        return new Complex(re * o.re - im * o.im, re * o.im + im * o.re);
    }
    private Complex cdiv(Complex o) {
        double d = o.re * o.re + o.im * o.im;
        if (d == 0.0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        return new Complex((re * o.re + im * o.im) / d, (im * o.re - re * o.im) / d);
    }

    private Complex cpow(Complex o) {
        if (o.isReal() && isInt(o.re) && Math.abs(o.re) <= 64) {
            int n = (int) Math.rint(o.re);
            if (n == 0) {
                return new Complex(1.0, 0.0);
            }
            Complex base = n < 0 ? new Complex(1.0, 0.0).cdiv(this) : this;
            int m = Math.abs(n);
            Complex acc = new Complex(1.0, 0.0);
            for (int k = 0; k < m; k++) {
                acc = acc.cmul(base);
            }
            return acc;
        }
        // a^b = exp(b * ln a)
        Complex ln = clog();
        return o.cmul(ln).cexp();
    }

    public Complex cexp() {
        double ex = Math.exp(re);
        return new Complex(ex * Math.cos(im), ex * Math.sin(im));
    }

    public Complex clog() {
        if (re == 0.0 && im == 0.0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        return new Complex(Math.log(modulus()), argument());
    }

    public Complex csqrt() {
        double r = modulus();
        double theta = argument() / 2.0;
        return new Complex(Math.sqrt(r) * Math.cos(theta), Math.sqrt(r) * Math.sin(theta));
    }

    @Override public Number add(Number o) { return cadd(of(o)); }
    @Override public Number sub(Number o) { return csub(of(o)); }
    @Override public Number mul(Number o) { return cmul(of(o)); }
    @Override public Number div(Number o) { return cdiv(of(o)); }
    @Override public Number pow(Number o) { return cpow(of(o)); }
    @Override public Number neg() { return new Complex(-re, -im); }

    @Override public double toDecimal() {
        if (im != 0.0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        return re;
    }

    @Override public boolean isExact() { return false; }
    @Override public boolean isZero() { return re == 0.0 && im == 0.0; }
    @Override public int signum() { return (int) Math.signum(re); } // Note: signum returns real part sign; see semantics in spec

    static String fmt(double v) {
        if (isInt(v) && Math.abs(v) < 1e15) {
            return Long.toString((long) Math.rint(v));
        }
        return Double.toString(v);
    }

    @Override
    public String toDisplayString() {
        if (im == 0.0) {
            return fmt(re);
        }
        if (re == 0.0) {
            if (im == 1.0) return "i";
            if (im == -1.0) return "-i";
            return fmt(im) + "i";
        }
        String sign = im < 0 ? "-" : "+";
        double a = Math.abs(im);
        String mag = a == 1.0 ? "" : fmt(a);
        return fmt(re) + sign + mag + "i";
    }

    @Override public String toString() { return toDisplayString(); }

    @Override public boolean equals(Object o) {
        return o instanceof Complex c && Double.compare(re, c.re) == 0 && Double.compare(im, c.im) == 0;
    }

    @Override public int hashCode() { return Double.hashCode(re) * 31 + Double.hashCode(im); }
}
