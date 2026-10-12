package calc.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RatioTest {

    @Test
    void simplifyReducesToLowestTerms() {
        assertEquals("3:2", Ratio.simplify(6, 4));
        assertEquals("2:3", Ratio.simplify(4, 6));
        assertEquals("1:2", Ratio.simplify(10, 20));
    }

    @Test
    void solveFourthTerm() {
        assertEquals("6", Ratio.solve(1, 2, 3, 0, 3));
    }

    @Test
    void solveFirstTermExactFraction() {
        assertEquals("3/2", Ratio.solve(0, 2, 3, 4, 0));
    }

    @Test
    void solveSecondAndThird() {
        assertEquals("16/5", Ratio.solve(2, 0, 5, 8, 1));
        assertEquals("5", Ratio.solve(2, 8, 0, 20, 2));
    }

    @Test
    void divisionByZeroThrows() {
        assertThrows(CalcException.class, () -> Ratio.solve(0, 2, 3, 4, 3));
    }
}
