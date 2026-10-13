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
    private final Paint axis = new Paint();
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trace = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;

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
        axis.setColor(Palette.subtext0);
        axis.setStrokeWidth(dp * 1.2f);
        label.setColor(Palette.subtext0);
        label.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
        trace.setColor(Palette.text);
        trace.setStrokeWidth(dp * 1.4f);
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
                    c.mask = sample.mask();
                    c.maskW = base;
                    c.maskH = base;
                }
                default -> { }
            }
            if (c.segs != null) {
                buildTrace(c);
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

    private void buildTrace(Cache c) {
        int n = 0;
        for (Sampler.Segment s : c.segs) {
            n += s.size();
        }
        c.px = new float[n];
        c.py = new float[n];
        c.wx = new float[n];
        c.wy = new float[n];
        int k = 0;
        for (Sampler.Segment s : c.segs) {
            for (int i = 0; i < s.size(); i++) {
                c.wx[k] = (float) s.xs()[i];
                c.wy[k] = (float) s.ys()[i];
                c.px[k] = (float) window.xToPx(s.xs()[i], getWidth());
                c.py[k] = (float) window.yToPx(s.ys()[i], getHeight());
                k++;
            }
        }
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
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(Palette.sky);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp);
            canvas.drawRect(Math.min(boxX0, boxX1), Math.min(boxY0, boxY1),
                    Math.max(boxX0, boxX1), Math.max(boxY0, boxY1), p);
        }
    }

    private void drawGrid(Canvas canvas, int w, int h) {
        double step = niceStep(window.xRange(), 10);
        double x = Math.ceil(window.xMin / step) * step;
        for (; x <= window.xMax; x += step) {
            float px = (float) window.xToPx(x, w);
            canvas.drawLine(px, 0, px, h, grid);
        }
        double ystep = niceStep(window.yRange(), 8);
        double y = Math.ceil(window.yMin / ystep) * ystep;
        for (; y <= window.yMax; y += ystep) {
            float py = (float) window.yToPx(y, h);
            canvas.drawLine(0, py, w, py, grid);
        }
        float ax = (float) window.xToPx(0, w);
        float ay = (float) window.yToPx(0, h);
        if (ay >= 0 && ay <= h) {
            canvas.drawLine(0, ay, w, ay, axis);
        }
        if (ax >= 0 && ax <= w) {
            canvas.drawLine(ax, 0, ax, h, axis);
        }
        x = Math.ceil(window.xMin / step) * step;
        Paint.FontMetrics fm = label.getFontMetrics();
        for (; x <= window.xMax; x += step) {
            if (Math.abs(x) < step / 2) {
                continue;
            }
            float px = (float) window.xToPx(x, w);
            float ly = Math.min(Math.max(ay, 4f), h - fm.descent - 2);
            canvas.drawText(fmtNum(x, step), px + 2, ly - 3, label);
        }
        y = Math.ceil(window.yMin / ystep) * ystep;
        for (; y <= window.yMax; y += ystep) {
            if (Math.abs(y) < ystep / 2) {
                continue;
            }
            float py = (float) window.yToPx(y, h);
            float lx = Math.min(Math.max(ax, 4f), w - 48);
            canvas.drawText(fmtNum(y, ystep), lx + 3, py - 3, label);
        }
        canvas.drawText("0", Math.min(Math.max(ax, 4f), w - 14), Math.min(Math.max(ay, 14f), h - 3), label);
    }

    private void drawSeries(Canvas canvas, int w, int h, GraphSeries s, Cache c) {
        if (c == null) {
            return;
        }
        if (c.mask != null) {
            Paint fill = new Paint();
            fill.setColor(s.color);
            fill.setAlpha(70);
            for (int j = 0; j < c.maskH; j++) {
                for (int i = 0; i < c.maskW; i++) {
                    if (!c.mask[j][i]) {
                        continue;
                    }
                    double x0 = window.xMin + window.xRange() * i / c.maskW;
                    double x1 = window.xMin + window.xRange() * (i + 1) / c.maskW;
                    double y0 = window.yMin + window.yRange() * j / c.maskH;
                    double y1 = window.yMin + window.yRange() * (j + 1) / c.maskH;
                    canvas.drawRect((float) window.xToPx(x0, w), (float) window.yToPx(y1, h),
                            (float) window.xToPx(x1, w) + 1, (float) window.yToPx(y0, h) + 1, fill);
                }
            }
        }
        if (c.segs == null) {
            return;
        }
        line.setColor(s.color);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(dp * 2.2f);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        for (Sampler.Segment seg : c.segs) {
            Path path = new Path();
            boolean started = false;
            for (int i = 0; i < seg.size(); i++) {
                float px = (float) window.xToPx(seg.xs()[i], w);
                float py = (float) window.yToPx(clamp(seg.ys()[i]), h);
                if (!started) {
                    path.moveTo(px, py);
                    started = true;
                } else {
                    path.lineTo(px, py);
                }
            }
            canvas.drawPath(path, line);
        }
    }

    private double clamp(double y) {
        double lim = window.yRange() * 100;
        if (Double.isNaN(y)) {
            return 0;
        }
        return Math.max(window.yMin - lim, Math.min(window.yMax + lim, y));
    }

    private void drawTrace(Canvas canvas, int w, int h) {
        if (!traceOn || !traceValid) {
            return;
        }
        canvas.drawLine(touchX, 0, touchX, h, trace);
        canvas.drawLine(0, touchY, w, touchY, trace);
        float snapX = touchX;
        float snapY = touchY;
        double best = Double.MAX_VALUE;
        int bestI = -1;
        Cache bestCache = null;
        for (Cache c : cache) {
            if (c.px == null) {
                continue;
            }
            for (int i = 0; i < c.px.length; i++) {
                float dx = c.px[i] - snapX;
                float dy = c.py[i] - snapY;
                double d = dx * dx + dy * dy;
                if (d < dp * dp * 144 && d < best) {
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
        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        dot.setColor(Palette.green);
        canvas.drawCircle(touchX, touchY, dp * 3.5f, dot);
        String text = "x=" + trim(traceXWorld) + "  y=" + trim(traceYWorld);
        Paint.FontMetrics fm = trace.getFontMetrics();
        float tw = trace.measureText(text);
        Paint bgp = new Paint();
        bgp.setColor(Palette.mantle);
        bgp.setAlpha(220);
        canvas.drawRect(4, 4, 4 + tw + 12, 4 + (fm.descent - fm.ascent) + 8, bgp);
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
                    requestRefresh();
                    invalidate();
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
        boolean[][] mask;
        int maskW;
        int maskH;
        float[] px;
        float[] py;
        float[] wx;
        float[] wy;
    }
}
