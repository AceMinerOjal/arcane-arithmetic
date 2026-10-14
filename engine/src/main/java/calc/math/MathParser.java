package calc.math;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Parses a math string into a {@link MathNode} tree. Accepts a practical subset
 * of LaTeX ({@code \frac}, {@code \sqrt}, {@code \left...\right}, big operators,
 * matrices, Greek and symbol commands) and the calculator's own plain input
 * ({@code sin(x)}, {@code sqrt(x)}, {@code x^2}, {@code pi}, unicode operators),
 * so one renderer can present both.
 */
public final class MathParser {

    private final List<Tok> toks;
    private int pos;

    private MathParser(List<Tok> toks) {
        this.toks = toks;
    }

    /** Parses {@code source}; never null (an empty string yields an empty row). */
    public static MathNode parse(String source) {
        MathParser p = new MathParser(lex(source == null ? "" : source));
        List<MathNode> items = p.parseRow(Stop.NONE);
        return new MathNode.Row(items);
    }

    // ------------------------------------------------------------------ lexer

    private enum Stop { NONE, RBRACE, RPAREN, RBRACKET, CELL, END }

    private record Tok(String kind, String text) {
    }

    private static final Map<String, String> GREEK = Map.ofEntries(
            Map.entry("alpha", "\u03b1"), Map.entry("beta", "\u03b2"),
            Map.entry("gamma", "\u03b3"), Map.entry("delta", "\u03b4"),
            Map.entry("epsilon", "\u03b5"), Map.entry("varepsilon", "\u03b5"),
            Map.entry("zeta", "\u03b6"), Map.entry("eta", "\u03b7"),
            Map.entry("theta", "\u03b8"), Map.entry("vartheta", "\u03d1"),
            Map.entry("iota", "\u03b9"), Map.entry("kappa", "\u03ba"),
            Map.entry("lambda", "\u03bb"), Map.entry("mu", "\u03bc"),
            Map.entry("nu", "\u03bd"), Map.entry("xi", "\u03be"),
            Map.entry("pi", "\u03c0"), Map.entry("varpi", "\u03d6"),
            Map.entry("rho", "\u03c1"), Map.entry("sigma", "\u03c3"),
            Map.entry("varsigma", "\u03c2"), Map.entry("tau", "\u03c4"),
            Map.entry("upsilon", "\u03c5"), Map.entry("phi", "\u03c6"),
            Map.entry("varphi", "\u03c6"), Map.entry("chi", "\u03c7"),
            Map.entry("psi", "\u03c8"), Map.entry("omega", "\u03c9"),
            Map.entry("Gamma", "\u0393"), Map.entry("Delta", "\u0394"),
            Map.entry("Theta", "\u0398"), Map.entry("Lambda", "\u039b"),
            Map.entry("Xi", "\u039e"), Map.entry("Pi", "\u03a0"),
            Map.entry("Sigma", "\u03a3"), Map.entry("Upsilon", "\u03a5"),
            Map.entry("Phi", "\u03a6"), Map.entry("Psi", "\u03a8"),
            Map.entry("Omega", "\u03a9"));

    /** Named operators set upright, e.g. {@code \sin}. */
    private static final java.util.Set<String> FUNCTIONS = java.util.Set.of(
            "sin", "cos", "tan", "cot", "sec", "csc",
            "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh", "coth",
            "log", "ln", "lg", "exp", "det", "dim", "gcd", "lcm", "mod",
            "max", "min", "sup", "inf", "arg", "deg", "Pr", "sgn");

