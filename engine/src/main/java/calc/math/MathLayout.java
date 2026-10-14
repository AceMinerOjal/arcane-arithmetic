package calc.math;

import java.util.List;
import java.util.Set;

/**
 * Lays out a {@link MathNode} tree into positioned {@link Box}es, following the
 * classic TeX math rules (script styles at 70%, a fraction bar on the math axis,
 * superscripts raised and subscripts lowered, big operators with limits above
 * and below in display style). All measurements go through {@link Metrics}, so
 * the engine is independent of Android.
 */
public final class MathLayout {

    private static final double SCRIPT = 0.7;
    private static final double FRAC_GAP = 0.13;
    private static final double FRAC_PAD = 0.14;
    private static final double SUP_SHIFT = 0.45;
    private static final double SUB_SHIFT = 0.22;
    /** TeX inter-atom spaces: thin 1/6 em, medium 2/9 em, thick 5/18 em. */
    private static final double THIN = 1.0 / 6.0;
    private static final double MED = 2.0 / 9.0;
    private static final double THICK = 5.0 / 18.0;
    private static final double BIG_SCALE = 1.5;

    /** Binary operators that take medium space on both sides (TeX "bin" class). */
    private static final Set<String> BINARY_OPS = Set.of(
            "+", "-", "\u00b1", "\u2213", "\u00d7", "\u00f7", "\u22c5", "\u00b7");

    private final Metrics m;

    private MathLayout(Metrics m) {
        this.m = m;
    }

    /** Lays out {@code node} with 1 em of text measuring {@code size} pixels. */
    public static Box layout(MathNode node, double size, Metrics m) {
        return new MathLayout(m).node(node, size);
    }

    private Box node(MathNode n, double size) {
        if (n instanceof MathNode.Row r) {
            return row(r.items(), size);
        }
        if (n instanceof MathNode.Atom a) {
            return atom(a, size);
        }
        if (n instanceof MathNode.Fraction f) {
            return fraction(f, size);
        }
        if (n instanceof MathNode.Script s) {
            return script(s, size);
        }
        if (n instanceof MathNode.Radical r) {
            return radical(r, size);
        }
        if (n instanceof MathNode.BigOp b) {
            return bigOp(b, size);
        }
        if (n instanceof MathNode.Fenced f) {
            return fenced(f, size);
        }
        if (n instanceof MathNode.Matrix mx) {
            return matrix(mx, size);
        }
        if (n instanceof MathNode.Styled st) {
            return node(st.body(), size * st.sizeScale());
        }
        if (n instanceof MathNode.Span sp) {
            Box b = node(sp.body(), size);
            if (b.start < 0) {
                b.start = sp.start();
                b.end = sp.end();
            }
            return b;
        }
        return Box.glyph("", size, true, m);
    }

    private Box atom(MathNode.Atom a, double size) {
        if (a.kind() == MathNode.Kind.SPACE) {
            Box b = Box.container();
            b.width = 0.25 * size;
            return b;
        }
        boolean roman = !"it".equals(a.font());
        return Box.glyph(a.text(), size, roman, m);
    }

    private Box row(List<MathNode> items, double size) {
        Box box = Box.container();
        double x = 0;
        MathNode prev = null;
        boolean prevOperand = false;
        boolean prevBinary = false;
        for (MathNode item : items) {
            // An operator is binary only when a left operand precedes it; at the
            // start of a row (or after another operator) it is a unary sign.
            boolean binary = isBinaryOp(item) && prevOperand;
            if (prev != null) {
                x += spaceBetween(prev, item, size, prevBinary, binary);
            }
            Box b = node(item, size);
            box.add(b, x, 0);
            x += b.width;
            prev = item;
            prevBinary = binary;
            prevOperand = isOperand(item);
        }
        box.width = x;
        return box.boundsFromChildren();
    }

    /** TeX inter-atom spacing: thick around relations, medium around binary operators. */
    private static double spaceBetween(MathNode a, MathNode b, double size,
                                       boolean aBinary, boolean bBinary) {
        if (isRel(a) || isRel(b)) {
            return THICK * size;
        }
        if (aBinary || bBinary) {
            return MED * size;
        }
        if (isPunct(a) || isPunct(b)) {
            return THIN * size;
        }
        return 0;
    }

