package calc.engine;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Registry of all functions (guide section 2.4 + Appendix A). Data-driven:
 * adding a function touches nothing else. "pi" and "e" are constants resolved
 * by the environment, not functions. Special forms (sum, prod, integral, deriv,
 * solve) are listed here so the parser builds a {@link calc.engine.ast.Call},
 * but they are evaluated lazily by {@link SpecialForms}.
 */
public final class Functions {

    @FunctionalInterface
    public interface Impl {
        Number apply(Number[] args, Environment env);
    }

    public record Def(int min, int max, Impl impl) {}

    private static final Map<String, Def> DEFS = new HashMap<>();
    private static final Set<String> SPECIAL = Set.of("sum", "prod", "integral", "deriv", "solve");

    private Functions() {}

    public static boolean isFunction(String name) {
        return DEFS.containsKey(norm(name));
    }

    public static boolean isSpecial(String name) {
        return SPECIAL.contains(norm(name));
    }

    public static boolean acceptsZero(String name) {
        Def def = DEFS.get(norm(name));
        return def != null && def.min() == 0;
    }

    public static Number apply(String name, Number[] args, Environment env) {
        Def def = DEFS.get(norm(name));
        if (def == null) {
            throw new CalcException(CalcException.Kind.VARIABLE, "Variable ERROR");
        }
        if (args.length < def.min() || args.length > def.max()) {
            throw new CalcException(CalcException.Kind.ARGUMENT, "Argument ERROR");
        }
        return def.impl().apply(args, env);
    }

    private static void def(String name, int min, int max, Impl impl) {
        DEFS.put(norm(name), new Def(min, max, impl));
    }

