package calc.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpecialFormsTest {

    static final double TOL = 1e-9;

    private static Environment env() {
        return new Environment();
    }

    @Test
    void summationAndProduct() {
        assertEquals(15.0, Engine.calculate("sum(k,k,1,5)", env()).toDecimal(), TOL);
        assertEquals(24.0, Engine.calculate("prod(k,k,1,4)", env()).toDecimal(), TOL);
        assertEquals(30.0, Engine.calculate("sum(2k,k,1,5)", env()).toDecimal(), TOL);
    }

    @Test
    void integralDefinite() {
        assertEquals(9.0, Engine.calculate("integral(x^2,x,0,3)", env()).toDecimal(), 1e-7);
        assertEquals(0.5, Engine.calculate("integral(x,x,0,1)", env()).toDecimal(), 1e-7);
        Environment rad = env();
        rad.setAngleUnit(Angles.Unit.RAD);
        assertEquals(2.0, Engine.calculate("integral(sin(x),x,0,pi)", rad).toDecimal(), 1e-7);
    }

    @Test
    void gaussLegendreIsExactForPolynomials() {
        // A 5-point Gauss rule integrates degree <= 9 exactly, so low-degree
        // polynomials need no subdivision at all.
        assertEquals(4.0, Engine.calculate("integral(x^3,x,0,2)", env()).toDecimal(), 1e-9);
        assertEquals(0.0, Engine.calculate("integral(x^3,x,-1,1)", env()).toDecimal(), 1e-12);
        // 1/3 is not representable in binary; check against the analytic value.
        assertEquals(1.0 / 3.0, Engine.calculate("integral(x^2,x,0,1)", env()).toDecimal(), 1e-12);
    }

    @Test
    void integralReversesSignWhenBoundsAreSwapped() {
        assertEquals(-4.0, Engine.calculate("integral(x^3,x,2,0)", env()).toDecimal(), 1e-9);
        assertEquals(-0.5, Engine.calculate("integral(x,x,1,0)", env()).toDecimal(), 1e-9);
        assertEquals(0.0, Engine.calculate("integral(x^2,x,2,2)", env()).toDecimal(), 1e-12);
    }

    @Test
    void integralHandlesReciprocalAndExponential() {
        // ln(e) - ln(1) = 1.
        assertEquals(1.0, Engine.calculate("integral(1/x,x,1,e)", env()).toDecimal(), 1e-7);
        // e^1 - e^0.
        assertEquals(Math.E - 1.0, Engine.calculate("integral(e^x,x,0,1)", env()).toDecimal(), 1e-7);
    }

    @Test
    void integralIsAccurateOnASmoothOscillation() {
        Environment rad = env();
        rad.setAngleUnit(Angles.Unit.RAD);
        // ∫₀^π sin² = π/2.
        assertEquals(Math.PI / 2,
                Engine.calculate("integral(sin(x)^2,x,0,pi)", rad).toDecimal(), 1e-6);
    }

    @Test
    void derivativeCentralDifference() {
        assertEquals(6.0, Engine.calculate("deriv(x^2,x,3)", env()).toDecimal(), 1e-6);
        assertEquals(2.0, Engine.calculate("deriv(2x+1,x,5)", env()).toDecimal(), 1e-6);
        assertTrue(calc.engine.Functions.isFunction("deriv"));
    }

    @Test
    void solveFindsRoot() {
        assertEquals(Math.sqrt(2), Engine.calculate("solve(x^2-2,x,1)", env()).toDecimal(), 1e-8);
        assertEquals(2.0, Engine.calculate("solve(x^2-5x+6,x,0)", env()).toDecimal(), 1e-8);
    }

    @Test
    void boundVariableIsRestored() {
        Environment env = env();
        env.set("X", Rational.ofLong(9));
        Engine.calculate("sum(X,X,1,3)", env);
        assertEquals(9.0, env.get("X").toDecimal(), TOL);
    }
}
