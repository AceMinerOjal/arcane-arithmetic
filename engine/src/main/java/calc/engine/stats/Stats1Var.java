package calc.engine.stats;

import calc.engine.CalcException;

/**
 * One-variable statistics (guide section 5.3). Frequencies are optional; when
 * omitted every value counts once. Quartiles use the 991EX rule: the median of
 * the lower/upper half of the expanded (frequency-weighted) data, excluding the
 * median itself when the count is odd.
 */
public final class Stats1Var {

    private Stats1Var() {}

    public record Result(
            double n,
            double sumX,
            double sumX2,
            double mean,
            double popVar,
            double popSd,
            double sampleVar,
            double sampleSd,
            double min,
            double q1,
            double median,
            double q3,
            double max,
            double mode) {}

    public static Result compute(double[] x, double[] freq) {
        if (x == null || x.length == 0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        double[] f = weights(x, freq);
        double n = 0;
        double sx = 0;
        double sxx = 0;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < x.length; i++) {
            double w = f[i];
            if (w < 0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            n += w;
            sx += w * x[i];
            sxx += w * x[i] * x[i];
            if (w > 0) {
                min = Math.min(min, x[i]);
                max = Math.max(max, x[i]);
            }
        }
        if (n <= 0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        double mean = sx / n;
        double ss = sxx - n * mean * mean;
        if (ss < 0) {
            ss = 0;
        }
        double popVar = ss / n;
        double sampleVar = n > 1 ? ss / (n - 1) : Double.NaN;

        double[][] sorted = sortedWithWeights(x, f);
        double[] xs = sorted[0];
        double[] ws = sorted[1];
        double q1 = quartile(xs, ws, 1);
        double med = quartile(xs, ws, 2);
        double q3 = quartile(xs, ws, 3);
        double mode = mode(xs, ws);

        return new Result(n, sx, sxx, mean, popVar, Math.sqrt(popVar),
                sampleVar, Double.isNaN(sampleVar) ? Double.NaN : Math.sqrt(sampleVar),
                min, q1, med, q3, max, mode);
    }

    private static double[] weights(double[] x, double[] freq) {
        if (freq == null) {
            double[] f = new double[x.length];
            java.util.Arrays.fill(f, 1.0);
            return f;
        }
        if (freq.length != x.length) {
            throw new CalcException(CalcException.Kind.DIMENSION, "Dimension ERROR");
        }
        return freq.clone();
    }

    private static double[][] sortedWithWeights(double[] x, double[] f) {
        Integer[] idx = new Integer[x.length];
        for (int i = 0; i < idx.length; i++) {
            idx[i] = i;
        }
        java.util.Arrays.sort(idx, (a, b) -> Double.compare(x[a], x[b]));
        double[] xs = new double[x.length];
        double[] ws = new double[x.length];
        for (int i = 0; i < idx.length; i++) {
            xs[i] = x[idx[i]];
            ws[i] = f[idx[i]];
        }
        return new double[][] {xs, ws};
    }

    private static double valueAt(double[] xs, double[] cum, int k) {
        for (int i = 0; i < xs.length; i++) {
            if (k < cum[i]) {
                return xs[i];
            }
        }
        return xs[xs.length - 1];
    }

    private static double medianAt(double[] xs, double[] cum, int offset, int len) {
        if (len % 2 == 1) {
            return valueAt(xs, cum, offset + (len - 1) / 2);
        }
        return (valueAt(xs, cum, offset + len / 2 - 1) + valueAt(xs, cum, offset + len / 2)) / 2.0;
    }

    private static double quartile(double[] xs, double[] ws, int which) {
        double[] cum = new double[xs.length];
        double acc = 0;
        for (int i = 0; i < xs.length; i++) {
            acc += ws[i];
            cum[i] = acc;
        }
        int total = (int) Math.round(acc);
        if (total <= 0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        if (which == 2) {
            return medianAt(xs, cum, 0, total);
        }
        if (total == 1) {
            return valueAt(xs, cum, 0);
        }
        int half = total / 2;
        return which == 1 ? medianAt(xs, cum, 0, half) : medianAt(xs, cum, total - half, half);
    }

    private static double mode(double[] xs, double[] ws) {
        double bestX = Double.NaN;
        double best = 0;
        boolean tie = false;
        for (int i = 0; i < xs.length; i++) {
            double w = 0;
            for (int j = 0; j < xs.length; j++) {
                if (xs[j] == xs[i]) {
                    w += ws[j];
                }
            }
            if (w > best) {
                best = w;
                bestX = xs[i];
                tie = false;
            } else if (w == best && xs[i] != bestX) {
                tie = true;
            }
        }
        return tie ? Double.NaN : bestX;
    }
}
