package com.himamis.retex.renderer.android;

import org.geogebra.common.awt.AwtFactory;
import org.geogebra.common.awt.android.AwtFactoryA;

import com.himamis.retex.renderer.android.font.FontFactoryA;
import com.himamis.retex.renderer.android.font.FontLoaderA;
import com.himamis.retex.renderer.android.graphics.GraphicsFactoryA;
import com.himamis.retex.renderer.share.platform.FactoryProvider;
import com.himamis.retex.renderer.share.CursorBox;
import com.himamis.retex.renderer.share.platform.font.FontFactory;
import com.himamis.retex.renderer.share.platform.graphics.GraphicsFactory;

import android.content.Context;

/**
 * Entry point that wires the platform-independent JLaTeXMath renderer to the
 * Android implementations. Must be called once (typically from
 * {@code Application.onCreate}) before any formula is laid out, because some
 * boxes read {@link AwtFactory#getPrototype()} during class initialisation.
 */
public final class FactoryProviderAndroid extends FactoryProvider {

    private static boolean initialized;

    private FactoryProviderAndroid() {
        // use ReTeX.init(...)
    }

    /**
     * Initialises the renderer for the given Android context. Safe to call
     * multiple times.
     *
     * @param context any context; the application context is retained
     */
    public static void init(Context context) {
        if (initialized) {
            return;
        }
        FontLoaderA.setContext(context);
        // The AwtFactory prototype must exist before any renderer class that
        // touches AwtFactory.getPrototype() gets initialised.
        AwtFactory.setPrototypeIfNull(new AwtFactoryA());
        FactoryProvider.setInstance(new FactoryProviderAndroid());
        // The caret marker (\jlmcursor) is used purely as a position probe; the
        // view draws GeoGebra's caret itself, so the marker's own glyph must
        // never paint.
        CursorBox.setBlink(false);
        initialized = true;
    }

    @Override
    protected FontFactory createFontFactory() {
        return new FontFactoryA();
    }

    @Override
    protected GraphicsFactory createGraphicsFactory() {
        return new GraphicsFactoryA();
    }
}
