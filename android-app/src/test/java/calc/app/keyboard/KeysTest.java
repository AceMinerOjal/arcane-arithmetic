package calc.app.keyboard;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pure-Java checks for the key table and the data-driven family layouts. */
class KeysTest {

    @Test
    void plainShiftAndAlphaTokens() {
        // Digits insert themselves.
        assertEquals("7", Keys.tokenFor("7", false, false));
        // SHIFT raises the inverse/alternate function.
        assertEquals("asin(", Keys.tokenFor("SIN", true, false));
        // ALPHA inserts the reserved variable letter.
        assertEquals("D", Keys.tokenFor("SIN", false, true));
        assertEquals("E", Keys.tokenFor("COS", false, true));
        // Parenthesis key: plain "(", shift "abs(", alpha "x".
        assertEquals("(", Keys.tokenFor("LP", false, false));
        assertEquals("abs(", Keys.tokenFor("LP", true, false));
        assertEquals("x", Keys.tokenFor("LP", false, true));
        // No insert for a modifier-only key.
        assertNull(Keys.tokenFor("SHIFT", false, false));
    }

    @Test
    void exponentKeySeparatesEulerFromSlotE() {
        // The ×10ˣ key inserts scientific-notation "E" plainly, π on SHIFT and
        // Euler's constant "e" (lowercase) on ALPHA. This is why the
        // environment must treat "E" and "e" differently.
        assertEquals("E", Keys.tokenFor("EXP", false, false));
        assertEquals("pi", Keys.tokenFor("EXP", true, false));
        assertEquals("e", Keys.tokenFor("EXP", false, true));
    }

    @Test
    void alphaTakesPrecedenceOverShift() {
        // DOT is "ranint(" on ALPHA and "rand()" on SHIFT; ALPHA wins.
        assertEquals("ranint(", Keys.tokenFor("DOT", true, true));
        assertEquals("rand()", Keys.tokenFor("DOT", true, false));
    }

    @Test
    void lettersForStoRcl() {
        assertEquals("A", Keys.letterFor("NEG"));
        assertEquals("E", Keys.letterFor("COS"));
        assertEquals("M", Keys.letterFor("MPLUS"));
        assertEquals("Y", Keys.letterFor("SD"));
        assertNull(Keys.letterFor("7"));
    }

    @Test
    void everyFamilyUsesKnownKeys() {
        List<String> families = List.of("EX", "ES PLUS", "CW");
        for (KeypadFamily f : KeypadFamily.values()) {
            assertTrue(families.contains(f.label()), "unexpected label " + f.label());
            List<List<KeypadFamily.Entry>> rows = f.rows();
            assertFalse(rows.isEmpty());
            for (List<KeypadFamily.Entry> row : rows) {
                for (KeypadFamily.Entry e : row) {
                    assertNotNull(Keys.get(e.id()), f + " references unknown key " + e.id());
                    assertTrue(e.weight() > 0);
                }
            }
        }
    }

    @Test
    void familyParserHandlesWeightsAndFallback() {
        assertEquals(KeypadFamily.EX, KeypadFamily.fromName("EX"));
        assertEquals(KeypadFamily.CW, KeypadFamily.fromName("CW"));
        // Unknown name falls back to EX rather than throwing.
        assertEquals(KeypadFamily.EX, KeypadFamily.fromName("nope"));

        List<List<KeypadFamily.Entry>> rows = KeypadFamily.EX.rows();
        long numericRows = rows.stream().filter(KeypadFamily::isNumericRow).count();
        assertEquals(4, numericRows);
        long navRows = rows.stream().filter(KeypadFamily::isNavRow).count();
        assertEquals(1, navRows);
    }
}
