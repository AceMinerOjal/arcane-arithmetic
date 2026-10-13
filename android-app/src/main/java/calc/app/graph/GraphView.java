package calc.app.graph;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import calc.app.view.Palette;
import calc.engine.Angles;
import calc.graph.GraphWindow;
import calc.graph.PlotPath;
import calc.graph.Sampler;

import java.util.ArrayList;
import java.util.List;

/**
 * Canvas renderer for the graph tab (guide section 7). Sampling/analysis live in
 * {@code calc.graph}; this view only scales world coordinates to pixels and
 * handles pan / zoom / box-zoom / trace gestures.
 */
public class GraphView extends View {

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint();
    private final Paint subGrid = new Paint();
    private final Paint axis = new Paint();
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trace = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint();
    private final Paint box = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint traceBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float dp;

    /**
     * Writes the clipped screen-space polyline into the single reused
     * {@link #path}, so a series costs one {@code drawPath} instead of one per
     * sampled segment. Algorithmics live in {@link PlotPath}.
     */
    private final PlotPath.Sink sink = new PlotPath.Sink() {
        @Override
        public void moveTo(double x, double y) {
            path.moveTo((float) x, (float) y);
        }

        @Override
        public void lineTo(double x, double y) {
            path.lineTo((float) x, (float) y);
        }
    };

    private final GraphWindow window = new GraphWindow();
    private List<GraphSeries> series = new ArrayList<>();
    private final List<Cache> cache = new ArrayList<>();

    private boolean gridOn = true;
    private boolean windowLocked;
    private boolean traceOn;
    private boolean boxZoomArmed;
    private float touchX;
    private float touchY;
    private float lastX;
    private float lastY;
    private float boxX0;
    private float boxY0;
    private float boxX1;
    private float boxY1;
    private boolean dragging;
    private boolean boxing;
    private boolean traceValid;
    private boolean sliderDrag;
    private boolean refreshQueued;
    private final android.view.ScaleGestureDetector scaleDetector;

    public GraphView(Context context) {
        this(context, null);
    }

