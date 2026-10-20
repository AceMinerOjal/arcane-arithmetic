package com.himamis.retex.renderer.android.font;

import com.himamis.retex.renderer.share.platform.font.Font;
import com.himamis.retex.renderer.share.platform.font.FontFactory;
import com.himamis.retex.renderer.share.platform.font.FontLoader;
import com.himamis.retex.renderer.share.platform.font.FontRenderContext;
import com.himamis.retex.renderer.share.platform.font.TextAttributeProvider;
import com.himamis.retex.renderer.share.platform.font.TextLayout;

import android.graphics.Typeface;

/**
 * Android implementation of {@link FontFactory}.
 */
public class FontFactoryA extends FontFactory {

    public FontFactoryA() {
    }

    @Override
    public Font createFont(String name, int style, int size) {
        return new FontA(Typeface.create(name, style), name, style, size);
    }

    @Override
    public TextLayout createTextLayout(String string, Font font,
            FontRenderContext fontRenderContext) {
        return new TextLayoutA(string, (FontA) font);
    }

    @Override
    public TextAttributeProvider createTextAttributeProvider() {
        return new TextAttributeProviderA();
    }

    @Override
    public FontLoader createFontLoader() {
        return new FontLoaderA();
    }

    @Override
    public int getFontScaleFactor() {
        return FontLoader.FONT_SCALE_FACTOR;
    }
}
