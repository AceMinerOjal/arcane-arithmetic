package calc.engine.steps;

import calc.engine.Decimal;
import calc.engine.Number;
import calc.engine.Rational;

import java.math.BigInteger;

/**
 * Tales-style step solvers for the classes we can compute exactly
 * (guide section 2.7). Each method returns the answer plus genuine steps.
 * Unsupported classes are not attempted here; callers should say so plainly.
 */
public final class StepSolver {

    private StepSolver() {}

    private static String f(Number n) {
        return n.toDisplayString();
    }

    /** Solves a x + b = 0. */
    public static StepRecorder.Solution linear(long a, long b) {
        if (a == 0) {
            throw new IllegalArgumentException("not a linear equation");
        }
        StepRecorder r = new StepRecorder();
        r.add("Start from the linear equation", a + "x + " + b + " = 0");
        r.add("Isolate the x term", a + "x = " + (-b));
        Number root = Rational.of(-b, a);
        r.add("Divide both sides by " + a, "x = " + f(root));
        return r.solution(root);
    }

    /** Solves a x^2 + b x + c = 0 (real roots). */
    public static StepRecorder.Solution quadratic(long a, long b, long c) {
        if (a == 0) {
            throw new IllegalArgumentException("not a quadratic equation");
        }
        StepRecorder r = new StepRecorder();
        r.add("Write in standard form", a + "x^2 + " + b + "x + " + c + " = 0");
        BigInteger disc = BigInteger.valueOf(b).pow(2)
                .subtract(BigInteger.valueOf(4L * a).multiply(BigInteger.valueOf(c)));
        r.add("Compute the discriminant Δ = b^2 − 4ac", "Δ = " + disc);
        BigInteger sqrt = disc.signum() >= 0 ? disc.sqrt() : null;
        boolean perfect = sqrt != null && sqrt.multiply(sqrt).equals(disc);
        Number answer = null;
        if (disc.signum() < 0) {
            r.add("Δ < 0: no real roots", "the roots are complex conjugates");
            return r.solution(null);
        }
        if (disc.signum() == 0) {
            Number root = Rational.of(-b, 2L * a);
            r.add("Δ = 0: one repeated root", "x = −b / (2a) = " + f(root));
            return r.solution(root);
        }
        if (perfect) {
            Number r1 = new Rational(BigInteger.valueOf(-b).subtract(sqrt), BigInteger.valueOf(2L * a));
            Number r2 = new Rational(BigInteger.valueOf(-b).add(sqrt), BigInteger.valueOf(2L * a));
            r.add("Apply the quadratic formula", "x = (−b ± √Δ) / (2a)");
            r.add("First root", "x₁ = " + f(r1));
            r.add("Second root", "x₂ = " + f(r2));
            if (a == 1 && r1 instanceof Rational q1 && q1.isInteger()
                    && r2 instanceof Rational q2 && q2.isInteger()) {
                r.add("Factor the trinomial", factorPair(q1.numerator().longValueExact(),
                        q2.numerator().longValueExact()));
            }
            answer = r1;
        } else {
            double d = Math.sqrt(disc.doubleValue());
            double x1 = (-b - d) / (2.0 * a);
            double x2 = (-b + d) / (2.0 * a);
            r.add("Apply the quadratic formula", "x = (−b ± √Δ) / (2a)");
            r.add("First root", "x₁ = " + new Decimal(x1).toDisplayString());
            r.add("Second root", "x₂ = " + new Decimal(x2).toDisplayString());
            answer = new Decimal(x1);
        }
        Number vx = Rational.of(-b, 2L * a);
        double vy = a * vx.toDecimal() * vx.toDecimal() + b * vx.toDecimal() + c;
        r.add("Vertex (turning point)", "x = " + f(vx) + ", y = " + new Decimal(vy).toDisplayString());
        return r.solution(answer);
    }

