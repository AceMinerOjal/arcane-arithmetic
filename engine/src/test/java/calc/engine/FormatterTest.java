package calc.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormatterTest {

    @Test
    void exactFractions() {
        assertEquals("7/2", Formatter.format(Rational.of(7, 2), 0, Formatter.Mode.EXACT));
        assertEquals("1/3", Formatter.format(Rational.of(1, 3), 0, Formatter.Mode.EXACT));
        assertEquals("2", Formatter.format(Rational.of(2, 1), 0, Formatter.Mode.EXACT));
        assertEquals("-7/2", Formatter.format(Rational.of(-7, 2), 0, Formatter.Mode.EXACT));
    }

    @Test
    void decimalSwap() {
        assertEquals("3.5", Formatter.format(Rational.of(7, 2), 0, Formatter.Mode.DECIMAL));
        assertEquals("0.3333333333333333", Formatter.format(Rational.of(1, 3), 0, Formatter.Mode.DECIMAL));
    }

    @Test
    void digitRounding() {
        assertEquals("0.333", Formatter.format(Rational.of(1, 3), 3, Formatter.Mode.DECIMAL));
        assertEquals("0.667", Formatter.format(Rational.of(2, 3), 3, Formatter.Mode.DECIMAL));
        assertEquals("2.5", Formatter.format(2.4999, 2, Formatter.Mode.DECIMAL));
        assertEquals("2.5", Formatter.format(2.5001, 2, Formatter.Mode.DECIMAL));
        assertEquals("0.9999", Formatter.format(0.9999, 0, Formatter.Mode.DECIMAL));
    }

    @Test
    void plainDecimals() {
        assertEquals("120", Formatter.format(120.0, 0, Formatter.Mode.DECIMAL));
        assertEquals("3.141592653589793", Formatter.format(Math.PI, 0, Formatter.Mode.EXACT));
        assertEquals("6.283185307179586", Formatter.format(2 * Math.PI, 0, Formatter.Mode.EXACT));
    }

    @Test
    void scientificForm() {
        assertEquals("1×10^12", Formatter.format(1e12, 0, Formatter.Mode.DECIMAL));
        assertEquals("2.5×10^12", Formatter.format(2.5e12, 0, Formatter.Mode.DECIMAL));
        assertEquals("1×10^-7", Formatter.format(1e-7, 0, Formatter.Mode.DECIMAL));
        assertTrue(Formatter.format(9.9e-9, 3, Formatter.Mode.DECIMAL).contains("×10^"));
        assertTrue(Formatter.format(1e7, 0, Formatter.Mode.DECIMAL).contains("×10^7"));
        assertTrue(Formatter.format(12345678.0, 0, Formatter.Mode.DECIMAL).contains("×10^7"));
        assertTrue(Formatter.format(1e-4, 0, Formatter.Mode.DECIMAL).contains("×10^-4") || Formatter.format(1e-4, 0, Formatter.Mode.DECIMAL).equals("1×10^-4") || Formatter.format(1e-4, 0, Formatter.Mode.DECIMAL).equals("0.0001"));
        assertTrue(Formatter.format(1e-5, 0, Formatter.Mode.DECIMAL).contains("×10^-5") || Formatter.format(1e-5, 0, Formatter.Mode.DECIMAL).equals("1×10^-5"));
    }
}
