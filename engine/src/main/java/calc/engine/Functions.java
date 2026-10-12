package calc.engine;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Registry of all functions (guide section 2.4 + Appendix A). Data-driven:
 * adding a function touches nothing else. "pi" and "e" are constants resolved
 * by the environment, not functions.
 */
public final class Functions {

    @FunctionalInterface
    public interface Impl {
        Number apply(Number[] args, Environment env);
    }

    public record Def(int min, int max, Impl impl) {}

    private static final Map<String, Def> DEFS = new HashMap<>();

    private Functions() {}

    public static boolean isFunction(String name) {
        return DEFS.containsKey(norm(name));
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
        def("asinh", 1, 1, (a, env) -> Numbers.checked(Math.log(d(a[0]) + Math.sqrt(d(a[0]) * d(a[0]) + 1.0))));
        def("acosh", 1, 1, (a, env) -> {
            if (d(a[0]) < 1.0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            return Numbers.checked(Math.log(d(a[0]) + Math.sqrt(d(a[0]) * d(a[0]) - 1.0)));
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
    }
}