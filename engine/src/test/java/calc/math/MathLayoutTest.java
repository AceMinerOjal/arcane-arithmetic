package calc.math;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Parser and layout coverage for the central math renderer. */
class MathLayoutTest {

    /** Deterministic metrics: every glyph is half an em wide, letters 0.7 em tall. */
    private static final Metrics M = new Metrics() {
        @Override
        public double width(String text, double size) {
            return 0.5 * size * Math.max(1, text.length());
        }

        @Override
        public double ascent(double size) {
            return 0.7 * size;
        }

        @Override
        public double descent(double size) {
            return 0.2 * size;
        }
    };

    private static MathNode one(String src) {
        List<MathNode> items = ((MathNode.Row) MathParser.parse(src)).items();
        assertEquals(1, items.size(), "expected one top-level item for: " + src);
        return items.get(0);
    }

    /** Lays out the single parsed item (a fraction, script, radical, fence...). */
    private static Box layoutOne(String src) {
        return MathLayout.layout(one(src), 1.0, M);
    }

    /** Lays out the whole parsed row. */
    private static Box layoutRow(String src) {
        return MathLayout.layout(MathParser.parse(src), 1.0, M);
    }

    @Test
    void parsesFractionRadicalAndScript() {
        assertInstanceOf(MathNode.Fraction.class, one("\\frac{a}{b}"));
        assertInstanceOf(MathNode.Radical.class, one("\\sqrt{x}"));
        MathNode.Script s = assertInstanceOf(MathNode.Script.class, one("x^2"));
        assertNotNull(s.sup());
        assertNull(s.sub());
    }

    @Test
    void slashFoldsIntoStackedFraction() {
        // Plain calculator division typesets as a stacked fraction.
        MathNode.Fraction f = assertInstanceOf(MathNode.Fraction.class, one("1/2"));
        assertEquals("1", ((MathNode.Atom) f.num()).text());
        assertEquals("2", ((MathNode.Atom) f.den()).text());

        // Folding is left-associative: a/b/c == (a/b)/c.
        MathNode.Fraction outer = assertInstanceOf(MathNode.Fraction.class, one("a/b/c"));
        assertInstanceOf(MathNode.Fraction.class, outer.num());
        assertEquals("c", ((MathNode.Atom) outer.den()).text());

        // The slash binds to the operands next to it, not the whole row.
        MathNode.Row r = (MathNode.Row) MathParser.parse("a+b/c");
        assertEquals(3, r.items().size());
        assertInstanceOf(MathNode.Atom.class, r.items().get(0));
        assertInstanceOf(MathNode.Atom.class, r.items().get(1));
        assertInstanceOf(MathNode.Fraction.class, r.items().get(2));

        // A script before the slash is the numerator.
        MathNode.Fraction g = assertInstanceOf(MathNode.Fraction.class, one("x^2/3"));
        assertInstanceOf(MathNode.Script.class, g.num());
    }

    @Test
    void parsesBigOperatorLimitsAndFences() {
        MathNode.BigOp sum = assertInstanceOf(MathNode.BigOp.class, one("\\sum_{i=1}^{n}"));
        assertTrue(sum.limits());
        assertNotNull(sum.sub());
        assertNotNull(sum.sup());
        MathNode.Fenced f = assertInstanceOf(MathNode.Fenced.class, one("\\left(\\frac{a}{b}\\right)"));
        assertEquals("(", f.left());
        assertEquals(")", f.right());
    }

    @Test
    void parsesPlainCalculatorInput() {
        // sin(x) is a function name followed by a fenced argument.
        MathNode.Row r = (MathNode.Row) MathParser.parse("sin(x)");
        assertEquals(2, r.items().size());
        assertInstanceOf(MathNode.Atom.class, r.items().get(0));
        assertInstanceOf(MathNode.Fenced.class, r.items().get(1));

        assertInstanceOf(MathNode.Radical.class, one("sqrt(x)"));
        MathNode.Atom pi = assertInstanceOf(MathNode.Atom.class, one("pi"));
        assertEquals("\u03c0", pi.text());

        // A run of letters with no function meaning reads as a product, i.e. one
        // top-level item that is itself a row of two identifiers.
        MathNode.Row outer = (MathNode.Row) MathParser.parse("ab");
        assertEquals(1, outer.items().size());
        MathNode.Row prod = assertInstanceOf(MathNode.Row.class, outer.items().get(0));
        assertEquals(2, prod.items().size());
    }

