package org.geogebra.common.awt.android;

import org.geogebra.common.awt.GRectangle2D;

import android.graphics.Path;
import android.graphics.RectF;

/**
 * Android implementation of {@link GRectangle2D}.
 */
public class GRectangle2DA extends GShapeA implements GRectangle2D {

    protected final RectF impl;

    public GRectangle2DA() {
        impl = new RectF();
    }

    public GRectangle2DA(double x, double y, double w, double h) {
        impl = new RectF((float) x, (float) y, (float) (x + w), (float) (y + h));
    }

    public RectF getImpl() {
        return impl;
    }

    @Override
    public double getX() {
        return impl.left;
    }

    @Override
    public double getY() {
        return impl.top;
    }

    @Override
    public double getWidth() {
        return impl.width();
    }

    @Override
    public double getHeight() {
        return impl.height();
    }

    @Override
    public void setRect(double x, double y, double width, double height) {
        impl.set((float) x, (float) y, (float) (x + width), (float) (y + height));
    }

    @Override
    public void setFrame(double x, double y, double width, double height) {
        setRect(x, y, width, height);
    }

    @Override
    public double getMinX() {
        return impl.left;
    }

    @Override
    public double getMaxX() {
        return impl.right;
    }

    @Override
    public double getMinY() {
        return impl.top;
    }

    @Override
    public double getMaxY() {
        return impl.bottom;
    }

    @Override
    public void add(double x, double y) {
        impl.union((float) x, (float) y);
    }

    @Override
    public GRectangle2D createIntersection(GRectangle2D r) {
        RectF other = new RectF((float) r.getX(), (float) r.getY(),
                (float) (r.getX() + r.getWidth()),
                (float) (r.getY() + r.getHeight()));
        RectF result = new RectF();
        if (result.setIntersect(impl, other)) {
            return new GRectangle2DA(result.left, result.top, result.width(),
                    result.height());
        }
        return new GRectangle2DA();
    }

    @Override
    public boolean intersectsLine(double xc, double yc, double xe, double ye) {
        double minX = Math.min(xc, xe);
        double maxX = Math.max(xc, xe);
        double minY = Math.min(yc, ye);
        double maxY = Math.max(yc, ye);
        return intersects(minX, minY, maxX - minX, maxY - minY);
    }

    @Override
    public boolean contains(double x, double y) {
        return x >= impl.left && x <= impl.right && y >= impl.top
                && y <= impl.bottom;
    }

    @Override
    public boolean intersects(double x, double y, double w, double h) {
        return RectF.intersects(impl,
                new RectF((float) x, (float) y, (float) (x + w), (float) (y + h)));
    }

    @Override
    public Path androidPath() {
        Path path = newPath();
        path.addRect(impl, Path.Direction.CW);
        return path;
    }

    @Override
    public GRectangle2D getBounds2D() {
        return new GRectangle2DA(impl.left, impl.top, impl.width(), impl.height());
    }
}
