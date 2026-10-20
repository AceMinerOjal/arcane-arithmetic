package com.himamis.retex.renderer.android.font;

import com.himamis.retex.renderer.share.exception.ResourceParseException;
import com.himamis.retex.renderer.share.platform.FactoryProvider;
import com.himamis.retex.renderer.share.platform.font.Font;
import com.himamis.retex.renderer.share.platform.font.FontLoader;

import android.content.Context;
import android.graphics.Typeface;

/**
 * Loads the bundled Computer Modern TrueType fonts from the application
 * assets. The {@code name} passed by the renderer is a path such as
 * {@code fonts/latin/jlm_cmr10.ttf} relative to the assets folder.
 */
public class FontLoaderA implements FontLoader {

    private static Context context;

    public static void setContext(Context ctx) {
        context = ctx.getApplicationContext();
    }

    @Override
    public Font loadFont(String name) throws ResourceParseException {
        FactoryProvider.debugS("loadFont():" + name);
        if (context == null) {
            throw new ResourceParseException(
                    "FontLoader: no Android Context registered");
        }
        try {
            Typeface typeface = Typeface.createFromAsset(context.getAssets(), name);
            return new FontA(typeface, name, Font.PLAIN, FONT_SCALE_FACTOR);
        } catch (Exception e) {
            throw new ResourceParseException("FontLoader: FontLoader '" + name
                    + "'. Error message: " + e.getMessage());
        }
    }
}
