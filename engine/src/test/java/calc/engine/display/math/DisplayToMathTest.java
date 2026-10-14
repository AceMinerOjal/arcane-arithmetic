package calc.engine.display.math;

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
}
