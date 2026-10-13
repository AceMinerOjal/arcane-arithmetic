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
    private float padPx;

    private DisplayNode tree;
    private int cursor;
    private float scroll;
    private boolean caretOn = true;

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
        paint.setTypeface(Typeface.MONOSPACE);
        paint.setColor(0xFFCDD6F4);
        caretPaint.setColor(0xFFA6E3A1);
        setTextSizeSp(20f);
        padPx = 2f * getResources().getDisplayMetrics().density;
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
        root.draw(canvas, ox, oy);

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
            caretPaint.setStrokeWidth(Math.max(2f, paint.getTextSize() * 0.06f));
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

        abstract void draw(Canvas canvas, float x, float baseline);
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
                float px = x + (text.isEmpty() ? 0f : paint.measureText(text, 0, k));
                c.set(start + k, px, baseline, ascent, descent);
            }
        }

        @Override
        void draw(Canvas canvas, float x, float baseline) {
            canvas.drawText(text, x, baseline, paint);
        }
    }

    private static final class RowBox extends Box {
        final List<Box> parts;
        final float gap;

        RowBox(List<Box> parts, float gap) {
            this.parts = parts;
            this.gap = gap;
            float w = 0f;
            float a = 0f;
            float d = 0f;
            for (int i = 0; i < parts.size(); i++) {
                Box p = parts.get(i);
                w += p.width;
                if (i < parts.size() - 1) {
                    w += gap;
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
                px += p.width + gap;
            }
        }

        @Override
        void draw(Canvas canvas, float x, float baseline) {
            float px = x;
            for (int i = 0; i < parts.size(); i++) {
                Box p = parts.get(i);
                p.draw(canvas, px, baseline);
                px += p.width + gap;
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
        void draw(Canvas canvas, float x, float baseline) {
            float numX = x + (width - num.width) / 2f;
            num.draw(canvas, numX, baseline - vpad - num.descent);
            float denX = x + (width - den.width) / 2f;
            den.draw(canvas, denX, baseline + vpad + den.ascent);
            Paint bar = new Paint(paint);
            bar.setStrokeWidth(Math.max(2f, paint.getTextSize() * 0.05f));
            canvas.drawLine(x, baseline, x + width, baseline, bar);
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
        void draw(Canvas canvas, float x, float baseline) {
            inner.draw(canvas, x + parenW + gap, baseline);
            drawParen(canvas, x + parenW, baseline - inner.ascent, baseline + inner.descent, true, paint);
            drawParen(canvas, x + width - parenW, baseline - inner.ascent, baseline + inner.descent,
                    false, paint);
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
        void draw(Canvas canvas, float x, float baseline) {
            radicand.draw(canvas, x + leftPad + glyphW, baseline);
            if (index != null) {
                index.draw(canvas, x, baseline - radicand.ascent * 0.55f);
            }
            float top = baseline - radicand.ascent - overbar;
            float left = x + leftPad;
            Path p = new Path();
            p.moveTo(left, baseline - radicand.ascent * 0.28f);
            p.lineTo(left + glyphW * 0.42f, baseline);
            p.lineTo(left + glyphW, top);
            p.lineTo(x + width - rightPad, top);
            Paint sp = new Paint(paint);
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeWidth(Math.max(2f, paint.getTextSize() * 0.05f));
            sp.setStrokeCap(Paint.Cap.ROUND);
            sp.setStrokeJoin(Paint.Join.ROUND);
            canvas.drawPath(p, sp);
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
        void draw(Canvas canvas, float x, float baseline) {
            base.draw(canvas, x, baseline);
            exp.draw(canvas, x + width - exp.width, baseline - raise);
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
        void draw(Canvas canvas, float x, float baseline) {
            mantissa.draw(canvas, x, baseline);
            float mx = x + mantissa.width + gap;
            mark.draw(canvas, mx, baseline);
            exp.draw(canvas, mx + mark.width, baseline - raise);
        }
    }

    private static final class BigOpBox extends Box {
        final Box glyph;
        final Box body;
        final int start;
        final int end;

        BigOpBox(Box glyph, Box body, int start, int end) {
            this.glyph = glyph;
            this.body = body;
            this.start = start;
            this.end = end;
            this.width = glyph.width + body.width;
            this.ascent = Math.max(glyph.ascent, body.ascent);
            this.descent = Math.max(glyph.descent, body.descent);
            this.startIndex = start;
            this.endIndex = end;
        }

        @Override
        void place(float x, float baseline, Caret c) {
            glyph.place(x, baseline, c);
            body.place(x + glyph.width, baseline, c);
            c.set(start, x, baseline, ascent, descent);
            c.set(end, x + width, baseline, ascent, descent);
        }

        @Override
        void draw(Canvas canvas, float x, float baseline) {
            glyph.draw(canvas, x, baseline);
            body.draw(canvas, x + glyph.width, baseline);
        }
    }

    private static void drawParen(Canvas canvas, float x, float top, float bottom,
                                  boolean opening, Paint paint) {
        float bulge = paint.getTextSize() * 0.16f;
        Path p = new Path();
        if (opening) {
            p.moveTo(x + bulge, top);
            p.quadTo(x - bulge * 0.3f, (top + bottom) / 2f, x + bulge, bottom);
        } else {
            p.moveTo(x - bulge, top);
            p.quadTo(x + bulge * 0.3f, (top + bottom) / 2f, x - bulge, bottom);
        }
        Paint sp = new Paint(paint);
        sp.setStyle(Paint.Style.STROKE);
        sp.setStrokeWidth(Math.max(2f, paint.getTextSize() * 0.05f));
        sp.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawPath(p, sp);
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
                List<Box> parts = new ArrayList<>();
                for (DisplayNode c : r.parts()) {
                    parts.add(measure(c, p));
                }
                return new RowBox(parts, p.getTextSize() * 0.06f);
            }
            if (n instanceof DisplayNode.Group g) {
                return new GroupBox(measure(g.inner(), p), p);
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
                Box glyph = new TextBox(b.glyph(), b.start(), scaled(1.35f));
                List<Box> args = new ArrayList<>();
                for (int i = 0; i < b.args().size(); i++) {
                    if (i > 0) {
                        args.add(new TextBox(",", b.args().get(i).start(), p));
                    }
                    args.add(measure(b.args().get(i), p));
                }
                Box body = new GroupBox(new RowBox(args, p.getTextSize() * 0.06f), p);
                return new BigOpBox(glyph, body, b.start(), b.end());
            }
            return new TextBox("", 0, p);
        }
    }
}
