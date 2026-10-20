package org.geogebra.common.awt.android;

import org.geogebra.common.awt.GRoundRectangle2D;

import android.graphics.Path;
import android.graphics.RectF;

/**
 * Android implementation of {@link GRoundRectangle2D}.
 */
public class GRoundRectangle2DA extends GShapeA implements GRoundRectangle2D {

    private final RectF impl = new RectF();
    private float arcWidth;
    private float arcHeight;

    @Override
    public void setRoundRect(double x, double y, double w, double h,
            double arcWidth, double arcHeight) {
        impl.set((float) x, (float) y, (float) (x + w), (float) (y + h));
        this.arcWidth = (float) arcWidth;
        this.arcHeight = (float) arcHeight;
    }

    @Override
    public Path androidPath() {
        Path path = newPath();
        path.addRoundRect(impl, arcWidth / 2f, arcHeight / 2f, Path.Direction.CW);
        return path;
    }
}
