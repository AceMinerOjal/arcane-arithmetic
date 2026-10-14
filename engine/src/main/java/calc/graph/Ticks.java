package calc.graph;

import java.util.Locale;

/**
 * Axis tick spacing and label formatting (guide section 7). GeoGebra lets an
 * axis count in plain numbers, in multiples of {@code \u03c0} (radians) or in
 * degrees; this class picks a "nice" step and renders the matching label.
 * Kept free of drawing so the whole thing is unit-testable.
 */
public final class Ticks {

    /** How an axis counts. */
    public enum Unit {
        /** Plain decimal numbers (the default). */
        NUMBER,
        /** Multiples of {@code \u03c0}: 0, \u03c0/2, \u03c0, 3\u03c0/2 \u2026 */
        PI,
        /** Degrees with a trailing {@code \u00b0}. */
        DEGREES
    }

    private Ticks() {
    }

    /** Rounds {@code unit} forward through the cycle, for a repeated UI toggle. */
    public static Unit next(Unit u) {
        return switch (u) {
            case NUMBER -> Unit.PI;
            case PI -> Unit.DEGREES;
            case DEGREES -> Unit.NUMBER;
        };
    }

    /** A 1/2/5\u00d710^n step that splits {@code range} into about {@code divisions} parts. */
    public static double niceStep(double range, int divisions) {
        if (range <= 0 || divisions <= 0) {
            return 1;
        }
        double raw = range / divisions;
        double mag = Math.pow(10, Math.floor(Math.log10(raw)));
        double f = raw / mag;
        double m = f < 1.5 ? 1 : f < 3 ? 2 : f < 7 ? 5 : 10;
        return m * mag;
    }

    /** Decimal label for {@code v} on an axis with the given {@code step}. */
    public static String format(double v, double step) {
        if (Math.abs(v) < 1e-9) {
            return "0";
        }
        if (step >= 1) {
            return String.valueOf(Math.round(v));
        }
        int decimals = Math.max(0, (int) Math.ceil(-Math.log10(step)));
        return String.format(Locale.US, "%." + decimals + "f", v);
    }

    /** A step that is a small multiple of {@code \u03c0}, for a {@code \u03c0}-unit axis. */
    public static double piStep(double range, int divisions) {
        if (range <= 0 || divisions <= 0) {
            return Math.PI;
        }
        double raw = range / divisions / Math.PI;
        double[] candidates = {1.0 / 6, 1.0 / 4, 1.0 / 3, 1.0 / 2, 1, 2, 4, 8};
        for (double c : candidates) {
            if (c >= raw * 0.999) {
                return c * Math.PI;
            }
        }
        double mag = Math.pow(10, Math.floor(Math.log10(raw)));
        return mag * Math.PI;
    }

    /** Label such as {@code 0}, {@code \u03c0/2}, {@code -\u03c0}, {@code 3\u03c0/2} for a {@code \u03c0} axis. */
    public static String formatPi(double v) {
        long den = 12;
        long num = Math.round(v / Math.PI * den);
        long g = gcd(Math.abs(num), den);
        num /= g;
        den /= g;
        if (num == 0) {
            return "0";
        }
        if (den == 1) {
            if (num == 1) {
                return "\u03c0";
            }
            if (num == -1) {
                return "-\u03c0";
            }
            return num + "\u03c0";
        }
        String sign = num < 0 ? "-" : "";
        long a = Math.abs(num);
        String n = a == 1 ? "\u03c0" : a + "\u03c0";
        return sign + n + "/" + den;
    }

    /** Degree label for {@code v}, e.g. {@code 90\u00b0}. */
    public static String formatDegrees(double v) {
        if (Math.abs(v) < 1e-9) {
            return "0";
        }
        return Math.round(v) + "\u00b0";
    }

    /** Formats a coordinate according to {@code unit}; {NUMBER} uses {@code step}. */
    public static String label(double v, double step, Unit unit) {
        return switch (unit) {
            case PI -> formatPi(v);
            case DEGREES -> formatDegrees(v);
            default -> format(v, step);
        };
    }

    private static long gcd(long a, long b) {
        while (b != 0) {
            long t = a % b;
            a = b;
            b = t;
        }
        return a == 0 ? 1 : a;
    }
}
