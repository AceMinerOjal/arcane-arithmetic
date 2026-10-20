package calc.engine.stats;

import calc.engine.CalcException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DistributionsTest {

    static final double TOL = 1e-6;

    @Test
    void normal() {
        assertEquals(0.3989422804014327, Distributions.normalPdf(0, 0, 1), 1e-12);
        assertEquals(0.5, Distributions.normalCdf(0, 0, 1), 1e-14);
        assertEquals(0.975, Distributions.normalCdf(1.959963984540054, 0, 1), 1e-10);
        assertEquals(0.8413447460685429, Distributions.normalCdf(1, 0, 1), 1e-12);
        assertEquals(1.959963984540054, Distributions.normalInv(0.975, 0, 1), 1e-12);
    }

    @Test
    void binomial() {
        assertEquals(0.3125, Distributions.binomialPdf(2, 5, 0.5), TOL);
        assertEquals(0.5, Distributions.binomialCdf(2, 5, 0.5), TOL);
        assertEquals(1.0, Distributions.binomialCdf(5, 5, 0.5), TOL);
    }

    @Test
    void poisson() {
        assertEquals(0.2240418077, Distributions.poissonPdf(2, 3), TOL);
        assertEquals(0.423190080, Distributions.poissonCdf(2, 3), TOL);
    }

    @Test
    void poissonZeroLambdaIsDegenerate() {
        // 0 * log(0) evaluates to NaN without the explicit degenerate case.
        assertEquals(1.0, Distributions.poissonPdf(0, 0.0), TOL);
        assertEquals(0.0, Distributions.poissonPdf(1, 0.0), TOL);
        assertEquals(1.0, Distributions.poissonCdf(0, 0.0), TOL);
    }

    @Test
    void geometric() {
        assertEquals(0.5, Distributions.geometricPdf(1, 0.5), TOL);
        assertEquals(0.875, Distributions.geometricCdf(3, 0.5), TOL);
    }

    @Test
    void hypergeometric() {
        assertEquals(0.4666666667, Distributions.hypergeometricPdf(1, 10, 3, 2), TOL);
        assertEquals(0.4666666667 + 0.0666666667 + 0.4666666667,
                Distributions.hypergeometricCdf(2, 10, 3, 2), TOL);
    }

    @Test
    void hypergeometricCdfValidatesLikePdf() {
        // K > N was silently accepted (returned 0) before validation was added.
        assertThrows(CalcException.class, () -> Distributions.hypergeometricCdf(3, 5, 10, 2));
        assertThrows(CalcException.class, () -> Distributions.hypergeometricCdf(1, 10, 3, 11));
    }

    @Test
    void invalidDomain() {
        assertThrows(CalcException.class, () -> Distributions.normalCdf(0, 0, 0));
        assertThrows(CalcException.class, () -> Distributions.binomialPdf(6, 5, 0.5));
        assertThrows(CalcException.class, () -> Distributions.normalInv(1.5, 0, 1));
    }
}
