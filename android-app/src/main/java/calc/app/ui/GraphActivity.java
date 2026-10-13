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
import calc.app.view.Palette;
import calc.app.view.Ui;
import calc.engine.Angles;
import calc.engine.Decimal;
import calc.engine.Environment;
import calc.graph.Analyzer;
import calc.graph.GraphWindow;
import calc.graph.Slider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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

    private void applyInsets() {
        root.setPadding(0, 0, 0, 0);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        ArrayList<String> exprs = new ArrayList<>();
        for (PlotRow row : plots) {
            exprs.add(row.text());
        }
        outState.putStringArrayList("graph_exprs", exprs);
        outState.putBoolean("graph_grid", graphView.gridOn());
        outState.putBoolean("graph_trace", graphView.isTraceOn());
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
        ArrayList<String> exprs = savedInstanceState.getStringArrayList("graph_exprs");
        if (exprs != null && plots != null) {
            for (int i = 0; i < Math.min(exprs.size(), plots.size()); i++) {
                try {
                    plots.get(i).setText(exprs.get(i));
                } catch (Exception ignored) {
                }
            }
        }
        graphView.setGrid(savedInstanceState.getBoolean("graph_grid", graphView.gridOn()));
        graphView.setTrace(savedInstanceState.getBoolean("graph_trace", graphView.isTraceOn()));
        graphView.setWindow(new GraphWindow(
                savedInstanceState.getDouble("wx0", -10),
                savedInstanceState.getDouble("wx1", 10),
                savedInstanceState.getDouble("wy0", -10),
                savedInstanceState.getDouble("wy1", 10)));
        graphView.invalidate();
        scheduleRecompile();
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

    private void onToolbar(String action) {
        switch (action) {
            case "+" -> graphView.zoom(0.8);
            case "-" -> graphView.zoom(1.25);
            case "Grid" -> graphView.setGrid(!graphView.gridOn());
            case "\u21ba" -> graphView.reset();
            case "\u2318" -> {
                graphView.setBoxZoomArmed(true);
                graphView.setTraceOn(false);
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

    // ------------------------------------------------------------- plot rows

    private final List<PlotRow> plots = new ArrayList<>();

    private void addPlotRow(String raw) {
        int colorIndex = plots.size() % PlotPalette.COLORS.length;
        PlotRow row = new PlotRow(this, raw, colorIndex, new PlotRow.Listener() {
            @Override public void onChanged() {
                recompile();
            }
            @Override public void onDeleted(PlotRow r) {
                plots.remove(r);
                recompile();
            }
        });
        plots.add(row);
        plotRows.addView(row);
        recompile();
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
        return bar;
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

    private void showAnalysis() {
        List<GraphSeries> funcs = functionSeries();
        if (funcs.isEmpty()) {
            toast(getString(R.string.graph_add_plot_first));
            return;
        }
        GraphWindow w = graphView.window();
        StringBuilder sb = new StringBuilder();
        for (GraphSeries s : funcs) {
            sb.append(s.label).append('\n');
            List<Double> roots = Analyzer.roots(s.f1, w);
            sb.append("  roots: ").append(list(roots)).append('\n');
            double y0 = Analyzer.yIntercept(s.f1);
            sb.append("  y-intercept: ").append(Double.isNaN(y0) ? "\u2014" : trim(y0)).append('\n');
            List<Analyzer.Extremum> ex = Analyzer.extrema(s.f1, w);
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
        if (funcs.size() >= 2) {
            List<Double> xs = Analyzer.intersections(funcs.get(0).f1, funcs.get(1).f1, w);
            sb.append("Intersections ").append(funcs.get(0).label).append(" \u2229 ")
                    .append(funcs.get(1).label).append(": ").append(list(xs));
        }
        dialog(getString(R.string.graph_analysis_title), sb.toString());
    }

    private void showTable() {
        List<GraphSeries> funcs = functionSeries();
        if (funcs.isEmpty()) {
            toast(getString(R.string.graph_add_plot_first));
            return;
        }
        GraphWindow w = graphView.window();
        int steps = 10;
        StringBuilder sb = new StringBuilder();
        sb.append("x");
        for (GraphSeries s : funcs) {
            sb.append("\t").append(s.label);
        }
        sb.append('\n');
        for (int i = 0; i <= steps; i++) {
            double x = w.xMin + w.xRange() * i / steps;
            sb.append(trim(x));
            for (GraphSeries s : funcs) {
                double y = s.f1.at("X", x);
                sb.append('\t').append(Double.isNaN(y) ? "\u2014" : trim(y));
            }
            sb.append('\n');
        }
        dialog(getString(R.string.graph_table_title), sb.toString());
    }

    // --------------------------------------------------------------- export

    private void exportPng() {
        Bitmap bmp = graphView.exportBitmap(1290, 1290);
        try {
            Uri saved = saveBitmap(bmp, "graph-" + System.currentTimeMillis());
            toast(getString(R.string.graph_exported, saved.getLastPathSegment()));
        } catch (IOException e) {
            toast(getString(R.string.graph_export_failed, e.getMessage()));
        }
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
        Bitmap bmp = graphView.exportBitmap(1080, 1080);
        try {
            File out = new File(ExportProvider.sharedDir(this), "graph-share.png");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)) {
                    throw new IOException("PNG encode failed");
                }
            }
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("image/png");
            i.putExtra(Intent.EXTRA_STREAM, ExportProvider.uriFor(this, out));
            i.putExtra(Intent.EXTRA_TEXT, shareCaption());
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, getString(R.string.graph_share)));
        } catch (IOException e) {
            toast(getString(R.string.graph_export_failed, e.getMessage()));
        }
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
        Ui.dialog(this, title, body);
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

    private static String trim(double v) {
        return Ui.num(v);
    }
}
