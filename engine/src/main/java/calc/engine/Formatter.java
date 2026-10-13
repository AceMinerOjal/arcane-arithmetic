package calc.engine;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;

/**
 * Turns a {@link Number} into a display string (guide section on display / S&lt;=&gt;D).
 * Two representation modes for the same value:
 * <ul>
 *   <li>{@link Mode#EXACT} keeps fractions (e.g. {@code 7/2}, {@code 3/4}) — the setting
 *       the calculator starts with; integers stay integers.</li>
 *   <li>{@link Mode#DECIMAL} shows the value as a decimal (e.g. {@code 3.5}).</li>
 * </ul>
 * A decimal digit limit (0–9 from settings) rounds the fractional part (half-up).
 * Values that are very large or very small are printed in {@code a×10^b} form.
 */
public final class Formatter {

    public enum Mode { EXACT, DECIMAL }

    private Formatter() {
    }

    /** Renders {@code n} for display. {@code digits} = fractional digits (0 = no rounding). */
    public static String format(Number n, int digits, Mode mode) {
        if (n instanceof Complex c) {
            return formatComplex(c, digits);
        }
        if (n instanceof Rational r) {
            if (r.isInteger()) {
                return r.numerator().toString();
            }
            if (mode == Mode.EXACT) {
                return r.numerator() + "/" + r.denominator();
            }
        }
        return decimal(n.toDecimal(), digits);
    }

    /** Renders a plain double with the same digit/rounding rules. */
    public static String format(double d, int digits, Mode mode) {
        return decimal(d, digits);
    }

    /** Renders a complex value as {@code a+bi} / {@code a-bi} / {@code bi}. */
    public static String formatComplex(Complex c, int digits) {
        double re = c.re();
        double im = c.im();
        if (im == 0.0) {
            return decimal(re, digits);
        }
        if (re == 0.0) {
            if (im == 1.0) return "i";
            if (im == -1.0) return "-i";
            return decimal(im, digits) + "i";
        }
        String sign = im < 0 ? "-" : "+";
        double a = Math.abs(im);
        String mag = a == 1.0 ? "" : decimal(a, digits);
        return decimal(re, digits) + sign + mag + "i";
    }

    private static String decimal(double d, int digits) {
        if (d == 0.0) {
            return "0";
        }
        double magnitude = Math.abs(d);
        // Use our scientific form outside [1e-5, 1e7); Java's Double.toString would
        // otherwise emit its own E-notation for very small or large magnitudes.
        if (magnitude >= 1e7 || magnitude < 1e-5) {
            return scientific(d);
        }
        if (digits > 0) {
            String s = Double.toString(d);
            // If Double.toString produced E notation, use scientific
            if (s.contains("E") || s.contains("e")) {
                return scientific(d);
            }
            BigDecimal bd = new BigDecimal(s);
            if (bd.scale() > digits) {
                bd = bd.setScale(digits, RoundingMode.HALF_UP).stripTrailingZeros();
                return bd.toPlainString();
            }
        }
        String result = Double.toString(d);
        if (result.contains("E") || result.contains("e")) {
            return scientific(d);
        }
        return result.replaceFirst("\\.0$", "");
    }

    private static String scientific(double d) {
        double abs = Math.abs(d);
        int e = (int) Math.floor(Math.log10(abs));
        double mantissa = d / Math.pow(10, e);
        String m = Double.toString(mantissa);
        if (m.endsWith(".0")) {
            m = m.substring(0, m.length() - 2);
        }
        return m + "×10^" + e;
    }
}