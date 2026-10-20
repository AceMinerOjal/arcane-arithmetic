package calc.engine;

import org.junit.jupiter.api.Test;

import java.util.function.DoubleUnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EquationSolverTest {

    static final double TOL = 1e-9;

    @Test
    void linearSystemExact() {
        Rational[][] a = {
                {Rational.ofLong(1), Rational.ofLong(1)},
                {Rational.ofLong(1), Rational.ofLong(-1)}};
        Rational[] b = {Rational.ofLong(3), Rational.ofLong(1)};
        Rational[] x = EquationSolver.solveLinear(a, b);
        assertEquals(Rational.ofLong(2), x[0]);
        assertEquals(Rational.ofLong(1), x[1]);
    }

    @Test
    void linearSystemThreeUnknowns() {
        Rational[][] a = {
                {Rational.ofLong(2), Rational.ofLong(1), Rational.ofLong(-1)},
                {Rational.ofLong(-3), Rational.ofLong(-1), Rational.ofLong(2)},
                {Rational.ofLong(-2), Rational.ofLong(1), Rational.ofLong(2)}};
        Rational[] b = {Rational.ofLong(8), Rational.ofLong(-11), Rational.ofLong(-3)};
        Rational[] x = EquationSolver.solveLinear(a, b);
        assertEquals(Rational.ofLong(2), x[0]);
        assertEquals(Rational.ofLong(3), x[1]);
        assertEquals(Rational.ofLong(-1), x[2]);
    }

    @Test
    void inconsistentSystemThrows() {
        Rational[][] a = {
                {Rational.ofLong(1), Rational.ofLong(1)},
                {Rational.ofLong(1), Rational.ofLong(1)}};
        Rational[] b = {Rational.ofLong(1), Rational.ofLong(2)};
        assertThrows(CalcException.class, () -> EquationSolver.solveLinear(a, b));
    }

    @Test
    void quadraticRoots() {
        Complex[] r = EquationSolver.polynomialRoots(new double[] {-1, 0, 1});
        assertHasRoot(r, 1.0, 0.0);
        assertHasRoot(r, -1.0, 0.0);
    }

    @Test
    void quadraticComplexRoots() {
        Complex[] r = EquationSolver.polynomialRoots(new double[] {1, 0, 1});
        assertHasRoot(r, 0.0, 1.0);
        assertHasRoot(r, 0.0, -1.0);
    }

    @Test
    void quadraticSmallRootKeepsPrecision() {
        // b^2 >> 4ac: the -b + sqrt(disc) branch cancels and loses the small root.
        Complex[] r = EquationSolver.polynomialRoots(new double[] {1, -1e8, 1});
        double best = Double.MAX_VALUE;
        for (Complex c : r) {
            best = Math.min(best, Math.abs(c.re() - 1e-8));
        }
        assertTrue(best < 1e-14, "small root precision lost, error=" + best);
    }

    @Test
    void cubicAndQuartic() {
        Complex[] c = EquationSolver.polynomialRoots(new double[] {-6, 11, -6, 1});
        assertHasRoot(c, 1.0, 0.0);
        assertHasRoot(c, 2.0, 0.0);
        assertHasRoot(c, 3.0, 0.0);
        assertAllRoots(c, new double[] {-6, 11, -6, 1});
    }

    @Test
    void vertexOfParabola() {
        double[] v = EquationSolver.vertex(1, -2, 3);
        assertEquals(1.0, v[0], TOL);
        assertEquals(2.0, v[1], TOL);
    }

    @Test
    void quadraticInequalities() {
        assertEquals("-1 < x < 1",
                EquationSolver.solveQuadraticInequality(1, 0, -1, EquationSolver.Relation.LT));
        assertEquals("x < -1 or x > 1",
                EquationSolver.solveQuadraticInequality(1, 0, -1, EquationSolver.Relation.GT));
        assertEquals("all real numbers",
                EquationSolver.solveQuadraticInequality(1, 0, 1, EquationSolver.Relation.GT));
        assertEquals("no solution",
                EquationSolver.solveQuadraticInequality(1, 0, 1, EquationSolver.Relation.LT));
        assertEquals("-1 \u2264 x \u2264 1",
                EquationSolver.solveQuadraticInequality(-1, 0, 1, EquationSolver.Relation.GE));
    }

    @Test
    void numericSolver() {
        DoubleUnaryOperator f = x -> x * x - 2;
        assertEquals(Math.sqrt(2), EquationSolver.numericSolve(f, 1.0), 1e-9);
        assertEquals(-Math.sqrt(2), EquationSolver.numericSolve(f, -1.0), 1e-9);
    }

    private static void assertHasRoot(Complex[] roots, double re, double im) {
        for (Complex r : roots) {
            if (Math.abs(r.re() - re) < 1e-6 && Math.abs(r.im() - im) < 1e-6) {
                return;
            }
        }
        throw new AssertionError("missing root " + re + (im < 0 ? "-" : "+") + Math.abs(im) + "i");
    }

    private static void assertAllRoots(Complex[] roots, double[] coeffs) {
        for (Complex r : roots) {
            double re = 0;
            double im = 0;
            for (int i = coeffs.length - 1; i >= 0; i--) {
                double nr = re * r.re() - im * r.im() + coeffs[i];
                double ni = re * r.im() + im * r.re();
                re = nr;
                im = ni;
            }
            assertEquals(0.0, Math.hypot(re, im), 1e-6);
        }
    }
}