    private static boolean isRel(MathNode n) {
        return n instanceof MathNode.Atom a && a.kind() == MathNode.Kind.REL;
    }

    private static boolean isPunct(MathNode n) {
        return n instanceof MathNode.Atom a && a.kind() == MathNode.Kind.PUNCT;
    }

    private static boolean isBinaryOp(MathNode n) {
        return n instanceof MathNode.Atom a && a.kind() == MathNode.Kind.OP
                && BINARY_OPS.contains(a.text());
    }

    /** Whether a node can end a left operand, so a following operator is binary. */
    private static boolean isOperand(MathNode n) {
        if (n instanceof MathNode.Span s) {
            return isOperand(s.body());
        }
        if (n instanceof MathNode.Atom a) {
            return switch (a.kind()) {
                case OP, REL, PUNCT, SPACE -> false;
                default -> true;
            };
        }
        return true;
    }

    private Box fraction(MathNode.Fraction f, double size) {
        double s = size * 0.95;
        Box num = node(f.num(), s);
        Box den = node(f.den(), s);
        double rt = m.ruleThickness(size);
        double bar = m.axisHeight(size);
        double gap = FRAC_GAP * size;
        double pad = FRAC_PAD * size;
        double w = Math.max(num.width, den.width) + 2 * pad;
        Box box = Box.container();
        double cx = w / 2;
        box.add(Box.rule(w, rt), 0, bar - rt / 2);
        box.add(num, cx - num.width / 2, bar + rt / 2 + gap + num.depth);
        box.add(den, cx - den.width / 2, bar - rt / 2 - gap - den.height);
        box.width = w;
        return box.boundsFromChildren();
    }

    private Box script(MathNode.Script s, double size) {
        Box base = node(s.base(), size);
        Box box = Box.container();
        box.add(base, 0, 0);
        double ss = size * SCRIPT;
        double x = base.width + 0.02 * size;
        double right = 0;
        if (s.sup() != null) {
            Box sup = node(s.sup(), ss);
            box.add(sup, x, SUP_SHIFT * size);
            right = Math.max(right, sup.width);
        }
        if (s.sub() != null) {
            Box sub = node(s.sub(), ss);
            box.add(sub, x, -SUB_SHIFT * size);
            right = Math.max(right, sub.width);
        }
        box.width = x + right;
        return box.boundsFromChildren();
    }

    private Box radical(MathNode.Radical r, double size) {
        Box body = node(r.body(), size);
        double rt = m.ruleThickness(size);
        double gap = 0.09 * size;
        double pad = 0.09 * size;
        double span = body.height + body.depth + gap + rt;
        Box sign = Box.radical(size, span, m);
        Box box = Box.container();
        box.add(sign, 0, -body.depth);
        box.add(Box.rule(body.width + pad, rt), sign.width, body.height + gap);
        box.add(body, sign.width, 0);
        box.width = sign.width + body.width + pad;
        if (r.index() != null) {
            Box idx = node(r.index(), size * SCRIPT);
            double ix = -idx.width + 0.05 * size;
            box.add(idx, ix, span * 0.45);
            box.boundsFromChildren();
            if (ix < 0) {
                double shift = -ix;
                for (Box c : box.children) {
                    c.x += shift;
                }
                box.width += shift;
            }
        }
        return box.boundsFromChildren();
    }

