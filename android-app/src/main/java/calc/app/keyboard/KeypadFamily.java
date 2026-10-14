package calc.app.keyboard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Data-driven keypad layouts for the three handheld families the guide asks
 * for (6.2): ES PLUS, EX and CW. Each family only rearranges/relabels the same
 * key ids, so the single input handler and the engine stay untouched.
 *
 * <p>Layout syntax: one string per row, whitespace-separated tokens. A token is
 * a key id, optionally suffixed with {@code :weight} for keys that span more
 * than one column. A leading {@code #} marks a row that should not auto-scale
 * like the numeric block.</p>
 */
public enum KeypadFamily {

    EX("EX"),
    ES_PLUS("ES PLUS"),
    CW("CW");

    /** One key placement: an id from {@link Keys} plus a relative column width. */
    public record Entry(String id, float weight) {
    }

    private final String label;

    KeypadFamily(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static KeypadFamily fromName(String name) {
        for (KeypadFamily f : values()) {
            if (f.name().equals(name)) {
                return f;
            }
        }
        return EX;
    }

    public List<List<Entry>> rows() {
        return switch (this) {
            case EX -> build(
                    "SHIFT ALPHA HYP NAV_UP NAV_DOWN NAV_LEFT NAV_RIGHT NAV_HOME NAV_END SETUP MODE HIST",
                    "FRAC SQRT SQR POW LOG LN",
                    "NEG DMS INV SIN COS TAN",
                    "STO X LP RP SD MPLUS",
                    "INTEGRAL SIGMA PROD DIFF STEPS",
                    "7 8 9 DEL AC",
                    "4 5 6 MUL DIV",
                    "1 2 3 ADD SUB",
                    "0 DOT EXP ANS EQ");
            case ES_PLUS -> build(
                    "SHIFT ALPHA NAV_UP NAV_LEFT NAV_RIGHT NAV_DOWN NAV_HOME NAV_END SETUP MODE HIST",
                    "FRAC SQRT SQR POW LOG LN",
                    "NEG DMS INV SIN COS TAN",
                    "STO X LP RP SD MPLUS",
                    "INTEGRAL SIGMA PROD DIFF HYP STEPS",
                    "7 8 9 DEL AC",
                    "4 5 6 MUL DIV",
                    "1 2 3 ADD SUB",
                    "0 DOT EXP ANS EQ");
            case CW -> build(
                    "SHIFT ALPHA NAV_UP NAV_LEFT NAV_RIGHT NAV_DOWN NAV_HOME NAV_END SETUP MODE HIST",
                    "FRAC SD SQR SQRT POW INV",
                    "LP RP LOG LN NEG DMS",
                    "SIN COS TAN STO MPLUS X",
                    "INTEGRAL DIFF SIGMA PROD STEPS ANS",
                    "7 8 9 DEL AC",
                    "4 5 6 MUL DIV",
                    "1 2 3 ADD SUB",
                    "0 DOT EXP HYP EQ");
        };
    }

    private static List<List<Entry>> build(String... lines) {
        List<List<Entry>> rows = new ArrayList<>();
        for (String line : lines) {
            String[] tokens = line.trim().split("\\s+");
            List<Entry> row = new ArrayList<>();
            for (String t : tokens) {
                int colon = t.indexOf(':');
                if (colon < 0) {
                    row.add(new Entry(t, 1f));
                } else {
                    row.add(new Entry(t.substring(0, colon), Float.parseFloat(t.substring(colon + 1))));
                }
            }
            rows.add(row);
        }
        return rows;
    }

    /** True for the modifier/navigation row, which is drawn a little shorter. */
    public static boolean isNavRow(List<Entry> row) {
        return row.stream().anyMatch(e -> e.id().equals("SHIFT"));
    }

    /** True for the four rows holding the numeric block. */
    public static boolean isNumericRow(List<Entry> row) {
        return row.stream().anyMatch(e -> Arrays.asList("7", "4", "1", "0").contains(e.id()));
    }
}
