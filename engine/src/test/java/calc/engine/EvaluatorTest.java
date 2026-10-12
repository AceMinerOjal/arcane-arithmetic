package calc.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EvaluatorTest {

    static final double TOL = 1e-9;

    private static Environment env() {
        return new Environment();
    }

    @Test
    void arithmeticOrderOfOperations() {
        assertEquals(7.0, Engine.calculate("1+2*3", env()).toDecimal(), TOL);
        assertEquals(9.0, Engine.calculate("(1+2)*3", env()).toDecimal(), TOL);
        assertEquals(12.0, Engine.calculate("2^2*3", env()).toDecimal(), TOL);
        assertEquals(-7.0, Engine.calculate("2-3^2", env()).toDecimal(), TOL);
    }

    @Test
    void exactRationalArithmetic() {
        assertEquals(Rational.of(1, 2), Engine.calculate("(1/3)+(1/6)", env()));
        assertEquals(Rational.of(2, 1), Engine.calculate("(2/3)*3", env()));
        assertEquals(Rational.of(7, 1), Engine.calculate("(7/5)*5", env()));
        assertEquals(Rational.of(7, 2), Engine.calculate("7/2", env()));
        assertEquals(3.5, Engine.calculate("7/2", env()).toDecimal(), TOL);
    }

    @Test
    void powerSemantics() {
        assertEquals(512.0, Engine.calculate("2^3^2", env()).toDecimal(), TOL);
        assertEquals(-4.0, Engine.calculate("-2^2", env()).toDecimal(), TOL);
        assertEquals(Rational.of(1, 4), Engine.calculate("2^-2", env()));
        assertEquals(Rational.of(27, 1), Engine.calculate("3^3", env()));
    }

    @Test
    void implicitMultiplication() {
        assertEquals(14.0, Engine.calculate("2(3+4)", env()).toDecimal(), TOL);
        assertEquals(6.0, Engine.calculate("2(3)", env()).toDecimal(), TOL);
        assertEquals(6.283185307179586, Engine.calculate("2pi", env()).toDecimal(), TOL);
        assertEquals(1.5707963267948966, Engine.calculate("1/2π", env()).toDecimal(), TOL);
    }

    @Test
    void degreesModeTrig() {
        Environment env = env(); // DEG default
        assertEquals(0.5, Engine.calculate("sin(30)", env).toDecimal(), TOL);
        assertEquals(0.5, Engine.calculate("cos(60)", env).toDecimal(), TOL);
        assertEquals(1.0, Engine.calculate("tan(45)", env).toDecimal(), TOL);
        assertEquals(1.0, Engine.calculate("sin(90°)", env).toDecimal(), TOL);
        assertEquals(30.0, Engine.calculate("asin(0.5)", env).toDecimal(), TOL);
    }

    @Test
    void radiansModeTrig() {
        Environment env = env();
        env.setAngleUnit(Angles.Unit.RAD);
        assertEquals(1.0, Engine.calculate("sin(pi/2)", env).toDecimal(), TOL);
        assertEquals(0.0, Engine.calculate("cos(pi/2)", env).toDecimal(), TOL);
        assertEquals(1.0, Engine.calculate("sin(90°)", env).toDecimal(), TOL);
    }

    @Test
    void transcendentalConstants() {
        assertEquals(Math.PI, Engine.calculate("pi", env()).toDecimal(), TOL);
        assertEquals(Math.E, Engine.calculate("e", env()).toDecimal(), TOL);
        assertEquals(2.0, Engine.calculate("log(100,10)", env()).toDecimal(), TOL);
        assertEquals(2.0, Engine.calculate("log(100)", env()).toDecimal(), 1e-9);
    }

    @Test
    void factorialPercentDegree() {
        assertEquals(120.0, Engine.calculate("5!", env()).toDecimal(), TOL);
        assertEquals(1.0, Engine.calculate("0!", env()).toDecimal(), TOL);
        assertEquals(Rational.of(1, 10), Engine.calculate("10%", env()));
        assertEquals(200.1, Engine.calculate("200+10%", env()).toDecimal(), TOL);
        assertEquals(Math.PI, Engine.calculate("180°", env()).toDecimal(), TOL);
    }

    @Test
    void variablesAndAns() {
        Environment env = env();
        Engine.calculate("3+4", env);
        assertEquals(7.0, env.ans().toDecimal(), TOL);
        Engine.calculate("Ans*2", env);
        assertEquals(14.0, env.ans().toDecimal(), TOL);
        assertEquals(7.0, env.preAns().toDecimal(), TOL);
        env.set("A", Rational.ofLong(5));
        assertEquals(10.0, Engine.calculate("A*2", env).toDecimal(), TOL);
        env.set("M", Rational.ofLong(3));
        assertEquals(9.0, Engine.calculate("M^2", env).toDecimal(), TOL);
    }

    @Test
    void unsetSlotReadsAsZero() {
        assertEquals(0.0, Engine.calculate("X", env()).toDecimal(), TOL);
    }

    @Test
    void floatingNoiseIsCleaned() {
        assertEquals(0.5, Engine.calculate("sin(30)", env()).toDecimal(), 0.0);
        assertEquals(0.5, Engine.calculate("cos(60)", env()).toDecimal(), 0.0);
        assertEquals(1.0, Engine.calculate("tan(45)", env()).toDecimal(), 0.0);
        assertEquals(0.3, Engine.calculate("0.1+0.2", env()).toDecimal(), 0.0);
        assertEquals(0.3, Engine.calculate(".1+.2", env()).toDecimal(), 0.0);
    }

    @Test
    void evaluateDoesNotCommitAns() {
        Environment env = env();
        Engine.calculate("3+4", env);
        assertEquals(14.0, Engine.evaluate("Ans*2", env).toDecimal(), TOL);
        assertEquals(7.0, env.ans().toDecimal(), TOL);
    }
}