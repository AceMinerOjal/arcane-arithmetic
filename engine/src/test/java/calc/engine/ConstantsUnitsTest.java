package calc.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConstantsUnitsTest {

    static final double TOL = 1e-6;

    @Test
    void constantsTable() {
        assertEquals(299792458.0, Constants.value("c0").toDecimal(), TOL);
        assertEquals(6.62607015e-34, Constants.value("h").toDecimal(), 1e-44);
        assertEquals(1.602176634e-19, Constants.value("ec").toDecimal(), 1e-29);
        assertTrue(Constants.has("na"));
        assertFalse(Constants.all().isEmpty());
    }

    @Test
    void lengthConversions() {
        assertEquals(3.280839895, Units.convert("Length", "m", "ft", 1.0), 1e-8);
        assertEquals(1.0, Units.convert("Length", "km", "m", 0.001), TOL);
        assertEquals(2.54, Units.convert("Length", "in", "cm", 1.0), 1e-9);
    }

    @Test
    void affineTemperature() {
        assertEquals(212.0, Units.convert("Temperature", "°C", "°F", 100.0), 1e-9);
        assertEquals(0.0, Units.convert("Temperature", "°C", "K", -273.15), 1e-9);
        assertEquals(100.0, Units.convert("Temperature", "K", "°C", 373.15), 1e-9);
        assertEquals(32.0, Units.convert("Temperature", "°C", "°F", 0.0), 1e-9);
    }

    @Test
    void roundTripAnyUnit() {
        double v = Units.convert("Mass", "kg", "lb", 3.0);
        assertEquals(3.0, Units.convert("Mass", "lb", "kg", v), 1e-9);
        assertTrue(Units.categories().contains("Energy"));
        assertTrue(Units.units("Data").contains("MiB"));
    }
}
