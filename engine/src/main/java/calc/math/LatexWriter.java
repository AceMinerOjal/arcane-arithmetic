package calc.math;

import java.util.List;
import java.util.Map;

/**
 * Emits LaTeX for a {@link MathNode} tree. This is the bridge between the
 * calculator's own syntax tree and a real TeX typesetter: {@link MathParser}
 * understands both LaTeX-ish commands and plain calculator input, and this
 * writer normalises either form into LaTeX that a TeX engine can render.
 *
 * <p>Only macros the bundled renderer actually knows are emitted, so the
 * output is guaranteed to parse.
 */
public final class LatexWriter {

    private LatexWriter() {
    }

    /** Function names that TeX sets upright as operators. */
    private static final java.util.Set<String> OP_MACROS = java.util.Set.of(
            "sin", "cos", "tan", "cot", "sec", "csc",
            "arcsin", "arccos", "arctan", "sinh", "cosh", "tanh", "coth",
            "log", "ln", "lg", "exp", "det", "dim", "arg", "deg",
            "max", "min", "sup", "inf", "lim");

    /** Unicode symbol glyphs emitted by {@link MathParser} mapped back to TeX. */
    private static final Map<String, String> SYMBOL_LATEX = Map.ofEntries(
            Map.entry("\u22c5", "\\cdot"), Map.entry("\u00d7", "\\times"),
            Map.entry("\u00f7", "\\div"), Map.entry("\u00b1", "\\pm"),
            Map.entry("\u2213", "\\mp"), Map.entry("\u2217", "\\ast"),
            Map.entry("\u2264", "\\le"), Map.entry("\u2265", "\\ge"),
            Map.entry("\u2260", "\\neq"), Map.entry("\u2248", "\\approx"),
            Map.entry("\u2261", "\\equiv"), Map.entry("\u2192", "\\to"),
            Map.entry("\u2190", "\\leftarrow"), Map.entry("\u2194", "\\leftrightarrow"),
            Map.entry("\u221e", "\\infty"), Map.entry("\u2202", "\\partial"),
            Map.entry("\u2207", "\\nabla"), Map.entry("\u2200", "\\forall"),
            Map.entry("\u2203", "\\exists"), Map.entry("\u2208", "\\in"),
            Map.entry("\u2209", "\\notin"), Map.entry("\u2282", "\\subset"),
            Map.entry("\u2286", "\\subseteq"), Map.entry("\u222a", "\\cup"),
            Map.entry("\u2229", "\\cap"), Map.entry("\u2205", "\\emptyset"),
            Map.entry("\u2220", "\\angle"), Map.entry("\u27c2", "\\perp"),
            Map.entry("\u2225", "\\parallel"), Map.entry("\u223c", "\\sim"),
            Map.entry("\u221d", "\\propto"), Map.entry("\u2026", "\\ldots"),
            Map.entry("\u22ef", "\\cdots"), Map.entry("\u00b0", "{}^{\\circ}"),
            Map.entry("\u2016", "\\Vert"), Map.entry("\u27e8", "\\langle"),
            Map.entry("\u27e9", "\\rangle"),
            // big-operator glyphs
            Map.entry("\u2211", "\\sum"), Map.entry("\u220f", "\\prod"),
            Map.entry("\u2210", "\\coprod"), Map.entry("\u222b", "\\int"),
            Map.entry("\u222c", "\\iint"), Map.entry("\u222d", "\\iiint"),
            Map.entry("\u222e", "\\oint"), Map.entry("\u22c3", "\\bigcup"),
            Map.entry("\u22c2", "\\bigcap"), Map.entry("\u2a01", "\\bigoplus"),
            Map.entry("\u2a02", "\\bigotimes"),
            // greek (lowercase)
            Map.entry("\u03b1", "\\alpha"), Map.entry("\u03b2", "\\beta"),
            Map.entry("\u03b3", "\\gamma"), Map.entry("\u03b4", "\\delta"),
            Map.entry("\u03b5", "\\varepsilon"), Map.entry("\u03b6", "\\zeta"),
            Map.entry("\u03b7", "\\eta"), Map.entry("\u03b8", "\\theta"),
            Map.entry("\u03d1", "\\vartheta"), Map.entry("\u03b9", "\\iota"),
            Map.entry("\u03ba", "\\kappa"), Map.entry("\u03bb", "\\lambda"),
            Map.entry("\u03bc", "\\mu"), Map.entry("\u03bd", "\\nu"),
            Map.entry("\u03be", "\\xi"), Map.entry("\u03c0", "\\pi"),
            Map.entry("\u03d6", "\\varpi"), Map.entry("\u03c1", "\\rho"),
            Map.entry("\u03c3", "\\sigma"), Map.entry("\u03c2", "\\varsigma"),
            Map.entry("\u03c4", "\\tau"), Map.entry("\u03c5", "\\upsilon"),
            Map.entry("\u03c6", "\\varphi"), Map.entry("\u03c7", "\\chi"),
            Map.entry("\u03c8", "\\psi"), Map.entry("\u03c9", "\\omega"),
            // greek (uppercase)
            Map.entry("\u0393", "\\Gamma"), Map.entry("\u0394", "\\Delta"),
            Map.entry("\u0398", "\\Theta"), Map.entry("\u039b", "\\Lambda"),
            Map.entry("\u039e", "\\Xi"), Map.entry("\u03a0", "\\Pi"),
            Map.entry("\u03a3", "\\Sigma"), Map.entry("\u03a5", "\\Upsilon"),
            Map.entry("\u03a6", "\\Phi"), Map.entry("\u03a8", "\\Psi"),
            Map.entry("\u03a9", "\\Omega"));