    private Box bigOp(MathNode.BigOp b, double size) {
        boolean textOp = b.op().length() > 1;
        double os = textOp ? size : size * BIG_SCALE;
        Box op = Box.glyph(b.op(), os, true, m);
        Box box = Box.container();
        double ss = size * SCRIPT;
        if (b.limits()) {
            Box sub = b.sub() == null ? null : node(b.sub(), ss);
            Box sup = b.sup() == null ? null : node(b.sup(), ss);
            double w = op.width;
            if (sub != null) {
                w = Math.max(w, sub.width);
            }
            if (sup != null) {
                w = Math.max(w, sup.width);
            }
            double below = -op.depth;
            if (sub != null) {
                box.add(sub, (w - sub.width) / 2, below - 0.15 * size - sub.height);
                below -= 0.15 * size + sub.height + sub.depth;
            }
            box.add(op, (w - op.width) / 2, 0);
            double above = op.height;
            if (sup != null) {
                box.add(sup, (w - sup.width) / 2, above + 0.15 * size + sup.depth);
                above += 0.15 * size + sup.height + sup.depth;
            }
            box.width = w;
            return box.boundsFromChildren();
        }
        box.add(op, 0, 0);
        double x = op.width + 0.02 * size;
        double right = 0;
        if (b.sup() != null) {
            Box sup = node(b.sup(), ss);
            box.add(sup, x, SUP_SHIFT * size);
            right = Math.max(right, sup.width);
        }
        if (b.sub() != null) {
            Box sub = node(b.sub(), ss);
            box.add(sub, x, -SUB_SHIFT * size);
            right = Math.max(right, sub.width);
        }
        box.width = x + right;
        return box.boundsFromChildren();
    }

    private Box fenced(MathNode.Fenced f, double size) {
        Box body = node(f.body(), size);
        double span = Math.max(size, body.height + body.depth + 0.2 * size);
        double center = (body.height - body.depth) / 2;
        Box box = Box.container();
        double x = 0;
        if (f.left() != null && !f.left().isEmpty()) {
            Box l = Box.delim(f.left(), size, span, m);
            l.y = center - l.height / 2;
            box.add(l, x, l.y);
            l.x = x;
            x += l.width;
        }
        box.add(body, x, 0);
        x += body.width;
        if (f.right() != null && !f.right().isEmpty()) {
            Box r = Box.delim(f.right(), size, span, m);
            r.y = center - r.height / 2;
            box.add(r, x, r.y);
            x += r.width;
        }
        box.width = x;
        return box.boundsFromChildren();
    }

    private Box matrix(MathNode.Matrix mx, double size) {
        int rows = mx.rows().size();
        int cols = 0;
        for (List<MathNode> r : mx.rows()) {
            cols = Math.max(cols, r.size());
        }
        if (rows == 0 || cols == 0) {
            return Box.glyph("", size, true, m);
        }
        Box[][] cells = new Box[rows][cols];
        double[] colW = new double[cols];
        double[] rowH = new double[rows];
        double[] rowD = new double[rows];
        for (int i = 0; i < rows; i++) {
            List<MathNode> r = mx.rows().get(i);
            for (int j = 0; j < r.size(); j++) {
                Box c = node(r.get(j), size);
                cells[i][j] = c;
                colW[j] = Math.max(colW[j], c.width);
                rowH[i] = Math.max(rowH[i], c.height);
                rowD[i] = Math.max(rowD[i], c.depth);
            }
        }
        double colGap = 0.8 * size;
        double rowGap = 0.35 * size;
        double inner = colGap * (cols - 1);
        for (double w : colW) {
            inner += w;
        }
        double totalH = rowGap * (rows - 1);
        for (int i = 0; i < rows; i++) {
            totalH += rowH[i] + rowD[i];
        }
        Box box = Box.container();
        double top = totalH;
        for (int i = 0; i < rows; i++) {
            double baseline = top - rowH[i];
            double x = 0;
            for (int j = 0; j < cols; j++) {
                Box c = cells[i][j];
                if (c != null) {
                    box.add(c, x, baseline);
                }
                x += colW[j] + colGap;
            }
            top -= rowH[i] + rowD[i] + rowGap;
        }
        double start = 0;
        if (mx.left() != null && !mx.left().isEmpty()) {
            Box l = Box.delim(mx.left(), size, totalH + 0.3 * size, m);
            l.y = (totalH - l.height) / 2;
            box.add(l, 0, l.y);
            start = l.width;
        }
        // Shift the cell grid right of the left fence.
        if (start > 0) {
            for (Box c : box.children) {
                if (c.kind != Box.Kind.DELIM) {
                    c.x += start;
                }
            }
        }
        double end = start + inner;
        if (mx.right() != null && !mx.right().isEmpty()) {
            Box r = Box.delim(mx.right(), size, totalH + 0.3 * size, m);
            r.y = (totalH - r.height) / 2;
            box.add(r, end, r.y);
            end += r.width;
        }
        box.width = end;
        return box.boundsFromChildren();
    }
}
