package calc.app.graph;

import android.graphics.Color;

import calc.app.view.Palette;

/** Colour cycle for graph plots, shared by the rows and the series factory. */
public final class PlotPalette {

    public static final int[] COLORS = {
            Palette.green, Palette.sky, Palette.mauve, Palette.peach,
            Palette.teal, Color.rgb(0xF3, 0x8B, 0xA8), Color.rgb(0xF9, 0xE2, 0xAF)
    };

    private PlotPalette() {
    }

    public static int color(int index) {
        return COLORS[Math.floorMod(index, COLORS.length)];
    }
}
