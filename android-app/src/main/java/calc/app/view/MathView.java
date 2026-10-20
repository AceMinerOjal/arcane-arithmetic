package calc.app.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import calc.engine.display.DisplayNode;
import calc.engine.display.math.DisplayToMath;
import calc.math.CaretTree;
import calc.math.FieldPos;
import calc.math.MathNode;

/**
 * Editable 2D "natural textbook" math view. The line is typeset by the vendored
 * GeoGebra renderer ({@link TexMath}) so it is pixel-identical to GeoGebra, and
 * the caret is GeoGebra's own: a marker is embedded at the caret's projected
 * source index and its box position is read back from the typeset output
 * ({@link TexCaretMap}), so the caret lands exactly on the glyphs.
 *
 * <p>The caret is a <em>structural</em> position ({@link FieldPos}) over the
 * display tree; navigation ({@link CaretTree}) moves it field-to-field exactly
 * like GeoGebra's {@code CursorController}. Rendering projects the position back
 * to a source index for the marker, so the layout stays glyph-identical.
 *
 * <p>The caret blinks on GeoGebra/MathQuill's 500&nbsp;ms cycle, is made solid
 * again on every edit, and stops blinking when detached or hidden.
 */
public class MathView extends View {

    /** Called when a tap moves the caret; the argument is the structural position. */
    public interface OnCaretMoved {
        void onCaretMoved(FieldPos cursor);
    }

    /** Blink half-period, matching MathQuill's {@code setInterval(this.blink, 500)}. */
    private static final long BLINK_MS = 500L;

    /**
     * Horizontal scroll padding, matching GeoGebra's
     * {@code MathFieldInternal.PADDING_LEFT_SCROLL}: the caret is kept this far
     * from either edge, but never more than a third of the visible width.
     */
    private static final float SCROLL_PADDING_DP = 20f;

    private final Paint caretPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private float padPx;
    private float emPx;
    private int textColor = Palette.text;

    private DisplayNode tree;
    private FieldPos cursor = FieldPos.root(0);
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

    private TexCaretMap texCaret;
    private CaretTree nav;
    /** Layout identity of {@link #texCaret}; null forces a rebuild. */
    private DisplayNode lastTree;
    private int lastLen = -1;
    private double lastSize = -1;
    private OnCaretMoved caretListener;

    public MathView(Context context) {
        this(context, null);
    }

    public MathView(Context context, AttributeSet attrs) {
        super(context, attrs);
        dp = getResources().getDisplayMetrics().density;
        caretPaint.setColor(Palette.green);
        setTextSizeSp(20f);
        padPx = 2f * dp;
    }

    public void setTextSizeSp(float sp) {
        emPx = sp * getResources().getDisplayMetrics().scaledDensity;
        lastTree = null; // font size changed: rebuild the typeset line
        relayout();
        requestLayout();
        invalidate();
    }

    public void setTextColor(int color) {
        textColor = color;
        invalidate();
    }

