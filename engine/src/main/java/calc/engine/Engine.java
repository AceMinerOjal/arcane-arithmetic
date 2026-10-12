package calc.engine;

import calc.engine.ast.Node;

import java.util.List;

/**
 * Entry facade for COMPUTE: string -> Number. Shared by all callers (table,
 * solver, graph) so there is exactly one parser and one evaluator.
 */
public final class Engine {

    private Engine() {}

    public static Number calculate(String expr, Environment env) {
        List<Token> toks = new Lexer(expr).lex();
        Node ast = new Parser(toks).parse();
        Number result = ast.eval(env);
        env.setResult(result);
        return result;
    }
}