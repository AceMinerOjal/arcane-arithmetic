package calc.math;

/**
 * Text metrics the layout engine needs but cannot compute itself (in a pure
 * Java module). The Android renderer implements it from a {@code Paint}; tests
 * supply a deterministic stub. All sizes are in em units (1 = the current font
 * size), so the same layout scales to any pixel size.
 */
public interface Metrics {

    /** Advance width of {@code text} when set at {@code size} em. */
    double width(String text, double size);

    /** Ascent above the baseline of an ordinary character at {@code size} em. */
    double ascent(double size);

    /** Descent below the baseline of an ordinary character at {@code size} em. */
    double descent(double size);

    /** Height (x-height) of a lowercase character at {@code size} em. */
    default double xHeight(double size) {
        return 0.45 * size;
    }

    /** Thickness of fraction bars and radical rules at {@code size} em. */
    default double ruleThickness(double size) {
        return 0.045 * size;
    }

    /** Height of the fraction bar above the baseline, at {@code size} em. */
    default double axisHeight(double size) {
        return 0.25 * size;
    }
}
