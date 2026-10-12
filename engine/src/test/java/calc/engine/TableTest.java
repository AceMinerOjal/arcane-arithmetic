package calc.engine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TableTest {

    static final double TOL = 1e-9;

    @Test
    void generatesRowsForBothFunctions() {
        Environment env = new Environment();
        List<Table.Row> rows = Table.generate("X^2", "2X", 0, 4, 1, env);
        assertEquals(5, rows.size());
        assertEquals(0, rows.get(0).x(), TOL);
        assertEquals(0, rows.get(0).f().toDecimal(), TOL);
        assertEquals(16, rows.get(4).f().toDecimal(), TOL);
        assertEquals(8, rows.get(4).g().toDecimal(), TOL);
    }

    @Test
    void capsRows() {
        Environment env = new Environment();
        List<Table.Row> rows = Table.generate("X", null, 0, 1000, 1, env);
        assertEquals(Table.DEFAULT_MAX_ROWS, rows.size());
    }

    @Test
    void errorCellBecomesNullAndXIsRestored() {
        Environment env = new Environment();
        env.set("X", Numbers.integer(7));
        List<Table.Row> rows = Table.generate("1/X", null, 0, 2, 1, env);
        assertNull(rows.get(0).f());
        assertNotNull(rows.get(1).f());
        assertEquals(7, env.get("X").toDecimal(), TOL);
    }

    @Test
    void missingXIsCleared() {
        Environment env = new Environment();
        Table.generate("X", null, 1, 1, 1, env);
        assertEquals(0, env.get("X").toDecimal(), TOL);
    }

    @Test
    void zeroStepIsRangeError() {
        Environment env = new Environment();
        assertThrows(CalcException.class, () -> Table.generate("X", null, 0, 5, 0, env));
    }
}
