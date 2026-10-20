package calc.app.view;

import java.util.Arrays;

import calc.math.CaretPositions;
import calc.math.LatexWriter;
import calc.math.MathNode;

/**
 * Caret positions for the editable line, backed by GeoGebra's typesetter. For a
 * source index it emits LaTeX carrying the caret marker at that index, lays it
 * out, and reads the marker's box position — so every caret lands exactly where
 * GeoGebra would put it, including vertically nested carets such as a
 * numerator's.
 *
 * <p>Positions are computed on demand and cached for the lifetime of one view
 * layout, so ordinary left/right moves (which need no geometry) cost nothing
 * and only the positions a gesture actually touches are typeset.
 */
final class TexCaretMap implements CaretPositions {

    private final MathNode node;
    private final double sizePx;
    private final boolean display;
    private final int length;

    private final boolean[] done;
    private final TexMath.Rendered[] rendered;
    private final float[] x;
    private final float[] baseline;
    private final float[] ascent;
    private final float[] descent;

    TexCaretMap(MathNode node, int sourceLen, double sizePx, boolean display) {
        this.node = node;
        this.sizePx = sizePx;
        this.display = display;
        this.length = Math.max(1, sourceLen + 1);
        this.done = new boolean[length];
        this.rendered = new TexMath.Rendered[length];
        this.x = new float[length];
        this.baseline = new float[length];
        this.ascent = new float[length];
        this.descent = new float[length];
        Arrays.fill(x, Float.NaN);
        Arrays.fill(baseline, Float.NaN);
        Arrays.fill(ascent, Float.NaN);
        Arrays.fill(descent, Float.NaN);
    }

    /**
     * The typeset line with the caret marker at {@code i} — the icon to draw,
     * whose marker also gives the caret geometry. {@code null} if it cannot be
     * parsed.
     */
    TexMath.Rendered render(int i) {
        ensure(i);
        return i < 0 || i >= length ? null : rendered[i];
    }

    private void ensure(int i) {
        if (i < 0 || i >= length || done[i]) {
            return;
        }
        done[i] = true;
        TexMath.Rendered r = TexMath.layoutCaret(
                LatexWriter.writeWithCaret(node, i), sizePx, display);
        rendered[i] = r;
        if (r != null && r.hasCaret) {
            // CaretMap semantics: x from the left edge, baseline offset from the
            // line baseline, and the caret's extent around that local baseline.
            x[i] = (float) (r.caretX * sizePx);
            baseline[i] = (float) (r.caretBaseline * sizePx);
            ascent[i] = (float) (0.8 * r.caretScale * sizePx);
            descent[i] = (float) (0.2 * r.caretScale * sizePx);
        }
    }

    @Override
    public int length() {
        return length;
    }

    @Override
    public float x(int i) {
        ensure(i);
        return x[i];
    }

    @Override
    public float baseline(int i) {
        ensure(i);
        return baseline[i];
    }

    @Override
    public float ascent(int i) {
        ensure(i);
        return ascent[i];
    }

    @Override
    public float descent(int i) {
        ensure(i);
        return descent[i];
    }
}
