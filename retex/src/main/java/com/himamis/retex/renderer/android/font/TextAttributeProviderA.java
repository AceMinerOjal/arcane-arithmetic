package com.himamis.retex.renderer.android.font;

import com.himamis.retex.renderer.share.platform.font.TextAttribute;
import com.himamis.retex.renderer.share.platform.font.TextAttributeProvider;

/**
 * Android implementation of {@link TextAttributeProvider}. Just like the
 * desktop implementation (which reflects over a field-less interface), the
 * lookups always fail, which correctly disables optional kerning/ligature
 * hints.
 */
public class TextAttributeProviderA implements TextAttributeProvider {

    @Override
    public TextAttribute getTextAttribute(String name) {
        return null;
    }

    @Override
    public Integer getTextAttributeValue(String name) {
        return null;
    }
}
