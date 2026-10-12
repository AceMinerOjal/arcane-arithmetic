package calc.engine.ast;

import calc.engine.Environment;
import calc.engine.Number;

/**
 * AST root for the expression forms M1 supports: Num, Var, BinOp, UnaryOp,
 * Call and Postfix. Template nodes (Fraction, Root, Pow, Sigma, Integral,
 * Deriv, Equation) join in later milestones.
 */
public abstract sealed class Node permits Num, Var, BinOp, UnaryOp, Call, Postfix {

    public abstract Number eval(Environment env);
}