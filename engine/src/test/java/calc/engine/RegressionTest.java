package calc.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for numeric edge cases found during review. Each test names
 * the specific defect it locks down.
 */
class RegressionTest {

    private static Environment env() {
        return new Environment();
    }

    @Test
    void eulerConstantAndSlotEAreDistinct() {
        Environment env = env();
        // Lowercase "e" is Euler's constant; uppercase "E" is the storage slot.
        assertEquals(Math.E, env.get("e").toDecimal(), 1e-15);
        env.set("E", Rational.ofLong(5));
        assertEquals(5.0, env.get("E").toDecimal(), 1e-12);
        assertEquals(Math.E, env.get("e").toDecimal(), 1e-15);
        assertEquals("E", env.variables().keySet().iterator().next());
    }

    @Test
    void nonFiniteLiteralIsMathError() {
        assertThrows(CalcException.class, () -> Engine.calculate("1E400", env()));
    }

    @Test
    void asymptoticInverseHyperbolicsDoNotOverflow() {
        Environment env = env();
        // Previously Math ERROR from sqrt(x*x + 1) overflowing.
        assertEquals(-35.23192357547063,
                Engine.calculate("asinh(-1E15)", env).toDecimal(), 1e-9);
        assertEquals(461.2101657793691,
                Engine.calculate("acosh(1E200)", env).toDecimal(), 1e-9);
        // Basic values still exact.
        assertEquals(0.0, Engine.calculate("asinh(0)", env).toDecimal(), 1e-15);
        assertEquals(0.0, Engine.calculate("acosh(1)", env).toDecimal(), 1e-15);
    }

    @Test
    void intSaturatesToRangeError() {
        assertThrows(CalcException.class, () -> Engine.calculate("int(1E30)", env()));
        assertThrows(CalcException.class, () -> Engine.calculate("intg(1E30)", env()));
        assertEquals(3.0, Engine.calculate("int(3.9)", env()).toDecimal(), 1e-12);
        assertEquals(3.0, Engine.calculate("intg(3.9)", env()).toDecimal(), 1e-12);
        assertEquals(-4.0, Engine.calculate("intg(-3.1)", env()).toDecimal(), 1e-12);
        assertEquals(-3.0, Engine.calculate("int(-3.1)", env()).toDecimal(), 1e-12);
    }

    @Test
    void rndRoundsHalfUpOnDecimalBoundary() {
        Environment env = env();
        env.setDigits(2);
        // BigDecimal(double) expanded 2.675 to 2.674999.. and rounded down.
        assertEquals(2.68, Engine.calculate("rnd(2.675)", env).toDecimal(), 1e-12);
    }

    @Test
    void bisectionFallbackReturnsAGenuineRoot() {
        Environment env = env();
        // Newton stalls (f'(0.5) = 0) and the old bracket scan reversed [lo,hi]
        // and returned 0, which is not a root of x^2 - x - 6.
        double r = Engine.calculate("solve(x^2-x-6,x,0.5)", env).toDecimal();
        assertTrue(Math.abs(r * r - r - 6) < 1e-6, "not a root: " + r);
    }
}
