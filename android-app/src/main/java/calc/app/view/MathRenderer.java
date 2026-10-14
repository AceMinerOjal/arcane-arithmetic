package calc.app.view;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;

import calc.math.Box;

/**
 * Draws a laid-out {@link Box} tree onto a {@link Canvas}. Kept separate from
 * any particular {@code View} so the same code renders the calculator, the graph
 * rows and dialogs. Coordinates follow the layout engine: a box's origin is its
 * left baseline, and a child's {@code y} is a baseline shift that grows upward.
 */
public final class MathRenderer {

    private MathRenderer() {
    }

    /**
     * Draws {@code root} with its origin at {@code (x, baselineY)}.
     *
     * @param baseSizePx pixel size of 1 em (layout {@code size} of the root call)
     */
    public static void draw(Canvas canvas, Box root, float x, float baselineY,
                            Paint paint, float baseSizePx,
                            Typeface roman, Typeface italic) {
        drawBox(canvas, root, x, baselineY, paint, baseSizePx, roman, italic, new Path());
    }

    private static void drawBox(Canvas canvas, Box b, float x, float baselineY,
                                Paint paint, float baseSizePx,
                                Typeface roman, Typeface italic, Path path) {
        switch (b.kind) {
            case GLYPH -> {
                if (!b.glyph.isEmpty()) {
                    paint.setTextSize((float) (baseSizePx * b.size));
                    paint.setTypeface(b.roman ? roman : italic);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawText(b.glyph, x, baselineY, paint);
                }
            }
            case RULE -> {
                paint.setStyle(Paint.Style.FILL);
                canvas.drawRect(x, (float) (baselineY - b.ruleH), (float) (x + b.ruleW),
                        baselineY, paint);
            }
            case DELIM -> drawDelim(canvas, b, x, baselineY, paint, baseSizePx, roman);
            case RADICAL -> drawRadical(canvas, b, x, baselineY, paint, baseSizePx);
            case CONTAINER -> { }
            default -> { }
        }
        for (Box c : b.children) {
            drawBox(canvas, c, (float) (x + c.x), (float) (baselineY - c.y),
                    paint, baseSizePx, roman, italic, path);
        }
    }

    /** A delimiter stretched vertically to span the box's height + depth. */
    private static void drawDelim(Canvas canvas, Box b, float x, float baselineY,
                                  Paint paint, float baseSizePx, Typeface roman) {
        float size = (float) (baseSizePx * b.size);
        paint.setTextSize(size);
        paint.setTypeface(roman);
        paint.setStyle(Paint.Style.FILL);
        Rect bounds = new Rect();
        paint.getTextBounds(b.glyph, 0, b.glyph.length(), bounds);
        float glyphH = Math.max(1f, bounds.height());
        float top = (float) (baselineY - b.height);
        float bottom = (float) (baselineY + b.depth);
        float span = bottom - top;
        canvas.save();
        canvas.translate(x, bottom);
        canvas.scale(1f, span / glyphH);
        canvas.drawText(b.glyph, 0, -bounds.bottom, paint);
        canvas.restore();
    }

    /** The radical sign: a shallow check that rises to meet the overbar. */
    private static void drawRadical(Canvas canvas, Box b, float x, float baselineY,
                                    Paint paint, float baseSizePx) {
        float w = (float) b.width;
        float top = (float) (baselineY - b.height);
        float bottom = baselineY;
        float h = bottom - top;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, baseSizePx * 0.055f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        Path p = new Path();
        p.moveTo(x, top + h * 0.55f);
        p.lineTo(x + w * 0.28f, bottom);
        p.lineTo(x + w * 0.68f, top);
        p.lineTo(x + w, top);
        canvas.drawPath(p, paint);
    }
}
