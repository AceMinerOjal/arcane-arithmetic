package calc.app.graph;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import calc.app.view.Palette;
import calc.engine.Angles;
import calc.engine.Environment;
import calc.graph.Expression;
import calc.graph.GraphWindow;
import calc.graph.PlotPath;
import calc.graph.Sampler;
import calc.graph.TileSampler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Canvas renderer for the graph tab (guide section 7). Sampling/analysis live in
 * {@code calc.graph}; this view only scales world coordinates to pixels and
 * handles pan / zoom / box-zoom / trace gestures.
 *
 * <p>Sampling runs on a fixed worker pool: implicit curves and inequalities are
 * split into row-band tiles (exact partition of the single-pass grid), the
 * other curve kinds run whole on one worker each, and a generation counter
 * discards stale results so pan/zoom stays ahead of the evaluation. The last
 * valid frame stays on screen while a refresh runs.</p>
 */
public class GraphView extends View {

    /**
     * Bundles the mutable drawing resources (paints + the single reused path) so
     * the live view and a background export each get their own set: Android
     * {@link Paint}/{@link Path} are not thread-safe, so the export thread must
     * never touch the ones {@code onDraw} is using.
     */
    private final class Kit {
        final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint grid = new Paint();
        final Paint subGrid = new Paint();
        final Paint axis = new Paint();
        final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint name = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint trace = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint fill = new Paint();
        final Paint box = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint traceBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path path = new Path();
        /**
         * Writes the clipped screen-space polyline into {@link #path}, so a
         * series costs one {@code drawPath} instead of one per sampled segment.
         * Algorithmics live in {@link PlotPath}.
         */
        final PlotPath.Sink sink = new PlotPath.Sink() {
            @Override
            public void moveTo(double x, double y) {
                path.moveTo((float) x, (float) y);
            }

            @Override
            public void lineTo(double x, double y) {
                path.lineTo((float) x, (float) y);
            }
        };

        void configure() {
            grid.setColor(Palette.surface0);
            grid.setStrokeWidth(dp * 0.7f);
            subGrid.setColor(Palette.surface0);
            subGrid.setAlpha(90);
            subGrid.setStrokeWidth(dp * 0.7f);
            axis.setColor(Palette.subtext0);
            axis.setStrokeWidth(dp * 1.2f);
            label.setColor(Palette.subtext0);
            label.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
            name.setColor(Palette.subtext0);
            name.setTextSize(12 * getResources().getDisplayMetrics().scaledDensity);
            name.setTypeface(android.graphics.Typeface.create(
                    android.graphics.Typeface.DEFAULT, android.graphics.Typeface.ITALIC));
            trace.setColor(Palette.text);
            trace.setStyle(Paint.Style.STROKE);
            trace.setStrokeWidth(dp * 1.4f);
            line.setStyle(Paint.Style.STROKE);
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
        }
    }

    private final Kit kit = new Kit();
    private final float dp;

    private final GraphWindow window = new GraphWindow();
    /** The series most recently requested; new samples are scheduled against it. */
    private volatile List<GraphSeries> series = new ArrayList<>();

    /**
     * The series/cache pair currently on screen, swapped atomically when a
     * sample generation lands so {@code onDraw} never pairs a curve with
     * another series' geometry.
     */
    private volatile DrawState drawState =
            new DrawState(new ArrayList<>(), new ArrayList<>());

    /** Environment the workers copy per tile so X/Y/θ writes never leak here. */
    private volatile Environment sharedEnv;
    private ExecutorService samplePool;
    private final int sampleWorkers = TileSampler.workerCount();
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    /** Monotonic id of the newest requested sample; results compare against it. */
    private volatile long sampleGen;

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
        kit.configure();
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

    /**
     * The environment graph expressions are bound to (sliders, angle unit,
     * Ans). Workers evaluate per-tile copies so sampling threads never mutate
     * the activity's shared environment.
     */
    public void setSharedEnvironment(Environment env) {
        this.sharedEnv = env;
    }

