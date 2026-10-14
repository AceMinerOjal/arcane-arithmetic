package calc.app.view;

import android.graphics.Paint;
import android.graphics.Typeface;

import calc.math.Metrics;

/**
 * Android {@link Metrics} for the math layout engine. Widths come from a real
 * {@link Paint} (Serif face, which carries the common math symbols); heights use
 * TeX-like constants (an em is about 0.78 above and 0.22 below the baseline) so
 * fractions and radicals keep steady proportions independent of the exact font.
 */
public final class AndroidMetrics implements Metrics {

    private final Paint paint;

    public AndroidMetrics(Paint base) {
        this.paint = new Paint(base);
        this.paint.setTypeface(Typeface.SERIF);
    }

    @Override
    public double width(String text, double size) {
        paint.setTextSize((float) size);
        return paint.measureText(text);
    }

    @Override
    public double ascent(double size) {
        return 0.78 * size;
    }

    @Override
    public double descent(double size) {
        return 0.22 * size;
    }

    @Override
    public double xHeight(double size) {
        return 0.45 * size;
    }

    @Override
    public double ruleThickness(double size) {
        return 0.045 * size;
    }

    @Override
    public double axisHeight(double size) {
        return 0.25 * size;
    }
}
