package org.geogebra.common.awt.android;

import org.geogebra.common.awt.GDimension;

/**
 * Android implementation of {@link GDimension}.
 */
public class GDimensionA extends GDimension {

    private final int width;
    private final int height;

    public GDimensionA(int width, int height) {
        this.width = width;
        this.height = height;
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public int getHeight() {
        return height;
    }
}
