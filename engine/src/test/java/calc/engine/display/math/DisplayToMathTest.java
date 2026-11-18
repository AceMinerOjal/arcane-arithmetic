package calc.engine.display.math;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import calc.engine.display.DisplayBuilder;
import calc.math.MathLayout;
import calc.math.MathNode;
import calc.math.Metrics;

/** The DisplayNode -> MathNode bridge that lets the central renderer present the display tree. */
class DisplayToMathTest {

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

    private static boolean contains(MathNode n, Class<?> type) {
        if (type.isInstance(n)) {
            return true;
        }
        if (n instanceof MathNode.Span s) {
            return contains(s.body(), type);
        }
        if (n instanceof MathNode.Row r) {
            for (MathNode i : r.items()) {
                if (contains(i, type)) {
                    return true;
                }
            }
            return false;
        }
        if (n instanceof MathNode.Styled s) {
            return contains(s.body(), type);
        }
        if (n instanceof MathNode.Fenced f) {
            return contains(f.body(), type);
        }
        if (n instanceof MathNode.Fraction f) {
            return contains(f.num(), type) || contains(f.den(), type);
        }
        if (n instanceof MathNode.Script s) {
            return contains(s.base(), type)
                    || (s.sub() != null && contains(s.sub(), type))
                    || (s.sup() != null && contains(s.sup(), type));
        }
        if (n instanceof MathNode.Radical r) {
            return contains(r.body(), type) || (r.index() != null && contains(r.index(), type));
        }
        if (n instanceof MathNode.BigOp b) {
            return (b.sub() != null && contains(b.sub(), type))
                    || (b.sup() != null && contains(b.sup(), type));
        }
        if (n instanceof MathNode.Matrix mx) {
            for (java.util.List<MathNode> row : mx.rows()) {
                for (MathNode c : row) {
                    if (contains(c, type)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Test
    void convertsDisplayTreeIntoMathNodes() {
        MathNode m = DisplayToMath.convert(DisplayBuilder.build("1/2+sqrt(x)"));
        assertTrue(contains(m, MathNode.Fraction.class), "fraction should survive conversion");
        assertTrue(contains(m, MathNode.Radical.class), "radical should survive conversion");
        assertTrue(MathLayout.layout(m, 1.0, M).width > 0, "converted tree should lay out");
    }

    @Test
    void carriesSourceIndices() {
        MathNode m = DisplayToMath.convert(DisplayBuilder.build("x"));
        assertTrue(m instanceof MathNode.Span, "top node should carry a source span");
    }

    @Test
    void handlesEmptyInput() {
        MathNode m = DisplayToMath.convert(DisplayBuilder.build(""));
        assertTrue(MathLayout.layout(m, 1.0, M).width == 0.0);
    }

    // ---------------------------------------------------- big-operator layout

    @Test
    void summationShowsVariableAndStartLikeGeoGebra() {
        MathNode m = DisplayToMath.convert(DisplayBuilder.build("sum(k,k,1,5)"));
        MathNode.BigOp op = firstBigOp(m);
        assertTrue(op.limits(), "sum limits stack");
        // The subscript reads "k=1", not just "1".
        String sub = calc.math.LatexWriter.write(op.sub());
        assertTrue(sub.contains("="), "subscript should read var=from, got: " + sub);
        // The full emission is \sum_{k=1}^{5} k, which retex stacks in display
        // style because \sum is a SCRIPT_NORMAL big operator.
        assertEquals("\\sum_{k=1}^{5}k", calc.math.LatexWriter.write(m));
    }

    @Test
    void productUsesTheDedicatedProductOperator() {
        MathNode m = DisplayToMath.convert(DisplayBuilder.build("prod(k,k,1,4)"));
        assertEquals("\\prod_{k=1}^{4}k", calc.math.LatexWriter.write(m));
    }

    @Test
    void piRendersAsTheSymbolNotTheLetters() {
        assertEquals("\\pi", calc.math.LatexWriter.write(DisplayToMath.convert(
                DisplayBuilder.build("pi"))));
        assertEquals("2\\pi", calc.math.LatexWriter.write(DisplayToMath.convert(
                DisplayBuilder.build("2pi"))));
        assertTrue(calc.math.LatexWriter.write(DisplayToMath.convert(
                DisplayBuilder.build("sin(pi)"))).contains("\\pi"));
        // The source text is still the parsable "pi".
        assertEquals("2pi", DisplayBuilder.build("2pi").toLinearString());
    }

    @Test
    void definiteIntegralStacksLimitsAndCarriesDifferential() {
        MathNode m = DisplayToMath.convert(DisplayBuilder.build("integral(x^2,x,0,3)"));
        MathNode.BigOp op = firstBigOp(m);
        assertTrue(op.limits(), "integral limits stack");
        String latex = calc.math.LatexWriter.write(m);
        assertTrue(latex.contains("\\limits"), "integral uses \\limits: " + latex);
        assertTrue(latex.contains("\\mathrm{d}"), "integral emits \\,\\mathrm{d}x: " + latex);
        // GeoGebra's order is limits, integrand, then \,\mathrm{d}x.
        assertTrue(latex.indexOf("\\mathrm{d}") > latex.indexOf("\\limits"),
                "the differential follows the limits: " + latex);
    }

    @Test
    void derivativeRendersAsFractionWithOptionalEvaluationBar() {
        // User choice: d/dx in fraction form, matching GeoGebra's \frac{d}{dvar}.
        assertEquals("\\frac{d}{dx}{x}^{2}", calc.math.LatexWriter.write(
                DisplayToMath.convert(DisplayBuilder.build("deriv(x^2,x)"))));
        // The 3-arg form adds \left.\right|_{var=point}.
        assertEquals("\\frac{d}{dx}{x}^{2}\\left.\\right|{}_{x=2}", calc.math.LatexWriter.write(
                DisplayToMath.convert(DisplayBuilder.build("deriv(x^2,x,2)"))));
        // The numerator/denominator wrap the variable, even for function bodies.
        assertEquals("\\frac{d}{dx}\\sin\\left( x \\right)", calc.math.LatexWriter.write(
                DisplayToMath.convert(DisplayBuilder.build("deriv(sin(x),x)"))));
    }

    private static MathNode.BigOp firstBigOp(MathNode n) {
        if (n instanceof MathNode.BigOp b) {
            return b;
        }
        if (n instanceof MathNode.Span s) {
            return firstBigOp(s.body());
        }
        if (n instanceof MathNode.Row r) {
            for (MathNode i : r.items()) {
                MathNode.BigOp found = firstBigOpOrNull(i);
                if (found != null) {
                    return found;
                }
            }
        }
        return firstBigOpOrNull(n);
    }

    private static MathNode.BigOp firstBigOpOrNull(MathNode n) {
        if (n instanceof MathNode.BigOp b) {
            return b;
        }
        if (n instanceof MathNode.Span s) {
            return firstBigOpOrNull(s.body());
        }
        if (n instanceof MathNode.Row r) {
            for (MathNode i : r.items()) {
                MathNode.BigOp found = firstBigOpOrNull(i);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