    public GraphView(Context context, AttributeSet attrs) {
        super(context, attrs);
        dp = getResources().getDisplayMetrics().density;
        grid.setColor(Palette.surface0);
        grid.setStrokeWidth(dp * 0.7f);
        subGrid.setColor(Palette.surface0);
        subGrid.setAlpha(90);
        subGrid.setStrokeWidth(dp * 0.7f);
        axis.setColor(Palette.subtext0);
        axis.setStrokeWidth(dp * 1.2f);
        label.setColor(Palette.subtext0);
        label.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
        trace.setColor(Palette.text);
        trace.setStrokeWidth(dp * 1.4f);
        line.setStrokeWidth(dp * 2.2f);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
        fill.setAntiAlias(false);
        box.setColor(Palette.sky);
        box.setStyle(Paint.Style.STROKE);
        box.setStrokeWidth(dp);
        dot.setColor(Palette.green);
        traceBg.setColor(Palette.mantle);
        traceBg.setAlpha(220);
        scaleDetector = new android.view.ScaleGestureDetector(context,
                new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(android.view.ScaleGestureDetector d) {
                        int w = getWidth();
                        int h = getHeight();
                        if (w > 0 && h > 0) {
                            window.zoom(1 / d.getScaleFactor(),
                                    window.pxToX(d.getFocusX(), w),
                                    window.pxToY(d.getFocusY(), h));
                            sample();
                            invalidate();
                        }
                        return true;
                    }
                });
    }

    public GraphWindow window() {
        return window;
    }

    /** Restores a saved viewport (M8 persistence). */
    public void setWindow(GraphWindow w) {
        if (w == null) {
            return;
        }
        window.set(w.xMin, w.xMax, w.yMin, w.yMax);
        windowLocked = true;
        sample();
        invalidate();
    }

    public void setSeries(List<GraphSeries> s) {
        this.series = s == null ? new ArrayList<>() : s;
        sample();
        invalidate();
    }

    public void setGrid(boolean on) {
        gridOn = on;
        invalidate();
    }

    public boolean gridOn() {
        return gridOn;
    }

    public boolean isTraceOn() {
        return traceOn;
    }

    public void setTrace(boolean on) {
        setTraceOn(on);
    }

    public void setTraceOn(boolean on) {
        traceOn = on;
        if (!on) {
            traceValid = false;
        } else {
            for (Cache c : cache) {
                if (c.px == null && c.segs != null) {
                    buildTrace(c, getWidth(), getHeight());
                }
            }
        }
        invalidate();
    }

    public void setBoxZoomArmed(boolean armed) {
        this.boxZoomArmed = armed;
    }

    public void reset() {
        window.standard();
        windowLocked = false;
        window.fitAspect(getWidth(), getHeight());
        sample();
        invalidate();
    }

    public void zoom(double factor) {
        window.zoom(factor, (window.xMin + window.xMax) / 2, (window.yMin + window.yMax) / 2);
        sample();
        invalidate();
    }

    /** Re-samples after a slider or expression change. */
    public void refresh() {
        sample();
        invalidate();
    }

    /** Coalesced re-sample: at most one pass per frame, so drags stay smooth. */
    public void requestRefresh() {
        if (refreshQueued) {
            return;
        }
        refreshQueued = true;
        postOnAnimation(() -> {
            refreshQueued = false;
            refresh();
        });
    }

    public void beginSliderDrag() {
        sliderDrag = true;
    }

    public void endSliderDrag() {
        sliderDrag = false;
        requestRefresh();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (oldw == 0 && oldh == 0) {
            if (!windowLocked) {
                window.fitAspect(w, h);
            }
        }
        sample();
    }

    private void sample() {
        sampleInternal(getWidth(), getHeight(),
                sliderDrag ? IMPLICIT_BASE_DRAG : IMPLICIT_BASE);
    }

    // Implicit curves start from a coarse grid; only the cells the contour
    // crosses are sub-divided (to IMPLICIT_LEAF_PX-sized leaves), so smooth
    // regions cost nothing. See Sampler for the GeoGebra-derived algorithm.
    private static final int IMPLICIT_BASE = 96;
    private static final int IMPLICIT_BASE_DRAG = 56;
    private static final int IMPLICIT_BASE_EXPORT = 128;
    private static final double IMPLICIT_LEAF_PX = 3.0;

    private static int implicitDepth(int width, int base) {
        if (base <= 0 || width <= 0) {
            return 1;
        }
        double cellPx = (double) width / base;
        int d = (int) Math.ceil(Math.log(Math.max(cellPx / IMPLICIT_LEAF_PX, 1)) / Math.log(2));
        return Math.max(1, Math.min(4, d));
    }

    private void sampleInternal(int w, int h, int base) {
        cache.clear();
        if (w <= 0) {
            return;
        }
        int depth = implicitDepth(w, base);
        for (GraphSeries s : series) {
            Cache c = new Cache();
            switch (s.kind) {
                case FUNCTION -> c.segs = Sampler.function(s.f1, window, w);
                case PARAMETRIC -> c.segs = Sampler.parametric(s.f1, s.f2,
                        0, 2 * Math.PI, window, w, h);
                case POLAR -> {
                    double[] range = angleRange();
                    c.segs = Sampler.polar(s.f1, currentAngleUnit(),
                            range[0], range[1], window, w, h);
                }
                case IMPLICIT -> c.segs = Sampler.implicit(s.f1, window, base, base, depth);
                case INEQUALITY -> {
                    Sampler.Sample sample =
                            Sampler.implicitAndRegion(s.f1, s.shadePositive, window, base, base, depth);
                    c.segs = sample.segments();
                    c.runs = Sampler.regionRuns(sample.mask());
                    c.maskW = base;
                    c.maskH = base;
                }
                default -> { }
            }
            // The traced point arrays are only needed while trace is on; building
            // them for every implicit contour would allocate needlessly.
            if (c.segs != null && traceOn) {
                buildTrace(c, w, h);
            }
            cache.add(c);
        }
    }

    private Angles.Unit currentAngleUnit() {
        return angleUnit;
    }

    private Angles.Unit angleUnit = Angles.Unit.RAD;

    public void setAngleUnit(Angles.Unit u) {
        this.angleUnit = u;
        sample();
        invalidate();
    }

    private double[] angleRange() {
        return angleUnit == Angles.Unit.DEG ? new double[]{0, 360}
                : angleUnit == Angles.Unit.GRAD ? new double[]{0, 400}
                : new double[]{0, 2 * Math.PI};
    }

    private void buildTrace(Cache c, int w, int h) {
        int n = 0;
        for (Sampler.Segment s : c.segs) {
            n += s.size();
        }
        c.px = new float[n];
        c.py = new float[n];
        c.wx = new float[n];
        c.wy = new float[n];
        float minX = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        int k = 0;
        for (Sampler.Segment s : c.segs) {
            for (int i = 0; i < s.size(); i++) {
                c.wx[k] = (float) s.xs()[i];
                c.wy[k] = (float) s.ys()[i];
                float px = (float) window.xToPx(s.xs()[i], w);
                float py = (float) window.yToPx(s.ys()[i], h);
                c.px[k] = px;
                c.py[k] = py;
                if (px < minX) {
                    minX = px;
                }
                if (px > maxX) {
                    maxX = px;
                }
                if (py < minY) {
                    minY = py;
                }
                if (py > maxY) {
                    maxY = py;
                }
                k++;
            }
        }
        c.minPx = minX;
        c.maxPx = maxX;
        c.minPy = minY;
        c.maxPy = maxY;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        render(canvas, getWidth(), getHeight());
    }

    private void render(Canvas canvas, int w, int h) {
        canvas.drawColor(Palette.base);
        if (gridOn) {
            drawGrid(canvas, w, h);
        }
        for (int i = 0; i < series.size() && i < cache.size(); i++) {
            drawSeries(canvas, w, h, series.get(i), cache.get(i));
        }
        drawTrace(canvas, w, h);
        if (boxing) {
            canvas.drawRect(Math.min(boxX0, boxX1), Math.min(boxY0, boxY1),
                    Math.max(boxX0, boxX1), Math.max(boxY0, boxY1), box);
        }
    }

    private static final int SUBGRID_DIV = 5;

    private void drawGrid(Canvas canvas, int w, int h) {
        double step = niceStep(window.xRange(), 10);
        double ystep = niceStep(window.yRange(), 8);
        float ax = (float) window.xToPx(0, w);
        float ay = (float) window.yToPx(0, h);
        boolean haveY = ax >= 0 && ax <= w;
        boolean haveX = ay >= 0 && ay <= h;

        // Faint sub-grid at 1/5 of the main spacing (GeoGebra's subGrid), drawn
        // first so the main grid and axes paint over it.
        double sxs = step / SUBGRID_DIV;
        for (double x = Math.ceil(window.xMin / sxs) * sxs; x <= window.xMax; x += sxs) {
            float px = snap((float) window.xToPx(x, w), subGrid.getStrokeWidth());
            canvas.drawLine(px, 0, px, h, subGrid);
        }
        double sys = ystep / SUBGRID_DIV;
        for (double y = Math.ceil(window.yMin / sys) * sys; y <= window.yMax; y += sys) {
            float py = snap((float) window.yToPx(y, h), subGrid.getStrokeWidth());
            canvas.drawLine(0, py, w, py, subGrid);
        }

        // Main grid. A grid line that sits on an axis is skipped (the axis paints
        // over that spot anyway), and every coordinate is snapped so a thin line
        // lands on a whole device pixel instead of straddling two.
        float gw = grid.getStrokeWidth();
        for (double x = Math.ceil(window.xMin / step) * step; x <= window.xMax; x += step) {
            float px = (float) window.xToPx(x, w);
            if (haveY && Math.abs(px - ax) < 2) {
                continue;
            }
            float sp = snap(px, gw);
            canvas.drawLine(sp, 0, sp, h, grid);
        }
        for (double y = Math.ceil(window.yMin / ystep) * ystep; y <= window.yMax; y += ystep) {
            float py = (float) window.yToPx(y, h);
            if (haveX && Math.abs(py - ay) < 2) {
                continue;
            }
            float sp = snap(py, gw);
            canvas.drawLine(0, sp, w, sp, grid);
        }

        if (haveX) {
            float sp = snap(ay, axis.getStrokeWidth());
            canvas.drawLine(0, sp, w, sp, axis);
        }
        if (haveY) {
            float sp = snap(ax, axis.getStrokeWidth());
            canvas.drawLine(sp, 0, sp, h, axis);
        }

        Paint.FontMetrics fm = label.getFontMetrics();
        double x = Math.ceil(window.xMin / step) * step;
        for (; x <= window.xMax; x += step) {
            if (Math.abs(x) < step / 2) {
                continue;
            }
            float px = (float) window.xToPx(x, w);
            float ly = Math.min(Math.max(ay, 4f), h - fm.descent - 2);
            canvas.drawText(fmtNum(x, step), px + 2, ly - 3, label);
        }
        double y = Math.ceil(window.yMin / ystep) * ystep;
        for (; y <= window.yMax; y += ystep) {
            if (Math.abs(y) < ystep / 2) {
                continue;
            }
            float py = (float) window.yToPx(y, h);
            float lx = Math.min(Math.max(ax, 4f), w - 48);
            canvas.drawText(fmtNum(y, ystep), lx + 3, py - 3, label);
        }
        canvas.drawText("0", Math.min(Math.max(ax, 4f), w - 14),
                Math.min(Math.max(ay, 14f), h - 3), label);
    }

    /** Aligns a stroke's edges to whole device pixels so thin lines stay crisp. */
    private static float snap(float px, float strokeWidth) {
        float half = strokeWidth / 2f;
        return Math.round(px - half) + half;
    }

    private void drawSeries(Canvas canvas, int w, int h, GraphSeries s, Cache c) {
        if (c == null) {
            return;
        }
        if (c.runs != null && c.runs.length >= 3) {
            fill.setColor(s.color);
            fill.setAlpha(70);
            int mw = c.maskW;
            int mh = c.maskH;
            double xMin = window.xMin;
            double yMin = window.yMin;
            double xr = window.xRange();
            double yr = window.yRange();
            // Each run is one wide filled rectangle; edges are rounded to whole
            // pixels so neighbouring rows meet without seams or double alpha.
            for (int k = 0; k + 2 < c.runs.length; k += 3) {
                int j = c.runs[k];
                int i0 = c.runs[k + 1];
                int i1 = c.runs[k + 2];
                float px0 = Math.round(window.xToPx(xMin + xr * i0 / mw, w));
                float px1 = Math.round(window.xToPx(xMin + xr * (i1 + 1) / mw, w));
                float py0 = Math.round(window.yToPx(yMin + yr * (j + 1) / mh, h));
                float py1 = Math.round(window.yToPx(yMin + yr * j / mh, h));
                canvas.drawRect(px0, py0, px1, py1, fill);
            }
        }
        if (c.segs == null) {
            return;
        }
        line.setColor(s.color);
        // One reused path, one draw call: clipping and decimation happen in
        // PlotPath while the world-to-pixel transform stays current for panning.
        path.reset();
        PlotPath.build(c.segs, window, w, h, sink);
        canvas.drawPath(path, line);
    }

    private void drawTrace(Canvas canvas, int w, int h) {
        if (!traceOn || !traceValid) {
            return;
        }
        canvas.drawLine(touchX, 0, touchX, h, trace);
        canvas.drawLine(0, touchY, w, touchY, trace);
        float snapX = touchX;
        float snapY = touchY;
        float limit = (float) (dp * dp * 144);
        float margin = (float) Math.sqrt(limit);
        double best = Double.MAX_VALUE;
        int bestI = -1;
        Cache bestCache = null;
        for (Cache c : cache) {
            if (c.px == null) {
                continue;
            }
            // Cheap bounds rejection before scanning every traced point.
            if (snapX < c.minPx - margin || snapX > c.maxPx + margin
                    || snapY < c.minPy - margin || snapY > c.maxPy + margin) {
                continue;
            }
            for (int i = 0; i < c.px.length; i++) {
                float dx = c.px[i] - snapX;
                float dy = c.py[i] - snapY;
                double d = dx * dx + dy * dy;
                if (d < limit && d < best) {
                    best = d;
                    bestI = i;
                    bestCache = c;
                }
            }
        }
        if (bestCache != null) {
            touchX = bestCache.px[bestI];
            touchY = bestCache.py[bestI];
            traceXWorld = bestCache.wx[bestI];
            traceYWorld = bestCache.wy[bestI];
        }
        canvas.drawCircle(touchX, touchY, dp * 3.5f, dot);
        String text = "x=" + trim(traceXWorld) + "  y=" + trim(traceYWorld);
        Paint.FontMetrics fm = trace.getFontMetrics();
        float tw = trace.measureText(text);
        canvas.drawRect(4, 4, 4 + tw + 12, 4 + (fm.descent - fm.ascent) + 8, traceBg);
        canvas.drawText(text, 10, 4 - fm.ascent + 4, trace);
    }

    private double traceXWorld;
    private double traceYWorld;

    private static String trim(double v) {
        String s = String.format(java.util.Locale.US, "%.4f", v);
        while (s.contains(".") && (s.endsWith("0") || s.endsWith("."))) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX();
        float y = e.getY();
        scaleDetector.onTouchEvent(e);
        if (scaleDetector.isInProgress()) {
            dragging = false;
            return true;
        }
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                lastX = x;
                lastY = y;
                if (traceOn) {
                    touchX = x;
                    touchY = y;
                    traceXWorld = window.pxToX(x, getWidth());
                    traceYWorld = window.pxToY(y, getHeight());
                    traceValid = true;
                    invalidate();
                } else if (boxZoomArmed) {
                    boxing = true;
                    boxX0 = boxX1 = x;
                    boxY0 = boxY1 = y;
                } else {
                    dragging = true;
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE -> {
                if (traceOn) {
                    touchX = x;
                    touchY = y;
                    invalidate();
                } else if (boxing) {
                    boxX1 = x;
                    boxY1 = y;
                    invalidate();
                } else if (dragging) {
                    double dxWorld = -(x - lastX) / getWidth() * window.xRange();
                    double dyWorld = (y - lastY) / getHeight() * window.yRange();
                    window.pan(dxWorld, dyWorld);
                    lastX = x;
                    lastY = y;
                    // The queued refresh re-samples and invalidates once per
                    // frame; drawing again here would just repaint stale pixels.
                    requestRefresh();
                }
                return true;
            }
            case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!boxing && !dragging) {
                    performClick();
                }
                if (boxing) {
                    int w = getWidth();
                    int h = getHeight();
                    double wx0 = window.pxToX(Math.min(boxX0, boxX1), w);
                    double wx1 = window.pxToX(Math.max(boxX0, boxX1), w);
                    double wy0 = window.pxToY(Math.max(boxY0, boxY1), h);
                    double wy1 = window.pxToY(Math.min(boxY0, boxY1), h);
                    window.boxZoom(wx0, wy0, wx1, wy1);
                    boxing = false;
                    sample();
                    invalidate();
                }
                dragging = false;
                return true;
            }
            default -> {
                return super.onTouchEvent(e);
            }
        }
    }

    /** Renders the current graph to a bitmap for PNG export. */
    public Bitmap exportBitmap(int width, int height) {
        Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        GraphWindow saved = new GraphWindow(window.xMin, window.xMax, window.yMin, window.yMax);
        int sw = getWidth();
        int sh = getHeight();
        boolean savedSliderDrag = sliderDrag;
        sliderDrag = false;
        try {
            window.fitAspect(width, height);
            List<Cache> savedCache = new ArrayList<>(cache);
            sampleFor(width, height);
            render(canvas, width, height);
            window.set(saved.xMin, saved.xMax, saved.yMin, saved.yMax);
            window.fitAspect(sw, sh);
            cache.clear();
            cache.addAll(savedCache);
        } finally {
            sliderDrag = savedSliderDrag;
        }
        return bmp;
    }

    private void sampleFor(int w, int h) {
        sampleInternal(w, h, IMPLICIT_BASE_EXPORT);
    }

    private static double niceStep(double range, int divisions) {
        double raw = range / divisions;
        double mag = Math.pow(10, Math.floor(Math.log10(raw)));
        double f = raw / mag;
        double m = f < 1.5 ? 1 : f < 3 ? 2 : f < 7 ? 5 : 10;
        return m * mag;
    }

    private static String fmtNum(double v, double step) {
        if (Math.abs(v) < 1e-9) {
            return "0";
        }
        if (step >= 1) {
            return String.valueOf(Math.round(v));
        }
        int decimals = Math.max(0, (int) Math.ceil(-Math.log10(step)));
        return String.format(java.util.Locale.US, "%." + decimals + "f", v);
    }

    private static final class Cache {
        List<Sampler.Segment> segs;
        /** Flat {@code [row, i0, i1]} inequality runs (see Sampler.regionRuns). */
        int[] runs;
        int maskW;
        int maskH;
        float[] px;
        float[] py;
        float[] wx;
        float[] wy;
        // Screen-space bounds of the traced points, used to skip caches the
        // touch is nowhere near.
        float minPx = Float.MAX_VALUE;
        float maxPx = -Float.MAX_VALUE;
        float minPy = Float.MAX_VALUE;
        float maxPy = -Float.MAX_VALUE;
    }
}
