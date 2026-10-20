package calc.app.view;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.View;

import calc.math.LatexWriter;
import calc.math.MathParser;

/**
 * A read-only view that typesets an expression using the vendored GeoGebra TeX
 * renderer. The source is parsed through the calculator's parser and emitted to
 * LaTeX before rendering, matching GeoGebra's spacing and glyphs.
 */
public class MathText extends View {

    private final float padX;
    private final float padY;

    private float emPx;
    private String source = "";
    private String lastLaTeX = "";
    private TexMath.Rendered rendered;

    public MathText(Context context) {
        this(context, null);
    }

    public MathText(Context context, AttributeSet attrs) {
        super(context, attrs);
        float dp = getResources().getDisplayMetrics().density;
        padX = 2f * dp;
        padY = 2f * dp;
        setTextColor(Palette.text);
        setTextSizeSp(20f);
    }

    private double lastSizePx = -1;

    public void setTextSizeSp(float sp) {
        emPx = sp * getResources().getDisplayMetrics().scaledDensity;
        relayout();
    }

    // View has no setTextColor; track it so onDraw can pass it to the renderer.
    private int textColor = Palette.text;

    public void setTextColor(int color) {
        this.textColor = color;
        invalidate();
    }

    /** Sets the expression to typeset (LaTeX or calculator syntax). */
    public void setMath(String expression) {
        source = expression == null ? "" : expression;
        relayout();
    }

    public float contentWidth() {
        return rendered == null ? 0f : (float) rendered.width;
    }

    public float contentHeight() {
        return rendered == null ? 0f : (float) rendered.height();
    }

    private void relayout() {
        String latex = LatexWriter.write(MathParser.parse(source));
        if (emPx > 0f && (rendered == null || !latex.equals(lastLaTeX)
                || Math.abs(lastSizePx - emPx) > 1e-6)) {
            rendered = TexMath.layout(latex, emPx, true);
            lastSizePx = emPx;
        }
        lastLaTeX = latex;
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        float h = contentHeight() + 2f * padY;
        h = Math.max(h, getSuggestedMinimumHeight());
        setMeasuredDimension(width,
                (int) Math.ceil(h) + getPaddingTop() + getPaddingBottom());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (rendered == null || emPx <= 0f) {
            return;
        }
        float x = getPaddingLeft() + padX;
        float baseline = getPaddingTop() + padY + (float) rendered.ascent;
        TexMath.draw(canvas, rendered, x, baseline, textColor);
    }
}
