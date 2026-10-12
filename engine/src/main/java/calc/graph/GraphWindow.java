package calc.graph;

/**
 * A rectangular viewport in world coordinates plus the affine transforms to and
 * from a pixel canvas (guide section 7). Pure math so it is unit-testable; the
 * UI owns the actual {@code Canvas}.
 */
public final class GraphWindow {

    public double xMin;
    public double xMax;
    public double yMin;
    public double yMax;

    public GraphWindow() {
        standard();
    }

    public GraphWindow(double xMin, double xMax, double yMin, double yMax) {
        set(xMin, xMax, yMin, yMax);
    }

    public void set(double xMin, double xMax, double yMin, double yMax) {
        this.xMin = xMin;
        this.xMax = xMax;
        this.yMin = yMin;
        this.yMax = yMax;
    }

    /** The default window used by reset / the standard-window button. */
    public void standard() {
        set(-10, 10, -10, 10);
    }

    public double xRange() {
        return xMax - xMin;
    }

    public double yRange() {
        return yMax - yMin;
    }

    public double xToPx(double x, int width) {
        return (x - xMin) / xRange() * width;
    }

    public double yToPx(double y, int height) {
        return (yMax - y) / yRange() * height;
    }

    public double pxToX(double px, int width) {
        return xMin + px / width * xRange();
    }

    public double pxToY(double py, int height) {
        return yMax - py / height * yRange();
    }

    /** Keeps the y-scale equal to the x-scale for the given canvas size (round circles). */
    public void fitAspect(int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }
        double cy = (yMin + yMax) / 2.0;
        double half = xRange() / 2.0 * height / width;
        yMin = cy - half;
        yMax = cy + half;
    }

    /** Zooms by {@code factor} (&lt;1 in, &gt;1 out) about the world point (cx, cy). */
    public void zoom(double factor, double cx, double cy) {
        xMin = cx + (xMin - cx) * factor;
        xMax = cx + (xMax - cx) * factor;
        yMin = cy + (yMin - cy) * factor;
        yMax = cy + (yMax - cy) * factor;
    }

    public void pan(double dxWorld, double dyWorld) {
        xMin += dxWorld;
        xMax += dxWorld;
        yMin += dyWorld;
        yMax += dyWorld;
    }

    /** Rescales to the world rectangle drawn by a box-zoom gesture. */
    public void boxZoom(double x0, double y0, double x1, double y1) {
        double xa = Math.min(x0, x1);
        double xb = Math.max(x0, x1);
        double ya = Math.min(y0, y1);
        double yb = Math.max(y0, y1);
        if (xb - xa <= 0 || yb - ya <= 0) {
            return;
        }
        set(xa, xb, ya, yb);
    }
}
