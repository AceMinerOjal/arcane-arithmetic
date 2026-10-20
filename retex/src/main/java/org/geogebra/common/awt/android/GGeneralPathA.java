package org.geogebra.common.awt.android;

import org.geogebra.common.awt.GAffineTransform;
import org.geogebra.common.awt.GGeneralPath;
import org.geogebra.common.awt.GPathIterator;
import org.geogebra.common.awt.GPoint2D;
import org.geogebra.common.awt.GRectangle2D;
import org.geogebra.common.awt.GShape;

import android.graphics.Path;

/**
 * Android implementation of {@link GGeneralPath} backed by
 * {@link android.graphics.Path}.
 */
public class GGeneralPathA extends GShapeA implements GGeneralPath {

    private final Path impl;

    public GGeneralPathA() {
        impl = new Path();
    }

    public GGeneralPathA(Path impl) {
        this.impl = impl;
    }

    public GGeneralPathA(int rule) {
        impl = new Path();
        impl.setFillType(rule == GPathIterator.WIND_EVEN_ODD
                ? Path.FillType.EVEN_ODD : Path.FillType.WINDING);
    }

    public Path getImpl() {
        return impl;
    }

    @Override
    public void moveTo(double x, double y) {
        impl.moveTo((float) x, (float) y);
    }

    @Override
    public void reset() {
        impl.reset();
    }

    @Override
    public void lineTo(double x, double y) {
        impl.lineTo((float) x, (float) y);
    }

    @Override
    public void append(GShape s, boolean connect) {
        impl.addPath(((AndroidShape) s).androidPath());
    }

    @Override
    public void closePath() {
        impl.close();
    }

    @Override
    public GShape createTransformedShape(GAffineTransform affineTransform) {
        Path copy = new Path(impl);
        copy.transform(((GAffineTransformA) affineTransform).getImpl());
        return new GGeneralPathA(copy);
    }

    @Override
    public GPoint2D getCurrentPoint() {
        return new GPoint2D();
    }

    @Override
    public boolean contains(GRectangle2D p) {
        return super.contains(p);
    }

    @Override
    public boolean contains(double x, double y, double w, double h) {
        return super.contains(x, y) && super.contains(x + w, y + h);
    }

    @Override
    public boolean contains(GPoint2D p) {
        return contains(p.getX(), p.getY());
    }

    @Override
    public void curveTo(double x1, double y1, double x2, double y2, double x3,
            double y3) {
        impl.cubicTo((float) x1, (float) y1, (float) x2, (float) y2, (float) x3,
                (float) y3);
    }

    @Override
    public void quadTo(double x1, double y1, double x2, double y2) {
        impl.quadTo((float) x1, (float) y1, (float) x2, (float) y2);
    }

    @Override
    public int getWindingRule() {
        return impl.getFillType() == Path.FillType.EVEN_ODD
                ? GPathIterator.WIND_EVEN_ODD : GPathIterator.WIND_NON_ZERO;
    }

    @Override
    public Path androidPath() {
        return impl;
    }
}