    private static String norm(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private static double trigArg(Number arg, Environment env) {
        if (arg instanceof DegreeMarked dm) {
            return dm.toRadians().toDecimal();
        }
        return Angles.toRadians(arg.toDecimal(), env.angleUnit());
    }

    private static Number angleResult(double radians, Environment env) {
        return Numbers.checked(Angles.fromRadians(radians, env.angleUnit()));
    }

    private static double d(Number n) {
        return n.toDecimal();
    }

    private static BigInteger integer(Number n) {
        if (n instanceof Rational r && r.isInteger()) {
            return r.numerator();
        }
        double v = n.toDecimal();
        if (v != Math.floor(v) || Double.isInfinite(v)) {
            throw new CalcException(CalcException.Kind.ARGUMENT, "Argument ERROR");
        }
        return BigInteger.valueOf((long) v);
    }

    private static long intArg(Number n) {
        BigInteger b = integer(n);
        if (b.bitLength() > 62) {
            throw new CalcException(CalcException.Kind.RANGE, "Range ERROR");
        }
        return b.longValueExact();
    }

    /** Truncating (or flooring) integer part, with a Range ERROR instead of saturation. */
    private static Rational integralPart(double v, boolean floor) {
        if (!(Math.abs(v) < 9.223372036854775e18)) {
            throw new CalcException(CalcException.Kind.RANGE, "Range ERROR");
        }
        return Rational.ofLong((long) (floor ? Math.floor(v) : v));
    }

    private static BigInteger factorialBI(BigInteger n) {
        if (n.signum() < 0) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        if (n.bitLength() > 31) {
            throw new CalcException(CalcException.Kind.RANGE, "Range ERROR");
        }
        if (n.compareTo(BigInteger.valueOf(100000)) > 0) {
            throw new CalcException(CalcException.Kind.RANGE, "Range ERROR");
        }
        BigInteger f = BigInteger.ONE;
        for (long i = 2; i <= n.longValueExact(); i++) {
            f = f.multiply(BigInteger.valueOf(i));
        }
        return f;
    }

    static {
        def("sin", 1, 1, (a, env) -> Numbers.checked(Math.sin(trigArg(a[0], env))));
        def("cos", 1, 1, (a, env) -> Numbers.checked(Math.cos(trigArg(a[0], env))));
        def("tan", 1, 1, (a, env) -> {
            double rad = trigArg(a[0], env);
            if (Math.abs(Math.cos(rad)) < 1e-12) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            return Numbers.checked(Math.tan(rad));
        });
        def("asin", 1, 1, (a, env) -> {
            double v = d(a[0]);
            if (v < -1.0 || v > 1.0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            return angleResult(Math.asin(v), env);
        });
        def("acos", 1, 1, (a, env) -> {
            double v = d(a[0]);
            if (v < -1.0 || v > 1.0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            return angleResult(Math.acos(v), env);
        });
        def("atan", 1, 1, (a, env) -> angleResult(Math.atan(d(a[0])), env));

        def("sinh", 1, 1, (a, env) -> Numbers.checked(Math.sinh(d(a[0]))));
        def("cosh", 1, 1, (a, env) -> Numbers.checked(Math.cosh(d(a[0]))));
        def("tanh", 1, 1, (a, env) -> Numbers.checked(Math.tanh(d(a[0]))));
        def("asinh", 1, 1, (a, env) -> {
            double x = d(a[0]);
            // log|x + sqrt(x^2+1)|; hypot avoids overflow and the sign keeps
            // precision for negative x (x + sqrt(x^2+1) cancels toward 0).
            return Numbers.checked(Math.copySign(Math.log(Math.abs(x) + Math.hypot(x, 1.0)), x));
        });
        def("acosh", 1, 1, (a, env) -> {
            double x = d(a[0]);
            if (!(x >= 1.0)) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            if (x > 1e150) {
                return Numbers.checked(Math.log(x) + Math.log(2.0));
            }
            // log1p((x-1) + sqrt(x-1)*sqrt(x+1)) is stable near x = 1.
            double t = x - 1.0;
            return Numbers.checked(Math.log1p(t + Math.sqrt(t) * Math.sqrt(t + 2.0)));
        });
        def("atanh", 1, 1, (a, env) -> {
            double v = d(a[0]);
            if (v <= -1.0 || v >= 1.0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            return Numbers.checked(0.5 * Math.log((1.0 + v) / (1.0 - v)));
        });

        def("sqrt", 1, 1, (a, env) -> {
            double v = d(a[0]);
            if (v < 0.0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            return Numbers.checked(Math.sqrt(v));
        });
        def("cbrt", 1, 1, (a, env) -> Numbers.checked(Math.cbrt(d(a[0]))));
        def("abs", 1, 1, (a, env) -> a[0].signum() < 0 ? a[0].neg() : a[0]);

        def("ln", 1, 1, (a, env) -> {
            double v = d(a[0]);
            if (v <= 0.0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            return Numbers.checked(Math.log(v));
        });
        def("log", 1, 2, (a, env) -> {
            double v = d(a[0]);
            if (v <= 0.0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            if (a.length == 2) {
                double base = d(a[1]);
                if (base <= 0.0 || base == 1.0) {
                    throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
                }
                return Numbers.checked(Math.log(v) / Math.log(base));
            }
            return Numbers.checked(Math.log10(v));
        });
        def("exp", 1, 1, (a, env) -> Numbers.checked(Math.exp(d(a[0]))));

        def("npr", 2, 2, (a, env) -> {
            BigInteger n = integer(a[0]);
            BigInteger r = integer(a[1]);
            if (n.signum() < 0 || r.signum() < 0 || r.compareTo(n) > 0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            BigInteger denom = factorialBI(n.subtract(r));
            return new Rational(factorialBI(n).divide(denom), BigInteger.ONE);
        });
        def("ncr", 2, 2, (a, env) -> {
            BigInteger n = integer(a[0]);
            BigInteger r = integer(a[1]);
            if (n.signum() < 0 || r.signum() < 0 || r.compareTo(n) > 0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            BigInteger k = r.min(n.subtract(r));
            BigInteger num = BigInteger.ONE;
            for (BigInteger i = BigInteger.ZERO; i.compareTo(k) < 0; i = i.add(BigInteger.ONE)) {
                num = num.multiply(n.subtract(i));
            }
            return new Rational(num.divide(factorialBI(k)), BigInteger.ONE);
        });
        def("comb", 2, 2, (a, env) -> {
            BigInteger n = integer(a[0]);
            BigInteger r = integer(a[1]);
            if (n.signum() < 0 || r.signum() < 0 || r.compareTo(n) > 0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            BigInteger k = r.min(n.subtract(r));
            BigInteger num = BigInteger.ONE;
            for (BigInteger i = BigInteger.ZERO; i.compareTo(k) < 0; i = i.add(BigInteger.ONE)) {
                num = num.multiply(n.subtract(i));
            }
            return new Rational(num.divide(factorialBI(k)), BigInteger.ONE);
        });
        def("perm", 2, 2, (a, env) -> {
            BigInteger n = integer(a[0]);
            BigInteger r = integer(a[1]);
            if (n.signum() < 0 || r.signum() < 0 || r.compareTo(n) > 0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            BigInteger denom = factorialBI(n.subtract(r));
            return new Rational(factorialBI(n).divide(denom), BigInteger.ONE);
        });

        def("gcd", 2, Integer.MAX_VALUE, (a, env) -> {
            BigInteger g = BigInteger.ZERO;
            for (Number x : a) {
                g = g.gcd(integer(x)).abs();
            }
            return new Rational(g, BigInteger.ONE);
        });
        def("lcm", 2, Integer.MAX_VALUE, (a, env) -> {
            BigInteger l = BigInteger.ONE;
            for (Number x : a) {
                BigInteger v = integer(x).abs();
                if (v.signum() == 0) {
                    return Rational.ofLong(0);
                }
                l = l.divide(l.gcd(v)).multiply(v);
            }
            return new Rational(l, BigInteger.ONE);
        });
        def("mod", 2, 2, (a, env) -> {
            BigInteger n = integer(a[0]);
            BigInteger m = integer(a[1]);
            if (m.signum() == 0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            BigInteger div = m.abs();
            BigInteger r = n.remainder(div);
            if (r.signum() < 0) {
                r = r.add(div);
            }
            return new Rational(r, BigInteger.ONE);
        });

        def("int", 1, 1, (a, env) -> integralPart(d(a[0]), false));
        def("intg", 1, 1, (a, env) -> integralPart(d(a[0]), true));
        def("sign", 1, 1, (a, env) -> Rational.ofLong(a[0].signum()));
        def("rnd", 1, 1, (a, env) -> {
            double v = d(a[0]);
            if (!Double.isFinite(v)) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            int digits = env.digits();
            // BigDecimal(double) expands the exact binary value (2.675 -> 2.67499..);
            // go through the shortest decimal string so ties round as users expect.
            java.math.BigDecimal bd = digits > 0
                    ? new java.math.BigDecimal(Double.toString(v)).setScale(digits, java.math.RoundingMode.HALF_UP)
                    : new java.math.BigDecimal(Double.toString(v)).round(new java.math.MathContext(10));
            double r = bd.doubleValue();
            if (r == Math.rint(r) && Math.abs(r) < 9.223372036854775e18) {
                return Rational.ofLong((long) r);
            }
            return Numbers.checked(r);
        });

        def("rand", 0, 0, (a, env) -> Numbers.checked(Math.random()));
        def("ranint", 2, 2, (a, env) -> {
            long lo = intArg(a[0]);
            long hi = intArg(a[1]);
            if (lo > hi) {
                throw new CalcException(CalcException.Kind.ARGUMENT, "Argument ERROR");
            }
            long span = hi - lo + 1;
            return Rational.ofLong(lo + (long) (Math.random() * span));
        });

        def("root", 2, 2, (a, env) -> {
            double order = d(a[0]);
            double x = d(a[1]);
            if (order == 0.0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            if (x < 0.0) {
                if (order == Math.rint(order) && Math.abs(order % 2.0) == 1.0) {
                    return Numbers.checked(-Math.pow(-x, 1.0 / order));
                }
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            return Numbers.checked(Math.pow(x, 1.0 / order));
        });

        def("pol", 2, 2, (a, env) -> {
            double x = d(a[0]);
            double y = d(a[1]);
            Number r = Numbers.checked(Math.hypot(x, y));
            Number theta = angleResult(Math.atan2(y, x), env);
            env.set("X", r);
            env.set("Y", theta);
            return r;
        });
        def("rec", 2, 2, (a, env) -> {
            double r = d(a[0]);
            double theta = trigArg(a[1], env);
            Number x = Numbers.checked(r * Math.cos(theta));
            Number y = Numbers.checked(r * Math.sin(theta));
            env.set("X", x);
            env.set("Y", y);
            return x;
        });

        def("dms", 3, 3, (a, env) -> Numbers.checked(d(a[0]) + d(a[1]) / 60.0 + d(a[2]) / 3600.0));

        Impl special = (a, env) -> {
            throw new CalcException(CalcException.Kind.SYNTAX, "Syntax ERROR");
        };
        def("sum", 4, 4, special);
        def("prod", 4, 4, special);
        def("integral", 4, 4, special);
        def("deriv", 2, 3, special);
        def("solve", 3, 3, special);
    }
}