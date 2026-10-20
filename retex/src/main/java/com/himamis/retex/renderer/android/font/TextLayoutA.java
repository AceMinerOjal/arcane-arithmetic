package com.himamis.retex.renderer.android.font;

import org.geogebra.common.awt.GRectangle2D;
import org.geogebra.common.awt.android.GRectangle2DA;

import com.himamis.retex.renderer.share.platform.font.TextLayout;
import com.himamis.retex.renderer.share.platform.graphics.Graphics2DInterface;

import android.graphics.Paint;
import android.graphics.Rect;

/**
 * Android implementation of {@link TextLayout}, used by
 * {@code JavaFontRenderingBox} to render upright text. Bounds are measured
 * with a throw-away {@link Paint} at the font's own size, matching the
 * desktop's {@code java.awt.font.TextLayout} units.
 */
public class TextLayoutA implements TextLayout {

    private final String string;
    private final FontA font;
    private final GRectangle2DA bounds;

    public TextLayoutA(String string, FontA font) {
        this.string = string == null ? "" : string;
        this.font = font;
        this.bounds = measure();
    }

    private GRectangle2DA measure() {
        Paint paint = new Paint();
        paint.setTypeface(font.getTypeface());
        paint.setTextSize(font.getSize());
        Rect r = new Rect();
        paint.getTextBounds(string, 0, string.length(), r);
        // java.awt.font.TextLayout reports y relative to the baseline, i.e.
        // negative for the ascent, hence the same convention is used here.
        float width = paint.measureText(string);
        return new GRectangle2DA(r.left, r.top, width, r.height());
    }

    @Override
    public GRectangle2D getBounds() {
        return bounds;
    }

    @Override
    public void draw(Graphics2DInterface graphics, int x, int y) {
        // The desktop TextLayout draws with its own font, independent of the
        // graphics state, so make sure that font is active here too.
        graphics.setFont(font);
        graphics.drawChars(string.toCharArray(), 0, string.length(), x, y);
    }
}
