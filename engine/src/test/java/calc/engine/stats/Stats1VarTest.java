package calc.engine.stats;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class Stats1VarTest {

    static final double TOL = 1e-9;

    @Test
    void basicSummary() {
        double[] x = {1, 2, 3, 4, 5};
        Stats1Var.Result r = Stats1Var.compute(x, null);
        assertEquals(5, r.n(), TOL);
        assertEquals(15, r.sumX(), TOL);
        assertEquals(55, r.sumX2(), TOL);
        assertEquals(3, r.mean(), TOL);
        assertEquals(2, r.popVar(), TOL);
        assertEquals(Math.sqrt(2), r.popSd(), TOL);
        assertEquals(2.5, r.sampleVar(), TOL);
        assertEquals(Math.sqrt(2.5), r.sampleSd(), TOL);
        assertEquals(1, r.min(), TOL);
        assertEquals(5, r.max(), TOL);
        assertEquals(1.5, r.q1(), TOL);
        assertEquals(3, r.median(), TOL);
        assertEquals(4.5, r.q3(), TOL);
    }

    @Test
    void weightedSummary() {
        double[] x = {1, 2, 3};
        double[] f = {1, 2, 1};
        Stats1Var.Result r = Stats1Var.compute(x, f);
        assertEquals(4, r.n(), TOL);
        assertEquals(8, r.sumX(), TOL);
        assertEquals(18, r.sumX2(), TOL);
        assertEquals(2, r.mean(), TOL);
        assertEquals(1.5, r.q1(), TOL);
        assertEquals(2, r.median(), TOL);
        assertEquals(2.5, r.q3(), TOL);
        assertEquals(2, r.mode(), TOL);
        assertEquals(0.5, r.popVar(), TOL);
        assertEquals(2.0 / 3.0, r.sampleVar(), TOL);
    }

    @Test
    void oddCountQuartilesExcludeMedian() {
        double[] x = {1, 2, 3, 4, 5, 6, 7};
        Stats1Var.Result r = Stats1Var.compute(x, null);
        assertEquals(2, r.q1(), TOL);
        assertEquals(4, r.median(), TOL);
        assertEquals(6, r.q3(), TOL);
    }

    @Test
    void singleValueHasNoSampleSd() {
        Stats1Var.Result r = Stats1Var.compute(new double[] {42}, null);
        assertEquals(42, r.mean(), TOL);
        assertEquals(0, r.popSd(), TOL);
        assertEquals(Double.NaN, r.sampleSd());
    }
}