    /**
     * Zero-width caret marker the bundled renderer understands. Its box lands
     * exactly at the caret, so a view can find it in the typeset output and
     * place GeoGebra's caret there.
     */
    private static final String MARKER = "\\jlmcursor{0}";

    /**
     * Highlight colour for an empty field, as a bare hex triplet. Mirrors
     * GeoGebra's {@code TeXSerializer.placeholderColor} (0xE6E6EB) in shape but
     * takes a Catppuccin token instead. Set once at start-up by the UI layer so
     * the engine stays free of any Android import; the default is Catppuccin
     * Mocha {@code surface1} (0x45475A).
     */
    private static volatile int placeholderColor = 0x45475A;

    /** Vertical scale of the empty-field box; GeoGebra uses 1.6 for fields. */
    private static final double FIELD_Y_SCALE = 1.6;

    /** Names whose argument fields get no box, matching {@code TeXBuilder.getPlaceholder}. */
    private static final java.util.Set<String> NO_PLACEHOLDER = java.util.Set.of(
            "log", "ln", "lg", "logbase", "exp");

    /**
     * Sets the ARGB colour used to fill empty-field placeholder boxes. Called by
     * the UI once the theme is known; the writer itself never imports Android.
     */
    public static void setPlaceholderColor(int argb) {
        placeholderColor = argb & 0xFFFFFF;
    }

    /** The current placeholder colour as a bare hex triplet. */
    static int placeholderColor() {
        return placeholderColor;
    }

    /** A grey box of roughly x-height, the way GeoGebra marks an empty field. */
    private static String placeholder() {
        // Braced exactly like GeoGebra's TeXSerializer.PLACEHOLDER, so the colour
        // and scale apply to the phantom alone in every nesting context.
        return "{\\bgcolor{#" + String.format("%06X", placeholderColor)
                + "}\\scalebox{1}[" + FIELD_Y_SCALE + "]{\\phantom{g}}}";
    }

    /** True when {@code n} is an empty field that should render as a box. */
    private static boolean isEmptyField(MathNode n) {
        if (n == null) {
            return false;
        }
        if (n instanceof MathNode.Span s) {
            return isEmptyField(s.body());
        }
        if (n instanceof MathNode.Atom a) {
            return a.text() == null || a.text().isEmpty();
        }
        if (n instanceof MathNode.Row r) {
            return r.items().isEmpty()
                    || r.items().stream().allMatch(LatexWriter::isEmptyField);
        }
        return false;
    }

    /** The source span of a (possibly spanned) field, or {@code null}. */
    private static int[] spanOf(MathNode n) {
        if (n instanceof MathNode.Span s) {
            return new int[] {s.start(), s.end()};
        }
        return null;
    }