    private static String factorPair(long r1, long r2) {
        return "(x " + term(-r1) + ")(x " + term(-r2) + ")";
    }

    private static String term(long v) {
        return v >= 0 ? "+ " + v : "− " + (-v);
    }

    /** Greatest common divisor via the Euclidean algorithm. */
    public static StepRecorder.Solution gcd(long a, long b) {
        StepRecorder r = new StepRecorder();
        long x = Math.abs(a);
        long y = Math.abs(b);
        while (y != 0) {
            long q = x / y;
            long rem = x % y;
            r.add("Divide " + x + " by " + y, x + " = " + q + "×" + y + " + " + rem);
            x = y;
            y = rem;
        }
        r.add("Last non-zero remainder is the GCD", "gcd = " + x);
        return r.solution(Rational.ofLong(x));
    }

    /** Prime factorization by trial division. */
    public static StepRecorder.Solution primeFactors(long n) {
        StepRecorder r = new StepRecorder();
        long m = Math.abs(n);
        r.add("Start with the number", String.valueOf(m));
        if (m < 2) {
            r.add("Not factorable into primes", String.valueOf(m));
            return r.solution(Rational.ofLong(m));
        }
        StringBuilder product = new StringBuilder();
        long remaining = m;
        for (long p = 2; p <= remaining / p; p++) {
            while (remaining % p == 0) {
                remaining /= p;
                product.append(product.isEmpty() ? "" : " × ").append(p);
                r.add("Divide by prime " + p, m + " = " + product + (remaining == 1 ? "" : " × " + remaining));
            }
        }
        if (remaining > 1) {
            product.append(product.isEmpty() ? "" : " × ").append(remaining);
        }
        r.add("Prime factorization", m + " = " + product);
        return r.solution(new Rational(BigInteger.valueOf(remaining), BigInteger.ONE));
    }

    /** nCr = n! / (r! (n−r)!). */
    public static StepRecorder.Solution nCr(long n, long r) {
        StepRecorder recorder = new StepRecorder();
        recorder.add("Combination formula", "nCr = n! / (r! (n−r)!)");
        recorder.add("Substitute", n + "C" + r + " = " + n + "! / (" + r + "! × " + (n - r) + "!)");
        BigInteger value = binomial(n, r);
        recorder.add("Evaluate", n + "C" + r + " = " + value);
        return recorder.solution(new Rational(value, BigInteger.ONE));
    }

    /** nPr = n! / (n−r)!. */
    public static StepRecorder.Solution nPr(long n, long r) {
        StepRecorder recorder = new StepRecorder();
        recorder.add("Permutation formula", "nPr = n! / (n−r)!");
        recorder.add("Substitute", n + "P" + r + " = " + n + "! / " + (n - r) + "!");
        BigInteger value = factorial(n).divide(factorial(n - r));
        recorder.add("Evaluate", n + "P" + r + " = " + value);
        return recorder.solution(new Rational(value, BigInteger.ONE));
    }

    /** Percent: p% of `of`. */
    public static StepRecorder.Solution percent(double p, double of) {
        StepRecorder r = new StepRecorder();
        r.add("Write the percentage as a fraction", p + "% = " + p + "/100");
        double result = p / 100.0 * of;
        r.add("Multiply by the base", (p + "/100") + " × " + of + " = " + new Decimal(result).toDisplayString());
        return r.solution(new Decimal(result));
    }

    private static BigInteger factorial(long n) {
        BigInteger f = BigInteger.ONE;
        for (long i = 2; i <= n; i++) {
            f = f.multiply(BigInteger.valueOf(i));
        }
        return f;
    }

    private static BigInteger binomial(long n, long r) {
        long k = Math.min(r, n - r);
        BigInteger num = BigInteger.ONE;
        for (long i = 0; i < k; i++) {
            num = num.multiply(BigInteger.valueOf(n - i));
        }
        return num.divide(factorial(k));
    }
}
