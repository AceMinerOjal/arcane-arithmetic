package calc.engine;

import calc.engine.ast.BinOp;
import calc.engine.ast.Call;
import calc.engine.ast.Node;
import calc.engine.ast.Num;
import calc.engine.ast.Postfix;
import calc.engine.ast.UnaryOp;
import calc.engine.ast.Var;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/**
 * Pratt / precedence-climbing parser (guide section 2.3). Precedence low->high:
 * | ; + - ; * / (and implicit mult); unary - + ; ^ (right); postfix ! % deg;
 * primary/call. Locks the 991EX semantics: 2^3^2 = 512, -2^2 = -4.
 */
public final class Parser {

    private final List<Token> toks;
    private int p;
    private TokenType lastPrimary = TokenType.EOF;
    private int depth;

    private static final int MAX_DEPTH = 2000;

    public Parser(List<Token> toks) {
        this.toks = toks;
    }

    public Node parse() {
        depth = 0;
        Node n = parsePipe();
        if (peek().type() != TokenType.EOF) {
            throw new CalcException(CalcException.Kind.SYNTAX, "Syntax ERROR");
        }
        return n;
    }

    private void checkDepth() {
        if (depth++ > MAX_DEPTH) {
            throw new CalcException(CalcException.Kind.STACK, "Stack ERROR");
        }
    }

    private void decDepth() {
        depth = Math.max(0, depth - 1);
    }

    private Token peek() {
        return toks.get(Math.min(p, toks.size() - 1));
    }

    private Token advance() {
        Token t = peek();
        if (t.type() != TokenType.EOF) {
            p++;
        }
        return t;
    }

    private boolean match(String op) {
        if (peek().isOperator(op)) {
            advance();
            return true;
        }
        return false;
    }

    private Node parsePipe() {
        checkDepth();
        Node l = parseAddSub();
        while (match("|")) {
            Node r = parseAddSub();
            l = new BinOp("|", l, r);
        }
        decDepth();
        return l;
    }

    private Node parseAddSub() {
        Node l = parseMulDiv();
        while (true) {
            if (match("+")) {
                l = new BinOp("+", l, parseMulDiv());
            } else if (match("-")) {
                l = new BinOp("-", l, parseMulDiv());
            } else {
                break;
            }
        }
        return l;
    }

    private Node parseMulDiv() {
        Node l = parseCombin();
        while (true) {
            if (match("*")) {
                l = new BinOp("*", l, parseCombin());
            } else if (match("/")) {
                l = new BinOp("/", l, parseCombin());
            } else if (startsFactor()) {
                l = new BinOp("*", l, parseCombin());
            } else {
                break;
            }
        }
        return l;
    }

    /** nPr (P) and nCr (C) bind tighter than * / but looser than unary minus. */
    private Node parseCombin() {
        Node l = parseUnary();
        while (true) {
            if (match("P")) {
                l = new Call("npr", List.of(l, parseUnary()));
            } else if (match("C")) {
                l = new Call("ncr", List.of(l, parseUnary()));
            } else {
                break;
            }
        }
        return l;
    }

    private Node parseUnary() {
        if (match("-")) {
            return new UnaryOp("-", parseUnary());
        }
        if (match("+")) {
            return new UnaryOp("+", parseUnary());
        }
        return parsePow();
    }

    private Node parsePow() {
        Node l = parsePostfix();
        while (match("^")) {
            Node r = parseUnary();
            l = new BinOp("^", l, r);
        }
        return l;
    }

    private Node parsePostfix() {
        Node n = parsePrimary();
        while (peek().type() == TokenType.POSTFIX) {
            Token t = advance();
            n = new Postfix(t.text(), n);
            lastPrimary = TokenType.POSTFIX;
        }
        return n;
    }

    private Node parsePrimary() {
        checkDepth();
        Token t = peek();
        switch (t.type()) {
            case NUMBER -> {
                advance();
                lastPrimary = TokenType.NUMBER;
                String text = t.text();
                if (!text.contains(".") && !text.contains("E")) {
                    try {
                        return new Num(Rational.ofLong(Long.parseLong(text)));
                    } catch (NumberFormatException e) {
                        return new Num(new Rational(new BigInteger(text), BigInteger.ONE));
                    }
                }
                return new Num(Numbers.checked(t.number()));
            }
            case LPAREN -> {
                advance();
                Node inner = parsePipe();
                expect(TokenType.RPAREN);
                lastPrimary = TokenType.RPAREN;
                return inner;
            }
            case ANS -> {
                advance();
                lastPrimary = TokenType.ANS;
                return new Var("Ans");
            }
            case PREANS -> {
                advance();
                lastPrimary = TokenType.PREANS;
                return new Var("PreAns");
            }
            case MEMORY -> {
                advance();
                lastPrimary = TokenType.MEMORY;
                return new Var("M");
            }
            case IDENT -> {
                advance();
                lastPrimary = TokenType.IDENT;
                return identOrCall(t);
            }
            default -> throw new CalcException(CalcException.Kind.SYNTAX, "Syntax ERROR");
        }
    }

    private Node identOrCall(Token t) {
        String name = t.text();
        if (Functions.isFunction(name)) {
            if (peek().type() == TokenType.LPAREN) {
                return parseCall(name);
            }
            if (startsFactor()) {
                Node arg = parseUnary();
                return new Call(name, List.of(arg));
            }
            if (Functions.acceptsZero(name)) {
                return new Call(name, List.of());
            }
            throw new CalcException(CalcException.Kind.SYNTAX, "Syntax ERROR");
        }
        return new Var(name);
    }

    private Node parseCall(String name) {
        expect(TokenType.LPAREN);
        List<Node> args = new ArrayList<>();
        if (peek().type() != TokenType.RPAREN) {
            args.add(parsePipe());
            while (peek().type() == TokenType.COMMA) {
                advance();
                args.add(parsePipe());
            }
        }
        expect(TokenType.RPAREN);
        lastPrimary = TokenType.RPAREN;
        return new Call(name, args);
    }

    private boolean startsFactor() {
        Token t = peek();
        if (t.type() == TokenType.NUMBER && lastPrimary == TokenType.NUMBER) {
            return false;
        }
        return switch (t.type()) {
            case NUMBER, IDENT, LPAREN, ANS, PREANS, MEMORY -> true;
            default -> false;
        };
    }

    private void expect(TokenType type) {
        if (peek().type() != type) {
            throw new CalcException(CalcException.Kind.SYNTAX, "Syntax ERROR");
        }
        advance();
    }
}