    private ExecutorService pool() {
        ExecutorService p = samplePool;
        if (p == null || p.isShutdown()) {
            p = Executors.newFixedThreadPool(sampleWorkers);
            samplePool = p;
        }
        return p;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (samplePool == null || samplePool.isShutdown()) {
            samplePool = Executors.newFixedThreadPool(sampleWorkers);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (samplePool != null) {
            samplePool.shutdown();
            samplePool = null;
        }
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
        traceValid = false;
        if (on) {
            // Trace arrays are built on the sampler workers from the same
            // window snapshot the geometry used, then published together.
            sample();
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
        scheduleSample(sliderDrag ? IMPLICIT_BASE_DRAG : IMPLICIT_BASE);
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

    /**
     * Schedules one sample generation on the worker pool. The window (and, when
     * trace is on, the trace arrays) are snapshotted here so geometry always
     * matches the viewport it was asked for; a later pan bumps {@link
     * #sampleGen} and any earlier result is discarded un-published.
     */
    private void scheduleSample(int base) {
        final int w = getWidth();
        final int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        final List<GraphSeries> snap = series;
        final long gen = ++sampleGen;
        final GraphWindow win = new GraphWindow(window.xMin, window.xMax, window.yMin, window.yMax);
        final boolean needTrace = traceOn;
        final Angles.Unit unit = angleUnit;
        // Snapshot the environment on the UI thread: it is owned here and
        // mutated by recompile/applySliders, so workers must copy a stable map.
        final Environment envSnapshot = sharedEnv == null ? null : sharedEnv.copy();
        final int depth = implicitDepth(w, base);

        // Heavy series (implicit / inequality) split their rows across the pool;
        // the cheap per-column / per-parameter kinds run whole on one worker, and
        // a recognised conic is closed-form so it needs no grid at all.
        int heavy = 0;
        for (GraphSeries s : snap) {
            if (isHeavy(s)) {
                heavy++;
            }
        }
        int rowTiles = heavy == 0 ? 1 : Math.max(1, sampleWorkers / heavy);

        List<Tile> tiles = new ArrayList<>();
        for (int si = 0; si < snap.size(); si++) {
            GraphSeries s = snap.get(si);
            int n = isHeavy(s) ? rowTiles : 1;
            for (int t = 0; t < n; t++) {
                tiles.add(new Tile(s, si, t, n));
            }
        }

        if (tiles.isEmpty()) {
            final List<Cache> empty = assemble(List.of(), snap, win, w, h, needTrace, base);
            uiHandler.post(() -> {
                if (gen == sampleGen) {
                    setPublished(snap, empty, needTrace);
                }
            });
            return;
        }

        final int taskCount = tiles.size();
        final SamplePiece[] pieces = new SamplePiece[taskCount];
        final AtomicInteger done = new AtomicInteger();
        final ExecutorService pool = pool();
        for (int k = 0; k < taskCount; k++) {
            final Tile tile = tiles.get(k);
            final int idx = k;
            pool.execute(() -> {
                // A newer generation (pinch/pan) may have superseded this one
                // before the pool got to it; skip the work so the latest sample
                // is not stuck behind stale tiles. Its result would be discarded.
                if (gen != sampleGen) {
                    return;
                }
                pieces[idx] = sampleTile(tile, win, w, h, base, depth, unit, envSnapshot);
                if (done.incrementAndGet() == taskCount) {
                    List<Cache> result =
                            assemble(Arrays.asList(pieces), snap, win, w, h, needTrace, base);
                    uiHandler.post(() -> {
                        if (gen == sampleGen) {
                            setPublished(snap, result, needTrace);
                        }
                    });
                }
            });
        }
    }

    private void setPublished(List<GraphSeries> snap, List<Cache> caches, boolean trace) {
        drawState = new DrawState(snap, caches);
        traceValid = trace;
        invalidate();
    }

    /**
     * Whether a series benefits from being split into row tiles. Implicit and
     * inequality curves evaluate a whole grid, so they dominate the cost and are
     * worth spreading across the pool; a recognised conic is closed-form and is
     * not.
     */
    private static boolean isHeavy(GraphSeries s) {
        return (s.kind == GraphSeries.Kind.IMPLICIT && s.conic == null)
                || s.kind == GraphSeries.Kind.INEQUALITY;
    }

    /** One band/parameter/column piece of a series' sampling work. */
    private static final class Tile {
        final GraphSeries series;
        final int seriesIndex;
        final int tile;
        final int tiles;

        Tile(GraphSeries series, int seriesIndex, int tile, int tiles) {
            this.series = series;
            this.seriesIndex = seriesIndex;
            this.tile = tile;
            this.tiles = tiles;
        }
    }

    /** One tile's output: segments plus, for inequalities, its mask rows. */
    private static final class SamplePiece {
        final int seriesIndex;
        final List<Sampler.Segment> segs;
        final boolean[][] maskRows;

        SamplePiece(int seriesIndex, List<Sampler.Segment> segs, boolean[][] maskRows) {
            this.seriesIndex = seriesIndex;
            this.segs = segs;
            this.maskRows = maskRows;
        }
    }

    /**
     * Samples one tile with a per-worker {@link Environment} copy so the shared
     * environment is never written off the UI thread: each worker shares the
     * series' immutable AST but owns its X/Y/θ bindings.
     */
    private SamplePiece sampleTile(Tile tile, GraphWindow win, int w, int h,
                                   int base, int depth, Angles.Unit unit, Environment envSnapshot) {
        GraphSeries s = tile.series;
        Environment env = envSnapshot == null ? new Environment() : envSnapshot.copy();
        List<Sampler.Segment> segs;
        boolean[][] maskRows = null;
        switch (s.kind) {
            case FUNCTION -> segs = Sampler.function(s.f1.forEnv(env), win, w);
            case PARAMETRIC -> {
                double[] r = TileSampler.rangeBounds(0, 2 * Math.PI, tile.tiles);
                int band = TileSampler.bandMinSamples(w, tile.tiles);
                Expression fx = s.f1.forEnv(env);
                Expression fy = s.f2 == null ? null : s.f2.forEnv(env);
                segs = Sampler.parametricBand(fx, fy, r[tile.tile], r[tile.tile + 1], win, w, h, band);
            }
            case POLAR -> {
                double[] full = angleRange(unit);
                double[] r = TileSampler.rangeBounds(full[0], full[1], tile.tiles);
                int band = TileSampler.bandMinSamples(w, tile.tiles);
                segs = Sampler.polarBand(s.f1.forEnv(env), unit,
                        r[tile.tile], r[tile.tile + 1], win, w, h, band);
            }
            case IMPLICIT -> {
                if (s.conic != null) {
                    // Closed-form conic: one exact polyline per branch, no grid.
                    segs = s.conic.sample(win, w, h);
                } else {
                    int[] rows = TileSampler.rowBounds(base, tile.tiles);
                    segs = Sampler.implicitBand(s.f1.forEnv(env), win, base, base, depth,
                            rows[tile.tile], rows[tile.tile + 1]);
                }
            }
            case INEQUALITY -> {
                int[] rows = TileSampler.rowBounds(base, tile.tiles);
                Sampler.Sample sample = Sampler.implicitAndRegionBand(s.f1.forEnv(env),
                        s.shadePositive, win, base, base, depth,
                        rows[tile.tile], rows[tile.tile + 1]);
                segs = sample.segments();
                maskRows = sample.mask();
            }
            default -> segs = null;
        }
        return new SamplePiece(tile.seriesIndex, segs, maskRows);
    }

    /**
     * Reorders per-tile pieces into per-series caches: segments concatenate in
     * tile order, inequality mask rows concatenate row-wise before run-encoding,
     * and trace arrays are built from the same window snapshot the geometry
     * used. Runs on the worker that finished last; the UI thread only posts.
     */
    private List<Cache> assemble(List<SamplePiece> pieces, List<GraphSeries> snap,
                                 GraphWindow win, int w, int h, boolean needTrace, int base) {
        List<Cache> out = new ArrayList<>(snap.size());
        for (int si = 0; si < snap.size(); si++) {
            Cache c = new Cache();
            List<boolean[][]> bands = null;
            for (SamplePiece p : pieces) {
                if (p == null || p.seriesIndex != si) {
                    continue;
                }
                if (p.segs != null) {
                    if (c.segs == null) {
                        c.segs = new ArrayList<>();
                    }
                    c.segs.addAll(p.segs);
                }
                if (p.maskRows != null) {
                    if (bands == null) {
                        bands = new ArrayList<>();
                    }
                    bands.add(p.maskRows);
                }
            }
            if (bands != null) {
                c.maskW = base;
                c.maskH = base;
                c.runs = Sampler.regionRuns(TileSampler.mergeMask(bands, base));
            }
            if (needTrace && c.segs != null && !c.segs.isEmpty()) {
                buildTrace(c, win, w, h);
            }
            out.add(c);
        }
        return out;
    }

    private Angles.Unit angleUnit = Angles.Unit.RAD;

    public void setAngleUnit(Angles.Unit u) {
        this.angleUnit = u;
        sample();
        invalidate();
    }

    private static double[] angleRange(Angles.Unit u) {
        return u == Angles.Unit.DEG ? new double[]{0, 360}
                : u == Angles.Unit.GRAD ? new double[]{0, 400}
                : new double[]{0, 2 * Math.PI};
    }

    private void buildTrace(Cache c, GraphWindow win, int w, int h) {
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
                float px = (float) win.xToPx(s.xs()[i], w);
                float py = (float) win.yToPx(s.ys()[i], h);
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
        render(canvas, getWidth(), getHeight(), window, drawState, true, kit);
    }

    /**
     * The live view uses the current {@link #window} (so panning re-projects the
     * sampled geometry with the latest transform) and the published {@link
     * DrawState}. Export renders the same way against its own fitted window and
     * its own sampled caches, which is how the two stay identical.
     */
    private void render(Canvas canvas, int w, int h, GraphWindow win, DrawState state,
                        boolean live, Kit k) {
        canvas.drawColor(Palette.base);
        if (gridOn) {
            drawGrid(canvas, w, h, win, k);
        }
        for (int i = 0; i < state.series.size() && i < state.cache.size(); i++) {
            drawSeries(canvas, w, h, win, state.series.get(i), state.cache.get(i), k);
        }
        if (live) {
            drawTrace(canvas, w, h, k);
            if (boxing) {
                canvas.drawRect(Math.min(boxX0, boxX1), Math.min(boxY0, boxY1),
                        Math.max(boxX0, boxX1), Math.max(boxY0, boxY1), k.box);
            }
        }
    }

    private static final int SUBGRID_DIV = 5;

    private void drawGrid(Canvas canvas, int w, int h, GraphWindow win, Kit k) {
        double step = niceStep(win.xRange(), 10);
        double ystep = niceStep(win.yRange(), 8);
        float ax = (float) win.xToPx(0, w);
        float ay = (float) win.yToPx(0, h);
        boolean haveY = ax >= 0 && ax <= w;
        boolean haveX = ay >= 0 && ay <= h;

        // Faint sub-grid at 1/5 of the main spacing (GeoGebra's subGrid), drawn
        // first so the main grid and axes paint over it.
        double sxs = step / SUBGRID_DIV;
        for (double x = Math.ceil(win.xMin / sxs) * sxs; x <= win.xMax; x += sxs) {
            float px = snap((float) win.xToPx(x, w), k.subGrid.getStrokeWidth());
            canvas.drawLine(px, 0, px, h, k.subGrid);
        }
        double sys = ystep / SUBGRID_DIV;
        for (double y = Math.ceil(win.yMin / sys) * sys; y <= win.yMax; y += sys) {
            float py = snap((float) win.yToPx(y, h), k.subGrid.getStrokeWidth());
            canvas.drawLine(0, py, w, py, k.subGrid);
        }

        // Main grid. A grid line that sits on an axis is skipped (the axis paints
        // over that spot anyway), and every coordinate is snapped so a thin line
        // lands on a whole device pixel instead of straddling two.
        float gw = k.grid.getStrokeWidth();
        for (double x = Math.ceil(win.xMin / step) * step; x <= win.xMax; x += step) {
            float px = (float) win.xToPx(x, w);
            if (haveY && Math.abs(px - ax) < 2) {
                continue;
            }
            float sp = snap(px, gw);
            canvas.drawLine(sp, 0, sp, h, k.grid);
        }
        for (double y = Math.ceil(win.yMin / ystep) * ystep; y <= win.yMax; y += ystep) {
            float py = (float) win.yToPx(y, h);
            if (haveX && Math.abs(py - ay) < 2) {
                continue;
            }
            float sp = snap(py, gw);
            canvas.drawLine(0, sp, w, sp, k.grid);
        }

        if (haveX) {
            float sp = snap(ay, k.axis.getStrokeWidth());
            canvas.drawLine(0, sp, w, sp, k.axis);
        }
        if (haveY) {
            float sp = snap(ax, k.axis.getStrokeWidth());
            canvas.drawLine(sp, 0, sp, h, k.axis);
        }

        // Tick marks, numeric labels and the axis names. Ticks sit on the axis
        // when it is visible, otherwise on the nearest viewport edge (GeoGebra
        // keeps the scale legible once the origin has scrolled away). Labels that
        // would collide with a neighbour are dropped rather than overprinted.
        float tick = dp * 3.5f;
        float ty = haveX ? ay : (ay < 0 ? 0 : h);
        float tx = haveY ? ax : (ax < 0 ? 0 : w);
        Paint.FontMetrics fm = k.label.getFontMetrics();
        float lineH = fm.descent - fm.ascent;

        float lastRight = -Float.MAX_VALUE;
        double x = Math.ceil(win.xMin / step) * step;
        for (; x <= win.xMax; x += step) {
            float px = (float) win.xToPx(x, w);
            canvas.drawLine(px, ty - tick, px, ty + tick, k.axis);
            if (Math.abs(x) < step / 2) {
                continue;
            }
            String s = fmtNum(x, step);
            float tw = k.label.measureText(s);
            float lx = px + 3;
            if (lx < lastRight + 4) {
                continue;
            }
            lastRight = lx + tw;
            float ly = Math.min(Math.max(ty + lineH, 4f), h - fm.descent - 2);
            canvas.drawText(s, lx, ly - 2, k.label);
        }

        float minPy = Float.MAX_VALUE;
        double y = Math.ceil(win.yMin / ystep) * ystep;
        for (; y <= win.yMax; y += ystep) {
            float py = (float) win.yToPx(y, h);
            canvas.drawLine(tx - tick, py, tx + tick, py, k.axis);
            if (Math.abs(y) < ystep / 2) {
                continue;
            }
            if (minPy - py < lineH + 2) {
                continue;
            }
            minPy = py;
            String s = fmtNum(y, ystep);
            float lx = Math.min(Math.max(tx + 4, 4f), w - k.label.measureText(s) - 4);
            canvas.drawText(s, lx, py - 3, k.label);
        }

        canvas.drawText("0", Math.min(Math.max(tx + 4, 4f), w - 14),
                Math.min(Math.max(ty + lineH, lineH + 2), h - 3), k.label);

        // Axis names in the GeoGebra style, tucked just inside the positive ends.
        if (haveX) {
            canvas.drawText("x", w - 18, Math.min(Math.max(ty - 7, 14f), h - 4), k.name);
        }
        if (haveY) {
            canvas.drawText("y", Math.min(Math.max(tx + 8, 4f), w - 16), 18, k.name);
        }
    }

    /** Aligns a stroke's edges to whole device pixels so thin lines stay crisp. */
    private static float snap(float px, float strokeWidth) {
        float half = strokeWidth / 2f;
        return Math.round(px - half) + half;
    }

    private void drawSeries(Canvas canvas, int w, int h, GraphWindow win,
                            GraphSeries s, Cache c, Kit k) {
        if (c == null) {
            return;
        }
        if (c.runs != null && c.runs.length >= 3) {
            k.fill.setColor(s.color);
            k.fill.setAlpha(70);
            int mw = c.maskW;
            int mh = c.maskH;
            double xMin = win.xMin;
            double yMin = win.yMin;
            double xr = win.xRange();
            double yr = win.yRange();
            // Each run is one wide filled rectangle; edges are rounded to whole
            // pixels so neighbouring rows meet without seams or double alpha.
            for (int i = 0; i + 2 < c.runs.length; i += 3) {
                int j = c.runs[i];
                int i0 = c.runs[i + 1];
                int i1 = c.runs[i + 2];
                float px0 = Math.round(win.xToPx(xMin + xr * i0 / mw, w));
                float px1 = Math.round(win.xToPx(xMin + xr * (i1 + 1) / mw, w));
                float py0 = Math.round(win.yToPx(yMin + yr * (j + 1) / mh, h));
                float py1 = Math.round(win.yToPx(yMin + yr * j / mh, h));
                canvas.drawRect(px0, py0, px1, py1, k.fill);
            }
        }
        if (c.segs == null) {
            return;
        }
        k.line.setColor(s.color);
        // One reused path, one draw call: clipping and decimation happen in
        // PlotPath while the world-to-pixel transform stays current for panning.
        k.path.reset();
        PlotPath.build(c.segs, win, w, h, k.sink);
        canvas.drawPath(k.path, k.line);
    }

    private void drawTrace(Canvas canvas, int w, int h, Kit k) {
        if (!traceOn || !traceValid) {
            return;
        }
        canvas.drawLine(touchX, 0, touchX, h, k.trace);
        canvas.drawLine(0, touchY, w, touchY, k.trace);
        float snapX = touchX;
        float snapY = touchY;
        float limit = (float) (dp * dp * 144);
        float margin = (float) Math.sqrt(limit);
        double best = Double.MAX_VALUE;
        int bestI = -1;
        Cache bestCache = null;
        for (Cache c : drawState.cache) {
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
        canvas.drawCircle(touchX, touchY, dp * 3.5f, k.dot);
        String text = "x=" + trim(traceXWorld) + "  y=" + trim(traceYWorld);
        Paint.FontMetrics fm = k.trace.getFontMetrics();
        float tw = k.trace.measureText(text);
        canvas.drawRect(4, 4, 4 + tw + 12, 4 + (fm.descent - fm.ascent) + 8, k.traceBg);
        canvas.drawText(text, 10, 4 - fm.ascent + 4, k.trace);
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

    /**
     * Renders the current graph to a bitmap on a background thread and hands
     * the result to {@code callback} on the main thread. Export is one
     * single-pass resample (no tiling) at the export resolution, from the
     * fitted window so the PNG matches the view exactly; the live window and
     * cache are never touched, so an in-flight export cannot disturb pan/zoom.
     */
    public void exportBitmapAsync(int width, int height, ExportCallback callback) {
        final int w = Math.max(1, width);
        final int h = Math.max(1, height);
        final List<GraphSeries> snap = series;
        final GraphWindow win = new GraphWindow(window.xMin, window.xMax, window.yMin, window.yMax);
        win.fitAspect(w, h);
        final Angles.Unit unit = angleUnit;
        final Environment envSnapshot = sharedEnv == null ? null : sharedEnv.copy();
        Thread t = new Thread(() -> {
            List<Cache> caches = sampleForExport(snap, win, w, h, unit, envSnapshot);
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            // A dedicated paint/path kit: onDraw may be using the view's one.
            Kit exportKit = new Kit();
            exportKit.configure();
            render(canvas, w, h, win, new DrawState(snap, caches), false, exportKit);
            callback.onBitmap(bmp);
        }, "graph-export");
        t.setDaemon(true);
        t.start();
    }

    /** Receives the rendered bitmap on the export worker thread. */
    public interface ExportCallback {
        /**
         * Called off the UI thread once the bitmap is ready; callers that touch
         * views must post to the main thread themselves.
         */
        void onBitmap(Bitmap bmp);
    }

    private List<Cache> sampleForExport(List<GraphSeries> snap, GraphWindow win, int w, int h,
                                        Angles.Unit unit, Environment envSnapshot) {
        List<SamplePiece> pieces = new ArrayList<>();
        int depth = implicitDepth(w, IMPLICIT_BASE_EXPORT);
        for (int si = 0; si < snap.size(); si++) {
            GraphSeries s = snap.get(si);
            Environment env = envSnapshot == null ? new Environment() : envSnapshot.copy();
            Expression f1 = s.f1.forEnv(env);
            Expression f2 = s.f2 == null ? null : s.f2.forEnv(env);
            List<Sampler.Segment> segs = null;
            boolean[][] mask = null;
            switch (s.kind) {
                case FUNCTION -> segs = Sampler.function(f1, win, w);
                case PARAMETRIC -> segs = Sampler.parametric(f1, f2, 0, 2 * Math.PI, win, w, h);
                case POLAR -> {
                    double[] r = angleRange(unit);
                    segs = Sampler.polar(f1, unit, r[0], r[1], win, w, h);
                }
                case IMPLICIT -> segs = Sampler.implicit(f1, win,
                        IMPLICIT_BASE_EXPORT, IMPLICIT_BASE_EXPORT, depth);
                case INEQUALITY -> {
                    Sampler.Sample sample = Sampler.implicitAndRegion(f1, s.shadePositive, win,
                            IMPLICIT_BASE_EXPORT, IMPLICIT_BASE_EXPORT, depth);
                    segs = sample.segments();
                    mask = sample.mask();
                }
                default -> { }
            }
            pieces.add(new SamplePiece(si, segs, mask));
        }
        return assemble(pieces, snap, win, w, h, false, IMPLICIT_BASE_EXPORT);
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

    private static final class DrawState {
        final List<GraphSeries> series;
        final List<Cache> cache;

        DrawState(List<GraphSeries> series, List<Cache> cache) {
            this.series = series;
            this.cache = cache;
        }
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
