package calc.engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Unit conversion table (guide section 5.10 / Appendix D). Temperature is
 * affine; every other unit is a pure scale to the category's base unit.
 */
public final class Units {

    /** A unit, expressed to the category base as {@code base = value * factor + offset}. */
    public record Unit(String name, double factor, double offset) {}

    private static final Map<String, Map<String, Unit>> CATEGORIES = new LinkedHashMap<>();

    private Units() {}

    private static void cat(String name, Unit... units) {
        Map<String, Unit> m = new LinkedHashMap<>();
        for (Unit u : units) {
            m.put(u.name().toLowerCase(Locale.ROOT), u);
        }
        CATEGORIES.put(name, m);
    }

    private static Unit u(String name, double factor) {
        return new Unit(name, factor, 0.0);
    }

    static {
        cat("Length",
                u("m", 1.0), u("km", 1000.0), u("cm", 0.01), u("mm", 0.001),
                u("mi", 1609.344), u("yd", 0.9144), u("ft", 0.3048), u("in", 0.0254),
                u("nmi", 1852.0));
        cat("Area",
                u("m²", 1.0), u("km²", 1e6), u("cm²", 1e-4), u("ha", 1e4),
                u("acre", 4046.8564224), u("ft²", 0.09290304), u("in²", 0.00064516));
        cat("Volume",
                u("m³", 1.0), u("L", 0.001), u("mL", 1e-6), u("cm³", 1e-6),
                u("gal(US)", 0.003785411784), u("gal(UK)", 0.00454609), u("ft³", 0.028316846592));
        cat("Mass",
                u("kg", 1.0), u("g", 0.001), u("mg", 1e-6), u("t", 1000.0),
                u("lb", 0.45359237), u("oz", 0.028349523125), u("ton(UK)", 1016.0469088),
                u("ton(US)", 907.18474));
        cat("Time",
                u("s", 1.0), u("min", 60.0), u("h", 3600.0), u("day", 86400.0),
                u("week", 604800.0), u("year", 31557600.0));
        cat("Temperature",
                new Unit("°C", 1.0, 273.15), new Unit("K", 1.0, 0.0),
                new Unit("°F", 5.0 / 9.0, 255.3722222222222), new Unit("°R", 5.0 / 9.0, 0.0));
        cat("Speed",
                u("m/s", 1.0), u("km/h", 1.0 / 3.6), u("mph", 0.44704), u("kt", 0.5144444444444445),
                u("ft/s", 0.3048));
        cat("Pressure",
                u("Pa", 1.0), u("kPa", 1000.0), u("bar", 100000.0), u("atm", 101325.0),
                u("mmHg", 133.322387415), u("psi", 6894.757293168));
        cat("Energy",
                u("J", 1.0), u("kJ", 1000.0), u("cal", 4.184), u("kcal", 4184.0),
                u("Wh", 3600.0), u("kWh", 3.6e6), u("eV", 1.602176634e-19), u("BTU", 1055.05585262));
        cat("Power",
                u("W", 1.0), u("kW", 1000.0), u("MW", 1e6), u("hp", 745.6998715822702),
                u("PS", 735.49875));
        cat("Angle",
                u("°", Math.PI / 180.0), u("rad", 1.0), u("grad", Math.PI / 200.0),
                u("turn", 2 * Math.PI));
        cat("Data",
                u("byte", 1.0), u("bit", 1.0 / 8.0), u("kB", 1000.0), u("KiB", 1024.0),
                u("MB", 1e6), u("MiB", 1048576.0), u("GB", 1e9), u("GiB", 1073741824.0));
    }

    public static List<String> categories() {
        return new ArrayList<>(CATEGORIES.keySet());
    }

    public static List<String> units(String category) {
        Map<String, Unit> m = CATEGORIES.get(category);
        if (m == null) {
            throw new CalcException(CalcException.Kind.ARGUMENT, "Argument ERROR");
        }
        List<String> names = new ArrayList<>();
        for (Unit u : m.values()) {
            names.add(u.name());
        }
        return names;
    }

    /** Converts {@code value} from one unit to another within a category. */
    public static double convert(String category, String from, String to, double value) {
        Map<String, Unit> m = CATEGORIES.get(category);
        if (m == null) {
            throw new CalcException(CalcException.Kind.ARGUMENT, "Argument ERROR");
        }
        Unit a = m.get(from.toLowerCase(Locale.ROOT));
        Unit b = m.get(to.toLowerCase(Locale.ROOT));
        if (a == null || b == null) {
            throw new CalcException(CalcException.Kind.ARGUMENT, "Argument ERROR");
        }
        double base = value * a.factor() + a.offset();
        return (base - b.offset()) / b.factor();
    }
}
