package calc.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FunctionsTest {

    static final double TOL = 1e-9;

    private static Environment env() {
        return new Environment();
    }

    @Test
    void combinatoricsInfixAndFunctions() {
        assertEquals(20.0, Engine.calculate("5P2", env()).toDecimal(), TOL);
        assertEquals(10.0, Engine.calculate("5C2", env()).toDecimal(), TOL);
        assertEquals(20.0, Engine.calculate("npr(5,2)", env()).toDecimal(), TOL);
        assertEquals(10.0, Engine.calculate("ncr(5,2)", env()).toDecimal(), TOL);
        assertEquals(Rational.ofLong(10), Engine.calculate("5C2", env()));
        assertEquals(Rational.ofLong(2_598_960), Engine.calculate("52C5", env()));
    }

    @Test
    void gcdAndLcm() {
        assertEquals(12.0, Engine.calculate("gcd(48,36)", env()).toDecimal(), TOL);
        assertEquals(6.0, Engine.calculate("gcd(12,18,30)", env()).toDecimal(), TOL);
        assertEquals(144.0, Engine.calculate("lcm(48,36)", env()).toDecimal(), TOL);
    }

    @Test
    void combinatoricsAndModAliases() {
        assertEquals(10.0, Engine.calculate("comb(5,2)", env()).toDecimal(), TOL);
        assertEquals(20.0, Engine.calculate("perm(5,2)", env()).toDecimal(), TOL);
        assertEquals(2_598_960.0, Engine.calculate("comb(52,5)", env()).toDecimal(), TOL);
        // mod uses the mathematical (non-negative) remainder.
        assertEquals(1.0, Engine.calculate("mod(7,3)", env()).toDecimal(), TOL);
        assertEquals(2.0, Engine.calculate("mod(-7,3)", env()).toDecimal(), TOL);
        assertEquals(1.0, Engine.calculate("mod(7,-3)", env()).toDecimal(), TOL);
        assertEquals(2.0, Engine.calculate("mod(-7,-3)", env()).toDecimal(), TOL);
        org.junit.jupiter.api.Assertions.assertThrows(CalcException.class,
                () -> Engine.calculate("mod(7,0)", env()));
    }

    @Test
    void numericHelpers() {
        assertEquals(-2.0, Engine.calculate("int(-2.5)", env()).toDecimal(), TOL);
        assertEquals(-3.0, Engine.calculate("intg(-2.5)", env()).toDecimal(), TOL);
        assertEquals(-1.0, Engine.calculate("sign(-3)", env()).toDecimal(), TOL);
        assertEquals(0.0, Engine.calculate("sign(0)", env()).toDecimal(), TOL);
        assertEquals(3.0, Engine.calculate("root(3,27)", env()).toDecimal(), TOL);
        assertEquals(3.0, Engine.calculate("root(2,9)", env()).toDecimal(), TOL);
        assertEquals(-2.0, Engine.calculate("root(3,-8)", env()).toDecimal(), TOL);
    }

    @Test
    void rndRespectsDigits() {
        Environment env = env();
        env.setDigits(2);
        assertEquals(3.14, Engine.calculate("rnd(pi)", env).toDecimal(), TOL);
        env.setDigits(0);
        assertEquals(3.141592654, Engine.calculate("rnd(pi)", env).toDecimal(), TOL);
    }

    @Test
    void randomWithinBounds() {
        for (int i = 0; i < 50; i++) {
            double r = Engine.calculate("rand()", env()).toDecimal();
            assertTrue(r >= 0.0 && r < 1.0, "rand out of range: " + r);
            double ri = Engine.calculate("ranint(3,7)", env()).toDecimal();
            assertTrue(ri >= 3.0 && ri <= 7.0 && ri == Math.rint(ri), "ranint out of range: " + ri);
        }
    }

    @Test
    void hyperbolic() {
        assertEquals(0.0, Engine.calculate("sinh(0)", env()).toDecimal(), TOL);
        assertEquals(1.0, Engine.calculate("cosh(0)", env()).toDecimal(), TOL);
        assertEquals(0.881373587019543, Engine.calculate("asinh(1)", env()).toDecimal(), TOL);
        assertEquals(0.5493061443340549, Engine.calculate("atanh(0.5)", env()).toDecimal(), TOL);
    }

    @Test
    void polAndRecStoreXandY() {
        Environment env = env();
        assertEquals(Math.sqrt(2), Engine.calculate("pol(1,1)", env).toDecimal(), TOL);
        assertEquals(45.0, env.get("Y").toDecimal(), TOL);
        assertEquals(Math.sqrt(2), env.get("X").toDecimal(), TOL);
        assertEquals(1.0, Engine.calculate("rec(2,60)", env).toDecimal(), TOL);
        assertEquals(1.0, env.get("X").toDecimal(), TOL);
    }

    @Test
    void dmsConversion() {
        assertEquals(1.5, Engine.calculate("dms(1,30,0)", env()).toDecimal(), TOL);
        assertEquals(Math.PI, Engine.calculate("180°", env()).toDecimal(), TOL);
    }
}