    @Test
    void parsesMatrix() {
        MathNode.Matrix mx = assertInstanceOf(MathNode.Matrix.class,
                one("\\begin{pmatrix} a & b \\\\ c & d \\end{pmatrix}"));
        assertEquals(2, mx.rows().size());
        assertEquals(2, mx.rows().get(0).size());
        assertEquals(2, mx.rows().get(1).size());
        assertEquals("(", mx.left());
        assertEquals(")", mx.right());
    }

    @Test
    void fractionStacksNumeratorAboveDenominator() {
        Box b = layoutOne("\\frac{a}{b}");
        // Children: bar rule, numerator, denominator.
        Box num = b.children.get(1);
        Box den = b.children.get(2);
        assertTrue(num.y > den.y, "numerator should sit above the denominator");
        assertTrue(num.y > b.height * 0.4, "numerator should be raised");
        assertTrue(den.y < 0, "denominator should go below the baseline");
        assertTrue(b.height > M.ascent(1.0), "fraction should exceed one line");
        assertTrue(b.depth > 0);
    }

    @Test
    void superscriptIsRaisedAndSmaller() {
        Box b = layoutOne("x^2");
        Box sup = b.children.get(1);
        assertTrue(sup.y > 0, "superscript baseline is above the base");
        assertEquals(0.7, sup.size, 1e-9);
        assertTrue(b.height > M.ascent(1.0));
    }

    @Test
    void radicalSpansItsBody() {
        Box b = layoutOne("\\sqrt{x+1}");
        Box sign = b.children.get(0);
        assertEquals(Box.Kind.RADICAL, sign.kind);
        assertTrue(sign.height >= M.ascent(1.0) + M.descent(1.0));
        assertTrue(b.width > sign.width);
    }

    @Test
    void bigOperatorWithLimitsHasScriptsAroundIt() {
        Box b = layoutRow("\\sum_{i=1}^{n} i");
        // The sum container is the first child; it must have content above and below.
        Box sum = b.children.get(0);
        boolean above = false;
        boolean below = false;
        for (Box c : sum.children) {
            if (c.y > 0) {
                above = true;
            }
            if (c.y < 0) {
                below = true;
            }
        }
        assertTrue(above, "limit above the operator");
        assertTrue(below, "limit below the operator");
    }

    @Test
    void fencesAreTallerThanTheirBody() {
        Box b = layoutOne("\\left(\\frac{a}{b}\\right)");
        Box left = null;
        Box right = null;
        for (Box c : b.children) {
            if (c.kind == Box.Kind.DELIM) {
                if (left == null) {
                    left = c;
                } else {
                    right = c;
                }
            }
        }
        assertNotNull(left);
        assertNotNull(right);
        assertTrue(left.height >= b.height - 1e-9);
        assertTrue(right.x > left.x);
    }

    @Test
    void emptyInputYieldsZeroWidth() {
        Box b = layoutRow("");
        assertEquals(0.0, b.width, 1e-9);
    }

    @Test
    void spacesBinaryOperatorsAndRelations() {
        double tight = layoutRow("12").width;
        double binary = layoutRow("1+2").width;
        double relation = layoutRow("1=2").width;
        double unary = layoutRow("-2").width;
        assertTrue(binary > tight, "binary + should add medium space");
        assertTrue(relation > binary, "relations are spaced wider than binary operators");
        assertEquals(tight, unary, 1e-9, "a leading unary sign stays tight");
    }

    @Test
    void doesNotSpaceOrdinarySlashLikeABinaryOperator() {
        // '/' is TeX-ordinary, so "a/b" is tighter than "a+b".
        assertTrue(layoutRow("a/b").width < layoutRow("a+b").width);
    }
}
