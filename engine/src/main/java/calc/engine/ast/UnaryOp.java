package calc.engine.ast;

import calc.engine.CalcException;
import calc.engine.Environment;
import calc.engine.Number;

public final class UnaryOp extends Node {

    private final String op;
    private final Node operand;

    public UnaryOp(String op, Node operand) {
        this.op = op;
        this.operand = operand;
    }

    @Override
    public Number eval(Environment env) {
        Number v = operand.eval(env);
        return switch (op) {
            case "-" -> v.neg();
            case "+" -> v;
            default -> throw new CalcException(CalcException.Kind.SYNTAX, "Syntax ERROR");
        };
    }
}