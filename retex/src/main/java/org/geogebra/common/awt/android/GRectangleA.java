package org.geogebra.common.awt.android;

import org.geogebra.common.awt.GPoint2D;
import org.geogebra.common.awt.GRectangle;

/**
 * Android implementation of {@link GRectangle} (an integer-flavoured
 * rectangle).
 */
public class GRectangleA extends GRectangle2DA implements GRectangle {

    public GRectangleA() {
        super();
    }

    public GRectangleA(int x, int y, int width, int height) {
        super(x, y, width, height);
    }

    @Override
    public void setBounds(int x, int y, int width, int height) {
        setRect(x, y, width, height);
    }

    @Override
    public void setLocation(int x, int y) {
        setRect(x, y, getWidth(), getHeight());
    }

    @Override
    public void setBounds(GRectangle rectangle) {
        setRect(rectangle.getX(), rectangle.getY(), rectangle.getWidth(),
                rectangle.getHeight());
    }

    @Override
    public void add(GRectangle r) {
        add(r.getX(), r.getY());
        add(r.getX() + r.getWidth(), r.getY() + r.getHeight());
    }

    @Override
    public boolean contains(GPoint2D p1) {
        return contains(p1.getX(), p1.getY());
    }

    @Override
    public GRectangle union(GRectangle r) {
        float left = Math.min(impl.left, (float) r.getX());
        float top = Math.min(impl.top, (float) r.getY());
        float right = Math.max(impl.right, (float) (r.getX() + r.getWidth()));
        float bottom = Math.max(impl.bottom, (float) (r.getY() + r.getHeight()));
        return new GRectangleA((int) left, (int) top, (int) (right - left),
                (int) (bottom - top));
    }

    @Override
    public void setSize(int width, int height) {
        setRect(getX(), getY(), width, height);
    }
}
