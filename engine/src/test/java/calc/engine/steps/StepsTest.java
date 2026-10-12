package calc.engine.steps;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StepsTest {

    static final double TOL = 1e-9;

    @Test
    void linearEquation() {
        StepRecorder.Solution s = StepSolver.linear(2, -6);
        assertEquals(3.0, s.answer().toDecimal(), TOL);
        assertEquals(3, s.steps().size());
    }

    @Test
    void quadraticWithIntegerRoots() {
        StepRecorder.Solution s = StepSolver.quadratic(1, -5, 6);
        assertEquals(2.0, s.answer().toDecimal(), TOL);
        assertTrue(s.steps().stream().anyMatch(st -> st.expression().contains("f = 1")
                || st.expression().contains("Δ = 1")), "discriminant step");
        assertTrue(s.steps().stream().anyMatch(st -> st.expression().contains("(x − 2)(x − 3)")),
                "factored form");
        assertTrue(s.steps().stream().anyMatch(st -> st.title().contains("Vertex")), "vertex step");
    }

    @Test
    void quadraticWithIrrationalRoots() {
        StepRecorder.Solution s = StepSolver.quadratic(1, 0, -2);
        assertEquals(-Math.sqrt(2), s.answer().toDecimal(), TOL);
        assertFalse(s.steps().isEmpty());
    }

    @Test
    void gcdSteps() {
        StepRecorder.Solution s = StepSolver.gcd(48, 36);
        assertEquals(12.0, s.answer().toDecimal(), TOL);
        assertTrue(s.steps().size() >= 3);
    }

    @Test
    void primeFactorization() {
        StepRecorder.Solution s = StepSolver.primeFactors(360);
        assertTrue(s.steps().stream().anyMatch(st -> st.expression().contains("2 × 2 × 2 × 3 × 3 × 5")));
    }

    @Test
    void combinatoricsSteps() {
        assertEquals(10.0, StepSolver.nCr(5, 2).answer().toDecimal(), TOL);
        assertEquals(20.0, StepSolver.nPr(5, 2).answer().toDecimal(), TOL);
        assertTrue(StepSolver.nCr(5, 2).steps().stream().anyMatch(st -> st.title().contains("Combination")));
    }

    @Test
    void percentSteps() {
        assertEquals(15.0, StepSolver.percent(30, 50).answer().toDecimal(), TOL);
    }
}
