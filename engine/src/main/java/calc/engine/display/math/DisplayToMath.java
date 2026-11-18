package calc.engine.display.math;

import calc.engine.display.DisplayNode;
import calc.math.MathNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Converts {@link DisplayNode} trees (the caret-aware display model) to
 * {@link MathNode} trees that can be laid out by {@link calc.math.MathLayout}.
 * Source indices are preserved via {@link MathNode.Span} wrappers so a caret
 * mapper can recover structural positions later.
 */
public final class DisplayToMath {

    private DisplayToMath() {
    }

    public static MathNode convert(DisplayNode node) {
        if (node == null) {
            return new MathNode.Row(List.of());
        }
        if (node instanceof DisplayNode.Text t) {
            return new MathNode.Span(textNode(t), t.start(), t.end());
        }
        if (node instanceof DisplayNode.Const c) {
            // One symbol atom across the whole name span, so the glyph renders as
            // π while the caret still steps over the two source characters once.
            return new MathNode.Span(
                    MathNode.Atom.of(c.glyph(), MathNode.Kind.SYMBOL), c.start(), c.end());
        }
        if (node instanceof DisplayNode.Fn f) {
            // One upright atom spanned across the whole name, so it stays a single
            // element both for layout and for the caret.
            return new MathNode.Span(
                    MathNode.Atom.of(f.text(), MathNode.Kind.FUNC), f.start(), f.end());
        }
        if (node instanceof DisplayNode.Row r) {
            List<MathNode> items = new ArrayList<>();
            for (DisplayNode p : r.parts()) {
                items.add(convert(p));
            }
            MathNode body = items.isEmpty() ? new MathNode.Row(List.of())
                    : (items.size() == 1 ? items.get(0) : new MathNode.Row(items));
            return new MathNode.Span(body, node.start(), node.end());
        }
        if (node instanceof DisplayNode.Group g) {
            MathNode body = new MathNode.Fenced("(", ")", convert(g.inner()));
            return new MathNode.Span(body, g.start(), g.end());
        }
        if (node instanceof DisplayNode.Delimited d) {
            MathNode body = new MathNode.Fenced(d.mark(), d.mark(), convert(d.inner()));
            return new MathNode.Span(body, d.start(), d.end());
        }
        if (node instanceof DisplayNode.Sub s) {
            MathNode body = new MathNode.Script(convert(s.base()), convert(s.index()), null);
            return new MathNode.Span(body, node.start(), node.end());
        }
        if (node instanceof DisplayNode.Frac f) {
            MathNode body = new MathNode.Fraction(convert(f.numerator()), convert(f.denominator()));
            return new MathNode.Span(body, node.start(), node.end());
        }
        if (node instanceof DisplayNode.Root r) {
            MathNode body = new MathNode.Radical(rootIndex(r.index()),
                    convert(r.radicand()));
            return new MathNode.Span(body, r.start(), r.end());
        }
        if (node instanceof DisplayNode.Pow pw) {
            MathNode body = new MathNode.Script(convert(pw.base()), null, convert(pw.exponent()));
            return new MathNode.Span(body, node.start(), node.end());
        }
        if (node instanceof DisplayNode.Sci sc) {
            List<MathNode> items = new ArrayList<>();
            items.add(convert(sc.mantissa()));
            items.add(MathNode.Atom.of("\u00d7", MathNode.Kind.OP));
            items.add(MathNode.Atom.of("10", MathNode.Kind.NUM));
            items.add(new MathNode.Script(MathNode.Atom.of("", MathNode.Kind.SPACE), null,
                    convert(sc.exponent())));
            return new MathNode.Span(new MathNode.Row(items), node.start(), node.end());
        }
        if (node instanceof DisplayNode.BigOp b) {
            List<DisplayNode> args = b.args();
            boolean integ = "integral".equals(b.name());
            boolean fold = "sum".equals(b.name()) || "prod".equals(b.name());
            boolean deriv = "deriv".equals(b.name());
            // GeoGebra stacks integral limits over/under the sign; sums and
            // products stack too, but only in display style (which we always use).
            boolean limits = integ || fold;
            MathNode sub = null;
            MathNode sup = null;
            if (integ) {
                // integral(expr, var, a, b): the variable is arg 1; the integrand
                // (arg 0) is followed by GeoGebra's "\,\mathrm{d}x".
                if (args.size() >= 4) {
                    sub = convert(args.get(2));
                    sup = convert(args.get(3));
                }
            } else if (fold) {
                // sum/prod(expr, var, from, to): GeoGebra writes \sum_{var=from}^{to}.
                if (args.size() >= 4) {
                    sub = new MathNode.Row(List.of(
                            convert(args.get(1)),
                            MathNode.Atom.of("=", MathNode.Kind.REL),
                            convert(args.get(2))));
                    sup = convert(args.get(3));
                } else if (args.size() == 3) {
                    sub = new MathNode.Row(List.of(
                            convert(args.get(1)),
                            MathNode.Atom.of("=", MathNode.Kind.REL),
                            convert(args.get(2))));
                }
            } else if (deriv) {
                // derivative rendered as \frac{d}{dvar}expr
                if (args.isEmpty()) {
                    return new MathNode.Span(new MathNode.Atom("d/dx", MathNode.Kind.OP, "rm"), b.start(), b.end());
                }
                MathNode var = args.size() >= 2 ? convert(args.get(1)) : MathNode.Atom.of("x", MathNode.Kind.IDENT);
                MathNode num = new MathNode.Row(List.of(MathNode.Atom.of("d", MathNode.Kind.IDENT)));
                MathNode den = new MathNode.Row(List.of(MathNode.Atom.of("d", MathNode.Kind.IDENT), var));
                MathNode frac = new MathNode.Fraction(num, den);
                MathNode expr = convert(args.get(0));
                MathNode body;
                if (args.size() >= 3) {
                    // add evaluation bar |_{var=point}
                    MathNode evalSub = new MathNode.Row(List.of(var,
                            MathNode.Atom.of("=", MathNode.Kind.REL),
                            convert(args.get(2))));
                    MathNode evalBar = new MathNode.Row(List.of(
                            MathNode.Atom.of("\\left.\\right|", MathNode.Kind.RAW),
                            new MathNode.Script(null, evalSub, null)));
                    body = new MathNode.Row(List.of(frac, expr, evalBar));
                } else {
                    body = new MathNode.Row(List.of(frac, expr));
                }
                return new MathNode.Span(body, b.start(), b.end());
            } else if (args.size() >= 4) {
                sub = convert(args.get(2));
                sup = convert(args.get(3));
            } else if (args.size() == 3) {
                sub = convert(args.get(1));
                sup = convert(args.get(2));
            }
            MathNode op = new MathNode.BigOp(b.glyph(), sub, sup, limits);
            if (args.isEmpty()) {
                return new MathNode.Span(op, b.start(), b.end());
            }
            MathNode body = integ && args.size() >= 4
                    ? new MathNode.Row(List.of(op, convert(args.get(0)), differential(args.get(1))))
                    : new MathNode.Row(List.of(op, convert(args.get(0))));
            return new MathNode.Span(body, b.start(), b.end());
        }
        return new MathNode.Row(List.of());
    }

