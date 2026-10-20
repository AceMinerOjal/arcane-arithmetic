package calc.math;

/**
 * Read-only view of caret positions for a laid-out expression: for each source
 * index, where the caret sits — its {@code x} from the line's left edge, the
 * {@code baseline} offset from the line's baseline (so vertically nested carets
 * such as a numerator's sit at their own height), and the {@code ascent} and
 * {@code descent} giving the caret's vertical extent around that local
 * baseline.
 *
 * <p>Extracted from {@link CaretMap} so {@link CaretNav} can navigate over
 * whichever renderer drew the line: {@link CaretMap} answers from the engine's
 * own layout, while the Android view's TeX-backed map answers from GeoGebra's
 * typesetter.
 */
public interface CaretPositions {

    /** Number of covered positions (source length + 1). */
    int length();

    /** Caret x for index {@code i}, or {@link Float#NaN} when out of range. */
    float x(int i);

    /** Baseline y for index {@code i} relative to the line baseline, or NaN. */
    float baseline(int i);

    /** Height above the local baseline at index {@code i}, or NaN. */
    float ascent(int i);

    /** Height below the local baseline at index {@code i}, or NaN. */
    float descent(int i);
}
