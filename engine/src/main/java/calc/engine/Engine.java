package calc.engine;

import calc.engine.ast.Node;

import java.util.List;

/**
 * Entry facade for COMPUTE: string -> Number. Shared by all callers (table,
 * solver, graph) so there is exactly one parser and one evaluator.
 */
public final class Engine {

    private Engine() {}

    /** Parses and evaluates; commits the result to Ans/PreAns (a finished calculation). */
    public static Number calculate(String expr, Environment env) {
        Number result = evaluate(expr, env);
        env.setResult(result);
        return result;
    }

    /** Parses and evaluates without touching Ans/PreAns — for live preview. */
    public static Number evaluate(String expr, Environment env) {
        List<Token> toks = new Lexer(expr).lex();
        Node ast = new Parser(toks).parse();
        return ast.eval(env);
    }
}