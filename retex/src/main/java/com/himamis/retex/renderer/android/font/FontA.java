package com.himamis.retex.renderer.android.font;

import java.util.Map;

import com.himamis.retex.renderer.share.platform.font.Font;
import com.himamis.retex.renderer.share.platform.font.FontLoader;
import com.himamis.retex.renderer.share.platform.font.TextAttribute;

import android.graphics.Typeface;

/**
 * Android implementation of the renderer's {@link Font}. Wraps a
 * {@link Typeface} together with the size the font was created/loaded at.
 */
public class FontA implements Font {

    private final Typeface typeface;
    private final String name;
    private final int style;
    private final int size;

    public FontA(Typeface typeface, String name, int style, int size) {
        this.typeface = typeface;
        this.name = name;
        this.style = style;
        this.size = size;
    }

    public Typeface getTypeface() {
        return typeface;
    }

    public String getName() {
        return name;
    }

    /** The size (in px) the font was created at. */
    public int getSize() {
        return size;
    }

    public int getStyle() {
        return style;
    }

    @Override
    public Font deriveFont(Map<TextAttribute, Object> map) {
        // Android Paint has no equivalent for the Java TextAttribute kerning
        // and ligature hints.
        return this;
    }

    @Override
    public Font deriveFont(int type) {
        if (type < 0 || type == style) {
            return this;
        }
        return new FontA(Typeface.create(typeface, type), name, type, size);
    }

    @Override
    public boolean isEqual(Font f) {
        if (!(f instanceof FontA)) {
            return false;
        }
        FontA other = (FontA) f;
        return size == other.size && style == other.style
                && typeface.equals(other.typeface);
    }

    @Override
    public int getScale() {
        return FontLoader.FONT_SCALE_FACTOR;
    }
}