    /** GeoGebra's definite-integral trailer: {@code \,\mathrm{d}x}. */
    private static MathNode differential(DisplayNode var) {
        MathNode variable = convert(var);
        return new MathNode.Row(List.of(
                MathNode.Atom.of("\\,\\mathrm{d}", MathNode.Kind.RAW),
                variable));
    }

    /** The radical's index: the drawn "3" of a cube root, else the source index. */
    private static MathNode rootIndex(DisplayNode index) {
        if (index == null) {
            return null;
        }
        if (index instanceof DisplayNode.CubeIndex c) {
            return new MathNode.Span(MathNode.Atom.of("3", MathNode.Kind.NUM),
                    c.start(), c.end());
        }
        return convert(index);
    }

    /** Splits a literal run into numeric/identifier/operator atoms, each spanned. */
    private static MathNode textNode(DisplayNode.Text t) {
        String txt = t.text();
        int base = t.start();
        if (txt.isEmpty()) {
            return MathNode.Atom.of("", MathNode.Kind.SPACE);
        }
        List<MathNode> parts = new ArrayList<>();
        int i = 0;
        while (i < txt.length()) {
            char c = txt.charAt(i);
            if (Character.isDigit(c) || c == '.') {
                int j = i;
                while (j < txt.length() && (Character.isDigit(txt.charAt(j)) || txt.charAt(j) == '.')) {
                    j++;
                }
                parts.add(new MathNode.Span(
                        MathNode.Atom.of(txt.substring(i, j), MathNode.Kind.NUM), base + i, base + j));
                i = j;
            } else if (isSymbolChar(c)) {
                // A Greek letter or other symbol glyph is one atom mapped to its
                // macro (\pi, \theta, ...), not a run of italic letters.
                parts.add(new MathNode.Span(
                        MathNode.Atom.of(String.valueOf(c), MathNode.Kind.SYMBOL),
                        base + i, base + i + 1));
                i++;
            } else if (Character.isLetter(c)) {
                int j = i;
                while (j < txt.length() && Character.isLetter(txt.charAt(j))) {
                    j++;
                }
                // A multi-letter run reads as a product of variables; keep a
                // one-character span on each so the caret can sit between them.
                for (int k = i; k < j; k++) {
                    parts.add(new MathNode.Span(
                            MathNode.Atom.of(String.valueOf(txt.charAt(k)), MathNode.Kind.IDENT),
                            base + k, base + k + 1));
                }
                i = j;
            } else {
                MathNode.Kind k = isRel(c) ? MathNode.Kind.REL
                        : (c == ',' || c == ';') ? MathNode.Kind.PUNCT : MathNode.Kind.OP;
                parts.add(new MathNode.Span(
                        MathNode.Atom.of(String.valueOf(c), k), base + i, base + i + 1));
                i++;
            }
        }
        return parts.size() == 1 ? parts.get(0) : new MathNode.Row(parts);
    }

    private static boolean isRel(char c) {
        return c == '=' || c == '<' || c == '>' || c == '\u2260' || c == '\u2264'
                || c == '\u2265' || c == '\u2248';
    }

    /** True for glyphs the LaTeX writer maps to a symbol macro (Greek, operators). */
    private static boolean isSymbolChar(char c) {
        return (c >= '\u0370' && c <= '\u03ff')   // Greek
                || (c >= '\u2200' && c <= '\u22ff') // math operators (\infty, \in, ...)
                || c == '\u221e' || c == '\u2202' || c == '\u2211' || c == '\u220f'
                || c == '\u222b';
    }
}
