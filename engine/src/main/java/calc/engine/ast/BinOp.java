package calc.engine.ast;

import calc.engine.CalcException;
import calc.engine.Environment;
import calc.engine.Number;

public final class BinOp extends Node {

    private final String op;
    private final Node left;
    private final Node right;

    public BinOp(String op, Node left, Node right) {
        this.op = op;
        this.left = left;
        this.right = right;
    }

    public String op() {
        return op;
    }

    @Override
    public Number eval(Environment env) {
        Number l = left.eval(env);
        Number r = right.eval(env);
        return switch (op) {
            case "+" -> l.add(r);
            case "-" -> l.sub(r);
            case "*" -> l.mul(r);
            case "/" -> {
                if (r.isZero()) {
                    throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
                }
                yield l.div(r);
            }
            case "^" -> {
                if (l.isZero() && r.isZero()) {
                    throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
                }
                yield l.pow(r);
            }
            case "|" -> throw new CalcException(CalcException.Kind.ARGUMENT, "Argument ERROR");
            default -> throw new CalcException(CalcException.Kind.SYNTAX, "Syntax ERROR");
        };
    }
}