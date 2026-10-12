package calc.engine.stats;

import calc.engine.CalcException;

/**
 * Curve fitting for the 991EX regression types (guide section 5.3):
 * linear, quadratic, cubic and quartic polynomials, y=a+b·ln(x),
 * y=a·e^(bx), y=a·b^x, y=a·x^b and y=a+b/x. Coefficients are ordered
 * a, b, c, d, e (constant first). Non-polynomial types are linearised, fitted
 * by weighted least squares, then transformed back; r is taken on the
 * linearised data, matching the 991EX.
 */
public final class Regressions {

    private Regressions() {}

    public enum Type {
        LINEAR(1), QUADRATIC(2), CUBIC(3), QUARTIC(4),
        LN(-1), EXP_E(-1), EXP_AB(-1), POWER(-1), INVERSE(-1);

        private final int degree;

        Type(int degree) {
            this.degree = degree;
        }

        public boolean isPolynomial() {
            return degree > 0;
        }

        public int degree() {
            return degree;
        }
    }

    public record Fit(Type type, double[] coeffs, double r, double r2) {
        public double a() {
            return coeffs[0];
        }

        public double b() {
            return coeffs.length > 1 ? coeffs[1] : Double.NaN;
        }

        public double c() {
            return coeffs.length > 2 ? coeffs[2] : Double.NaN;
        }
    }

    public static Fit fit(Type type, double[] x, double[] y, double[] freq) {
        if (x == null || y == null || x.length == 0 || x.length != y.length) {
            throw new CalcException(CalcException.Kind.DIMENSION, "Dimension ERROR");
        }
        double[] w = freqOf(x.length, freq);
        if (type.isPolynomial()) {
            double[] coeffs = polyFit(x, y, w, type.degree());
            double r2 = polyR2(x, y, w, coeffs);
            return new Fit(type, coeffs, Math.sqrt(Math.max(0, r2)), r2);
        }
        return transformedFit(type, x, y, w);
    }