    public void setContent(DisplayNode tree, FieldPos cursor, int exprLen) {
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

    /** Previous structural position, or {@code null} at the start. */
    public FieldPos cursorLeft(FieldPos from) {
        return nav == null ? null : nav.left(from);
    }

    /** Next structural position, or {@code null} at the end. */
    public FieldPos cursorRight(FieldPos from) {
        return nav == null ? null : nav.right(from);
    }

    /** Structural move up, or {@code null} when there is nowhere to go. */
    public FieldPos cursorUp(FieldPos from) {
        return nav == null ? null : nav.up(from);
    }

    /** Structural move down, or {@code null} when there is nowhere to go. */
    public FieldPos cursorDown(FieldPos from) {
        return nav == null ? null : nav.down(from);
    }

    /** Start of the whole line. */
    public FieldPos cursorHome() {
        return nav == null ? FieldPos.root(0) : nav.home();
    }

    /** End of the whole line. */
    public FieldPos cursorEnd() {
        return nav == null ? FieldPos.root(0) : nav.end();
    }

    /** The structural position at (or nearest to) a source index. */
    public FieldPos cursorAt(int index) {
        return nav == null ? FieldPos.root(0) : nav.resolve(index);
    }

    /**
     * Resolves a source index against an arbitrary tree, for re-anchoring the
     * caret after an edit (when the view's own tree is not yet updated).
     */
    public FieldPos cursorAtOn(DisplayNode tree, int index, int sourceLen) {
        return CaretTree.of(tree, Math.max(sourceLen, tree.end())).resolve(index);
    }

    /** The source index a structural position projects to. */
    public int cursorIndex(FieldPos pos) {
        return nav == null ? 0 : nav.project(pos);
    }

    /**
     * Source range a backward delete at {@code from} should remove, or
     * {@code null} to delete a single character. Function names delete whole,
     * matching the way the caret crosses them.
     */
    public int[] deleteRange(FieldPos from) {
        if (nav == null || tree == null) {
            return null;
        }
        return nav.deleteRange(nav.project(from));
    }

    /**
     * The caret position nearest to a tapped point (view-local x, baseline offset),
     * using GeoGebra's {@code MathFieldInternal.moveToSelectionIterative} cost: the
     * Manhattan distance {@code |caretX - x| + |caretY - y|} to the caret's own
     * baseline point, scanned in reading order with ties going to the first.
     */
    private FieldPos seek(float x, float baselineY) {
        if (nav == null || texCaret == null) {
            return FieldPos.root(0);
        }
        FieldPos best = FieldPos.root(0);
        double bestCost = Double.MAX_VALUE;
        for (FieldPos p : nav.allPositions()) {
            int i = nav.project(p);
            float sx = texCaret.x(i);
            if (Float.isNaN(sx)) {
                continue;
            }
            double cost = Math.abs(sx - x) + Math.abs(texCaret.baseline(i) - baselineY);
            if (cost < bestCost) {
                bestCost = cost;
                best = p;
            }
        }
        return nav.snapToPlaceholder(best);
    }

    // ------------------------------------------------------------- layout

    private void relayout() {
        relayout(tree == null ? 0 : tree.end());
    }

    private void relayout(int len) {
        if (tree == null) {
            texCaret = null;
            nav = null;
            lastTree = null;
            lastLen = -1;
            return;
        }
        int sourceLen = Math.max(len, tree.end());
        boolean reusable = texCaret != null && lastTree != null
                && lastTree.equals(tree) && lastLen == sourceLen && lastSize == emPx;
        if (!reusable) {
            MathNode node = DisplayToMath.convert(tree);
            texCaret = new TexCaretMap(node, sourceLen, emPx, true);
            lastTree = tree;
            lastLen = sourceLen;
            lastSize = emPx;
        }
        nav = CaretTree.of(tree, sourceLen);
    }

    /** The typeset line carrying the caret marker at the current cursor. */
    private TexMath.Rendered display() {
        return texCaret == null ? null : texCaret.render(nav == null ? 0 : nav.project(cursor));
    }

    /** Left edge of the expression in view coordinates (mirrors {@link #onDraw}). */
    private float originX(TexMath.Rendered r, float available) {
        if (r.width <= available) {
            return getPaddingLeft() + padPx + (float) (available - r.width);
        }
        return getPaddingLeft() + padPx - scroll;
    }

    private float availableWidth() {
        return getWidth() - 2f * padPx - getPaddingLeft() - getPaddingRight();
    }

    /** The line's baseline in view coordinates. */
    private float baselineY(TexMath.Rendered r) {
        return getPaddingTop() + padPx + (float) r.ascent;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (texCaret == null || nav == null) {
            return false;
        }
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            return true;
        }
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            TexMath.Rendered r = display();
            if (r == null) {
                return false;
            }
            float ox = originX(r, availableWidth());
            float localX = event.getX() - ox;
            float localY = event.getY() - baselineY(r);
            FieldPos hit = seek(localX, localY);
            if (caretListener != null) {
                caretListener.onCaretMoved(hit);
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
        TexMath.Rendered r = display();
        float h = r == null ? 0f : (float) r.height() + 2f * padPx;
        h = Math.max(h, getSuggestedMinimumHeight());
        setMeasuredDimension(width, (int) Math.ceil(h) + getPaddingTop() + getPaddingBottom());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        TexMath.Rendered r = display();
        if (r == null) {
            return;
        }
        float available = availableWidth();
        ensureCaretVisible(r, available);
        float ox = originX(r, available);
        float baseline = baselineY(r);
        TexMath.draw(canvas, r, ox, baseline, textColor);

        if (caretOn && r.hasCaret) {
            double sizePx = r.icon.getPointSize();
            float x = (float) (ox + r.caretX * sizePx);
            float top = (float) (baseline + r.caretTop() * sizePx);
            float h = (float) (r.caretHeight() * sizePx);
            // GeoGebra's caret is a hairline one em tall (0.8 em above the
            // baseline, 0.2 below): TeXIcon.paintCursor draws max(1, h / 20).
            float w = Math.max(1f, h / 20f);
            canvas.drawRect(x, top, x + w, top + h, caretPaint);
        }
    }

    private void ensureCaretVisible(TexMath.Rendered r, float available) {
        if (!r.hasCaret) {
            scroll = 0f;
            return;
        }
        float caretLocal = (float) (r.caretX * r.icon.getPointSize());
        if (r.width <= available) {
            scroll = 0f;
            return;
        }
        // GeoGebra's MathFieldInternal.getHorizontalScroll: keep the caret at
        // least `padding` from either edge, where padding is the fixed left-scroll
        // margin clamped to a third of the visible width.
        float padding = Math.min(SCROLL_PADDING_DP * dp, available / 3f);
        if (available + scroll - padding < caretLocal) {
            scroll = caretLocal - available + padding;
        } else if (caretLocal < scroll + padding) {
            scroll = caretLocal - padding;
        }
        scroll = Math.max(0f, Math.min(scroll, (float) r.width - available));
    }
}
