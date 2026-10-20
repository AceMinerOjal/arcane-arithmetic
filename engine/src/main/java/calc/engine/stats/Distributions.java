package calc.engine.stats;

import calc.engine.CalcException;

/**
 * Probability distributions (guide section 5.9). Returns plain doubles; callers
 * wrap them as {@link calc.engine.Number} for display. Domain errors raise a
 * Math ERROR, matching the 991EX.
 */
public final class Distributions {

    private Distributions() {}

    private static final double SQRT2 = Math.sqrt(2.0);

    // ------------------------------------------------------------- normal

    public static double normalPdf(double x, double mu, double sigma) {
        requirePositive(sigma);
        double z = (x - mu) / sigma;
        return Math.exp(-0.5 * z * z) / (sigma * Math.sqrt(2 * Math.PI));
    }

    public static double normalCdf(double x, double mu, double sigma) {
        requirePositive(sigma);
        return 0.5 * erfc((mu - x) / (sigma * SQRT2));
    }

    /** Inverse standard normal CDF (Acklam's algorithm), then affine transform. */
    public static double normalInv(double p, double mu, double sigma) {
        requirePositive(sigma);
        if (p <= 0 || p >= 1) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        return mu + sigma * invNorm(p);
    }

    // ----------------------------------------------------------- discrete

    public static double binomialPdf(int k, int n, double p) {
        if (n < 0 || k < 0 || k > n) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        requireProbability(p);
        if (p == 0) {
            return k == 0 ? 1 : 0;
        }
        if (p == 1) {
            return k == n ? 1 : 0;
        }
        return Math.exp(logChoose(n, k) + k * Math.log(p) + (n - k) * Math.log1p(-p));
    }

