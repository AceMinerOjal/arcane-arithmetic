package calc.app.ui;

import android.app.Application;

import com.himamis.retex.renderer.android.FactoryProviderAndroid;

import calc.app.view.Palette;
import calc.math.LatexWriter;

/**
 * Application entry point. Its only job is to initialise the TeX renderer
 * ({@link FactoryProviderAndroid}) before any view tries to typeset a formula:
 * some renderer classes read the platform factory during class initialisation,
 * so this must happen as early as possible. It also hands the engine the
 * Catppuccin colour used for empty-field placeholder boxes, so the engine never
 * has to import an Android class.
 */
public class CalcApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        FactoryProviderAndroid.init(this);
        LatexWriter.setPlaceholderColor(Palette.overlay0);
    }
}
