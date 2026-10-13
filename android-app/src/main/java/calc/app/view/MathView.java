package calc.app.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import calc.engine.display.DisplayNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Native 2D "natural textbook" math view. Lays out a {@link DisplayNode} tree
 * into boxes (rows, stacked fractions, radicals, raised exponents) and draws it
 * with a {@link Canvas}, mapping a linear caret index back to a 2D position.
 */
public class MathView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint caretPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private float padPx;

    private DisplayNode tree;
    private int cursor;
    private float scroll;
    private boolean caretOn = true;

    private final Scratch scratch;

    private Box root;
    private float[] cx;
    private float[] cb;
    private float[] ca;
    private float[] cd;

    public MathView(Context context) {
        this(context, null);
    }

    public MathView(Context context, AttributeSet attrs) {
        super(context, attrs);
        dp = getResources().getDisplayMetrics().density;
        paint.setTypeface(Typeface.MONOSPACE);
        paint.setColor(Palette.text);
        caretPaint.setColor(Palette.green);
        scratch = new Scratch(dp);
        setTextSizeSp(20f);
        padPx = 2f * dp;
    }

    public void setTextSizeSp(float sp) {
        paint.setTextSize(sp * getResources().getDisplayMetrics().scaledDensity);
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

    // ------------------------------------------------------------- layout

    private void relayout() {
        relayout(tree == null ? 0 : sourceLength(tree));
    }

    private void relayout(int len) {
        if (tree == null) {
            root = null;
            return;
        }
        Measurer m = new Measurer(paint);
        root = m.measure(tree, paint);
        int cap = Math.max(len, root == null ? 0 : tree.end()) + 1;
        cx = new float[cap];
        cb = new float[cap];
        ca = new float[cap];
        cd = new float[cap];
        java.util.Arrays.fill(cx, Float.NaN);
        Caret caret = new Caret(cx, cb, ca, cd);
        root.place(0f, root.ascent, caret);
        fillGaps(cx, cb, ca, cd);
    }

    private static int sourceLength(DisplayNode n) {
        return n.end();
    }

    private static void fillGaps(float[] cx, float[] cb, float[] ca, float[] cd) {
        for (int i = 1; i < cx.length; i++) {
            if (Float.isNaN(cx[i])) {
                cx[i] = cx[i - 1];
                cb[i] = cb[i - 1];
                ca[i] = ca[i - 1];
                cd[i] = cd[i - 1];
            }
        }
        for (int i = cx.length - 2; i >= 0; i--) {
            if (Float.isNaN(cx[i])) {
                cx[i] = cx[i + 1];
                cb[i] = cb[i + 1];
                ca[i] = ca[i + 1];
                cd[i] = cd[i + 1];
            }
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        float h = root == null ? 0f : root.height() + 2f * padPx;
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
                ? getPaddingLeft() + padPx + (available - root.width)
                : getPaddingLeft() + padPx - scroll;
        float oy = getPaddingTop() + padPx + root.ascent;
        root.draw(canvas, ox, oy, scratch);

        if (caretOn && cursor >= 0) {
            float x;
            float top;
            float bottom;
            if (cursor < cx.length && !Float.isNaN(cx[cursor])) {
                x = ox + cx[cursor];
                top = getPaddingTop() + padPx + cb[cursor] - ca[cursor];
                bottom = getPaddingTop() + padPx + cb[cursor] + cd[cursor];
            } else {
                Paint.FontMetrics fm = paint.getFontMetrics();
                x = ox;
                top = oy + fm.ascent;
                bottom = oy + fm.descent;
            }
            caretPaint.setStrokeWidth(Math.max(dp, paint.getTextSize() * 0.06f));
            canvas.drawLine(x, top, x, bottom, caretPaint);
        }
    }

    private void ensureCaretVisible(float available) {
        if (root == null || cursor < 0 || cursor >= cx.length || Float.isNaN(cx[cursor])) {
            return;
        }
        if (root.width <= available) {
            scroll = 0f;
            return;
        }
        float caretLocal = cx[cursor];
        float left = scroll;
        float right = scroll + available;
        if (caretLocal < left) {
            scroll = caretLocal - 2f * padPx;
        } else if (caretLocal > right) {
            scroll = caretLocal - available + 2f * padPx;
        }
        scroll = Math.max(0f, Math.min(scroll, root.width - available));
    }

    public void setCaretVisible(boolean visible) {
        caretOn = visible;
        invalidate();
    }

    // -------------------------------------------------------------- boxes

    private static final class Caret {
        final float[] x;
        final float[] b;
        final float[] a;
        final float[] d;

        Caret(float[] x, float[] b, float[] a, float[] d) {
            this.x = x;
            this.b = b;
            this.a = a;
            this.d = d;
        }

        void set(int i, float px, float pbase, float ascent, float descent) {
            if (i < 0 || i >= x.length) {
                return;
            }
            x[i] = px;
            b[i] = pbase;
            a[i] = ascent;
            d[i] = descent;
        }
    }

    private abstract static class Box {
        float width;
        float ascent;
        float descent;
        int startIndex;
        int endIndex;

        float height() {
            return ascent + descent;
        }

        int startIndex() {
            return startIndex;
        }

        int endIndex() {
            return endIndex;
        }

        abstract void place(float x, float baseline, Caret c);

        abstract void draw(Canvas canvas, float x, float baseline, Scratch s);
    }

    /** Shared drawing state so strokes and paths are not rebuilt every frame. */
    private static final class Scratch {
        final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        final float dp;

        Scratch(float dp) {
            this.dp = dp;
        }

        /** Prepares {@link #stroke} for a stroked outline of {@code paint}. */
        void beginStroke(Paint paint, float width) {
            Paint sp = stroke;
            sp.setColor(paint.getColor());
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeWidth(Math.max(dp, width));
            sp.setStrokeCap(Paint.Cap.ROUND);
            sp.setStrokeJoin(Paint.Join.ROUND);
        }
    }

    private static final class TextBox extends Box {
        final String text;
        final int start;
        final Paint paint;
        final float charWidth;

        TextBox(String text, int start, Paint paint) {
            this.text = text;
            this.start = start;
            this.paint = paint;
            Paint.FontMetrics fm = paint.getFontMetrics();
            this.ascent = -fm.ascent;
            this.descent = fm.descent;
            this.width = paint.measureText(text);
            this.charWidth = paint.measureText("0");
            this.startIndex = start;
            this.endIndex = start + text.length();
        }

        @Override
        void place(float x, float baseline, Caret c) {
            for (int k = 0; k <= text.length(); k++) {
                float px = x + (text.isEmpty() ? 0f : charWidth * k);
                c.set(start + k, px, baseline, ascent, descent);
            }
        }

        @Override
        void draw(Canvas canvas, float x, float baseline, Scratch s) {
            canvas.drawText(text, x, baseline, paint);
        }
    }

    private static final class RowBox extends Box {
        final List<Box> parts;
        final float[] gaps;

        RowBox(List<Box> parts, float[] gaps) {
            this.parts = parts;
            this.gaps = gaps;
            float w = 0f;
            float a = 0f;
            float d = 0f;
            for (int i = 0; i < parts.size(); i++) {
                Box p = parts.get(i);
                w += p.width;
                if (i < gaps.length) {
                    w += gaps[i];
                }
                a = Math.max(a, p.ascent);
                d = Math.max(d, p.descent);
            }
            this.width = w;
            this.ascent = a;
            this.descent = d;
            this.startIndex = parts.isEmpty() ? 0 : parts.get(0).startIndex();
            this.endIndex = parts.isEmpty() ? 0 : parts.get(parts.size() - 1).endIndex();
        }

        @Override
        void place(float x, float baseline, Caret c) {
            float px = x;
            for (int i = 0; i < parts.size(); i++) {
                Box p = parts.get(i);
                p.place(px, baseline, c);
                px += p.width + (i < gaps.length ? gaps[i] : 0f);
            }
        }

        @Override
        void draw(Canvas canvas, float x, float baseline, Scratch s) {
            float px = x;
            for (int i = 0; i < parts.size(); i++) {
                Box p = parts.get(i);
                p.draw(canvas, px, baseline, s);
                px += p.width + (i < gaps.length ? gaps[i] : 0f);
            }
        }
    }

    private static final class FracBox extends Box {
        final Box num;
        final Box den;
        final Paint paint;
        final float vpad;

        FracBox(Box num, Box den, Paint paint) {
            this.num = num;
            this.den = den;
            this.paint = paint;
            this.vpad = paint.getTextSize() * 0.20f;
            float hpad = paint.getTextSize() * 0.18f;
            this.width = Math.max(num.width, den.width) + 2f * hpad;
            this.ascent = num.height() + vpad;
            this.descent = den.height() + vpad;
            this.startIndex = num.startIndex();
            this.endIndex = den.endIndex();
        }

        @Override
        void place(float x, float baseline, Caret c) {
            float numX = x + (width - num.width) / 2f;
            num.place(numX, baseline - vpad - num.descent, c);
            float denX = x + (width - den.width) / 2f;
            den.place(denX, baseline + vpad + den.ascent, c);
            c.set(num.startIndex(), x, baseline, ascent, descent);
            c.set(den.endIndex(), x + width, baseline, ascent, descent);
        }

        @Override
        void draw(Canvas canvas, float x, float baseline, Scratch s) {
            float numX = x + (width - num.width) / 2f;
            num.draw(canvas, numX, baseline - vpad - num.descent, s);
            float denX = x + (width - den.width) / 2f;
            den.draw(canvas, denX, baseline + vpad + den.ascent, s);
            s.beginStroke(paint, paint.getTextSize() * 0.05f);
            canvas.drawLine(x, baseline, x + width, baseline, s.stroke);
        }
    }

    private static final class GroupBox extends Box {
        final Box inner;
        final Paint paint;
        final float parenW;
        final float gap;

        GroupBox(Box inner, Paint paint) {
            this.inner = inner;
            this.paint = paint;
            this.parenW = paint.getTextSize() * 0.34f;
            this.gap = paint.getTextSize() * 0.05f;
            float vpad = paint.getTextSize() * 0.10f;
            this.width = inner.width + 2f * parenW + 2f * gap;
            this.ascent = inner.ascent + vpad;
            this.descent = inner.descent + vpad;
            this.startIndex = inner.startIndex() - 1;
            this.endIndex = inner.endIndex() + 1;
        }

        @Override
        void place(float x, float baseline, Caret c) {
            inner.place(x + parenW + gap, baseline, c);
            c.set(inner.startIndex() - 1, x, baseline, ascent, descent);
            c.set(inner.endIndex() + 1, x + width, baseline, ascent, descent);
        }

        @Override
        void draw(Canvas canvas, float x, float baseline, Scratch s) {
            inner.draw(canvas, x + parenW + gap, baseline, s);
            drawParen(canvas, x + parenW, baseline - inner.ascent, baseline + inner.descent, true, paint, s);
            drawParen(canvas, x + width - parenW, baseline - inner.ascent, baseline + inner.descent,
                    false, paint, s);
        }
    }

    private static final class RootBox extends Box {
        final Box radicand;
        final Box index;
        final Paint paint;
        final float glyphW;
        final float overbar;
        final float leftPad;
        final float rightPad;

        RootBox(Box radicand, Box index, Paint paint) {
            this.radicand = radicand;
            this.index = index;
            this.paint = paint;
            this.glyphW = paint.getTextSize() * 0.62f;
            this.overbar = paint.getTextSize() * 0.26f;
            this.leftPad = index == null ? 0f : index.width + paint.getTextSize() * 0.05f;
            this.rightPad = paint.getTextSize() * 0.14f;
            this.width = leftPad + glyphW + radicand.width + rightPad;
            this.ascent = radicand.ascent + overbar;
            this.descent = radicand.descent;
            this.startIndex = radicand.startIndex() - 1;
            this.endIndex = radicand.endIndex() + 1;
        }

        @Override
        void place(float x, float baseline, Caret c) {
            radicand.place(x + leftPad + glyphW, baseline, c);
            if (index != null) {
                index.place(x, baseline - radicand.ascent * 0.55f, c);
            }
            c.set(radicand.startIndex() - 1, x, baseline, ascent, descent);
            c.set(radicand.endIndex() + 1, x + width, baseline, ascent, descent);
        }

        @Override
        void draw(Canvas canvas, float x, float baseline, Scratch s) {
            radicand.draw(canvas, x + leftPad + glyphW, baseline, s);
            if (index != null) {
                index.draw(canvas, x, baseline - radicand.ascent * 0.55f, s);
            }
            float top = baseline - radicand.ascent - overbar;
            float left = x + leftPad;
            Path p = s.path;
            p.reset();
            p.moveTo(left, baseline - radicand.ascent * 0.28f);
            p.lineTo(left + glyphW * 0.42f, baseline);
            p.lineTo(left + glyphW, top);
            p.lineTo(x + width - rightPad, top);
            s.beginStroke(paint, paint.getTextSize() * 0.05f);
            canvas.drawPath(p, s.stroke);
        }
    }

    private static final class PowBox extends Box {
        final Box base;
        final Box exp;
        final float raise;

        PowBox(Box base, Box exp, Paint paint) {
            this.base = base;
            this.exp = exp;
            this.raise = base.ascent * 0.42f;
            this.width = base.width + exp.width + paint.getTextSize() * 0.05f;
            this.ascent = Math.max(base.ascent, raise + exp.ascent);
            this.descent = base.descent;
            this.startIndex = base.startIndex();
            this.endIndex = exp.endIndex();
        }

        @Override
        void place(float x, float baseline, Caret c) {
            base.place(x, baseline, c);
            exp.place(x + width - exp.width, baseline - raise, c);
        }

        @Override
        void draw(Canvas canvas, float x, float baseline, Scratch s) {
            base.draw(canvas, x, baseline, s);
            exp.draw(canvas, x + width - exp.width, baseline - raise, s);
        }
    }

    private static final class SciBox extends Box {
        final Box mantissa;
        final Box mark;
        final Box exp;
        final float raise;
        final float gap;

        SciBox(Box mantissa, Box exp, Paint paint) {
            this.mantissa = mantissa;
            this.exp = exp;
            this.mark = new TextBox("×10", 0, paint);
            this.gap = paint.getTextSize() * 0.05f;
            this.raise = paint.getTextSize() * 0.42f;
            this.width = mantissa.width + gap + mark.width + exp.width;
            this.ascent = Math.max(mantissa.ascent, raise + exp.ascent);
            this.descent = mantissa.descent;
            this.startIndex = mantissa.startIndex();
            this.endIndex = exp.endIndex();
        }

        @Override
        void place(float x, float baseline, Caret c) {
            mantissa.place(x, baseline, c);
            float mx = x + mantissa.width + gap;
            c.set(mantissa.endIndex(), mx, baseline, ascent, descent);
            exp.place(mx + mark.width, baseline - raise, c);
        }

        @Override
        void draw(Canvas canvas, float x, float baseline, Scratch s) {
            mantissa.draw(canvas, x, baseline, s);
            float mx = x + mantissa.width + gap;
            mark.draw(canvas, mx, baseline, s);
            exp.draw(canvas, mx + mark.width, baseline - raise, s);
        }
    }

    private static final class BigOpBox extends Box {
        final Box glyph;
        final Box body;
        final Box lower;
        final Box upper;
        final int start;
        final int end;
        final float opW;
        final float gap;
        final float vGap;
        final boolean limits;

        BigOpBox(Box glyph, Box body, Box lower, Box upper, int start, int end, Paint paint) {
            this.glyph = glyph;
            this.body = body;
            this.lower = lower;
            this.upper = upper;
            this.start = start;
            this.end = end;
            this.limits = upper != null || lower != null;
            this.vGap = paint.getTextSize() * 0.08f;
            this.gap = paint.getTextSize() * 0.14f;
            float opW = glyph.width;
            if (limits) {
                opW = Math.max(opW, lower == null ? 0f : lower.width);
                opW = Math.max(opW, upper == null ? 0f : upper.width);
            }
            this.opW = opW;
            this.width = opW + gap + body.width;
            float a = Math.max(glyph.ascent, body.ascent);
            float d = Math.max(glyph.descent, body.descent);
            if (upper != null) {
                a = Math.max(a, glyph.ascent - vGap + upper.ascent);
            }
            if (lower != null) {
                d = Math.max(d, glyph.descent - vGap + lower.descent);
            }
            this.ascent = a;
            this.descent = d;
            this.startIndex = start;
            this.endIndex = end;
        }

        @Override
        void place(float x, float baseline, Caret c) {
            float gx = limits ? x + (opW - glyph.width) / 2f : x;
            glyph.place(gx, baseline, c);
            if (upper != null) {
                upper.place(x + (opW - upper.width) / 2f,
                        baseline - glyph.ascent + vGap, c);
            }
            if (lower != null) {
                lower.place(x + (opW - lower.width) / 2f,
                        baseline + glyph.descent - vGap, c);
            }
            float bodyBaseline = baseline - (glyph.ascent - glyph.descent) / 2f
                    + (body.ascent - body.descent) / 2f;
            body.place(x + opW + gap, limits ? bodyBaseline : baseline, c);
            c.set(start, x, baseline, ascent, descent);
            c.set(end, x + width, baseline, ascent, descent);
        }

        @Override
        void draw(Canvas canvas, float x, float baseline, Scratch s) {
            float gx = limits ? x + (opW - glyph.width) / 2f : x;
            glyph.draw(canvas, gx, baseline, s);
            if (upper != null) {
                upper.draw(canvas, x + (opW - upper.width) / 2f,
                        baseline - glyph.ascent + vGap, s);
            }
            if (lower != null) {
                lower.draw(canvas, x + (opW - lower.width) / 2f,
                        baseline + glyph.descent - vGap, s);
            }
            float bodyBaseline = baseline - (glyph.ascent - glyph.descent) / 2f
                    + (body.ascent - body.descent) / 2f;
            body.draw(canvas, x + opW + gap, limits ? bodyBaseline : baseline, s);
        }
    }

    /** A subscript rendered smaller and dropped below the base's baseline. */
    private static final class SubBox extends Box {
        final Box base;
        final Box index;
        final float gap;
        final float drop;

        SubBox(Box base, Box index, Paint paint) {
            this.base = base;
            this.index = index;
            this.gap = paint.getTextSize() * 0.04f;
            this.drop = paint.getTextSize() * 0.30f;
            this.width = base.width + gap + index.width;
            this.ascent = base.ascent;
            this.descent = Math.max(base.descent, drop + index.descent);
            this.startIndex = base.startIndex();
            this.endIndex = index.endIndex();
        }

        @Override
        void place(float x, float baseline, Caret c) {
            base.place(x, baseline, c);
            float ix = x + base.width + gap;
            index.place(ix, baseline + drop, c);
            c.set(base.endIndex(), ix, baseline, ascent, descent);
            c.set(index.endIndex(), x + width, baseline, ascent, descent);
        }

        @Override
        void draw(Canvas canvas, float x, float baseline, Scratch s) {
            base.draw(canvas, x, baseline, s);
            index.draw(canvas, x + base.width + gap, baseline + drop, s);
        }
    }

    /** High, stretchable delimiters (e.g. the bars of {@code abs}). */
    private static final class DelimBox extends Box {
        final Box inner;
        final Paint paint;
        final float barW;
        final float gap;
        final int start;
        final int end;

        DelimBox(Box inner, Paint paint, int start, int end) {
            this.inner = inner;
            this.paint = paint;
            this.barW = paint.getTextSize() * 0.13f;
            this.gap = paint.getTextSize() * 0.05f;
            float vpad = paint.getTextSize() * 0.05f;
            this.width = inner.width + 2f * (barW + gap);
            this.ascent = inner.ascent + vpad;
            this.descent = inner.descent + vpad;
            this.start = start;
            this.end = end;
            this.startIndex = start;
            this.endIndex = end;
        }

        @Override
        void place(float x, float baseline, Caret c) {
            inner.place(x + barW + gap, baseline, c);
            c.set(start, x, baseline, ascent, descent);
            c.set(end, x + width, baseline, ascent, descent);
        }

        @Override
        void draw(Canvas canvas, float x, float baseline, Scratch s) {
            inner.draw(canvas, x + barW + gap, baseline, s);
            float top = baseline - inner.ascent;
            float bottom = baseline + inner.descent;
            s.beginStroke(paint, paint.getTextSize() * 0.07f);
            canvas.drawLine(x + gap, top, x + gap, bottom, s.stroke);
            canvas.drawLine(x + width - gap, top, x + width - gap, bottom, s.stroke);
        }
    }

    private static void drawParen(Canvas canvas, float x, float top, float bottom,
                                  boolean opening, Paint paint, Scratch s) {
        float bulge = paint.getTextSize() * 0.16f;
        Path p = s.path;
        p.reset();
        if (opening) {
            p.moveTo(x + bulge, top);
            p.quadTo(x - bulge * 0.3f, (top + bottom) / 2f, x + bulge, bottom);
        } else {
            p.moveTo(x - bulge, top);
            p.quadTo(x + bulge * 0.3f, (top + bottom) / 2f, x - bulge, bottom);
        }
        s.beginStroke(paint, paint.getTextSize() * 0.05f);
        canvas.drawPath(p, s.stroke);
    }

    // ---------------------------------------------------------- measurer

    private static final class Measurer {
        private final Paint base;

        Measurer(Paint base) {
            this.base = base;
        }

        private Paint scaled(float s) {
            Paint p = new Paint(base);
            p.setTextSize(base.getTextSize() * s);
            return p;
        }

        Box measure(DisplayNode n, Paint p) {
            if (n instanceof DisplayNode.Text t) {
                return new TextBox(t.text(), t.start(), p);
            }
            if (n instanceof DisplayNode.Row r) {
                List<DisplayNode> nodes = r.parts();
                List<Box> parts = new ArrayList<>();
                for (DisplayNode c : nodes) {
                    parts.add(measure(c, p));
                }
                return new RowBox(parts, rowGaps(nodes, p.getTextSize()));
            }
            if (n instanceof DisplayNode.Group g) {
                return new GroupBox(measure(g.inner(), p), p);
            }
            if (n instanceof DisplayNode.Delimited d) {
                return new DelimBox(measure(d.inner(), p), p, d.start(), d.end());
            }
            if (n instanceof DisplayNode.Sub s) {
                return new SubBox(measure(s.base(), p), measure(s.index(), scaled(0.62f)), p);
            }
            if (n instanceof DisplayNode.Frac f) {
                return new FracBox(measure(f.numerator(), p), measure(f.denominator(), p), p);
            }
            if (n instanceof DisplayNode.Root r) {
                Box idx = r.index() == null ? null : measure(r.index(), scaled(0.55f));
                return new RootBox(measure(r.radicand(), p), idx, p);
            }
            if (n instanceof DisplayNode.Pow pw) {
                return new PowBox(measure(pw.base(), p), measure(pw.exponent(), scaled(0.62f)), p);
            }
            if (n instanceof DisplayNode.Sci s) {
                return new SciBox(measure(s.mantissa(), p), measure(s.exponent(), scaled(0.62f)), p);
            }
            if (n instanceof DisplayNode.BigOp b) {
                return measureBigOp(b, p);
            }
            return new TextBox("", 0, p);
        }

        private Box measureBigOp(DisplayNode.BigOp b, Paint p) {
            if (isLimitedOp(b.name()) && b.args().size() == 4) {
                Box glyph = new TextBox(b.glyph(), b.start(), scaled(1.35f));
                Box body = measure(b.args().get(0), p);
                Box upper = measure(b.args().get(3), scaled(0.72f));
                Box lower;
                if ("integral".equals(b.name())) {
                    lower = measure(b.args().get(2), scaled(0.72f));
                } else {
                    DisplayNode var = b.args().get(1);
                    DisplayNode lo = b.args().get(2);
                    lower = measure(new DisplayNode.Row(List.of(var,
                            new DisplayNode.Text("=", lo.start()), lo)), scaled(0.72f));
                }
                return new BigOpBox(glyph, body, lower, upper, b.start(), b.end(), p);
            }
            Box glyph = new TextBox(b.glyph(), b.start(), scaled(1.35f));
            List<DisplayNode> nodes = new ArrayList<>();
            for (int i = 0; i < b.args().size(); i++) {
                if (i > 0) {
                    nodes.add(new DisplayNode.Text(",", b.args().get(i).start()));
                }
                nodes.add(b.args().get(i));
            }
            List<Box> parts = new ArrayList<>();
            for (DisplayNode node : nodes) {
                parts.add(measure(node, p));
            }
            Box body = new GroupBox(new RowBox(parts, rowGaps(nodes, p.getTextSize())), p);
            return new BigOpBox(glyph, body, null, null, b.start(), b.end(), p);
        }

        private static boolean isLimitedOp(String name) {
            return "sum".equals(name) || "prod".equals(name) || "integral".equals(name);
        }

        /**
         * Type-aware inter-part spacing (GeoGebra's EuclidianStatic.getSpace):
         * wide around binary operators and commas, tight around unary signs and
         * between implicit-multiplication operands.
         */
        private static float[] rowGaps(List<DisplayNode> nodes, float em) {
            float[] gaps = new float[Math.max(0, nodes.size() - 1)];
            for (int i = 0; i < gaps.length; i++) {
                DisplayNode a = nodes.get(i);
                DisplayNode b = nodes.get(i + 1);
                boolean opA = isBinaryOp(a);
                boolean opB = isBinaryOp(b);
                if (opA || opB) {
                    gaps[i] = opA && i == 0 ? em * 0.06f : em * 0.18f;
                } else {
                    gaps[i] = em * 0.02f;
                }
            }
            return gaps;
        }

        private static boolean isBinaryOp(DisplayNode n) {
            if (!(n instanceof DisplayNode.Text t)) {
                return false;
            }
            String s = t.text();
            return s.length() == 1 && "+-=<>≈×/,".indexOf(s.charAt(0)) >= 0;
        }
    }
}
