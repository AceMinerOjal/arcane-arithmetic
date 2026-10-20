package calc.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BaseNTest {

    @Test
    void parseAndDisplay() {
        BaseN n = BaseN.parse("FF", BaseN.Base.HEX, 32);
        assertEquals("255", n.inBase(BaseN.Base.DEC));
        assertEquals("FF", n.inBase(BaseN.Base.HEX));
        assertEquals("11111111", trimLeadingZeros(n.inBase(BaseN.Base.BIN)));
        assertEquals("377", n.inBase(BaseN.Base.OCT));
    }

    @Test
    void decimalAndBinaryInput() {
        assertEquals("FF", BaseN.parse("255", BaseN.Base.DEC, 32).inBase(BaseN.Base.HEX));
        assertEquals("10", BaseN.parse("1010", BaseN.Base.BIN, 32).inBase(BaseN.Base.DEC));
    }

    @Test
    void binaryPaddedToWordSize() {
        String bin = BaseN.parse("1", BaseN.Base.DEC, 16).inBase(BaseN.Base.BIN);
        assertEquals(16, bin.length());
        assertEquals("0000000000000001", bin);
    }

    @Test
    void bitwiseOps() {
        BaseN a = BaseN.parse("12", BaseN.Base.HEX, 32);
        BaseN b = BaseN.parse("0A", BaseN.Base.HEX, 32);
        assertEquals("2", a.and(b).inBase(BaseN.Base.HEX));
        assertEquals("1A", a.or(b).inBase(BaseN.Base.HEX));
        assertEquals("18", a.xor(b).inBase(BaseN.Base.HEX));
        assertEquals("FFFFFFE7", a.xnor(b).inBase(BaseN.Base.HEX));
        assertEquals("FFFFFFED", a.not().inBase(BaseN.Base.HEX));
    }

    @Test
    void signedDecimalWithinWord() {
        BaseN n = BaseN.parse("FFFFFFFF", BaseN.Base.HEX, 32);
        assertEquals("-1", n.inBase(BaseN.Base.DEC));
        assertEquals("-1", BaseN.of(-1, 32).inBase(BaseN.Base.DEC));
    }

    @Test
    void shifts() {
        assertEquals("20", BaseN.parse("1", BaseN.Base.DEC, 32)
                .logicalShl(5).inBase(BaseN.Base.HEX));
        assertEquals("1", BaseN.parse("20", BaseN.Base.HEX, 32)
                .logicalShr(5).inBase(BaseN.Base.HEX));
    }

    @Test
    void shiftOutsideWordIsRangeError() {
        // Java shifts use n mod 64, so an unvalidated 32-bit shift 32 was a no-op.
        assertThrows(CalcException.class,
                () -> BaseN.parse("1", BaseN.Base.DEC, 32).logicalShl(32));
        assertThrows(CalcException.class,
                () -> BaseN.parse("1", BaseN.Base.DEC, 32).logicalShr(64));
        assertThrows(CalcException.class,
                () -> BaseN.parse("1", BaseN.Base.DEC, 32).logicalShl(-1));
    }

    @Test
    void wordSizeMasking() {
        BaseN n = BaseN.parse("1FF", BaseN.Base.HEX, 8);
        assertEquals("FF", n.inBase(BaseN.Base.HEX));
    }

    @Test
    void invalidInputThrows() {
        assertThrows(CalcException.class, () -> BaseN.parse("2", BaseN.Base.BIN, 32));
        assertThrows(CalcException.class, () -> BaseN.parse("xyz", BaseN.Base.HEX, 32));
    }

    private static String trimLeadingZeros(String s) {
        int i = 0;
        while (i < s.length() - 1 && s.charAt(i) == '0') {
            i++;
        }
        return s.substring(i);
    }
}