    /**
     * Emits {@code body}, substituting a visible placeholder box when the field
     * is empty. {@code allowBox} is false for constructs whose empty arguments
     * GeoGebra deliberately leaves invisible (log/ln arguments, etc.).
     *
     * <p>An empty field still carries the caret: the zero-width marker is written
     * <em>before</em> the box so the caret sits at the field's left edge and the
     * box's own box position is unaffected.
     */
    private static void writeField(MathNode body, StringBuilder b, int caret, boolean[] done,
            boolean allowBox) {
        if (allowBox && isEmptyField(body)) {
            int[] span = spanOf(body);
            if (caret >= 0 && !done[0] && span != null && caret >= span[0] && caret <= span[1]) {
                b.append(MARKER);
                done[0] = true;
            }
            b.append(placeholder());
            return;
        }
        write(body, b, caret, done);
    }

    /** Renders {@code node} as a LaTeX fragment with no caret marker. */
    public static String write(MathNode node) {
        StringBuilder b = new StringBuilder();
        write(node, b, -1, new boolean[] {true});
        return b.toString();
    }

    /**
     * Renders {@code node} as LaTeX with a zero-width caret marker inserted at
     * source index {@code caret}. The marker is layout-neutral: it sits at the
     * caret boundary without shifting any glyph, so the output typesets exactly
     * like {@link #write(MathNode)}.
     */
    public static String writeWithCaret(MathNode node, int caret) {
        StringBuilder b = new StringBuilder();
        boolean[] done = {false};
        write(node, b, caret, done);
        if (!done[0]) {
            b.append(MARKER);
        }
        return b.toString();
    }

    private static void write(MathNode n, StringBuilder b, int caret, boolean[] done) {
        if (n == null) {
            return;
        }
        if (n instanceof MathNode.Atom a) {
            writeAtom(a, b);
        } else if (n instanceof MathNode.Row r) {
            for (MathNode c : r.items()) {
                write(c, b, caret, done);
            }
        } else if (n instanceof MathNode.Fraction f) {
            b.append("\\frac{");
            writeField(f.num(), b, caret, done, true);
            b.append("}{");
            writeField(f.den(), b, caret, done, true);
            b.append('}');
        } else if (n instanceof MathNode.Script s) {
            b.append('{');
            writeField(s.base(), b, caret, done, true);
            b.append('}');
            if (s.sub() != null) {
                b.append("_{");
                writeField(s.sub(), b, caret, done, true);
                b.append('}');
            }
            if (s.sup() != null) {
                b.append("^{");
                writeField(s.sup(), b, caret, done, true);
                b.append('}');
            }
        } else if (n instanceof MathNode.Radical rad) {
            if (rad.index() == null) {
                b.append("\\sqrt{");
            } else {
                b.append("\\sqrt[");
                write(rad.index(), b, caret, done);
                b.append("]{");
            }
            writeField(rad.body(), b, caret, done, true);
            b.append('}');
        } else if (n instanceof MathNode.BigOp op) {
            String macro = bigOpMacro(op.op());
            b.append(macro);
            // GeoGebra stacks definite-integral limits with an explicit
            // \limits; \sum and \prod stack on their own in display style.
            if ("\\int".equals(macro)) {
                b.append("\\limits");
            }
            boolean box = !NO_PLACEHOLDER.contains(op.op());
            if (op.sub() != null) {
                b.append("_{");
                writeField(op.sub(), b, caret, done, box);
                b.append('}');
            }
            if (op.sup() != null) {
                b.append("^{");
                writeField(op.sup(), b, caret, done, box);
                b.append('}');
            }
        } else if (n instanceof MathNode.Fenced f) {
            // Parenthesised groups and fences behave like GeoGebra's APPLY /
            // single-cell arrays: their empty body stays invisible.
            b.append("\\left").append(delim(f.left())).append(' ');
            write(f.body(), b, caret, done);
            b.append(" \\right").append(delim(f.right()));
        } else if (n instanceof MathNode.Matrix m) {
            writeMatrix(m, b, caret, done);
        } else if (n instanceof MathNode.Styled s) {
            if (s.roman()) {
                b.append("\\mathrm{");
                write(s.body(), b, caret, done);
                b.append('}');
            } else {
                write(s.body(), b, caret, done);
            }
        } else if (n instanceof MathNode.Span s) {
            writeSpan(s, b, caret, done);
        }
    }