    /** Commands replaced by a single symbol glyph. */
    private static final Map<String, String> SYMBOLS = Map.ofEntries(
            Map.entry("cdot", "\u22c5"), Map.entry("times", "\u00d7"),
            Map.entry("div", "\u00f7"), Map.entry("pm", "\u00b1"),
            Map.entry("mp", "\u2213"), Map.entry("ast", "\u2217"),
            Map.entry("le", "\u2264"), Map.entry("leq", "\u2264"),
            Map.entry("ge", "\u2265"), Map.entry("geq", "\u2265"),
            Map.entry("ne", "\u2260"), Map.entry("neq", "\u2260"),
            Map.entry("approx", "\u2248"), Map.entry("equiv", "\u2261"),
            Map.entry("to", "\u2192"), Map.entry("rightarrow", "\u2192"),
            Map.entry("leftarrow", "\u2190"), Map.entry("leftrightarrow", "\u2194"),
            Map.entry("infty", "\u221e"), Map.entry("partial", "\u2202"),
            Map.entry("nabla", "\u2207"), Map.entry("forall", "\u2200"),
            Map.entry("exists", "\u2203"), Map.entry("in", "\u2208"),
            Map.entry("notin", "\u2209"), Map.entry("subset", "\u2282"),
            Map.entry("subseteq", "\u2286"), Map.entry("cup", "\u222a"),
            Map.entry("cap", "\u2229"), Map.entry("emptyset", "\u2205"),
            Map.entry("angle", "\u2220"), Map.entry("perp", "\u27c2"),
            Map.entry("parallel", "\u2225"), Map.entry("sim", "\u223c"),
            Map.entry("propto", "\u221d"), Map.entry("ldots", "\u2026"),
            Map.entry("cdots", "\u22ef"), Map.entry("degree", "\u00b0"));

    private static final Map<String, String> BIG = Map.ofEntries(
            Map.entry("sum", "\u2211"), Map.entry("prod", "\u220f"),
            Map.entry("coprod", "\u2210"), Map.entry("int", "\u222b"),
            Map.entry("iint", "\u222c"), Map.entry("iiint", "\u222d"),
            Map.entry("oint", "\u222e"), Map.entry("bigcup", "\u22c3"),
            Map.entry("bigcap", "\u22c2"), Map.entry("bigoplus", "\u2a01"),
            Map.entry("bigotimes", "\u2a02"), Map.entry("lim", "lim"),
            Map.entry("limsup", "lim sup"), Map.entry("liminf", "lim inf"),
            Map.entry("sup", "sup"), Map.entry("inf", "inf"),
            Map.entry("max", "max"), Map.entry("min", "min"));

