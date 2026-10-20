package org.geogebra.common.awt.android;

import org.geogebra.common.awt.GBasicStroke;
import org.geogebra.common.awt.GShape;

/**
 * Android implementation of {@link GBasicStroke}. Android has no native
 * {@code BasicStroke}; the parameters are kept and applied to the
 * {@link android.graphics.Paint} when a stroke is set on
 * {@link Graphics2DA}.
 */
public class GBasicStrokeA implements GBasicStroke {

    private final double lineWidth;
    private final int endCap;
    private final int lineJoin;
    private final double miterLimit;
    private final double[] dashArray;
    private final double dashPhase;

    public GBasicStrokeA(double lineWidth) {
        this(lineWidth, CAP_SQUARE, JOIN_MITER, 10.0, null, 0.0);
    }

    public GBasicStrokeA(double lineWidth, int endCap, int lineJoin) {
        this(lineWidth, endCap, lineJoin, 10.0, null, 0.0);
    }

    public GBasicStrokeA(double lineWidth, int endCap, int lineJoin,
            double miterLimit, double[] dashArray, double dashPhase) {
        this.lineWidth = lineWidth;
        this.endCap = endCap;
        this.lineJoin = lineJoin;
        this.miterLimit = miterLimit;
        this.dashArray = dashArray;
        this.dashPhase = dashPhase;
    }

    public double getDashPhase() {
        return dashPhase;
    }

    @Override
    public GShape createStrokedShape(GShape shape, int capacity) {
        // Stroking is purely visual here; the renderer never relies on the
        // geometric outline of a stroked shape.
        return shape;
    }

    @Override
    public int getEndCap() {
        return endCap;
    }

    @Override
    public double getMiterLimit() {
        return miterLimit;
    }

    @Override
    public int getLineJoin() {
        return lineJoin;
    }

    @Override
    public double getLineWidth() {
        return lineWidth;
    }

    @Override
    public double[] getDashArray() {
        return dashArray;
    }
}
