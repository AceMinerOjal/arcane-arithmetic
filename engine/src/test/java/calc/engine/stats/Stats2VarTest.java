package calc.engine.stats;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class Stats2VarTest {

    static final double TOL = 1e-9;

    @Test
    void perfectLinearCorrelation() {
        double[] x = {1, 2, 3, 4};
        double[] y = {2, 4, 6, 8};
        Stats2Var.Result r = Stats2Var.compute(x, y, null);
        assertEquals(4, r.n(), TOL);
        assertEquals(10, r.sumX(), TOL);
        assertEquals(20, r.sumY(), TOL);
        assertEquals(30, r.sumX2(), TOL);
        assertEquals(120, r.sumY2(), TOL);
        assertEquals(60, r.sumXY(), TOL);
        assertEquals(2.5, r.meanX(), TOL);
        assertEquals(5, r.meanY(), TOL);
        assertEquals(2.5, r.covariance(), TOL);
        assertEquals(1, r.r(), TOL);
        assertEquals(Math.sqrt(5.0 / 3.0), r.sampleSdX(), TOL);
    }

    @Test
    void zeroVarianceHasUndefinedCorrelation() {
        double[] x = {-1, 0, 1};
        double[] y = {1, 1, 1};
        Stats2Var.Result r = Stats2Var.compute(x, y, null);
        assertEquals(Double.NaN, r.r());
    }
}