    /**
     * Emits a source-spanned node, dropping the marker at the one point where
     * emission crosses {@code caret}: before the first span starting at or past
     * the caret, inside a literal token the caret sits within, or at a span's
     * exact end. At most one marker is ever written.
     */
    private static void writeSpan(MathNode.Span s, StringBuilder b, int caret, boolean[] done) {
        boolean live = caret >= 0 && !done[0];
        if (live && caret <= s.start()) {
            b.append(MARKER);
            done[0] = true;
            live = false;
        }
        MathNode body = s.body();
        if (live && body instanceof MathNode.Atom a && caret > s.start() && caret < s.end()) {
            if (a.kind() == MathNode.Kind.FUNC) {
                // A function name is one element: never split it. The marker goes
                // before the whole name, matching the atomic caret slot.
                b.append(MARKER);
                done[0] = true;
                writeAtom(a, b);
                return;
            }
            // Caret sits inside a literal token (e.g. between digits of 12.5).
            String t = a.text() == null ? "" : a.text();
            int off = Math.max(0, Math.min(caret - s.start(), t.length()));
            writeAtom(new MathNode.Atom(t.substring(0, off), a.kind(), a.font()), b);
            b.append(MARKER);
            done[0] = true;
            writeAtom(new MathNode.Atom(t.substring(off), a.kind(), a.font()), b);
            return;
        }
        write(body, b, caret, done);
        if (caret >= 0 && !done[0] && caret == s.end()) {
            b.append(MARKER);
            done[0] = true;
        }
    }

    /**
     * The LaTeX macro for a big operator. The display model uses the Greek
     * capital glyphs for sum and product, but GeoGebra (and TeX) want the
     * dedicated {@code \sum}/{@code \prod} operators.
     */
    private static String bigOpMacro(String op) {
        return switch (op) {
            case "\u03a3" -> "\\sum";
            case "\u03a0" -> "\\prod";
            default -> SYMBOL_LATEX.getOrDefault(op, op);
        };
    }

    private static void writeAtom(MathNode.Atom a, StringBuilder b) {
        String t = a.text() == null ? "" : a.text();
        switch (a.kind()) {
            case FUNC -> {
                if (OP_MACROS.contains(t)) {
                    b.append('\\').append(t);
                } else {
                    b.append("\\operatorname{").append(escapeText(t)).append('}');
                }
            }
            case TEXT -> b.append("\\text{").append(escapeText(t)).append('}');
            case RAW -> b.append(t);
            case SPACE -> b.append("\\ ");
            case SYMBOL -> b.append(SYMBOL_LATEX.getOrDefault(t, escapeText(t)));
            case NUM -> b.append(t);
            case IDENT -> b.append(escapeIdent(t));
            case OP, REL, PUNCT -> b.append(SYMBOL_LATEX.getOrDefault(t, t));
        }
    }

    private static void writeMatrix(MathNode.Matrix m, StringBuilder b, int caret,
            boolean[] done) {
        String env = switch (m.left() == null ? "" : m.left()) {
            case "(" -> "pmatrix";
            case "[" -> "bmatrix";
            case "{" -> "Bmatrix";
            case "|" -> "vmatrix";
            case "\u2016" -> "Vmatrix";
            default -> "matrix";
        };
        b.append("\\begin{").append(env).append('}');
        List<List<MathNode>> rows = m.rows();
        for (int i = 0; i < rows.size(); i++) {
            if (i > 0) {
                b.append(" \\\\ ");
            }
            List<MathNode> row = rows.get(i);
            for (int j = 0; j < row.size(); j++) {
                if (j > 0) {
                    b.append(" & ");
                }
                writeField(row.get(j), b, caret, done, true);
            }
        }
        b.append("\\end{").append(env).append('}');
    }

    /** A fence mark as a TeX delimiter; null/empty becomes an invisible one. */
    private static String delim(String mark) {
        if (mark == null || mark.isEmpty()) {
            return ".";
        }
        return switch (mark) {
            case "{" -> "\\{";
            case "}" -> "\\}";
            case "\u27e8" -> "\\langle";
            case "\u27e9" -> "\\rangle";
            case "\u2016" -> "\\Vert";
            default -> mark;
        };
    }

    private static String escapeIdent(String t) {
        // Variable names are single letters in the calculator; keep them as-is
        // (math italic) but escape anything TeX would treat specially.
        return escapeText(t);
    }

    private static final java.util.Set<Character> SPECIAL =
            java.util.Set.of('\\', '{', '}', '$', '&', '#', '%', '_');

    private static String escapeText(String t) {
        StringBuilder b = new StringBuilder(t.length() + 8);
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c == '~') {
                b.append("\\ ");
            } else if (SPECIAL.contains(c)) {
                b.append('\\').append(c);
            } else {
                b.append(c);
            }
        }
        return b.toString();
    }
}
