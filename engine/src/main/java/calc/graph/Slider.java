package calc.graph;

/**
 * A constant that becomes an interactive slider (guide section 7): a line such
 * as {@code a=2} defines slider {@code a} with the given value; dragging it
 * re-samples the curve live.
 */
public final class Slider {

    public String name;
    public double value;
    public double min;
    public double max;
    public double step;

    public Slider(String name, double value, double min, double max, double step) {
        this.name = name;
        this.value = value;
        this.min = min;
        this.max = max;
        this.step = step;
    }

    public static Slider of(String name, double value) {
        return new Slider(name, value, -10, 10, 0.1);
    }

    /** Parses "a=1.5" (or "a = 1.5"); returns null when the line is not a definition. */
    public static Slider parseDefinition(String src) {
        if (src == null) {
            return null;
        }
        String s = src.trim();
        int eq = s.indexOf('=');
        if (eq <= 0 || eq != s.lastIndexOf('=')) {
            return null;
        }
        String name = s.substring(0, eq).trim();
        if (name.length() != 1 || !Character.isLetter(name.charAt(0))) {
            return null;
        }
        try {
            double v = Double.parseDouble(s.substring(eq + 1).trim());
            return Slider.of(name, v);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
