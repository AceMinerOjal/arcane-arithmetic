package calc.engine.stats;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RegressionsTest {

    static final double TOL = 1e-6;

    private static Regressions.Fit fit(Regressions.Type t, double[] x, double[] y) {
        return Regressions.fit(t, x, y, null);
    }

    @Test
    void linear() {
        Regressions.Fit f = fit(Regressions.Type.LINEAR, new double[] {1, 2, 3, 4}, new double[] {2, 4, 6, 8});
        assertEquals(0, f.a(), TOL);
        assertEquals(2, f.b(), TOL);
        assertEquals(1, f.r(), TOL);
        assertEquals(10, Regressions.predictY(f, 5), TOL);
        assertEquals(3, Regressions.predictX(f, 6, 1), TOL);
    }

    @Test
    void quadratic() {
        Regressions.Fit f = fit(Regressions.Type.QUADRATIC, new double[] {-1, 0, 1}, new double[] {1, 0, 1});
        assertEquals(0, f.a(), TOL);
        assertEquals(0, f.b(), TOL);
        assertEquals(1, f.c(), TOL);
        assertEquals(1, f.r2(), TOL);
        assertEquals(4, Regressions.predictY(f, 2), TOL);
    }

    @Test
    void cubic() {
        double[] x = {-2, -1, 0, 1, 2, 3};
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            y[i] = x[i] * x[i] * x[i] - 2 * x[i] + 1;
        }
        Regressions.Fit f = fit(Regressions.Type.CUBIC, x, y);
        assertEquals(1, f.a(), 1e-4);
        assertEquals(-2, f.b(), 1e-4);
        assertEquals(0, f.coeffs()[2], 1e-4);
        assertEquals(1, f.coeffs()[3], 1e-4);
    }

    @Test
    void logarithmic() {
        double[] x = {1, Math.E, Math.E * Math.E};
        double[] y = {0, 1, 2};
        Regressions.Fit f = fit(Regressions.Type.LN, x, y);
        assertEquals(0, f.a(), TOL);
        assertEquals(1, f.b(), TOL);
        assertEquals(1, f.r(), TOL);
    }

    @Test
    void exponentialE() {
        double[] x = {0, 1, 2};
        double[] y = {1, Math.E, Math.E * Math.E};
        Regressions.Fit f = fit(Regressions.Type.EXP_E, x, y);
        assertEquals(1, f.a(), TOL);
        assertEquals(1, f.b(), TOL);
        assertEquals(Math.E * Math.E, Regressions.predictY(f, 2), 1e-6);
    }

    @Test
    void exponentialAB() {
        double[] x = {0, 1, 2};
        double[] y = {3, 6, 12};
        Regressions.Fit f = fit(Regressions.Type.EXP_AB, x, y);
        assertEquals(3, f.a(), TOL);
        assertEquals(2, f.b(), TOL);
    }

    @Test
    void power() {
        double[] x = {1, 2, 3, 4};
        double[] y = {1, 4, 9, 16};
        Regressions.Fit f = fit(Regressions.Type.POWER, x, y);
        assertEquals(1, f.a(), TOL);
        assertEquals(2, f.b(), TOL);
    }

    @Test
    void inverse() {
        double[] x = {1, 2, 4};
        double[] y = {3, 2, 1.5};
        Regressions.Fit f = fit(Regressions.Type.INVERSE, x, y);
        assertEquals(1, f.a(), TOL);
        assertEquals(2, f.b(), TOL);
    }
}
