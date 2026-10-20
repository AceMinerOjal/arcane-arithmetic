package com.himamis.retex.renderer.android.font;

import com.himamis.retex.renderer.share.platform.font.Font;
import com.himamis.retex.renderer.share.platform.font.FontRenderContext;

/**
 * Android implementation of {@link FontRenderContext}. Android's
 * {@link android.graphics.Paint} carries the font state, so the context simply
 * remembers the current font.
 */
public class FontRenderContextA implements FontRenderContext {

    private final Font font;

    public FontRenderContextA(Font font) {
        this.font = font;
    }

    @Override
    public Font getFont() {
        return font;
    }
}
