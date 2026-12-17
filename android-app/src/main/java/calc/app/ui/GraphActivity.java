package calc.app.ui;
import calc.app.R;
import calc.app.data.AppSettings;

import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import calc.app.data.ExportProvider;
import calc.app.graph.GraphSeries;
import calc.app.graph.GraphToolbar;
import calc.app.graph.GraphView;
import calc.app.graph.PlotInput;
import calc.app.graph.PlotPalette;
import calc.app.graph.PlotRow;
import calc.app.graph.SeriesFactory;
import calc.app.graph.SliderRow;
import calc.app.view.MathKeypad;
import calc.app.view.MathText;
import calc.app.view.Palette;
import calc.app.view.Ui;
import calc.engine.Angles;
import calc.engine.Decimal;
import calc.engine.Environment;
import calc.graph.Analyzer;
import calc.graph.Expression;
import calc.graph.GraphWindow;
import calc.graph.Slider;
import calc.graph.TileSampler;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * M7 Graph tab (guide section 7): live function/implicit/inequality/parametric/
 * polar plots, sliders, trace, table, analysis, zoom/pan and export/share.
 */
public class GraphActivity extends BaseActivity {

    private Environment env;
    private AppSettings settings;
    private GraphView graphView;
    private LinearLayout plotRows;
    private LinearLayout sliderRows;
    private TextView slidersTitle;
    private LinearLayout root;
    private boolean recompiling;
    private EditText command;
    private MathText commandPreview;
    private MathKeypad keypad;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new AppSettings(this);
        env = new Environment();
        // Graph trig in radians (GeoGebra convention) regardless of the
        // calculator's DEG/RAD setting, so y=sin(x) plots a wave.
        env.setAngleUnit(Angles.Unit.RAD);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Palette.base);
        applyInsets();

        root.addView(new GraphToolbar(this, this::onToolbar));

        graphView = new GraphView(this);
        graphView.setAngleUnit(Angles.Unit.RAD);
        // Sampling runs on workers; they copy this environment so slider and
        // angle settings apply without touching it off the UI thread.
        graphView.setSharedEnvironment(env);
        root.addView(graphView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundResource(R.drawable.bg_display);
        int pad = dp(10);
        panel.setPadding(pad, pad, pad, pad);

        plotRows = new LinearLayout(this);
        plotRows.setOrientation(LinearLayout.VERTICAL);
        panel.addView(plotRows);

        panel.addView(commandBar());

        commandPreview = new MathText(this);
        commandPreview.setTextColor(Palette.subtext1);
        commandPreview.setTextSizeSp(18f);
        commandPreview.setContentDescription("No equation");
        panel.addView(commandPreview);
        command.addTextChangedListener(Ui.watcher(() -> {
            String s = command.getText().toString();
            commandPreview.setMath(s);
            commandPreview.setContentDescription(s.isEmpty() ? "No equation" : "Preview " + s);
        }));

        keypad = new MathKeypad(this, this::insertCommand);
        keypad.setVisibility(View.GONE);
        panel.addView(keypad);

        slidersTitle = new TextView(this);
        slidersTitle.setText(R.string.graph_sliders_title);
        slidersTitle.setTextColor(Palette.subtext0);
        slidersTitle.setPadding(0, dp(6), 0, 0);
        slidersTitle.setVisibility(View.GONE);
        panel.addView(slidersTitle);

        sliderRows = new LinearLayout(this);
        sliderRows.setOrientation(LinearLayout.VERTICAL);
        panel.addView(sliderRows);

        root.addView(panel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);

        // On a configuration change the saved instance state (restored in
        // onRestoreInstanceState) rebuilds the session, so seeding from the
        // intent here would duplicate the plot row on every rotation.
        if (savedInstanceState == null) {
            seedInitialPlots();
        }
    }

    private void seedInitialPlots() {
        String seed = getIntent().getStringExtra("expr");
        if (seed != null && !seed.trim().isEmpty()) {
            seed = seed.trim();
            Slider slider = sliderFrom(seed);
            if (slider != null) {
                addSliderRow(slider);
                addPlotRow("a*x^2");
            } else {
                addPlotRow(seed);
            }
        } else {
            List<String> saved = settings.loadGraphExprs();
            if (!saved.isEmpty()) {
                for (Slider s : settings.loadGraphSliders()) {
                    addSliderRow(s);
                }
                for (String s : saved) {
                    addPlotRow(s);
                }
                graphView.setWindow(settings.loadGraphWindow());
            } else {
                Slider a = Slider.of("a", 2);
                addSliderRow(a);
                applySliders();
                addPlotRow("(x^2+y^2-a^2)^3-ax^2y^3=0");
                graphView.post(() -> {
                    int w = graphView.getWidth();
                    int h = graphView.getHeight();
                    if (w > 0 && h > 0) {
                        double xr = 2.2 * a.value;
                        double yr = xr * h / w;
                        graphView.setWindow(new GraphWindow(-xr, xr, -yr, yr));
                    }
                });
            }
        }
    }

    @SuppressWarnings("deprecation")
    private void applyInsets() {
        // The theme is fullscreen; honour display cutouts so the toolbar is not
        // hidden under a notch in landscape.
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        ArrayList<String> exprs = new ArrayList<>();
        for (PlotRow row : plots) {
            exprs.add(row.text());
        }
        outState.putStringArrayList("graph_exprs", exprs);
        ArrayList<String> sl = new ArrayList<>();
        for (Slider s : sliders) {
            sl.add(s.name + "=" + s.value + ";" + s.min + ";" + s.max + ";" + s.step);
        }
        outState.putStringArrayList("graph_sliders", sl);
        outState.putBoolean("graph_grid", graphView.gridOn());
        outState.putBoolean("graph_trace", graphView.isTraceOn());
        outState.putString("graph_xunit", graphView.xUnit().name());
        GraphWindow w = graphView.window();
        outState.putDouble("wx0", w.xMin);
        outState.putDouble("wx1", w.xMax);
        outState.putDouble("wy0", w.yMin);
        outState.putDouble("wy1", w.yMax);
    }

    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        if (savedInstanceState == null) {
            return;
        }
        ArrayList<String> slidersSaved = savedInstanceState.getStringArrayList("graph_sliders");
        if (slidersSaved != null) {
            for (String s : slidersSaved) {
                Slider slider = parseSliderState(s);
                if (slider != null) {
                    addSliderRow(slider);
                }
            }
            applySliders();
        }
        ArrayList<String> exprs = savedInstanceState.getStringArrayList("graph_exprs");
        if (exprs != null) {
            for (String e : exprs) {
                addPlotRow(e);
            }
        }
        graphView.setGrid(savedInstanceState.getBoolean("graph_grid", graphView.gridOn()));
        graphView.setTrace(savedInstanceState.getBoolean("graph_trace", graphView.isTraceOn()));
        traceOn = graphView.isTraceOn();
        graphView.setXUnit(parseXUnit(savedInstanceState.getString("graph_xunit")));
        graphView.setWindow(new GraphWindow(
                savedInstanceState.getDouble("wx0", -10),
                savedInstanceState.getDouble("wx1", 10),
                savedInstanceState.getDouble("wy0", -10),
                savedInstanceState.getDouble("wy1", 10)));
        graphView.invalidate();
        scheduleRecompile();
    }

    private static Slider parseSliderState(String s) {
        try {
            int eq = s.indexOf('=');
            if (eq <= 0) {
                return null;
            }
            String[] parts = s.substring(eq + 1).split(";");
            Slider slider = Slider.of(s.substring(0, eq), Double.parseDouble(parts[0]));
            if (parts.length >= 4) {
                slider.min = Double.parseDouble(parts[1]);
                slider.max = Double.parseDouble(parts[2]);
                slider.step = Double.parseDouble(parts[3]);
            }
            return slider;
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        List<String> exprs = new ArrayList<>();
        for (PlotRow row : plots) {
            exprs.add(row.text());
        }
        settings.persistGraph(exprs, sliders, graphView.window());
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacks(recompileTask);
        ui.removeCallbacksAndMessages(null);
        analysisPool.shutdownNow();
        super.onDestroy();
    }

    private void onToolbar(String action) {
        switch (action) {
            case "+" -> graphView.zoom(0.8);
            case "-" -> graphView.zoom(1.25);
            case "Grid" -> graphView.setGrid(!graphView.gridOn());
            case "\u03c0" -> {
                graphView.setXUnit(calc.graph.Ticks.next(graphView.xUnit()));
                toast(getString(R.string.graph_axis_unit, xUnitName(graphView.xUnit())));
            }
            case "\u21ba" -> graphView.reset();
            case "\u2318" -> {
                graphView.setBoxZoomArmed(true);
                graphView.setTraceOn(false);
                traceOn = false;
                toast(getString(R.string.graph_drag_zoom));
            }
            case "\u25c9" -> {
                graphView.setBoxZoomArmed(false);
                boolean on = !traceOn;
                traceOn = !traceOn;
                graphView.setTraceOn(on);
            }
            case "Table" -> showTable();
            case "Analyze" -> showAnalysis();
            case "Export" -> exportPng();
            case "Share" -> shareGraph();
            default -> { }
        }
    }

    private boolean traceOn;

    private static String xUnitName(calc.graph.Ticks.Unit u) {
        return switch (u) {
            case PI -> "\u03c0";
            case DEGREES -> "\u00b0";
            default -> "1";
        };
    }

    private static calc.graph.Ticks.Unit parseXUnit(String name) {
        if (name == null) {
            return calc.graph.Ticks.Unit.NUMBER;
        }
        try {
            return calc.graph.Ticks.Unit.valueOf(name);
        } catch (IllegalArgumentException e) {
            return calc.graph.Ticks.Unit.NUMBER;
        }
    }

    // ------------------------------------------------------------- plot rows

    private final List<PlotRow> plots = new ArrayList<>();

    private void addPlotRow(String raw) {
        int colorIndex = plots.size() % PlotPalette.COLORS.length;
        PlotRow row = new PlotRow(this, raw, colorIndex, new PlotRow.Listener() {
            @Override public void onChanged() {
                scheduleRecompile();
            }
            @Override public void onDeleted(PlotRow r) {
                plots.remove(r);
                scheduleRecompile();
            }
        });
        plots.add(row);
        plotRows.addView(row);
        scheduleRecompile();
    }

    /**
     * GeoGebra-style command bar: type any equation/relation and press Graph (or
     * Enter) to add it. A lone {@code a=2} defines a slider instead of a plot.
     */
    private View commandBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, dp(4), 0, dp(4));

        command = Ui.edit(this, "Input  e.g.  y=sin(x)  |  x^2+y^2=9  |  r=2cos(2\u03b8)  |  (sin(t),cos(t))  |  a=2 (slider)");
        command.setContentDescription("Equation input");
        command.setSingleLine(true);
        command.setImeOptions(EditorInfo.IME_ACTION_DONE);
        command.setOnEditorActionListener((v, actionId, event) -> {
            boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_DONE || enter) {
                addFromCommand();
                return true;
            }
            return false;
        });
        bar.addView(command, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button graph = new Button(this);
        graph.setText(R.string.title_graph);
        graph.setContentDescription("Add equation to graph");
        graph.setAllCaps(false);
        graph.setMinWidth(0);
        graph.setMinHeight(dp(48));
        graph.setOnClickListener(v -> addFromCommand());
        bar.addView(graph);

        Button keys = new Button(this);
        keys.setText("\u2328");
        keys.setContentDescription("Math keypad");
        keys.setAllCaps(false);
        keys.setMinWidth(0);
        keys.setMinHeight(dp(48));
        keys.setOnClickListener(v -> keypad.setVisibility(
                keypad.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        bar.addView(keys);
        return bar;
    }

    /** Inserts a math-keypad token at the command caret, then steps back inside. */
    private void insertCommand(String token, int caretBack) {
        android.text.Editable e = command.getText();
        int start = Math.max(0, command.getSelectionStart());
        int end = Math.max(start, command.getSelectionEnd());
        if (end > e.length()) {
            end = e.length();
        }
        e.replace(start, end, token);
        int pos = Math.max(0, Math.min(start + token.length() - caretBack, e.length()));
        command.setSelection(pos);
    }

    private void addFromCommand() {
        String t = command.getText().toString().trim();
        if (t.isEmpty()) {
            return;
        }
        Slider slider = sliderFrom(t);
        if (slider != null) {
            addSliderRow(slider);
        } else {
            addPlotRow(t);
        }
        command.setText("");
        recompile();
    }

    /**
     * Slider definition for the given line, or {@code null} when the line is a
     * polar plot ({@code r=...} or containing {@code theta}); "r" is reserved
     * for the polar radius so {@code r=9} plots a circle rather than a slider.
     */
    private static Slider sliderFrom(String t) {
        PlotInput in = PlotInput.parse(t);
        if (in != null && in.kind() == GraphSeries.Kind.POLAR) {
            return null;
        }
        return Slider.parseDefinition(t);
    }

    // ----------------------------------------------------------- slider rows

    private final List<Slider> sliders = new ArrayList<>();

    private void addSliderRow(Slider s) {
        sliders.add(s);
        slidersTitle.setVisibility(View.VISIBLE);
        SliderRow row = new SliderRow(this, s, new SliderRow.Listener() {
            @Override public void onValueChanged() {
                applySliders();
                graphView.requestRefresh();
            }
            @Override public void onDragStart() {
                graphView.beginSliderDrag();
            }
            @Override public void onDragEnd() {
                graphView.endSliderDrag();
            }
            @Override public void onDeleted() {
                sliders.remove(s);
                env.clearVariable(s.name);
                recompile();
            }
            @Override public void onRenamed() {
                scheduleRecompile();
            }
        });
        sliderRows.addView(row);
    }

    private void applySliders() {
        for (Slider s : sliders) {
            if (s.name != null && !s.name.isEmpty()) {
                env.set(s.name, new Decimal(s.value));
            }
        }
    }

    // --------------------------------------------------------------- compile

    private final android.os.Handler ui =
            new android.os.Handler(android.os.Looper.getMainLooper());
    /**
     * Background pool for table/analysis so their repeated evaluations never
     * block the UI thread; sized like the graph sampler so a low-end device
     * still leaves its single core to the UI.
     */
    private final ExecutorService analysisPool =
            Executors.newFixedThreadPool(Math.max(1, TileSampler.workerCount()));
    private final Runnable recompileTask = this::recompile;
    private String lastSignature = "";

    /**
     * Debounced entry point used by the text watchers: typing schedules a single
     * recompile after a short idle instead of re-sampling the (expensive)
     * implicit/inequality grids on every keystroke.
     */
    private void scheduleRecompile() {
        ui.removeCallbacks(recompileTask);
        ui.postDelayed(recompileTask, 140);
    }

    private void recompile() {
        ui.removeCallbacks(recompileTask);
        if (recompiling) {
            return;
        }
        String signature = signature();
        if (signature.equals(lastSignature)) {
            return;
        }
        lastSignature = signature;
        recompiling = true;
        try {
            env.setAngleUnit(Angles.Unit.RAD);
            applySliders();
            List<GraphSeries> out = new ArrayList<>();
            for (PlotRow row : plots) {
                if (!row.visible()) {
                    continue;
                }
                GraphSeries s = build(row);
                if (s != null) {
                    out.add(s);
                }
            }
            graphView.setSeries(out);
        } finally {
            recompiling = false;
        }
    }

    /** Cheap change key so identical consecutive compiles are skipped. */
    private String signature() {
        StringBuilder b = new StringBuilder(settings.angleUnit().name());
        for (Slider s : sliders) {
            b.append('|').append(s.name).append('=').append(s.value);
        }
        for (PlotRow row : plots) {
            b.append('|').append(row.visible() ? '1' : '0').append(row.colorIndex())
                    .append(':').append(row.text());
        }
        return b.toString();
    }

    private GraphSeries build(PlotRow row) {
        PlotInput in = PlotInput.parse(row.text());
        row.setKind(in == null ? "input" : in.kindName());
        return SeriesFactory.build(in, PlotPalette.color(row.colorIndex()), env);
    }

    // ------------------------------------------------------------- analysis

    private List<GraphSeries> functionSeries() {
        List<GraphSeries> out = new ArrayList<>();
        for (PlotRow row : plots) {
            GraphSeries s = build(row);
            if (s != null && s.kind == GraphSeries.Kind.FUNCTION) {
                out.add(s);
            }
        }
        return out;
    }

    /** Implicit/inequality curves, analysed with the implicit curve tools. */
    private List<GraphSeries> implicitSeries() {
        List<GraphSeries> out = new ArrayList<>();
        for (PlotRow row : plots) {
            GraphSeries s = build(row);
            if (s != null && (s.kind == GraphSeries.Kind.IMPLICIT
                    || s.kind == GraphSeries.Kind.INEQUALITY)) {
                out.add(s);
            }
        }
        return out;
    }

    private void showAnalysis() {
        final List<GraphSeries> funcs = functionSeries();
        final List<GraphSeries> curves = implicitSeries();
        if (funcs.isEmpty() && curves.isEmpty()) {
            toast(getString(R.string.graph_add_plot_first));
            return;
        }
        final GraphWindow w = snapshotWindow();
        // Copy on the UI thread: workers must never read the shared environment
        // (the UI thread owns it), so each series gets its own copy off that one.
        final Environment snapshot = env.copy();
        analysisPool.execute(() -> {
            StringBuilder sb = new StringBuilder();
            for (GraphSeries s : funcs) {
                Expression f = s.f1.forEnv(snapshot.copy());
                sb.append(s.label).append('\n');
                List<Double> roots = Analyzer.roots(f, w);
                sb.append("  roots: ").append(list(roots)).append('\n');
                double y0 = Analyzer.yIntercept(f);
                sb.append("  y-intercept: ").append(Double.isNaN(y0) ? "\u2014" : trim(y0)).append('\n');
                List<Analyzer.Extremum> ex = Analyzer.extrema(f, w);
                sb.append("  extrema: ");
                if (ex.isEmpty()) {
                    sb.append("\u2014");
                } else {
                    for (int i = 0; i < ex.size(); i++) {
                        Analyzer.Extremum e = ex.get(i);
                        if (i > 0) {
                            sb.append(", ");
                        }
                        sb.append(e.maximum() ? "max" : "min")
                                .append(" (").append(trim(e.x())).append(", ")
                                .append(trim(e.y())).append(")");
                    }
                }
                sb.append("\n\n");
            }
            for (GraphSeries s : curves) {
                Expression g = s.f1.forEnv(snapshot.copy());
                sb.append(s.label).append('\n');
                sb.append("  x-axis roots: ").append(list(Analyzer.implicitRootsOnAxisX(g, w)))
                        .append('\n');
                sb.append("  y-axis roots: ").append(list(Analyzer.implicitRootsOnAxisY(g, w)))
                        .append('\n');
                sb.append('\n');
            }
            if (funcs.size() >= 2) {
                Expression f0 = funcs.get(0).f1.forEnv(snapshot.copy());
                Expression f1 = funcs.get(1).f1.forEnv(snapshot.copy());
                List<Double> xs = Analyzer.intersections(f0, f1, w);
                sb.append("Intersections ").append(funcs.get(0).label).append(" \u2229 ")
                        .append(funcs.get(1).label).append(": ").append(list(xs)).append('\n');
            }
            for (int i = 0; i < curves.size(); i++) {
                for (int j = i + 1; j < curves.size(); j++) {
                    Expression g1 = curves.get(i).f1.forEnv(snapshot.copy());
                    Expression g2 = curves.get(j).f1.forEnv(snapshot.copy());
                    List<Analyzer.Point> pts = Analyzer.curveIntersections(g1, g2, w);
                    sb.append("Intersections ").append(curves.get(i).label).append(" \u2229 ")
                            .append(curves.get(j).label).append(": ").append(points(pts))
                            .append('\n');
                }
            }
            final String body = sb.toString();
            postUi(() -> dialog(getString(R.string.graph_analysis_title), body));
        });
    }

    private void showTable() {
        final List<GraphSeries> funcs = functionSeries();
        if (funcs.isEmpty()) {
            toast(getString(R.string.graph_add_plot_first));
            return;
        }
        final GraphWindow w = snapshotWindow();
        final int steps = 10;
        final Environment snapshot = env.copy();
        analysisPool.execute(() -> {
            List<Expression> fs = new ArrayList<>();
            for (GraphSeries s : funcs) {
                fs.add(s.f1.forEnv(snapshot.copy()));
            }
            StringBuilder sb = new StringBuilder();
            sb.append("x");
            for (GraphSeries s : funcs) {
                sb.append('\t').append(s.label);
            }
            sb.append('\n');
            for (int i = 0; i <= steps; i++) {
                double x = w.xMin + w.xRange() * i / steps;
                sb.append(trim(x));
                for (Expression f : fs) {
                    double y = f.at("X", x);
                    sb.append('\t').append(Double.isNaN(y) ? "\u2014" : trim(y));
                }
                sb.append('\n');
            }
            final String body = sb.toString();
            postUi(() -> dialog(getString(R.string.graph_table_title), body));
        });
    }

    /** Immutable copy of the live viewport for background analysis. */
    private GraphWindow snapshotWindow() {
        GraphWindow live = graphView.window();
        return new GraphWindow(live.xMin, live.xMax, live.yMin, live.yMax);
    }

    private void postUi(Runnable r) {
        ui.post(() -> {
            if (!isFinishing() && !isDestroyed()) {
                r.run();
            }
        });
    }

    // --------------------------------------------------------------- export

    private void exportPng() {
        // The callback runs on the export worker thread, so encode + write the
        // PNG there too; only the toast hops back to the UI thread.
        graphView.exportBitmapAsync(1290, 1290, bmp -> {
            try {
                Uri saved = saveBitmap(bmp, "graph-" + System.currentTimeMillis());
                final String name = saved.getLastPathSegment();
                postUi(() -> toast(getString(R.string.graph_exported, name)));
            } catch (IOException e) {
                postUi(() -> toast(getString(R.string.graph_export_failed, e.getMessage())));
            }
        });
    }

    /** Saves to the Pictures library on API 29+ (visible in gallery), else app storage. */
    private Uri saveBitmap(Bitmap bmp, String name) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, name + ".png");
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            values.put(MediaStore.Images.Media.RELATIVE_PATH,
                    android.os.Environment.DIRECTORY_PICTURES + "/Arcane Arithmetic");
            values.put(MediaStore.Images.Media.IS_PENDING, 1);
            Uri target = getContentResolver()
                    .insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (target == null) {
                throw new IOException("MediaStore unavailable");
            }
            try (OutputStream os = getContentResolver().openOutputStream(target)) {
                if (os == null || !bmp.compress(Bitmap.CompressFormat.PNG, 100, os)) {
                    throw new IOException("PNG encode failed");
                }
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.Images.Media.IS_PENDING, 0);
            getContentResolver().update(target, done, null, null);
            return target;
        }
        File dir = getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES);
        if (dir == null) {
            dir = getFilesDir();
        }
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("no storage");
        }
        File out = new File(dir, name + ".png");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)) {
                throw new IOException("PNG encode failed");
            }
        }
        return Uri.fromFile(out);
    }

    /** Shares the rendered graph as an image via the app's {@link ExportProvider}. */
    private void shareGraph() {
        // Snapshot the caption on the UI thread so the worker never iterates the
        // live plot rows.
        final String caption = shareCaption();
        graphView.exportBitmapAsync(1080, 1080, bmp -> {
            try {
                File out = new File(ExportProvider.sharedDir(this), "graph-share.png");
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)) {
                        throw new IOException("PNG encode failed");
                    }
                }
                final Uri uri = ExportProvider.uriFor(this, out);
                // startActivity must run on the UI thread.
                postUi(() -> {
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("image/png");
                    i.putExtra(Intent.EXTRA_STREAM, uri);
                    i.putExtra(Intent.EXTRA_TEXT, caption);
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(i, getString(R.string.graph_share)));
                });
            } catch (IOException e) {
                postUi(() -> toast(getString(R.string.graph_export_failed, e.getMessage())));
            }
        });
    }

    private String shareCaption() {
        StringBuilder sb = new StringBuilder(getString(R.string.app_name)).append(" graph\n");
        for (PlotRow row : plots) {
            String e = row.text().trim();
            if (!e.isEmpty()) {
                sb.append(label(row)).append('\n');
            }
        }
        return sb.toString();
    }

    private String label(PlotRow row) {
        PlotInput in = PlotInput.parse(row.text());
        return in == null ? "" : in.label();
    }

    // ----------------------------------------------------------------- misc

    private void dialog(String title, String body) {
        track(Ui.dialog(this, title, body));
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return Ui.dp(this, v);
    }

    private static String list(List<Double> xs) {
        if (xs.isEmpty()) {
            return "\u2014";
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < xs.size(); i++) {
            if (i > 0) {
                b.append(", ");
            }
            b.append(trim(xs.get(i)));
        }
        return b.toString();
    }

    private static String points(List<Analyzer.Point> pts) {
        if (pts.isEmpty()) {
            return "\u2014";
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < pts.size(); i++) {
            if (i > 0) {
                b.append(", ");
            }
            b.append('(').append(trim(pts.get(i).x())).append(", ")
                    .append(trim(pts.get(i).y())).append(')');
        }
        return b.toString();
    }

    private static String trim(double v) {
        return Ui.num(v);
    }
}
