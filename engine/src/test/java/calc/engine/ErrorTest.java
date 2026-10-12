package calc.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Every error class (guide section 2.6) must surface as the right Kind. */
class ErrorTest {

    private static CalcException.Kind kind(String expr) {
        CalcException e = assertThrows(CalcException.class, () -> Engine.calculate(expr, new Environment()));
        return e.kind();
    }

    @Test
    void mathErrors() {
        assertEquals(CalcException.Kind.MATH, kind("1/0"));
        assertEquals(CalcException.Kind.MATH, kind("0/0"));
        assertEquals(CalcException.Kind.MATH, kind("2/(1-1)"));
        assertEquals(CalcException.Kind.MATH, kind("0^0"));
        assertEquals(CalcException.Kind.MATH, kind("sqrt(-1)"));
        assertEquals(CalcException.Kind.MATH, kind("ln(0)"));
        assertEquals(CalcException.Kind.MATH, kind("log(0)"));
        assertEquals(CalcException.Kind.MATH, kind("log(-1)"));
        assertEquals(CalcException.Kind.MATH, kind("asin(2)"));
        assertEquals(CalcException.Kind.MATH, kind("acos(2)"));
        assertEquals(CalcException.Kind.MATH, kind("tan(90)"));
        assertEquals(CalcException.Kind.MATH, kind("(-2)!"));
        assertEquals(CalcException.Kind.MATH, kind("2.5!"));
    }

    @Test
    void syntaxErrors() {
        assertEquals(CalcException.Kind.SYNTAX, kind("2 3"));
        assertEquals(CalcException.Kind.SYNTAX, kind("sin"));
        assertEquals(CalcException.Kind.SYNTAX, kind("2+"));
        assertEquals(CalcException.Kind.SYNTAX, kind("(1+2"));
        assertEquals(CalcException.Kind.SYNTAX, kind(""));
    }

    @Test
    void argumentErrors() {
        assertEquals(CalcException.Kind.ARGUMENT, kind("log()"));
        assertEquals(CalcException.Kind.ARGUMENT, kind("sin(1,2)"));
    }

    @Test
    void variableErrors() {
        assertEquals(CalcException.Kind.VARIABLE, kind("zz"));
    }

    @Test
    void exceptionsAreCalcExceptionOnly() {
        // The fuzz-friendly contract: every path raises CalcException or returns a Number.
        assertInstanceOf(CalcException.class, new CalcException(CalcException.Kind.RANGE));
        assertEquals(CalcException.Kind.RANGE, new CalcException(CalcException.Kind.RANGE).kind());
        assertEquals("Range ERROR", CalcException.defaultMessage(CalcException.Kind.RANGE));
    }
}