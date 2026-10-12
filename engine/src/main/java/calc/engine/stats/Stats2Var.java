package calc.engine.stats;

import calc.engine.CalcException;

/**
 * Two-variable statistics (guide section 5.3): paired summations, covariance and
 * (Pearson) correlation coefficient. Frequencies are optional.
 */
public final class Stats2Var {

    private Stats2Var() {}

    public record Result(
            double n,
            double sumX,
            double sumY,
            double sumX2,
            double sumY2,
            double sumXY,
            double meanX,
            double meanY,
            double popVarX,
            double popVarY,
            double sampleVarX,
            double sampleVarY,
            double popSdX,
            double popSdY,
            double sampleSdX,
            double sampleSdY,
            double covariance,
            double r) {}

    public static Result compute(double[] x, double[] y, double[] freq) {
        if (x == null || y == null || x.length == 0 || x.length != y.length) {
            throw new CalcException(CalcException.Kind.DIMENSION, "Dimension ERROR");
        }
        double[] f = freqOf(x.length, freq);
        double n = 0;
        double sx = 0;
        double sy = 0;
        double sxx = 0;
        double syy = 0;
        double sxy = 0;
        for (int i = 0; i < x.length; i++) {
            double w = f[i];
            if (w < 0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            n += w;
            sx += w * x[i];
            sy += w * y[i];
            sxx += w * x[i] * x[i];
            syy += w * y[i] * y[i];
            sxy += w * x[i] * y[i];
        }
        if (n <= 0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        double meanX = sx / n;
        double meanY = sy / n;
        double cxx = sxx - n * meanX * meanX;
        double cyy = syy - n * meanY * meanY;
        double cxy = sxy - n * meanX * meanY;
        if (cxx < 0) {
            cxx = 0;
        }
        if (cyy < 0) {
            cyy = 0;
        }
        double popVarX = cxx / n;
        double popVarY = cyy / n;
        double sampleVarX = n > 1 ? cxx / (n - 1) : Double.NaN;
        double sampleVarY = n > 1 ? cyy / (n - 1) : Double.NaN;
        double covariance = cxy / n;
        double denom = Math.sqrt(cxx * cyy);
        double r = denom == 0 ? Double.NaN : cxy / denom;

        return new Result(n, sx, sy, sxx, syy, sxy, meanX, meanY,
                popVarX, popVarY, sampleVarX, sampleVarY,
                Math.sqrt(popVarX), Math.sqrt(popVarY),
                Double.isNaN(sampleVarX) ? Double.NaN : Math.sqrt(sampleVarX),
                Double.isNaN(sampleVarY) ? Double.NaN : Math.sqrt(sampleVarY),
                covariance, r);
    }

    private static double[] freqOf(int len, double[] freq) {
        if (freq == null) {
            double[] f = new double[len];
            java.util.Arrays.fill(f, 1.0);
            return f;
        }
        if (freq.length != len) {
            throw new CalcException(CalcException.Kind.DIMENSION, "Dimension ERROR");
        }
        return freq.clone();
    }
}
