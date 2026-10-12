package calc.engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Scientific constants table (guide Appendix C). Values are the 991EX/CODATA
 * set; the UI constant menu inserts the numeric value into the expression.
 */
public final class Constants {

    public record Entry(String key, String symbol, double value, String unit) {}

    private static final Map<String, Entry> TABLE = new LinkedHashMap<>();

    private Constants() {}

    private static void add(String key, String symbol, double value, String unit) {
        TABLE.put(key.toLowerCase(Locale.ROOT), new Entry(key, symbol, value, unit));
    }

    static {
        add("c0", "c₀", 299792458.0, "m/s");
        add("h", "h", 6.62607015e-34, "J·s");
        add("hbar", "ℏ", 1.054571817e-34, "J·s");
        add("ec", "e", 1.602176634e-19, "C");
        add("me", "mₑ", 9.1093837015e-31, "kg");
        add("mp", "mₚ", 1.67262192369e-27, "kg");
        add("mn", "mₙ", 1.67492749804e-27, "kg");
        add("na", "N_A", 6.02214076e23, "1/mol");
        add("k", "k", 1.380649e-23, "J/K");
        add("r", "R", 8.314462618, "J/(mol·K)");
        add("g", "g", 9.80665, "m/s²");
        add("g0", "G", 6.67430e-11, "m³/(kg·s²)");
        add("f", "F", 96485.33212, "C/mol");
        add("mu0", "μ₀", 1.25663706212e-6, "N/A²");
        add("eps0", "ε₀", 8.8541878128e-12, "F/m");
        add("atm", "atm", 101325.0, "Pa");
        add("ry", "Ry", 10973731.568160, "1/m");
        add("faraday", "Faraday", 96485.33212, "C/mol");
    }

    /** Returns the value of a constant or throws a Variable ERROR. */
    public static Number value(String key) {
        Entry e = TABLE.get(key.toLowerCase(Locale.ROOT));
        if (e == null) {
            throw new CalcException(CalcException.Kind.VARIABLE, "Variable ERROR");
        }
        return new Decimal(e.value());
    }

    public static boolean has(String key) {
        return TABLE.containsKey(key.toLowerCase(Locale.ROOT));
    }

    public static List<Entry> all() {
        return new ArrayList<>(TABLE.values());
    }
}
