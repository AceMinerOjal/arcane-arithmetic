package calc.engine;

/**
 * Angle-unit conversions. Trig enters radians internally; inverse trig returns
 * the active unit. The graph reuses the same unit.
 */
public final class Angles {

    public enum Unit { DEG, RAD, GRAD }

    private Angles() {}

    public static double toRadians(double v, Unit unit) {
        return switch (unit) {
            case DEG -> v * Math.PI / 180.0;
            case GRAD -> v * Math.PI / 200.0;
            case RAD -> v;
        };
    }

    public static double fromRadians(double v, Unit unit) {
        return switch (unit) {
            case DEG -> v * 180.0 / Math.PI;
            case GRAD -> v * 200.0 / Math.PI;
            case RAD -> v;
        };
    }
}