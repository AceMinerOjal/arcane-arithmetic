package org.geogebra.common.awt.android;

import org.geogebra.common.awt.GAffineTransform;
import org.geogebra.common.awt.GPathIterator;
import org.geogebra.common.awt.GRectangle;
import org.geogebra.common.awt.GRectangle2D;
import org.geogebra.common.awt.GShape;

import android.graphics.Path;
import android.graphics.RectF;

/**
 * Base class for the Android-backed {@link GShape} implementations. Concrete
 * subclasses only have to expose their geometry as an
 * {@link android.graphics.Path}; hit testing and bounds are derived from it.
 */
public abstract class GShapeA implements GShape, AndroidShape {

    @Override
    public GRectangle getBounds() {
        RectF r = pathBounds();
        return new GRectangleA((int) Math.floor(r.left), (int) Math.floor(r.top),
                (int) Math.ceil(r.width()), (int) Math.ceil(r.height()));
    }

    @Override
    public GRectangle2D getBounds2D() {
        RectF r = pathBounds();
        return new GRectangle2DA(r.left, r.top, r.width(), r.height());
    }

    protected RectF pathBounds() {
        RectF r = new RectF();
        androidPath().computeBounds(r, true);
        return r;
    }

    @Override
    public boolean contains(int x, int y) {
        return contains((double) x, (double) y);
    }

    @Override
    public boolean contains(double x, double y) {
        RectF r = pathBounds();
        return x >= r.left && x <= r.right && y >= r.top && y <= r.bottom;
    }

    @Override
    public boolean contains(GRectangle2D rectangle) {
        return contains(rectangle.getX(), rectangle.getY())
                && contains(rectangle.getX() + rectangle.getWidth(),
                        rectangle.getY() + rectangle.getHeight());
    }

    @Override
    public boolean intersects(int x, int y, int w, int h) {
        return intersects((double) x, (double) y, (double) w, (double) h);
    }

    @Override
    public boolean intersects(double x, double y, double w, double h) {
        RectF a = pathBounds();
        RectF b = new RectF((float) x, (float) y, (float) (x + w), (float) (y + h));
        return RectF.intersects(a, b);
    }

    @Override
    public boolean intersects(GRectangle2D r) {
        return intersects(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    @Override
    public GPathIterator getPathIterator(GAffineTransform affineTransform) {
        return null;
    }

    protected static Path newPath() {
        return new Path();
    }
}
