package calc.engine.display;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds a {@link DisplayNode} tree from a linear expression string. Tolerant of
 * incomplete input (unbalanced parentheses, trailing operators) so it can run on
 * every keystroke while the user is typing.
 *
 * <p>Recognised structures: stacked fractions ({@code /}), radicals
 * ({@code sqrt}, {@code cbrt}, {@code root}), powers ({@code ^}) rendered as
 * superscripts, scientific notation ({@code E}), postfix operators
 * ({@code !}, {@code °}, {@code %}) and ordinary function calls. Everything else
 * becomes literal text.
 */
public final class DisplayBuilder {

    private DisplayBuilder() {
    }

    public static DisplayNode build(String expr) {
        if (expr == null || expr.isEmpty()) {
            return new DisplayNode.Row(List.of());
        }
        return new Parser(lex(expr)).parseSequence();
    }

    // ---------------------------------------------------------------- lexer

    private enum Kind { NUM, IDENT, OP, LPAREN, RPAREN, COMMA, POSTFIX, UNDERSCORE, LBRACE, RBRACE, EOF }

    private record Tok(Kind kind, String text, int start) {
        int end() {
            return start + text.length();
        }
    }

    private static List<Tok> lex(String s) {
        List<Tok> out = new ArrayList<>();
        int i = 0;
        int n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (Character.isDigit(c) || c == '.') {
                int j = i;
                while (j < n && (Character.isDigit(s.charAt(j)) || s.charAt(j) == '.')) {
                    j++;
                }
                if (j < n && s.charAt(j) == 'E') {
                    int k = j + 1;
                    if (k < n && (s.charAt(k) == '+' || s.charAt(k) == '-')) {
                        k++;
                    }
                    if (k < n && Character.isDigit(s.charAt(k))) {
                        while (k < n && Character.isDigit(s.charAt(k))) {
                            k++;
                        }
                        j = k;
                    }
                }
                out.add(new Tok(Kind.NUM, s.substring(i, j), i));
                i = j;
                continue;
            }
            if (Character.isLetter(c)) {
                int j = i + 1;
                while (j < n && Character.isLetterOrDigit(s.charAt(j))) {
                    j++;
                }
                out.add(new Tok(Kind.IDENT, s.substring(i, j), i));
                i = j;
                continue;
            }
            switch (c) {
                case '(' -> out.add(new Tok(Kind.LPAREN, "(", i));
                case ')' -> out.add(new Tok(Kind.RPAREN, ")", i));
                case ',' -> out.add(new Tok(Kind.COMMA, ",", i));
                case '_' -> out.add(new Tok(Kind.UNDERSCORE, "_", i));
                case '{' -> out.add(new Tok(Kind.LBRACE, "{", i));
                case '}' -> out.add(new Tok(Kind.RBRACE, "}", i));
                case '+', '-' -> out.add(new Tok(Kind.OP, String.valueOf(c), i));
                case '*' , '×', '·' -> out.add(new Tok(Kind.OP, "*", i));
                case '/', '÷' -> out.add(new Tok(Kind.OP, "/", i));
                case '^' -> out.add(new Tok(Kind.OP, "^", i));
                case '\u2212' -> out.add(new Tok(Kind.OP, "-", i)); // unicode minus
                case '=', '\u2248', '<', '>' -> out.add(new Tok(Kind.OP, String.valueOf(c), i));
                case '!', '°', '%' -> out.add(new Tok(Kind.POSTFIX, String.valueOf(c), i));
                default -> out.add(new Tok(Kind.IDENT, String.valueOf(c), i));
            }
            i++;
        }
        out.add(new Tok(Kind.EOF, "", n));
        return out;
    }

    // --------------------------------------------------------------- parser

    private static final class Parser {
        private final List<Tok> toks;
        private int p;

        Parser(List<Tok> toks) {
            this.toks = toks;
        }

        private Tok peek() {
            return toks.get(p);
        }

        private Tok next() {
            return toks.get(p++);
        }

        private boolean atOp(String op) {
            Tok t = peek();
            return t.kind() == Kind.OP && t.text().equals(op);
        }

        DisplayNode parseSequence() {
            return parseAdditive();
        }

        private DisplayNode parseAdditive() {
            List<DisplayNode> parts = new ArrayList<>();
            parts.add(parseMultiplicative());
            while (atOp("+") || atOp("-") || atOp("=") || atOp("≈")
                    || atOp("<") || atOp(">")) {
                Tok op = next();
                parts.add(new DisplayNode.Text(op.text(), op.start()));
                parts.add(parseMultiplicative());
            }
            return row(parts);
        }

        private DisplayNode parseMultiplicative() {
            DisplayNode left = parseUnary();
            while (true) {
                if (atOp("*")) {
                    Tok op = next();
                    left = row(List.of(left, new DisplayNode.Text("×", op.start()), parseUnary()));
                } else if (atOp("/")) {
                    next();
                    left = new DisplayNode.Frac(left, parseUnary());
                } else if (startsPrimary()) {
                    left = row(List.of(left, parseUnary()));
                } else {
                    return left;
                }
            }
        }

        private boolean startsPrimary() {
            Kind k = peek().kind();
            return k == Kind.NUM || k == Kind.IDENT || k == Kind.LPAREN;
        }

        private DisplayNode parseUnary() {
            if (atOp("+") || atOp("-")) {
                Tok op = next();
                return row(List.of(new DisplayNode.Text(op.text(), op.start()), parseUnary()));
            }
            return parsePower();
        }

        private DisplayNode parsePower() {
            DisplayNode base = parsePostfix();
            if (atOp("^")) {
                next();
                DisplayNode exp = unwrap(parsePowerOperand());
                return new DisplayNode.Pow(base, exp);
            }
            return base;
        }

        private DisplayNode parsePowerOperand() {
            if (atOp("+") || atOp("-")) {
                Tok op = next();
                return row(List.of(new DisplayNode.Text(op.text(), op.start()), parsePowerOperand()));
            }
            return parsePower();
        }

        private DisplayNode parsePostfix() {
            DisplayNode n = parseSubscript(parsePrimary());
            while (peek().kind() == Kind.POSTFIX) {
                Tok t = next();
                n = row(List.of(n, new DisplayNode.Text(t.text(), t.start())));
            }
            return n;
        }

        /** Attaches a subscript {@code base_index} or {@code base_{...}}. */
        private DisplayNode parseSubscript(DisplayNode base) {
            if (peek().kind() != Kind.UNDERSCORE) {
                return base;
            }
            Tok us = next();
            DisplayNode index;
            if (peek().kind() == Kind.LBRACE) {
                next();
                index = parseSequence();
                if (peek().kind() == Kind.RBRACE) {
                    next();
                }
            } else if (peek().kind() == Kind.EOF) {
                Tok eof = peek();
                index = new DisplayNode.Text("", eof.start());
            } else {
                index = parsePrimary();
            }
            return new DisplayNode.Sub(base, index);
        }

        private DisplayNode parsePrimary() {
            Tok t = peek();
            switch (t.kind()) {
                case NUM -> {
                    next();
                    return number(t);
                }
                case IDENT -> {
                    next();
                    if (peek().kind() == Kind.LPAREN) {
                        return functionCall(t);
                    }
                    return constant(t);
                }
                case LPAREN -> {
                    Tok lp = next();
                    DisplayNode inner = parseSequence();
                    if (peek().kind() == Kind.RPAREN) {
                        Tok rp = next();
                        return new DisplayNode.Group(inner, lp.start(), rp.end());
                    }
                    return new DisplayNode.Group(inner, lp.start(), inner.end());
                }
                case EOF, RPAREN, COMMA, OP, UNDERSCORE, LBRACE, RBRACE -> {
                    return new DisplayNode.Text("", t.start());
                }
                default -> {
                    Tok x = next();
                    return new DisplayNode.Text(x.text(), x.start());
                }
            }
        }

        private DisplayNode number(Tok t) {
            String text = t.text();
            int e = text.indexOf('E');
            if (e <= 0 || e == text.length() - 1) {
                return new DisplayNode.Text(text, t.start());
            }
            String mantissa = text.substring(0, e);
            String exp = text.substring(e + 1);
            return new DisplayNode.Sci(
                    new DisplayNode.Text(mantissa, t.start()),
                    new DisplayNode.Text(exp, t.start() + e + 1));
        }

        /**
         * A bare identifier. Named constants ({@code pi}/{@code π}) display as
         * their glyph and are caret-atomic; everything else is plain text.
         */
        private DisplayNode constant(Tok t) {
            String name = t.text();
            String glyph = switch (name.toLowerCase(java.util.Locale.ROOT)) {
                case "pi", "\u03c0" -> "\u03c0";
                default -> null;
            };
            if (glyph != null) {
                return new DisplayNode.Const(glyph, name, t.start());
            }
            return new DisplayNode.Text(name, t.start());
        }

        private DisplayNode functionCall(Tok name) {
            next(); // consume '('
            List<DisplayNode> args = new ArrayList<>();
            if (peek().kind() != Kind.RPAREN) {
                args.add(parseSequence());
                while (peek().kind() == Kind.COMMA) {
                    next();
                    if (peek().kind() == Kind.RPAREN || peek().kind() == Kind.EOF) {
                        break;
                    }
                    args.add(parseSequence());
                }
            }
            int end = peek().kind() == Kind.RPAREN ? next().end()
                    : (args.isEmpty() ? name.end() : args.get(args.size() - 1).end());
            return buildFunction(name.text(), args, name.start(), end);
        }

        private DisplayNode buildFunction(String name, List<DisplayNode> args, int start, int end) {
            switch (name) {
                case "sqrt":
                    if (args.size() == 1) {
                        return new DisplayNode.Root(args.get(0), null, start, end);
                    }
                    break;
                case "cbrt":
                    if (args.size() == 1) {
                        return new DisplayNode.Root(args.get(0),
                                new DisplayNode.CubeIndex(start), start, end);
                    }
                    break;
                case "root":
                    if (args.size() == 2) {
                        return new DisplayNode.Root(args.get(1), args.get(0), start, end);
                    }
                    break;
                case "abs":
                    if (args.size() == 1) {
                        return new DisplayNode.Delimited(args.get(0), "|", start, end);
                    }
                    break;
                default:
                    break;
            }
            String glyph = switch (name) {
                case "sum" -> "Σ";
                case "prod" -> "Π";
                case "integral" -> "∫";
                case "deriv" -> "d/dx";
                default -> null;
            };
            if (glyph != null) {
                return new DisplayNode.BigOp(glyph, name, args, start, end);
            }
            return row(List.of(
                    new DisplayNode.Fn(name, start),
                    new DisplayNode.Group(joinArgs(args), start + name.length(), end)));
        }

        private DisplayNode joinArgs(List<DisplayNode> args) {
            List<DisplayNode> parts = new ArrayList<>();
            for (int i = 0; i < args.size(); i++) {
                if (i > 0) {
                    parts.add(new DisplayNode.Text(",", args.get(i).start()));
                }
                parts.add(args.get(i));
            }
            return row(parts);
        }
    }

    private static DisplayNode unwrap(DisplayNode n) {
        return n instanceof DisplayNode.Group g ? g.inner() : n;
    }

    private static DisplayNode row(List<DisplayNode> parts) {
        if (parts.size() == 1) {
            return parts.get(0);
        }
        return new DisplayNode.Row(parts);
    }
}
