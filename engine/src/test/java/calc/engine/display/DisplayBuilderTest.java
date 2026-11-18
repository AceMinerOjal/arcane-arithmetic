package calc.engine.display;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DisplayBuilderTest {

    @Test
    void empty() {
        DisplayNode n = DisplayBuilder.build("");
        assertInstanceOf(DisplayNode.Row.class, n);
        assertEquals("", n.toLinearString());
    }

    @Test
    void plainText() {
        DisplayNode n = DisplayBuilder.build("1+2");
        assertEquals("1+2", n.toLinearString());
        assertEquals(0, n.start());
        assertEquals(3, n.end());
    }

    @Test
    void piIsAConstantNode() {
        DisplayNode n = DisplayBuilder.build("pi");
        DisplayNode.Const c = assertInstanceOf(DisplayNode.Const.class, n);
        assertEquals("\u03c0", c.glyph());
        assertEquals("pi", c.name());
        assertEquals("pi", n.toLinearString(), "linearises back to the parsable name");
        assertEquals(0, n.start());
        assertEquals(2, n.end(), "the span covers both source characters");
    }

    @Test
    void fraction() {
        DisplayNode n = DisplayBuilder.build("1/2");
        DisplayNode.Frac f = assertInstanceOf(DisplayNode.Frac.class, n);
        assertEquals("1", f.numerator().toLinearString());
        assertEquals("2", f.denominator().toLinearString());
        assertEquals("1/2", n.toLinearString());
        assertEquals(0, n.start());
        assertEquals(3, n.end());
    }

    @Test
    void fractionWithinSum() {
        DisplayNode n = DisplayBuilder.build("1+2/3");
        assertEquals("1+2/3", n.toLinearString());
        assertTrue(contains(n, DisplayNode.Frac.class));
    }

    @Test
    void groupedNumerator() {
        DisplayNode n = DisplayBuilder.build("(1+2)/3");
        DisplayNode.Frac f = assertInstanceOf(DisplayNode.Frac.class, n);
        assertInstanceOf(DisplayNode.Group.class, f.numerator());
        assertEquals("(1+2)/3", n.toLinearString());
    }

    @Test
    void squareRoot() {
        DisplayNode n = DisplayBuilder.build("sqrt(2)");
        DisplayNode.Root r = assertInstanceOf(DisplayNode.Root.class, n);
        assertNull(r.index());
        assertEquals("sqrt(2)", n.toLinearString());
        assertEquals(0, n.start());
        assertEquals(7, n.end());
    }

    @Test
    void cubeRoot() {
        DisplayNode n = DisplayBuilder.build("cbrt(8)");
        DisplayNode.Root r = assertInstanceOf(DisplayNode.Root.class, n);
        // The drawn "3" is a marker with no source characters, so the caret never
        // stops inside it.
        assertInstanceOf(DisplayNode.CubeIndex.class, r.index());
        assertEquals("8", r.radicand().toLinearString());
        assertEquals("cbrt(8)", n.toLinearString());
    }

    @Test
    void nthRoot() {
        DisplayNode n = DisplayBuilder.build("root(4,16)");
        DisplayNode.Root r = assertInstanceOf(DisplayNode.Root.class, n);
        assertEquals("4", r.index().toLinearString());
        assertEquals("16", r.radicand().toLinearString());
        assertEquals("root(4,16)", n.toLinearString());
    }

    @Test
    void power() {
        DisplayNode n = DisplayBuilder.build("2^3");
        DisplayNode.Pow p = assertInstanceOf(DisplayNode.Pow.class, n);
        assertEquals("2", p.base().toLinearString());
        assertEquals("3", p.exponent().toLinearString());
        assertEquals("2^3", n.toLinearString());
    }

    @Test
    void negativeExponentUnwrapsParens() {
        DisplayNode n = DisplayBuilder.build("x^(-1)");
        DisplayNode.Pow p = assertInstanceOf(DisplayNode.Pow.class, n);
        assertEquals("-1", p.exponent().toLinearString());
        assertEquals("x^(-1)", n.toLinearString());
    }

    @Test
    void powerIsRightAssociative() {
        DisplayNode n = DisplayBuilder.build("2^3^2");
        DisplayNode.Pow outer = assertInstanceOf(DisplayNode.Pow.class, n);
        assertInstanceOf(DisplayNode.Pow.class, outer.exponent());
        assertEquals("2^3^2", n.toLinearString());
    }

    @Test
    void unaryMinusBindsLooserThanPower() {
        DisplayNode n = DisplayBuilder.build("-2^2");
        assertEquals("-2^2", n.toLinearString());
        DisplayNode.Row row = assertInstanceOf(DisplayNode.Row.class, n);
        assertEquals("-", row.parts().get(0).toLinearString());
        assertInstanceOf(DisplayNode.Pow.class, row.parts().get(1));
    }

    @Test
    void scientificNotation() {
        DisplayNode n = DisplayBuilder.build("1.5E3");
        DisplayNode.Sci sci = assertInstanceOf(DisplayNode.Sci.class, n);
        assertEquals("1.5", sci.mantissa().toLinearString());
        assertEquals("3", sci.exponent().toLinearString());
        assertEquals("1.5E3", n.toLinearString());
    }

    @Test
    void negativeScientificExponent() {
        DisplayNode n = DisplayBuilder.build("1E-3");
        DisplayNode.Sci sci = assertInstanceOf(DisplayNode.Sci.class, n);
        assertEquals("-3", sci.exponent().toLinearString());
        assertEquals("1E-3", n.toLinearString());
    }

    @Test
    void functionCall() {
        DisplayNode n = DisplayBuilder.build("sin(30)");
        assertEquals("sin(30)", n.toLinearString());
        DisplayNode.Row row = assertInstanceOf(DisplayNode.Row.class, n);
        assertEquals("sin", row.parts().get(0).toLinearString());
        assertInstanceOf(DisplayNode.Group.class, row.parts().get(1));
    }

    @Test
    void absoluteValue() {
        DisplayNode n = DisplayBuilder.build("abs(-3)");
        assertEquals("|-3|", n.toLinearString());
    }

    @Test
    void absoluteValueIsScalableDelimited() {
        DisplayNode n = DisplayBuilder.build("abs(1/2)");
        DisplayNode.Delimited d = assertInstanceOf(DisplayNode.Delimited.class, n);
        assertEquals("|", d.mark());
        assertEquals("1/2", d.inner().toLinearString());
        assertEquals("|1/2|", n.toLinearString());
    }

    @Test
    void subscript() {
        DisplayNode n = DisplayBuilder.build("a_1");
        DisplayNode.Sub s = assertInstanceOf(DisplayNode.Sub.class, n);
        assertEquals("a", s.base().toLinearString());
        assertEquals("1", s.index().toLinearString());
        assertEquals("a_1", n.toLinearString());
        assertEquals(0, n.start());
        assertEquals(3, n.end());
    }

    @Test
    void bracedSubscript() {
        DisplayNode n = DisplayBuilder.build("x_{a+1}");
        DisplayNode.Sub s = assertInstanceOf(DisplayNode.Sub.class, n);
        assertEquals("x", s.base().toLinearString());
        assertEquals("a+1", s.index().toLinearString());
        assertEquals("x_{a+1}", n.toLinearString());
    }

    @Test
    void bracedSingleWordSubscript() {
        DisplayNode n = DisplayBuilder.build("s_{ab}");
        DisplayNode.Sub s = assertInstanceOf(DisplayNode.Sub.class, n);
        assertEquals("ab", s.index().toLinearString());
        assertEquals("s_ab", n.toLinearString());
    }

    @Test
    void danglingUnderscoreIsTolerated() {
        assertEquals("a_", DisplayBuilder.build("a_").toLinearString());
    }

    @Test
    void bigOperatorKeepsLinearName() {
        DisplayNode n = DisplayBuilder.build("sum(X,X,1,5)");
        DisplayNode.BigOp op = assertInstanceOf(DisplayNode.BigOp.class, n);
        assertEquals("Σ", op.glyph());
        assertEquals("sum", op.name());
        assertEquals("sum(X,X,1,5)", n.toLinearString());
    }

    @Test
    void integralKeepsLinearName() {
        DisplayNode n = DisplayBuilder.build("integral(X^2,X,0,3)");
        DisplayNode.BigOp op = assertInstanceOf(DisplayNode.BigOp.class, n);
        assertEquals("∫", op.glyph());
        assertEquals("integral(X^2,X,0,3)", n.toLinearString());
    }

    @Test
    void factorialPostfix() {
        DisplayNode n = DisplayBuilder.build("3!");
        assertEquals("3!", n.toLinearString());
    }

    @Test
    void implicitMultiplication() {
        assertEquals("2X", DisplayBuilder.build("2X").toLinearString());
        assertEquals("3sin(30)", DisplayBuilder.build("3sin(30)").toLinearString());
        assertEquals("(1+2)(3)", DisplayBuilder.build("(1+2)(3)").toLinearString());
    }

    @Test
    void equationSequence() {
        DisplayNode n = DisplayBuilder.build("= 5/6");
        assertEquals("=5/6", n.toLinearString());
        assertTrue(contains(n, DisplayNode.Frac.class));
    }

    @Test
    void unbalancedIsTolerated() {
        DisplayNode n = DisplayBuilder.build("(1+2");
        assertEquals("(1+2)", n.toLinearString());
        DisplayNode n2 = DisplayBuilder.build("1/");
        assertEquals("1/", n2.toLinearString());
    }

    @Test
    void nestedFraction() {
        DisplayNode n = DisplayBuilder.build("1/(2+3/4)");
        assertEquals("1/(2+3/4)", n.toLinearString());
        assertTrue(contains(n, DisplayNode.Frac.class));
    }

    private static boolean contains(DisplayNode n, Class<?> type) {
        if (type.isInstance(n)) {
            return true;
        }
        if (n instanceof DisplayNode.Row r) {
            return r.parts().stream().anyMatch(c -> contains(c, type));
        }
        if (n instanceof DisplayNode.Group g) {
            return contains(g.inner(), type);
        }
        if (n instanceof DisplayNode.Frac f) {
            return contains(f.numerator(), type) || contains(f.denominator(), type);
        }
        if (n instanceof DisplayNode.Pow p) {
            return contains(p.base(), type) || contains(p.exponent(), type);
        }
        if (n instanceof DisplayNode.Sci s) {
            return contains(s.mantissa(), type) || contains(s.exponent(), type);
        }
        if (n instanceof DisplayNode.Root r) {
            return contains(r.radicand(), type) || (r.index() != null && contains(r.index(), type));
        }
        if (n instanceof DisplayNode.BigOp b) {
            return b.args().stream().anyMatch(c -> contains(c, type));
        }
        return false;
    }
}
