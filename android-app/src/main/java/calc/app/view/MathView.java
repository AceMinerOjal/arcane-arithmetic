package calc.app.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import calc.engine.display.DisplayNode;
import calc.engine.display.math.DisplayToMath;
import calc.math.Box;
import calc.math.CaretMap;
import calc.math.MathLayout;
import calc.math.MathNode;

/**
 * Editable 2D "natural textbook" math view. The layout and drawing are the same
 * central engine used everywhere else ({@link MathLayout} + {@link MathRenderer}):
 * a {@link DisplayNode} tree is converted to a {@link MathNode} tree, laid out
 * into a {@link Box} tree and drawn. A {@link CaretMap} recovers a caret position
 * for any source index so the line stays editable.
 */
public class MathView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint caretPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface roman = Typeface.SERIF;
    private final Typeface italic = Typeface.create(Typeface.SERIF, Typeface.ITALIC);
    private final AndroidMetrics metrics;
    private final float dp;
    private float padPx;

    private DisplayNode tree;
    private int cursor;
    private float scroll;
    private boolean caretOn = true;

    private Box root;
    private CaretMap caret;
    private float emPx;

    public MathView(Context context) {
        this(context, null);
    }

    public MathView(Context context, AttributeSet attrs) {
        super(context, attrs);
        dp = getResources().getDisplayMetrics().density;
        paint.setTypeface(roman);
        paint.setColor(Palette.text);
        caretPaint.setColor(Palette.green);
        metrics = new AndroidMetrics(paint);
        setTextSizeSp(20f);
        padPx = 2f * dp;
    }

    public void setTextSizeSp(float sp) {
        emPx = sp * getResources().getDisplayMetrics().scaledDensity;
        relayout();
        requestLayout();
        invalidate();
    }

    public void setTextColor(int color) {
        paint.setColor(color);
        invalidate();
    }

    public void setContent(DisplayNode tree, int cursor, int exprLen) {
        this.tree = tree;
        this.cursor = cursor;
        relayout(exprLen);
        requestLayout();
        invalidate();
    }

    public void setCaretVisible(boolean visible) {
        caretOn = visible;
        invalidate();
    }

    // ------------------------------------------------------------- layout

    private void relayout() {
        relayout(tree == null ? 0 : tree.end());
    }

    private void relayout(int len) {
        if (tree == null) {
            root = null;
            caret = null;
            return;
        }
        MathNode node = DisplayToMath.convert(tree);
        root = MathLayout.layout(node, emPx, metrics);
        caret = CaretMap.of(root, Math.max(len, tree.end()), metrics);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        float h = root == null ? 0f : (float) (root.height + root.depth) + 2f * padPx;
        h = Math.max(h, getSuggestedMinimumHeight());
        setMeasuredDimension(width, (int) Math.ceil(h) + getPaddingTop() + getPaddingBottom());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (root == null) {
            return;
        }
        float available = getWidth() - 2f * padPx - getPaddingLeft() - getPaddingRight();
        ensureCaretVisible(available);
        float ox = root.width <= available
                ? getPaddingLeft() + padPx + (available - (float) root.width)
                : getPaddingLeft() + padPx - scroll;
        float baseline = getPaddingTop() + padPx + (float) root.height;
        MathRenderer.draw(canvas, root, ox, baseline, paint, emPx, roman, italic);

        if (caretOn && cursor >= 0 && caret != null) {
            float cx = caret.x(cursor);
            if (!Float.isNaN(cx)) {
                float x = ox + cx;
                float cy = getPaddingTop() + padPx + (float) root.height + caret.baseline(cursor);
                float top = cy - caret.ascent(cursor);
                float bottom = cy + caret.descent(cursor);
                caretPaint.setStrokeWidth(Math.max(dp, emPx * 0.06f));
                canvas.drawLine(x, top, x, bottom, caretPaint);
            }
        }
    }

    private void ensureCaretVisible(float available) {
        if (root == null || caret == null || cursor < 0) {
            return;
        }
        float caretLocal = caret.x(cursor);
        if (Float.isNaN(caretLocal) || root.width <= available) {
            scroll = 0f;
            return;
        }
        float left = scroll;
        float right = scroll + available;
        if (caretLocal < left) {
            scroll = caretLocal - 2f * padPx;
        } else if (caretLocal > right) {
            scroll = caretLocal - available + 2f * padPx;
        }
        scroll = Math.max(0f, Math.min(scroll, (float) root.width - available));
    }
}