    private static Fit transformedFit(Type type, double[] x, double[] y, double[] w) {
        double[] tx = new double[x.length];
        double[] ty = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            tx[i] = switch (type) {
                case LN, POWER -> Math.log(x[i]);
                case INVERSE -> 1.0 / x[i];
                default -> x[i];
            };
            ty[i] = switch (type) {
                case EXP_E, EXP_AB, POWER -> Math.log(y[i]);
                default -> y[i];
            };
        }
        double[] line = polyFit(tx, ty, w, 1);
        double slope = line[1];
        double intercept = line[0];
        double r2 = polyR2(tx, ty, w, line);
        double r = Math.sqrt(Math.max(0, r2));
        double a;
        double b;
        switch (type) {
            case LN -> {
                a = intercept;
                b = slope;
            }
            case EXP_E -> {
                a = Math.exp(intercept);
                b = slope;
            }
            case EXP_AB -> {
                a = Math.exp(intercept);
                b = Math.exp(slope);
            }
            case POWER -> {
                a = Math.exp(intercept);
                b = slope;
            }
            case INVERSE -> {
                a = intercept;
                b = slope;
            }
            default -> throw new CalcException(CalcException.Kind.SYNTAX, "Syntax ERROR");
        }
        return new Fit(type, new double[] {a, b}, r, r2);
    }

    /** Weighted least squares for a0 + a1 x + ... + ad x^d via normal equations. */
    private static double[] polyFit(double[] x, double[] y, double[] w, int deg) {
        int m = deg + 1;
        double[] powSum = new double[2 * deg + 1];
        double[] rhs = new double[m];
        for (int i = 0; i < x.length; i++) {
            double p = 1.0;
            double[] xp = new double[2 * deg + 1];
            for (int k = 0; k <= 2 * deg; k++) {
                xp[k] = p;
                p *= x[i];
            }
            for (int k = 0; k <= 2 * deg; k++) {
                powSum[k] += w[i] * xp[k];
            }
            for (int k = 0; k <= deg; k++) {
                rhs[k] += w[i] * xp[k] * y[i];
            }
        }
        double[][] a = new double[m][m + 1];
        for (int i = 0; i < m; i++) {
            for (int j = 0; j < m; j++) {
                a[i][j] = powSum[i + j];
            }
            a[i][m] = rhs[i];
        }
        return gaussian(a, m);
    }

    private static double[] gaussian(double[][] a, int m) {
        for (int col = 0; col < m; col++) {
            int pivot = col;
            for (int row = col + 1; row < m; row++) {
                if (Math.abs(a[row][col]) > Math.abs(a[pivot][col])) {
                    pivot = row;
                }
            }
            if (Math.abs(a[pivot][col]) < 1e-300) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            double[] tmp = a[col];
            a[col] = a[pivot];
            a[pivot] = tmp;
            for (int row = 0; row < m; row++) {
                if (row == col) {
                    continue;
                }
                double factor = a[row][col] / a[col][col];
                for (int k = col; k <= m; k++) {
                    a[row][k] -= factor * a[col][k];
                }
            }
        }
        double[] out = new double[m];
        for (int i = 0; i < m; i++) {
            out[i] = a[i][m] / a[i][i];
        }
        return out;
    }

    private static double polyR2(double[] x, double[] y, double[] w, double[] coeffs) {
        double n = 0;
        double sy = 0;
        for (int i = 0; i < x.length; i++) {
            n += w[i];
            sy += w[i] * y[i];
        }
        double meanY = sy / n;
        double ssTot = 0;
        double ssRes = 0;
        for (int i = 0; i < x.length; i++) {
            double pred = evalPoly(coeffs, x[i]);
            ssTot += w[i] * (y[i] - meanY) * (y[i] - meanY);
            ssRes += w[i] * (y[i] - pred) * (y[i] - pred);
        }
        if (ssTot == 0) {
            return 1.0;
        }
        return 1.0 - ssRes / ssTot;
    }

    private static double evalPoly(double[] coeffs, double x) {
        double acc = 0;
        for (int i = coeffs.length - 1; i >= 0; i--) {
            acc = acc * x + coeffs[i];
        }
        return acc;
    }

    /** Predicted y for a given x. */
    public static double predictY(Fit fit, double x) {
        double[] c = fit.coeffs();
        return switch (fit.type()) {
            case LINEAR, QUADRATIC, CUBIC, QUARTIC -> evalPoly(c, x);
            case LN -> c[0] + c[1] * Math.log(x);
            case EXP_E -> c[0] * Math.exp(c[1] * x);
            case EXP_AB -> c[0] * Math.pow(c[1], x);
            case POWER -> c[0] * Math.pow(x, c[1]);
            case INVERSE -> c[0] + c[1] / x;
        };
    }

    /**
     * Predicted x for a given y. The quadratic type has two estimates (x1, x2):
     * pass {@code root} = 1 or 2; other types ignore it.
     */
    public static double predictX(Fit fit, double y, int root) {
        double[] c = fit.coeffs();
        double a = c[0];
        double b = c.length > 1 ? c[1] : Double.NaN;
        return switch (fit.type()) {
            case LINEAR -> (y - a) / b;
            case LN -> Math.exp((y - a) / b);
            case EXP_E -> Math.log(y / a) / b;
            case EXP_AB -> Math.log(y / a) / Math.log(b);
            case POWER -> Math.exp((Math.log(y) - Math.log(a)) / b);
            case INVERSE -> b / (y - a);
            case QUADRATIC -> {
                double cc = c[2];
                double disc = b * b - 4 * cc * (a - y);
                if (disc < 0) {
                    throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
                }
                double s = Math.sqrt(disc);
                yield root == 1 ? (-b + s) / (2 * cc) : (-b - s) / (2 * cc);
            }
            default -> throw new CalcException(CalcException.Kind.SYNTAX, "Syntax ERROR");
        };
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