    private static List<Tok> lex(String s) {
        List<Tok> out = new ArrayList<>();
        int i = 0;
        int n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                i++;
                continue;
            }
            if (c == '\\') {
                if (i + 1 >= n) {
                    i++;
                    continue;
                }
                char d = s.charAt(i + 1);
                if (Character.isLetter(d)) {
                    int j = i + 1;
                    while (j < n && Character.isLetter(s.charAt(j))) {
                        j++;
                    }
                    out.add(new Tok("cmd", s.substring(i + 1, j)));
                    i = j;
                } else {
                    switch (d) {
                        case '\\' -> out.add(new Tok("rowsep", "\\\\"));
                        case '{' -> out.add(new Tok("char", "{"));
                        case '}' -> out.add(new Tok("char", "}"));
                        case ',', ';', ':', ' ' -> out.add(new Tok("space", " "));
                        case '!' -> { /* negative space: ignore */ }
                        default -> out.add(new Tok("char", String.valueOf(d)));
                    }
                    i += 2;
                }
                continue;
            }
            switch (c) {
                case '{' -> { out.add(new Tok("lb", "{")); i++; }
                case '}' -> { out.add(new Tok("rb", "}")); i++; }
                case '(' -> { out.add(new Tok("lp", "(")); i++; }
                case ')' -> { out.add(new Tok("rp", ")")); i++; }
                case '[' -> { out.add(new Tok("lbk", "[")); i++; }
                case ']' -> { out.add(new Tok("rbk", "]")); i++; }
                case '^' -> { out.add(new Tok("caret", "^")); i++; }
                case '_' -> { out.add(new Tok("under", "_")); i++; }
                case '&' -> { out.add(new Tok("amp", "&")); i++; }
                default -> {
                    if (Character.isDigit(c) || c == '.') {
                        int j = i;
                        while (j < n && (Character.isDigit(s.charAt(j)) || s.charAt(j) == '.')) {
                            j++;
                        }
                        out.add(new Tok("num", s.substring(i, j)));
                        i = j;
                    } else if (c < 128 && Character.isLetter(c)) {
                        int j = i;
                        while (j < n && s.charAt(j) < 128 && Character.isLetter(s.charAt(j))) {
                            j++;
                        }
                        out.add(new Tok("word", s.substring(i, j)));
                        i = j;
                    } else {
                        out.add(new Tok("char", String.valueOf(c)));
                        i++;
                    }
                }
            }
        }
        out.add(new Tok("eof", ""));
        return out;
    }

    // ----------------------------------------------------------------- parser

    private Tok peek() {
        return toks.get(pos);
    }

    private Tok next() {
        return toks.get(pos++);
    }

    private boolean at(String kind) {
        return peek().kind().equals(kind);
    }

    private void expect(String kind) {
        if (at(kind)) {
            pos++;
        }
    }

    private List<MathNode> parseRow(Stop stop) {
        List<MathNode> items = new ArrayList<>();
        while (true) {
            String k = peek().kind();
            if (k.equals("eof")) {
                break;
            }
            if (k.equals("cmd") && (peek().text().equals("right")
                    || peek().text().equals("end"))) {
                break;
            }
            if (k.equals("rb") || k.equals("rp") || k.equals("rbk")
                    || k.equals("amp") || k.equals("rowsep")) {
                break;
            }
            MathNode base = parseItem();
            if (base != null) {
                items.add(parseScripts(base));
            }
        }
        return foldFractions(items);
    }

    /**
     * Folds {@code a / b} into a stacked {@link MathNode.Fraction} so plain
     * calculator input (e.g. a result of {@code 1/2}) typesets the way GeoGebra
     * renders it, matching the {@code DisplayNode} path used by the editable
     * line. Folding is left-associative and pairs the operand immediately before
     * the slash with the operand immediately after it.
     */
    private static List<MathNode> foldFractions(List<MathNode> items) {
        if (items.size() < 3) {
            return items;
        }
        List<MathNode> out = new ArrayList<>(items.size());
        int i = 0;
        while (i < items.size()) {
            MathNode it = items.get(i);
            if (isSlash(it) && !out.isEmpty() && i + 1 < items.size()) {
                MathNode num = out.remove(out.size() - 1);
                MathNode den = items.get(i + 1);
                out.add(new MathNode.Fraction(num, den));
                i += 2;
            } else {
                out.add(it);
                i++;
            }
        }
        return out;
    }

    private static boolean isSlash(MathNode n) {
        return n instanceof MathNode.Atom a
                && a.kind() == MathNode.Kind.OP
                && a.text().equals("/");
    }

    private MathNode parseScripts(MathNode base) {
        MathNode sub = null;
        MathNode sup = null;
        boolean any = false;
        while (at("caret") || at("under")) {
            boolean up = at("caret");
            next();
            MathNode arg = parseOperand();
            if (arg == null) {
                continue;
            }
            any = true;
            if (up && sup == null) {
                sup = arg;
            } else if (!up && sub == null) {
                sub = arg;
            }
        }
        if (!any) {
            return base;
        }
        if (base instanceof MathNode.BigOp op && op.sub() == null && op.sup() == null) {
            // Scripts attached to a big operator become its limits.
            return new MathNode.BigOp(op.op(), sub, sup, op.limits());
        }
        return new MathNode.Script(base, sub, sup);
    }

    /** A script argument: a braced group, or a single item. */
    private MathNode parseOperand() {
        if (at("lb")) {
            return parseGroup();
        }
        return parseItem();
    }

    private MathNode parseGroup() {
        expect("lb");
        List<MathNode> items = parseRow(Stop.RBRACE);
        expect("rb");
        return new MathNode.Row(items);
    }

    private MathNode parseItem() {
        Tok t = peek();
        switch (t.kind()) {
            case "lb":
                return parseGroup();
            case "lp":
                return parseFencedPlain("lp", "rp", "(", ")");
            case "lbk":
                return parseFencedPlain("lbk", "rbk", "[", "]");
            case "cmd":
                return parseCommand();
            case "num":
                next();
                return MathNode.Atom.of(t.text(), MathNode.Kind.NUM);
            case "word":
                next();
                return parseWord(t.text());
            case "char":
                next();
                return parseChar(t.text());
            case "space":
                next();
                return MathNode.Atom.of(" ", MathNode.Kind.SPACE);
            default:
                next();
                return null;
        }
    }

    private MathNode parseFencedPlain(String open, String close, String l, String r) {
        expect(open);
        List<MathNode> items = parseRow(close.equals("rp") ? Stop.RPAREN : Stop.RBRACKET);
        expect(close);
        return new MathNode.Fenced(l, r, new MathNode.Row(items));
    }

    private MathNode parseWord(String word) {
        if (word.equals("sqrt")) {
            MathNode index = null;
            if (at("lbk")) {
                next();
                index = new MathNode.Row(parseRow(Stop.RBRACKET));
                expect("rbk");
            }
            MathNode body = parseOperand();
            return new MathNode.Radical(index, bodyOrEmpty(body));
        }
        if (word.equals("abs")) {
            return new MathNode.Fenced("|", "|", bodyOrEmpty(parseOperand()));
        }
        if (word.equals("pi") || word.equals("Pi")) {
            return MathNode.Atom.of("\u03c0", MathNode.Kind.SYMBOL);
        }
        if (word.equals("theta")) {
            return MathNode.Atom.of("\u03b8", MathNode.Kind.SYMBOL);
        }
        if (GREEK.containsKey(word)) {
            return MathNode.Atom.of(GREEK.get(word), MathNode.Kind.SYMBOL);
        }
        if (FUNCTIONS.contains(word)) {
            return new MathNode.Atom(word, MathNode.Kind.FUNC, "rm");
        }
        if (word.length() == 1) {
            return MathNode.Atom.of(word, MathNode.Kind.IDENT);
        }
        // A run of letters that is not a function name reads as a product.
        List<MathNode> letters = new ArrayList<>();
        for (int i = 0; i < word.length(); i++) {
            letters.add(MathNode.Atom.of(String.valueOf(word.charAt(i)), MathNode.Kind.IDENT));
        }
        return new MathNode.Row(letters);
    }

    private static MathNode bodyOrEmpty(MathNode n) {
        return n == null ? new MathNode.Row(List.of()) : n;
    }

    private MathNode parseChar(String c) {
        return switch (c) {
            case "+", "-", "=", "<", ">", "*", "/", "!" -> {
                if (c.equals("=")) {
                    yield MathNode.Atom.of("=", MathNode.Kind.REL);
                }
                if (c.equals("<") || c.equals(">")) {
                    yield MathNode.Atom.of(c, MathNode.Kind.REL);
                }
                if (c.equals("*")) {
                    yield MathNode.Atom.of("\u22c5", MathNode.Kind.OP);
                }
                yield MathNode.Atom.of(c, MathNode.Kind.OP);
            }
            case "," , ";" -> MathNode.Atom.of(c, MathNode.Kind.PUNCT);
            case "\u221a" -> new MathNode.Radical(null, bodyOrEmpty(parseOperand()));
            case "\u222b", "\u222c", "\u222d", "\u222e" ->
                    new MathNode.BigOp(c, null, null, false);
            case "\u2211" -> new MathNode.BigOp(c, null, null, true);
            case "\u220f" -> new MathNode.BigOp(c, null, null, true);
            case "\u03c0", "\u03b8", "\u03b1", "\u03b2", "\u03b3", "\u03bb",
                 "\u03bc", "\u03c6", "\u03c9", "\u0394", "\u221e" ->
                    MathNode.Atom.of(c, MathNode.Kind.SYMBOL);
            case "\u2264", "\u2265", "\u2260", "\u2248" ->
                    MathNode.Atom.of(c, MathNode.Kind.REL);
            case "\u2212" -> MathNode.Atom.of("-", MathNode.Kind.OP);
            case "\u00d7" -> MathNode.Atom.of("\u00d7", MathNode.Kind.OP);
            case "\u00f7" -> MathNode.Atom.of("\u00f7", MathNode.Kind.OP);
            default -> MathNode.Atom.of(c, MathNode.Kind.OP);
        };
    }

    private MathNode parseCommand() {
        String name = next().text();
        switch (name) {
            case "frac", "dfrac", "tfrac":
                return parseFraction(name);
            case "sqrt":
                return parseSqrt();
            case "left":
                return parseLeftRight();
            case "text", "mathrm", "operatorname":
                return parseText();
            case "begin":
                return parseEnvironment();
            case "overline":
                return new MathNode.Styled(bodyOrEmpty(parseOperand()), 1, true);
            default:
                break;
        }
        if (BIG.containsKey(name)) {
            boolean limits = !name.startsWith("int");
            return new MathNode.BigOp(BIG.get(name), null, null, limits);
        }
        if (GREEK.containsKey(name)) {
            return MathNode.Atom.of(GREEK.get(name), MathNode.Kind.SYMBOL);
        }
        if (SYMBOLS.containsKey(name)) {
            return MathNode.Atom.of(SYMBOLS.get(name), MathNode.Kind.SYMBOL);
        }
        if (FUNCTIONS.contains(name)) {
            return new MathNode.Atom(name, MathNode.Kind.FUNC, "rm");
        }
        // Unknown command: show its name upright so nothing is silently lost.
        return new MathNode.Atom(name, MathNode.Kind.FUNC, "rm");
    }

    private MathNode parseFraction(String name) {
        MathNode num = at("lb") ? parseGroup() : bodyOrEmpty(parseItem());
        MathNode den = at("lb") ? parseGroup() : bodyOrEmpty(parseItem());
        return new MathNode.Fraction(num, den);
    }

    private MathNode parseSqrt() {
        MathNode index = null;
        if (at("lbk")) {
            next();
            index = new MathNode.Row(parseRow(Stop.RBRACKET));
            expect("rbk");
        }
        MathNode body = parseOperand();
        return new MathNode.Radical(index, bodyOrEmpty(body));
    }

    private MathNode parseText() {
        StringBuilder sb = new StringBuilder();
        if (at("lb")) {
            next();
            int depth = 1;
            while (!at("eof") && depth > 0) {
                Tok t = next();
                if (t.kind().equals("lb")) {
                    depth++;
                } else if (t.kind().equals("rb")) {
                    depth--;
                    if (depth == 0) {
                        break;
                    }
                }
                sb.append(raw(t));
            }
        } else {
            MathNode n = parseItem();
            sb.append(n);
        }
        return new MathNode.Styled(MathNode.Atom.of(sb.toString(), MathNode.Kind.TEXT), 1, true);
    }

    private static String raw(Tok t) {
        return switch (t.kind()) {
            case "cmd" -> "\\" + t.text();
            case "space" -> " ";
            default -> t.text();
        };
    }

    private MathNode parseLeftRight() {
        String left = readDelim();
        List<MathNode> items = parseRow(Stop.NONE);
        String right = "";
        if (at("cmd") && peek().text().equals("right")) {
            next();
            right = readDelim();
        }
        return new MathNode.Fenced(left, right, new MathNode.Row(items));
    }

    private String readDelim() {
        if (at("lp")) {
            next();
            return "(";
        }
        if (at("rp")) {
            next();
            return ")";
        }
        if (at("lbk")) {
            next();
            return "[";
        }
        if (at("rbk")) {
            next();
            return "]";
        }
        if (at("char")) {
            String c = next().text();
            return c.equals(".") ? null : c;
        }
        if (at("cmd")) {
            String c = next().text();
            return switch (c) {
                case "lbrace" -> "{";
                case "rbrace" -> "}";
                case "langle" -> "\u27e8";
                case "rangle" -> "\u27e9";
                case "vert", "mid" -> "|";
                case "Vert" -> "\u2016";
                default -> "";
            };
        }
        if (at("lb")) {
            next();
            return "{";
        }
        return "";
    }

    private MathNode parseEnvironment() {
        expect("lb");
        String env = at("word") ? next().text() : "";
        expect("rb");
        List<List<MathNode>> rows = new ArrayList<>();
        List<MathNode> cell = new ArrayList<>();
        boolean any = false;
        while (!at("eof")) {
            if (at("cmd") && peek().text().equals("end")) {
                break;
            }
            if (at("amp")) {
                next();
                continue;
            }
            if (at("rowsep")) {
                next();
                rows.add(cell);
                cell = new ArrayList<>();
                any = true;
                continue;
            }
            MathNode item = parseItem();
            if (item != null) {
                cell.add(parseScripts(item));
                any = true;
            }
        }
        rows.add(cell);
        if (at("cmd") && peek().text().equals("end")) {
            next();
            expect("lb");
            if (at("word")) {
                next();
            }
            expect("rb");
        }
        String l;
        String r;
        switch (env) {
            case "pmatrix" -> { l = "("; r = ")"; }
            case "bmatrix" -> { l = "["; r = "]"; }
            case "Bmatrix" -> { l = "{"; r = "}"; }
            case "vmatrix" -> { l = "|"; r = "|"; }
            case "Vmatrix" -> { l = "\u2016"; r = "\u2016"; }
            default -> { l = ""; r = ""; }
        }
        if (!any) {
            return MathNode.Atom.of("", MathNode.Kind.SPACE);
        }
        return new MathNode.Matrix(rows, l, r);
    }
}