    public static double binomialCdf(int k, int n, double p) {
        if (n < 0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        requireProbability(p);
        if (k < 0) {
            return 0;
        }
        if (k >= n) {
            return 1;
        }
        double sum = 0;
        for (int i = 0; i <= k; i++) {
            sum += binomialPdf(i, n, p);
        }
        return Math.min(1.0, sum);
    }

    public static double poissonPdf(int k, double lambda) {
        if (k < 0 || lambda < 0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        if (lambda == 0.0) {
            return k == 0 ? 1 : 0; // degenerate point mass at 0
        }
        return Math.exp(-lambda + k * Math.log(lambda) - logFactorial(k));
    }

    public static double poissonCdf(int k, double lambda) {
        if (lambda < 0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        if (k < 0) {
            return 0;
        }
        if (lambda == 0.0) {
            return 1;
        }
        double sum = 0;
        for (int i = 0; i <= k; i++) {
            sum += poissonPdf(i, lambda);
        }
        return Math.min(1.0, sum);
    }

    /** Number of trials up to and including the first success (k >= 1). */
    public static double geometricPdf(int k, double p) {
        if (k < 1) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        requireProbability(p);
        if (p == 1) {
            return k == 1 ? 1 : 0;
        }
        return Math.pow(1 - p, k - 1) * p;
    }

    public static double geometricCdf(int k, double p) {
        if (k < 1) {
            return 0;
        }
        requireProbability(p);
        if (p == 1) {
            return 1;
        }
        return 1 - Math.pow(1 - p, k);
    }

    /** N population, K successes, n draws, k observed successes. */
    public static double hypergeometricPdf(int k, int N, int K, int n) {
        if (N < 0 || K < 0 || K > N || n < 0 || n > N) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        int lo = Math.max(0, n - (N - K));
        int hi = Math.min(n, K);
        if (k < lo || k > hi) {
            return 0;
        }
        return Math.exp(logChoose(K, k) + logChoose(N - K, n - k) - logChoose(N, n));
    }

    public static double hypergeometricCdf(int k, int N, int K, int n) {
        if (N < 0 || K < 0 || K > N || n < 0 || n > N) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        int lo = Math.max(0, n - (N - K));
        if (k < lo) {
            return 0;
        }
        int hi = Math.min(n, K);
        if (k >= hi) {
            return 1;
        }
        double sum = 0;
        for (int i = lo; i <= k; i++) {
            sum += hypergeometricPdf(i, N, K, n);
        }
        return Math.min(1.0, sum);
    }

    // ------------------------------------------------------------ helpers

    private static void requirePositive(double sigma) {
        if (!(sigma > 0)) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
    }

    private static void requireProbability(double p) {
        if (!(p >= 0 && p <= 1)) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
    }

    private static double logChoose(int n, int k) {
        return logFactorial(n) - logFactorial(k) - logFactorial(n - k);
    }

    private static double logFactorial(int n) {
        return logGamma(n + 1.0);
    }

    private static final double[] LANCZOS = {
            676.5203681218851, -1259.1392167224028, 771.32342877765313,
            -176.61502916214059, 12.507343278686905, -0.13857109526572012,
            9.9843695780195716e-6, 1.5056327351493116e-7
    };

    /** Lanczos approximation, accurate to ~1e-15 for x > 0. */
    static double logGamma(double x) {
        if (x < 0.5) {
            return Math.log(Math.PI / Math.sin(Math.PI * x)) - logGamma(1 - x);
        }
        double z = x - 1;
        double a = 0.99999999999980993;
        double t = z + 7.5;
        for (int i = 0; i < LANCZOS.length; i++) {
            a += LANCZOS[i] / (z + i + 1);
        }
        return 0.5 * Math.log(2 * Math.PI) + (z + 0.5) * Math.log(t) - t + Math.log(a);
    }

    /**
     * Complementary error function, accurate to ~1e-15. Small arguments use the
     * Maclaurin series for erf; larger ones use the regularized upper incomplete
     * gamma Γ(1/2, x²)/√π via Lentz's continued fraction.
     */
    static double erfc(double x) {
        if (x < 0) {
            return 2.0 - erfc(-x);
        }
        if (x < 1.0) {
            return 1.0 - erfSeries(x);
        }
        return gcf(0.5, x * x);
    }

    private static double erfSeries(double x) {
        double x2 = x * x;
        double a = x;
        double sum = x;
        for (int n = 1; n < 200; n++) {
            a *= x2 / n;
            double term = a / (2 * n + 1);
            sum += (n % 2 == 1) ? -term : term;
            if (term < 1e-18) {
                break;
            }
        }
        return 2.0 / Math.sqrt(Math.PI) * sum;
    }

    /** Regularized upper incomplete gamma Q(a,x) by continued fraction (NR gcf). */
    private static double gcf(double a, double x) {
        final double eps = 1e-16;
        final double fpmin = 1e-300;
        double b = x + 1 - a;
        double c = 1 / fpmin;
        double d = 1 / b;
        double h = d;
        for (int i = 1; i <= 500; i++) {
            double an = -i * (i - a);
            b += 2;
            d = an * d + b;
            if (Math.abs(d) < fpmin) {
                d = fpmin;
            }
            c = b + an / c;
            if (Math.abs(c) < fpmin) {
                c = fpmin;
            }
            d = 1 / d;
            double del = d * c;
            h *= del;
            if (Math.abs(del - 1) < eps) {
                break;
            }
        }
        return Math.exp(-x + a * Math.log(x) - logGamma(a)) * h;
    }

    /** Inverse standard normal CDF: Acklam's estimate + one Newton refinement. */
    static double invNorm(double p) {
        double x = acklam(p);
        double err = 0.5 * erfc(-x / SQRT2) - p;
        double pdf = Math.exp(-0.5 * x * x) / Math.sqrt(2 * Math.PI);
        return x - err / pdf;
    }

    private static double acklam(double p) {
        final double[] a = {-3.969683028665376e+01, 2.209460984245205e+02,
                -2.759285104469687e+02, 1.383577518672690e+02,
                -3.066479806614716e+01, 2.506628277459239e+00};
        final double[] b = {-5.447609879822406e+01, 1.615858368580409e+02,
                -1.556989798598866e+02, 6.680131188771972e+01, -1.328068155288572e+01};
        final double[] c = {-7.784894002430293e-03, -3.223964580411365e-01,
                -2.400758277161838e+00, -2.549732539343734e+00,
                4.374664141464968e+00, 2.938163982698783e+00};
        final double[] d = {7.784695709041462e-03, 3.224671290700398e-01,
                2.445134137142996e+00, 3.754408661907416e+00};
        double plow = 0.02425;
        double phigh = 1 - plow;
        double q;
        double r;
        if (p < plow) {
            q = Math.sqrt(-2 * Math.log(p));
            return (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5])
                    / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1);
        }
        if (p <= phigh) {
            q = p - 0.5;
            r = q * q;
            return (((((a[0] * r + a[1]) * r + a[2]) * r + a[3]) * r + a[4]) * r + a[5]) * q
                    / (((((b[0] * r + b[1]) * r + b[2]) * r + b[3]) * r + b[4]) * r + 1);
        }
        q = Math.sqrt(-2 * Math.log(1 - p));
        return -(((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5])
                / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1);
    }
}
