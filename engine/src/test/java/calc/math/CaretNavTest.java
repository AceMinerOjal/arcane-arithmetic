package calc.math;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import calc.engine.display.DisplayBuilder;
import calc.engine.display.DisplayNode;
import calc.engine.display.math.DisplayToMath;

/** Structural caret navigation over a real layout of the display tree. */
class CaretNavTest {

    private static final double SIZE = 20;

    /** Same deterministic metrics as {@link CaretMapTest}. */
    private static final Metrics M = new Metrics() {
        @Override
        public double width(String text, double size) {
            return text.isEmpty() ? 0 : 0.5 * size * text.length();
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

    private static CaretNav navFor(String s) {
        DisplayNode d = DisplayBuilder.build(s);
        Box root = MathLayout.layout(DisplayToMath.convert(d), SIZE, M);
        CaretMap map = CaretMap.of(root, s.length(), M);
        return CaretNav.of(d, map);
    }

    @Test
    void leftRightSkipTheSqrtPrefix() {
        CaretNav nav = navFor("sqrt(9)");
        // Source indices: 0..4 are "sqrt(", 5 is "9", 6 is ")".
        assertEquals(5, nav.right(0), "one press crosses the whole prefix");
        assertEquals(6, nav.right(5));
        assertEquals(7, nav.right(6));
        assertEquals(CaretNav.EDGE, nav.right(7));

        assertEquals(6, nav.left(7));
        assertEquals(5, nav.left(6));
        assertEquals(0, nav.left(5), "left returns before the radical, not into its prefix");
        assertEquals(CaretNav.EDGE, nav.left(0));
    }

    @Test
    void leftRightCrossAFunctionCall() {
        CaretNav nav = navFor("sin(x)");
        // The name "sin(" is one element: indices 0..3 are crossed in one press,
        // then the caret enters the argument group.
        assertEquals(3, nav.right(0), "one press crosses the whole name");
        assertEquals(4, nav.right(3));
        assertEquals(5, nav.right(4));
        assertEquals(6, nav.right(5));
        assertEquals(CaretNav.EDGE, nav.right(6));

        assertEquals(5, nav.left(6));
        assertEquals(4, nav.left(5));
        assertEquals(3, nav.left(4));
        assertEquals(0, nav.left(3), "left returns before the name, not into it");
        assertEquals(CaretNav.EDGE, nav.left(0));
    }

    @Test
    void cubeRootNameIsNotWalked() {
        CaretNav nav = navFor("cbrt(8)");
        // The drawn "3" carries no characters, so the caret only stops before and
        // inside the root.
        assertEquals(5, nav.right(0));
        assertEquals(6, nav.right(5));
        assertEquals(7, nav.right(6));
    }

    @Test
    void fractionMovesBetweenNumeratorAndDenominator() {
        CaretNav nav = navFor("1/2");
        // numerator indices 0,1; denominator indices 2,3.
        assertEquals(0, nav.up(2), "up from the denominator reaches the numerator");
        assertEquals(2, nav.down(0), "down from the numerator reaches the denominator");
        assertEquals(CaretNav.EDGE, nav.up(0), "nothing above the numerator");
        assertEquals(CaretNav.EDGE, nav.down(2), "nothing below the denominator");
    }

    @Test
    void powerMovesBetweenBaseAndExponent() {
        CaretNav nav = navFor("2^3");
        assertEquals(2, nav.up(0), "up from the base reaches the exponent");
        assertEquals(1, nav.down(2), "down from the exponent returns to the base");
        assertEquals(CaretNav.EDGE, nav.up(2), "nothing above the exponent");
    }

    @Test
    void subscriptMovesBetweenBaseAndIndex() {
        CaretNav nav = navFor("x_1");
        assertEquals(2, nav.down(0), "down from the base reaches the index");
        assertEquals(1, nav.up(2), "up from the index returns to the base");
        assertEquals(CaretNav.EDGE, nav.down(2));
    }

    @Test
    void nestedFractionInsidePowerBubblesUp() {
        CaretNav nav = navFor("(1/2)^3");
        // Numerator is index 1; the power's exponent is index 6.
        assertEquals(6, nav.up(1), "up from inside the fraction reaches the power's exponent");
        assertEquals(3, nav.down(1), "down crosses to the denominator first");
    }

    @Test
    void homeAndEndCoverTheWholeLine() {
        CaretNav nav = navFor("1/2");
        assertEquals(0, nav.home());
        assertEquals(3, nav.end());
    }

    // ------------------------------------------------------------- delete unit

    @Test
    void backspaceDeletesAWholeFunctionName() {
        CaretNav nav = navFor("sin()");
        // Caret just after "sin(" (index 3) and just inside the empty "()"
        // (index 4) both delete the whole call in one press.
        assertEquals(java.util.List.of(0, 5), toList(nav.deleteRange(3)));
        assertEquals(java.util.List.of(0, 5), toList(nav.deleteRange(4)));
    }

    @Test
    void backspaceDeletesAnUnclosedFunctionName() {
        CaretNav nav = navFor("sin(");
        // Unclosed: the name and its lone "(" are removed together.
        assertEquals(java.util.List.of(0, 4), toList(nav.deleteRange(3)));
    }

    @Test
    void backspaceBeforeAFilledGroupKeepsTheArgument() {
        CaretNav nav = navFor("sin(2)");
        // Caret at index 3 (between "sin" and "("): only the name goes.
        assertEquals(java.util.List.of(0, 3), toList(nav.deleteRange(3)));
        // With the caret past the "(", a filled group is left alone.
        assertEquals(null, nav.deleteRange(4));
    }

    @Test
    void backspaceOutsideAFunctionDeletesOneCharacter() {
        CaretNav nav = navFor("1+2");
        assertEquals(null, nav.deleteRange(2), "ordinary characters keep single-char delete");
        assertEquals(null, nav.deleteRange(3));
    }

    private static java.util.List<Integer> toList(int[] range) {
        return range == null ? null
                : java.util.List.of(range[0], range[1]);
    }

    @Test
    void tapSeeksTheNearestPosition() {
        CaretNav nav = navFor("1/2");
        CaretMap map = mapFor("1/2");
        assertEquals(0, nav.seek(map.x(0), map.baseline(0)));
        assertEquals(2, nav.seek(map.x(2), map.baseline(2)), "a tap on the denominator picks index 2");
    }

    @Test
    void emptyAndLeafOnlyInputsStillWork() {
        CaretNav empty = navFor("");
        assertEquals(0, empty.home());
        assertEquals(0, empty.end());
        assertEquals(CaretNav.EDGE, empty.left(0));
        assertEquals(CaretNav.EDGE, empty.up(0));

        CaretNav one = navFor("5");
        assertEquals(CaretNav.EDGE, one.up(0));
        assertEquals(CaretNav.EDGE, one.down(0));
        assertEquals(1, one.end());
    }

    private static CaretMap mapFor(String s) {
        DisplayNode d = DisplayBuilder.build(s);
        Box root = MathLayout.layout(DisplayToMath.convert(d), SIZE, M);
        return CaretMap.of(root, s.length(), M);
    }
}
