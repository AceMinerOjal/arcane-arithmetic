package calc.engine.ast;

import calc.engine.CalcException;
import calc.engine.Decimal;
import calc.engine.DegreeMarked;
import calc.engine.Environment;
import calc.engine.Number;
import calc.engine.Rational;

import java.math.BigInteger;

/** Postfix operators: factorial (!), percent (%) and degree sign (deg). */
public final class Postfix extends Node {

    private final String op;
    private final Node operand;

    public Postfix(String op, Node operand) {
        this.op = op;
        this.operand = operand;
    }

    @Override
    public Number eval(Environment env) {
        Number v = operand.eval(env);
        return switch (op) {
            case "!" -> factorial(v);
            case "%" -> v.div(Rational.ofLong(100));
            case "deg" -> new DegreeMarked(v);
            default -> throw new CalcException(CalcException.Kind.SYNTAX, "Syntax ERROR");
        };
    }

    private static Number factorial(Number v) {
        if (v instanceof Rational r) {
            if (!r.isInteger() || r.signum() < 0) {
                throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
            }
            BigInteger n = r.numerator();
            if (n.bitLength() > 20) {
                throw new CalcException(CalcException.Kind.RANGE, "Range ERROR");
            }
            long k = n.longValueExact();
            BigInteger f = BigInteger.ONE;
            for (long i = 2; i <= k; i++) {
                f = f.multiply(BigInteger.valueOf(i));
            }
            return new Rational(f, BigInteger.ONE);
        }
        double d = v.toDecimal();
        if (d < 0.0 || d != Math.floor(d)) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        if (d > 170.0) {
            throw new CalcException(CalcException.Kind.RANGE, "Range ERROR");
        }
        double f = 1.0;
        for (int i = 2; i <= (int) d; i++) {
            f *= i;
        }
        return new Decimal(f);
    }
}