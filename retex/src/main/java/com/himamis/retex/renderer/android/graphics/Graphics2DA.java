package com.himamis.retex.renderer.android.graphics;

import org.geogebra.common.awt.GAffineTransform;
import org.geogebra.common.awt.GBasicStroke;
import org.geogebra.common.awt.GColor;
import org.geogebra.common.awt.GShape;
import org.geogebra.common.awt.RenderingHints;
import org.geogebra.common.awt.android.AndroidShape;
import org.geogebra.common.awt.android.GAffineTransformA;
import org.geogebra.common.awt.android.GBasicStrokeA;

import com.himamis.retex.renderer.android.font.FontA;
import com.himamis.retex.renderer.android.font.FontRenderContextA;
import com.himamis.retex.renderer.share.platform.font.Font;
import com.himamis.retex.renderer.share.platform.font.FontLoader;
import com.himamis.retex.renderer.share.platform.font.FontRenderContext;
import com.himamis.retex.renderer.share.platform.graphics.Graphics2DInterface;
import com.himamis.retex.renderer.share.platform.graphics.Image;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * Android implementation of {@link Graphics2DInterface} drawing onto an
 * {@link android.graphics.Canvas}. The transform is kept on the canvas (so
 * save/restore maps to canvas save/restore) while colour, font and stroke live
 * on a private {@link Paint}.
 */
public class Graphics2DA implements Graphics2DInterface {

    private final Canvas canvas;
    private final Paint paint;

    private FontA font;
    private GColor color = GColor.BLACK;
    private GBasicStroke stroke = new GBasicStrokeA(1);
    private int renderingHint = 0;

    public Graphics2DA(Canvas canvas) {
        this.canvas = canvas;
        this.paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        this.paint.setStyle(Paint.Style.FILL);
    }

    public Canvas getCanvas() {
        return canvas;
    }

    private void applyStroke() {
        paint.setStrokeWidth((float) stroke.getLineWidth());
        switch (stroke.getEndCap()) {
        case GBasicStroke.CAP_ROUND:
            paint.setStrokeCap(Paint.Cap.ROUND);
            break;
        case GBasicStroke.CAP_SQUARE:
            paint.setStrokeCap(Paint.Cap.SQUARE);
            break;
        default:
            paint.setStrokeCap(Paint.Cap.BUTT);
            break;
        }
        switch (stroke.getLineJoin()) {
        case GBasicStroke.JOIN_ROUND:
            paint.setStrokeJoin(Paint.Join.ROUND);
            break;
        case GBasicStroke.JOIN_BEVEL:
            paint.setStrokeJoin(Paint.Join.BEVEL);
            break;
        default:
            paint.setStrokeJoin(Paint.Join.MITER);
            break;
        }
        paint.setStrokeMiter((float) stroke.getMiterLimit());
    }

    @Override
    public void setStroke(GBasicStroke stroke) {
        this.stroke = stroke;
        applyStroke();
    }

    @Override
    public GBasicStroke getStroke() {
        return stroke;
    }

    @Override
    public void setColor(GColor color) {
        this.color = color;
        paint.setColor(color.getARGB());
    }

    @Override
    public GColor getColor() {
        return color;
    }

    @Override
    public GAffineTransform getTransform() {
        return new GAffineTransformA(canvas.getMatrix());
    }

    @Override
    public void saveTransform() {
        canvas.save();
    }

    @Override
    public void restoreTransform() {
        canvas.restore();
    }

    @Override
    public Font getFont() {
        if (font == null) {
            return defaultFont();
        }
        return font;
    }

    /**
     * The renderer assumes {@code getFont()} is never null: {@code CharBox}
     * reads the current font and compares it against the one it is about to set.
     * A fresh {@link Graphics2DA} has no font yet, so fall back to the paint's
     * own default typeface at a nominal size and remember it. It is only ever
     * used for that equality check and is replaced on the first {@code setFont}.
     */
    private FontA defaultFont() {
        FontA f = new FontA(paint.getTypeface(), "default", Font.PLAIN,
                FontLoader.FONT_SCALE_FACTOR);
        font = f;
        paint.setTextSize(f.getSize());
        return f;
    }

