package calc.app.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import calc.math.Box;
import calc.math.MathLayout;
import calc.math.MathParser;

/**
 * A read-only view that typesets a LaTeX-like expression using the central
 * {@code calc.math} engine (fractions, radicals, scripts, fences, big operators,
 * matrices). Used wherever a formula must be shown but not edited: results,
 * graph expression rows, dialog headers and the input-field preview.
 */
public class MathText extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface roman = Typeface.SERIF;
    private final Typeface italic = Typeface.create(Typeface.SERIF, Typeface.ITALIC);
    private final AndroidMetrics metrics;
    private final float padX;
    private final float padY;

    private float emPx;
    private String source = "";
    private Box root;

    public MathText(Context context) {
        this(context, null);
    }

    public MathText(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setColor(Palette.text);
        metrics = new AndroidMetrics(paint);
        float dp = getResources().getDisplayMetrics().density;
        padX = 2f * dp;
        padY = 2f * dp;
        setTextSizeSp(20f);
    }

    public void setTextSizeSp(float sp) {
        emPx = sp * getResources().getDisplayMetrics().scaledDensity;
        relayout();
    }

    public void setTextColor(int color) {
        paint.setColor(color);
        invalidate();
    }

    /** Sets the expression to typeset (LaTeX or calculator syntax). */
    public void setMath(String expression) {
        source = expression == null ? "" : expression;
        relayout();
    }

    public float contentWidth() {
        return root == null ? 0f : (float) root.width;
    }

    public float contentHeight() {
        return root == null ? 0f : (float) (root.height + root.depth);
    }

    private void relayout() {
        root = MathLayout.layout(MathParser.parse(source), emPx, metrics);
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        float h = contentHeight() + 2f * padY;
        h = Math.max(h, getSuggestedMinimumHeight());
        setMeasuredDimension(width, (int) Math.ceil(h) + getPaddingTop() + getPaddingBottom());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (root == null || emPx <= 0f) {
            return;
        }
        float x = getPaddingLeft() + padX;
        float baseline = getPaddingTop() + padY + (float) root.height;
        MathRenderer.draw(canvas, root, x, baseline, paint, emPx, roman, italic);
    }
}
