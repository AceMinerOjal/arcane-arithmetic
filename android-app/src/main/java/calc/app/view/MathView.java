package calc.app.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import calc.engine.display.DisplayNode;
import calc.engine.display.math.DisplayToMath;
import calc.math.Box;
import calc.math.CaretMap;
import calc.math.CaretNav;
import calc.math.MathLayout;
import calc.math.MathNode;

/**
 * Editable 2D "natural textbook" math view. The layout and drawing are the same
 * central engine used everywhere else ({@link MathLayout} + {@link MathRenderer}):
 * a {@link DisplayNode} tree is converted to a {@link MathNode} tree, laid out
 * into a {@link Box} tree and drawn. A {@link CaretMap} recovers a caret position
 * for any source index so the line stays editable, and a {@link CaretNav} turns
 * arrow keys and taps into structural caret moves.
 *
 * <p>The caret mirrors GeoGebra's math field (MathQuill): a thin bar that blinks
 * on a 500&nbsp;ms cycle, is made solid again on every edit, and stops blinking
 * when the view is detached or hidden.
 */
public class MathView extends View {

    /** Called when a tap moves the caret; the argument is a source index. */
    public interface OnCaretMoved {
        void onCaretMoved(int cursor);
    }

    /** Blink half-period, matching MathQuill's {@code setInterval(this.blink, 500)}. */
    private static final long BLINK_MS = 500L;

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
    private boolean attached;
    private boolean windowVisible = true;

    private final Handler blinkHandler = new Handler(Looper.getMainLooper());
    /** Toggles the caret's visibility, like MathQuill's {@code Cursor#blink}. */
    private final Runnable blink = new Runnable() {
        @Override
        public void run() {
            caretOn = !caretOn;
            invalidate();
            blinkHandler.postDelayed(this, BLINK_MS);
        }
    };

    private Box root;
    private CaretMap caret;
    private CaretNav nav;
    private float emPx;
    private OnCaretMoved caretListener;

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
        // MathQuill calls Cursor#show() after every edit, so the caret is solid
        // while typing and the blink restarts from the visible phase.
        showCaret();
        requestLayout();
        invalidate();
    }

    /** Forces the caret shown ({@code true}) or hidden ({@code false}). */
    public void setCaretVisible(boolean visible) {
        if (visible) {
            showCaret();
        } else {
            hideCaret();
        }
    }

    /** MathQuill's {@code Cursor#show()}: solid caret, blink interval restarted. */
    private void showCaret() {
        caretOn = true;
        blinkHandler.removeCallbacks(blink);
        if (attached && windowVisible) {
            blinkHandler.postDelayed(blink, BLINK_MS);
        }
        invalidate();
    }

    /** MathQuill's {@code Cursor#hide()}: stop blinking and hide the caret. */
    private void hideCaret() {
        stopBlink();
        caretOn = false;
        invalidate();
    }

    private void stopBlink() {
        blinkHandler.removeCallbacks(blink);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        showCaret();
    }

    @Override
    protected void onDetachedFromWindow() {
        attached = false;
        stopBlink();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        windowVisible = visibility == VISIBLE;
        if (windowVisible) {
            showCaret();
        } else {
            stopBlink();
        }
    }

    /** Registers a listener for caret moves caused by tapping the rendered line. */
    public void setOnCaretMoved(OnCaretMoved listener) {
        this.caretListener = listener;
    }

    // ---------------------------------------------------------- navigation

    /** Previous caret position, or {@link CaretNav#EDGE}. */
    public int cursorLeft(int from) {
        return nav == null ? CaretNav.EDGE : nav.left(from);
    }

    /** Next caret position, or {@link CaretNav#EDGE}. */
    public int cursorRight(int from) {
        return nav == null ? CaretNav.EDGE : nav.right(from);
    }

    /** Structural move up, or {@link CaretNav#EDGE}. */
    public int cursorUp(int from) {
        return nav == null ? CaretNav.EDGE : nav.up(from);
    }

    /** Structural move down, or {@link CaretNav#EDGE}. */
    public int cursorDown(int from) {
        return nav == null ? CaretNav.EDGE : nav.down(from);
    }

    /** Start of the whole line. */
    public int cursorHome() {
        return nav == null ? 0 : nav.home();
    }

    /** End of the whole line. */
    public int cursorEnd() {
        return nav == null ? 0 : nav.end();
    }

    // ------------------------------------------------------------- layout

    private void relayout() {
        relayout(tree == null ? 0 : tree.end());
    }

    private void relayout(int len) {
        if (tree == null) {
            root = null;
            caret = null;
            nav = null;
            return;
        }
        MathNode node = DisplayToMath.convert(tree);
        root = MathLayout.layout(node, emPx, metrics);
        caret = CaretMap.of(root, Math.max(len, tree.end()), metrics);
        nav = CaretNav.of(tree, caret);
    }

    /** Left edge of the expression in view coordinates (mirrors {@link #onDraw}). */
    private float originX() {
        float available = getWidth() - 2f * padPx - getPaddingLeft() - getPaddingRight();
        if (root.width <= available) {
            return getPaddingLeft() + padPx + (available - (float) root.width);
        }
        return getPaddingLeft() + padPx - scroll;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (root == null || nav == null) {
            return false;
        }
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            return true;
        }
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            float localX = event.getX() - originX();
            float localY = event.getY() - getPaddingTop() - padPx - (float) root.height;
            int index = nav.seek(localX, localY);
            if (caretListener != null) {
                caretListener.onCaretMoved(index);
            }
            performClick();
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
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
        float ox = originX();
        float baseline = getPaddingTop() + padPx + (float) root.height;
        MathRenderer.draw(canvas, root, ox, baseline, paint, roman, italic);

        if (caretOn && cursor >= 0 && caret != null) {
            float cx = caret.x(cursor);
            if (!Float.isNaN(cx)) {
                float x = ox + cx;
                float cy = getPaddingTop() + padPx + (float) root.height + caret.baseline(cursor);
                float ascent = caret.ascent(cursor);
                float descent = caret.descent(cursor);
                // An empty row has no glyphs to give the caret a height, so fall
                // back to the font's strut (MathQuill keeps an invisible "c").
                if (ascent + descent < emPx * 0.3f) {
                    ascent = (float) metrics.ascent(emPx);
                    descent = (float) metrics.descent(emPx);
                }
                caretPaint.setStrokeWidth(Math.max(dp, emPx * 0.06f));
                canvas.drawLine(x, cy - ascent, x, cy + descent, caretPaint);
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
