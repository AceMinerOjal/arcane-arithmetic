package calc.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Tick step selection and label formatting for number / PI / degree axes. */
class TicksTest {

    private static final double EPS = 1e-9;

    @Test
    void niceStepPicksOneTwoFive() {
        assertEquals(1.0, Ticks.niceStep(10, 10), EPS);
        assertEquals(10.0, Ticks.niceStep(100, 10), EPS);
        assertEquals(2.0, Ticks.niceStep(16, 10), EPS);
        assertEquals(0.5, Ticks.niceStep(4, 10), EPS);
    }

    @Test
    void piStepSnapsToNiceFractionsOfPi() {
        // A window of 4*pi over 10 divisions wants a step near 0.4*pi -> pi/2.
        assertEquals(Math.PI / 2, Ticks.piStep(4 * Math.PI, 10), 1e-9);
        // A window of 2*pi over 4 divisions wants 0.5*pi -> pi/2.
        assertEquals(Math.PI / 2, Ticks.piStep(2 * Math.PI, 4), 1e-9);
    }

    @Test
    void piLabelsAreExactFractions() {
        assertEquals("0", Ticks.formatPi(0));
        assertEquals("\u03c0", Ticks.formatPi(Math.PI));
        assertEquals("-\u03c0", Ticks.formatPi(-Math.PI));
        assertEquals("2\u03c0", Ticks.formatPi(2 * Math.PI));
        assertEquals("\u03c0/2", Ticks.formatPi(Math.PI / 2));
        assertEquals("3\u03c0/2", Ticks.formatPi(3 * Math.PI / 2));
        assertEquals("-\u03c0/3", Ticks.formatPi(-Math.PI / 3));
    }

    @Test
    void degreeAndNumberLabels() {
        assertEquals("90\u00b0", Ticks.formatDegrees(90));
        assertEquals("0", Ticks.formatDegrees(0));
        assertEquals("1.5", Ticks.format(1.5, 0.5));
    }

    @Test
    void labelDispatchesOnUnit() {
        assertEquals("1.00", Ticks.label(1.0, 0.01, Ticks.Unit.NUMBER));
        assertEquals("\u03c0", Ticks.label(Math.PI, Math.PI / 2, Ticks.Unit.PI));
        assertEquals("180\u00b0", Ticks.label(180, 30, Ticks.Unit.DEGREES));
    }

    @Test
    void unitCycles() {
        assertEquals(Ticks.Unit.PI, Ticks.next(Ticks.Unit.NUMBER));
        assertEquals(Ticks.Unit.DEGREES, Ticks.next(Ticks.Unit.PI));
        assertEquals(Ticks.Unit.NUMBER, Ticks.next(Ticks.Unit.DEGREES));
    }
}
