package calc.math;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import calc.engine.display.DisplayBuilder;
import calc.engine.display.DisplayNode;
import calc.engine.display.math.DisplayToMath;

/** Caret mapping over a real layout of the display tree. */
class CaretMapTest {

    private static final double SIZE = 20;

    /** Deterministic metrics: n characters are 0.5 em wide, letters 0.7 em tall. */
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

    private static CaretMap mapFor(String s) {
        DisplayNode d = DisplayBuilder.build(s);
        Box root = MathLayout.layout(DisplayToMath.convert(d), SIZE, M);
        return CaretMap.of(root, s.length(), M);
    }

    @Test
    void placesCaretAtEachDigit() {
        CaretMap c = mapFor("12");
        assertEquals(3, c.length());
        assertEquals(0f, c.x(0), 1e-4);
        assertEquals(0.5 * SIZE, c.x(1), 1e-4);
        assertEquals(1.0 * SIZE, c.x(2), 1e-4);
        for (int i = 0; i < 3; i++) {
            assertEquals(0f, c.baseline(i), 1e-4);
            assertEquals(0.7 * SIZE, c.ascent(i), 1e-3);
            assertEquals(0.2 * SIZE, c.descent(i), 1e-3);
        }
    }

    @Test
    void caretAdvancesLeftToRightOverOperators() {
        CaretMap c = mapFor("1+2");
        assertEquals(4, c.length());
        for (int i = 1; i < 4; i++) {
            assertFalse(Float.isNaN(c.x(i)));
            assertTrue(c.x(i) >= c.x(i - 1), "caret should not move left");
        }
        assertTrue(c.x(3) > c.x(0));
    }

    @Test
    void caretFollowsNumeratorAndDenominatorOfAFraction() {
        CaretMap c = mapFor("1/2");
        assertEquals(4, c.length());
        for (int i = 0; i < 4; i++) {
            assertFalse(Float.isNaN(c.x(i)));
        }
        // The numerator's baseline sits above the denominator's (smaller y).
        assertTrue(c.baseline(0) < c.baseline(2), "numerator sits above denominator");
    }

    @Test
    void emptyInputStillHasOnePosition() {
        CaretMap c = mapFor("");
        assertNotNull(c);
        assertEquals(1, c.length());
    }

    @Test
    void radicalBoundarySitsBeforeTheSign() {
        CaretMap c = mapFor("sqrt(9)");
        // Index 0 is before the radical; index 5 is inside the radicand.
        assertEquals(0f, c.x(0), 1e-4);
        assertTrue(c.x(5) > c.x(0), "the radicand starts right of the radical sign");
        // The "sqrt(" prefix has no glyph of its own and shares the boundary.
        assertEquals(c.x(0), c.x(3), 1e-4);
    }
}