    @Override
    public void setFont(Font font) {
        if (font instanceof FontA) {
            this.font = (FontA) font;
            paint.setTypeface(this.font.getTypeface());
            paint.setTextSize(this.font.getSize());
        }
    }

    @Override
    public void fillRect(double x, double y, double width, double height) {
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect((float) x, (float) y, (float) (x + width),
                (float) (y + height), paint);
    }

    @Override
    public void fill(GShape shape) {
        paint.setStyle(Paint.Style.FILL);
        canvas.drawPath(pathOf(shape), paint);
    }

    @Override
    public void draw(GShape shape) {
        applyStroke();
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawPath(pathOf(shape), paint);
    }

    private static Path pathOf(GShape shape) {
        if (shape instanceof AndroidShape) {
            return ((AndroidShape) shape).androidPath();
        }
        throw new IllegalArgumentException(
                "Unknown shape type: " + shape.getClass());
    }

    @Override
    public void drawChars(char[] data, int offset, int length, int x, int y) {
        paint.setStyle(Paint.Style.FILL);
        canvas.drawText(data, offset, length, x, y, paint);
    }

    @Override
    public void drawArc(int x, int y, int width, int height, int startAngle,
            int arcAngle) {
        applyStroke();
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawArc(new RectF(x, y, x + width, y + height), startAngle,
                arcAngle, true, paint);
    }

    @Override
    public void fillArc(int x, int y, int width, int height, int startAngle,
            int arcAngle) {
        paint.setStyle(Paint.Style.FILL);
        canvas.drawArc(new RectF(x, y, x + width, y + height), startAngle,
                arcAngle, true, paint);
    }

    @Override
    public void translate(double x, double y) {
        canvas.translate((float) x, (float) y);
    }

    @Override
    public void scale(double x, double y) {
        canvas.scale((float) x, (float) y);
    }

    @Override
    public void rotate(double theta, double x, double y) {
        canvas.rotate((float) Math.toDegrees(theta), (float) x, (float) y);
    }

    @Override
    public void rotate(double theta) {
        canvas.rotate((float) Math.toDegrees(theta));
    }

    @Override
    public void drawImage(Image image, int x, int y) {
        if (image instanceof ImageA) {
            canvas.drawBitmap(((ImageA) image).getBitmap(), x, y, paint);
        }
    }

    @Override
    public void drawImage(Image image, GAffineTransform transform) {
        if (!(image instanceof ImageA)) {
            return;
        }
        int save = canvas.save();
        canvas.concat(((GAffineTransformA) transform).getImpl());
        canvas.drawBitmap(((ImageA) image).getBitmap(), 0, 0, paint);
        canvas.restoreToCount(save);
    }

    @Override
    public FontRenderContext getFontRenderContext() {
        return new FontRenderContextA(font);
    }

    @Override
    public void setRenderingHint(int key, int value) {
        this.renderingHint = value;
        switch (key) {
        case RenderingHints.KEY_ANTIALIASING:
            paint.setAntiAlias(value == RenderingHints.VALUE_ANTIALIAS_ON);
            break;
        case RenderingHints.KEY_TEXT_ANTIALIASING:
            paint.setSubpixelText(value == RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            break;
        case RenderingHints.KEY_INTERPOLATION:
            paint.setFilterBitmap(
                    value == RenderingHints.VALUE_INTERPOLATION_BILINEAR
                            || value == RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            break;
        default:
            break;
        }
    }

    @Override
    public int getRenderingHint(int key) {
        return renderingHint;
    }

    @Override
    public void dispose() {
        // nothing to release
    }
}
