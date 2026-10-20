package org.geogebra.common.awt.android;

import org.geogebra.common.awt.GLine2D;
import org.geogebra.common.awt.GPoint2D;

import android.graphics.Path;

/**
 * Android implementation of {@link GLine2D}.
 */
public class GLine2DA extends GShapeA implements GLine2D {

    private double x1;
    private double y1;
    private double x2;
    private double y2;

    @Override
    public void setLine(double x1, double y1, double x2, double y2) {
        this.x1 = x1;
        this.y1 = y1;
        this.x2 = x2;
        this.y2 = y2;
    }

    @Override
    public GPoint2D getP1() {
        return new GPoint2D(x1, y1);
    }

    @Override
    public GPoint2D getP2() {
        return new GPoint2D(x2, y2);
    }

    @Override
    public double getX1() {
        return x1;
    }

    @Override
    public double getY1() {
        return y1;
    }

    @Override
    public double getX2() {
        return x2;
    }

    @Override
    public double getY2() {
        return y2;
    }

    @Override
    public Path androidPath() {
        Path path = newPath();
        path.moveTo((float) x1, (float) y1);
        path.lineTo((float) x2, (float) y2);
        return path;
    }
}
