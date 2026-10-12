package calc.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComplexTest {

    static final double TOL = 1e-12;

    private static Environment complexEnv() {
        Environment e = new Environment();
        e.set("i", Complex.I);
        return e;
    }

    private static Complex calc(String expr) {
        return (Complex) Engine.evaluate(expr, complexEnv());
    }

    @Test
    void arithmetic() {
        Complex m = calc("(2+3i)*(1-i)");
        assertEquals(5.0, m.re(), TOL);
        assertEquals(1.0, m.im(), TOL);

        Complex q = calc("(1+i)/(1-i)");
        assertEquals(0.0, q.re(), TOL);
        assertEquals(1.0, q.im(), TOL);
    }

    @Test
    void imaginaryUnit() {
        Complex sq = calc("i^2");
        assertEquals(-1.0, sq.re(), TOL);
        assertEquals(0.0, sq.im(), TOL);

        assertEquals(Complex.I.toDisplayString(), calc("i^1").toDisplayString());
        assertEquals("1", calc("i^0").toDisplayString());
        assertEquals("-i", calc("i^3").toDisplayString());
    }

    @Test
    void modulusArgumentConjugate() {
        Complex z = new Complex(3.0, 4.0);
        assertEquals(5.0, z.modulus(), TOL);
        assertEquals(Math.atan2(4.0, 3.0), z.argument(), TOL);
        assertEquals(new Complex(3.0, -4.0), z.conjugate());
    }

    @Test
    void polarRoundTrip() {
        Complex z = new Complex(3.0, 4.0);
        Complex back = Complex.fromPolar(z.modulus(), z.argument());
        assertEquals(z.re(), back.re(), 1e-9);
        assertEquals(z.im(), back.im(), 1e-9);
    }

    @Test
    void exponentialAndLog() {
        Complex e = new Complex(0.0, Math.PI).cexp();
        assertEquals(-1.0, e.re(), 1e-9);
        assertEquals(0.0, e.im(), 1e-9);
    }

    @Test
    void displayAndFormatter() {
        assertEquals("5+i", new Complex(5.0, 1.0).toDisplayString());
        assertEquals("i", new Complex(0.0, 1.0).toDisplayString());
        assertEquals("-i", new Complex(0.0, -1.0).toDisplayString());
        assertEquals("2-i", new Complex(2.0, -1.0).toDisplayString());
        assertEquals("3", new Complex(3.0, 0.0).toDisplayString());
        assertEquals("5+i", Formatter.format(new Complex(5.0, 1.0), 0, Formatter.Mode.DECIMAL));
    }

    @Test
    void realDecimalRejectsNonReal() {
        boolean threw = false;
        try {
            new Complex(1.0, 2.0).toDecimal();
        } catch (CalcException ex) {
            threw = true;
        }
        assertTrue(threw);
    }
}
