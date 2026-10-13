package calc.graph;

import calc.engine.CalcException;
import calc.engine.Environment;
import calc.engine.Lexer;
import calc.engine.Parser;
import calc.engine.ast.Node;

import java.util.concurrent.atomic.AtomicLong;

/**
 * A parsed graph expression that can be sampled many times without re-lexing.
 * Uses the same {@link Lexer}/{@link Parser} as COMPUTE (guide section 7:
 * "parse with the SAME Lexer/Parser/Evaluator"). Evaluation failures (domain
 * errors, asymptotes) yield {@link Double#NaN} so samplers can skip them.
 */
public final class Expression {

    private final Node ast;
    private final Environment env;
    private final AtomicLong evaluations = new AtomicLong();

    public Expression(String src, Environment env) {
        this.ast = new Parser(new Lexer(src).lex()).parse();
        this.env = env;
    }

    Expression(Node ast, Environment env) {
        this.ast = ast;
        this.env = env;
    }

    /**
     * A worker-local clone sharing this expression's immutable parsed tree but
     * bound to its own {@link Environment}. Sampling tiles run concurrently on
     * a pool; each one binds X/Y/θ on its own copy so the shared environment is
     * never touched off the UI thread.
     */
    public Expression forEnv(Environment env) {
        return new Expression(this.ast, env);
    }

    public double value() {
        evaluations.incrementAndGet();
        try {
            return ast.eval(env).toDecimal();
        } catch (CalcException | ArithmeticException e) {
            return Double.NaN;
        }
    }

    /**
     * Number of evaluations performed since construction. Used by the graph
     * tests to assert that the samplers stay within their evaluation budget.
     * Package-private on purpose: it is a diagnostic, not part of the API.
     */
    long evaluations() {
        return evaluations.get();
    }

    public double at(String v, double x) {
        env.set(v, new calc.engine.Decimal(x));
        return value();
    }

    public double at(String v1, double x1, String v2, double x2) {
        env.set(v1, new calc.engine.Decimal(x1));
        env.set(v2, new calc.engine.Decimal(x2));
        return value();
    }

    public boolean finiteAt(String v, double x) {
        return !Double.isNaN(at(v, x));
    }
}
