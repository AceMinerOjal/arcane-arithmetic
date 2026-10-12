package calc.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import calc.app.graph.GraphSeries;
import calc.app.graph.GraphView;
import calc.app.view.Palette;
import calc.engine.Angles;
import calc.engine.Decimal;
import calc.engine.Environment;
import calc.graph.Analyzer;
import calc.graph.Expression;
import calc.graph.GraphWindow;
import calc.graph.Relations;
import calc.graph.Slider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * M7 Graph tab (guide section 7): live function/implicit/inequality/parametric/
 * polar plots, sliders, trace, table, analysis, zoom/pan and export/share.
 */
public class GraphActivity extends Activity {

    private static final int[] COLORS = {
            Palette.green, Palette.sky, Palette.mauve, Palette.peach,
            Palette.teal, Color.rgb(0xF3, 0x8B, 0xA8), Color.rgb(0xF9, 0xE2, 0xAF)
    };
    /** GeoGebra-style input: {@code f(x)=}/{@code y=} assignment. */
    private static final Pattern ASSIGN =
            Pattern.compile("^([a-zA-Z]\\s*\\(\\s*[a-zA-Z]\\s*\\)|y)\\s*=\\s*(.+)$");
    /** Standalone parameter {@code t} (not the t in sin/tan/...). */
    private static final Pattern TVAR = Pattern.compile("(^|[^a-z])t([^a-z]|$)");

    private Environment env;
    private AppSettings settings;
    private GraphView graphView;
    private LinearLayout plotRows;
    private LinearLayout sliderRows;
    private LinearLayout root;
    private boolean recompiling;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new AppSettings(this);
        env = new Environment();
        env.setAngleUnit(settings.angleUnit());

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Palette.base);
        applyInsets();

        root.addView(toolbar());

        graphView = new GraphView(this);
        graphView.setAngleUnit(settings.angleUnit());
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

        Button addPlot = smallButton("+ Add plot");
        addPlot.setOnClickListener(v -> addPlotMenu());
        panel.addView(addPlot);

        TextView slidersTitle = new TextView(this);
        slidersTitle.setText("Sliders (constant \u2192 drag)");
        slidersTitle.setTextColor(Palette.subtext0);
        slidersTitle.setPadding(0, dp(6), 0, 0);
        panel.addView(slidersTitle);

        sliderRows = new LinearLayout(this);
        sliderRows.setOrientation(LinearLayout.VERTICAL);
        panel.addView(sliderRows);

        Button addSlider = smallButton("+ Add slider");
        addSlider.setOnClickListener(v -> {
            Slider s = Slider.of(nextSliderName(), 1);
            addSliderRow(s);
            recompile();
        });
        panel.addView(addSlider);

        root.addView(panel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);

        String seed = getIntent().getStringExtra("expr");
        if (seed != null && !seed.trim().isEmpty()) {
            seed = seed.trim();
            Slider slider = Slider.parseDefinition(seed);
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
                addPlotRow("x^2-3sin(x)");
            }
        }
    }

    private void applyInsets() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        int top = id > 0 ? getResources().getDimensionPixelSize(id) : dp(24);
        root.setPadding(0, top, 0, 0);
    }

    @Override
    protected void onPause() {
        super.onPause();
        List<String> exprs = new ArrayList<>();
        for (PlotRow row : plots) {
            exprs.add(row.input.getText().toString());
        }
        settings.persistGraph(exprs, sliders, graphView.window());
    }

    private View toolbar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Palette.mantle);
        String[][] buttons = {
                {"+", "Zoom in"}, {"-", "Zoom out"}, {"Grid", "Toggle grid"},
                {"\u21ba", "Reset view"}, {"\u2318", "Box zoom"}, {"\u25c9", "Trace"},
                {"Table", "Table of values"}, {"Analyze", "Analyze graph"},
                {"Export", "Export PNG"}, {"Share", "Share graph"}
        };
        for (String[] b : buttons) {
            Button btn = new Button(this);
            btn.setText(b[0]);
            btn.setContentDescription(b[1]);
            btn.setAllCaps(false);
            btn.setTextColor(Palette.text);
            btn.setTextSize(12);
            btn.setMinWidth(0);
            btn.setMinHeight(dp(48));
            btn.setBackgroundColor(Color.TRANSPARENT);
            btn.setOnClickListener(v -> onToolbar(b[0]));
            bar.addView(btn, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return bar;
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
                toast("Drag a rectangle to zoom");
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
            case "Share" -> shareText();
            default -> { }
        }
    }

    private boolean traceOn;

    // ------------------------------------------------------------- plot rows

    private final class PlotRow {
        int colorIndex;
        boolean visible = true;
        View swatch;
        TextView kindLabel;
        EditText input;
    }

    private final List<PlotRow> plots = new ArrayList<>();

    private void addPlotRow(String raw) {
        PlotRow row = new PlotRow();
        row.colorIndex = plots.size() % COLORS.length;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        LinearLayout line1 = new LinearLayout(this);
        line1.setOrientation(LinearLayout.HORIZONTAL);
        line1.setGravity(Gravity.CENTER_VERTICAL);

        android.widget.CheckBox vis = new android.widget.CheckBox(this);
        vis.setChecked(true);
        vis.setContentDescription("Show plot");
        vis.setButtonTintList(android.content.res.ColorStateList.valueOf(Palette.mauve));
        vis.setOnCheckedChangeListener((b, on) -> {
            row.visible = on;
            recompile();
        });
        line1.addView(vis);

        row.swatch = new View(this);
        row.swatch.setBackgroundColor(COLORS[row.colorIndex]);
        line1.addView(row.swatch, new LinearLayout.LayoutParams(dp(14), dp(14)));
        ((LinearLayout.LayoutParams) row.swatch.getLayoutParams()).setMargins(0, 0, dp(8), 0);

        row.kindLabel = new TextView(this);
        row.kindLabel.setTextColor(Palette.subtext0);
        row.kindLabel.setTextSize(11);
        line1.addView(row.kindLabel, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button del = new Button(this);
        del.setText("\u2715");
        del.setContentDescription("Delete plot");
        del.setAllCaps(false);
        del.setTextColor(Palette.peach);
        del.setBackgroundColor(Color.TRANSPARENT);
        del.setMinWidth(0);
        del.setMinHeight(dp(48));
        del.setOnClickListener(v -> {
            plots.remove(row);
            plotRows.removeView(box);
            recompile();
        });
        line1.addView(del, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(line1);

        row.input = edit("");
        row.input.setContentDescription("Plot expression");
        row.input.setHint("input  e.g.  x^2  |  y=x^2  |  x^2+y^2=9  |  y<x^2  |  r=2cos(2\u03b8)  |  (sin(t),cos(t))");
        row.input.setText(raw);
        row.input.addTextChangedListener(watch());
        box.addView(row.input);

        plots.add(row);
        plotRows.addView(box);
        recompile();
    }

    private void addPlotMenu() {
        String[][] tpl = {
                {"y = f(x)  (custom)", "", ""},
                {"y = x^2", "x^2", ""},
                {"y = sin(x)", "sin(x)", ""},
                {"Line  y = a\u00b7x + b", "y=a*x+b", "ab"},
                {"Circle  x^2 + y^2 = r^2", "x^2+y^2=9", ""},
                {"Inequality  y < x^2", "y<x^2", ""},
                {"Polar circle  r = k", "r=a", "a"},
                {"Polar rose  r = 2cos(2\u03b8)", "r=2cos(2\u03b8)", ""},
                {"Unit circle  (sin t, cos t)", "(sin(t), cos(t))", ""}
        };
        String[] labels = new String[tpl.length];
        for (int i = 0; i < tpl.length; i++) {
            labels[i] = tpl[i][0];
        }
        new AlertDialog.Builder(this)
                .setTitle("ADD PLOT")
                .setItems(labels, (DialogInterface d, int i) -> {
                    String sliders = tpl[i][2];
                    if ("ab".equals(sliders)) {
                        addSliderRow(Slider.of("a", 1));
                        addSliderRow(Slider.of("b", 0));
                    } else if ("a".equals(sliders)) {
                        addSliderRow(Slider.of("a", 1));
                    }
                    addPlotRow(tpl[i][1]);
                })
                .show();
    }

    private TextWatcher watch() {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                scheduleRecompile();
            }
        };
    }

    // ----------------------------------------------------------- slider rows

    private final List<Slider> sliders = new ArrayList<>();

    private void addSliderRow(Slider s) {
        sliders.add(s);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        EditText name = edit("");
        name.setText(s.name);
        name.setContentDescription("Slider name");
        name.setInputType(InputType.TYPE_CLASS_TEXT);
        name.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void afterTextChanged(Editable e) {
                s.name = e.toString().trim();
                scheduleRecompile();
            }
        });
        head.addView(name, new LinearLayout.LayoutParams(dp(48),
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView value = new TextView(this);
        value.setTextColor(Palette.text);
        value.setPadding(dp(8), 0, 0, 0);
        value.setText(fmt(s.value));
        value.setContentDescription("Slider value, tap to type");
        value.setMinHeight(dp(48));
        SeekBar seek = new SeekBar(this);
        seek.setMax(400);
        seek.setContentDescription("Slider " + s.name);
        seek.setProgress(valueToProgress(s.value));
        value.setOnClickListener(v -> {
            EditText in = new EditText(GraphActivity.this);
            in.setText(fmt(s.value));
            in.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                    | InputType.TYPE_NUMBER_FLAG_SIGNED);
            new AlertDialog.Builder(GraphActivity.this)
                    .setTitle("SLIDER \u2014 " + s.name)
                    .setMessage("min " + trim(s.min) + "  max " + trim(s.max)
                            + "  step " + trim(s.step))
                    .setView(in)
                    .setPositiveButton("OK", (DialogInterface d, int w2) -> {
                        try {
                            double v2 = Double.parseDouble(in.getText().toString().trim());
                            s.value = v2;
                        } catch (NumberFormatException ignored) {
                            return;
                        }
                        value.setText(fmt(s.value));
                        seek.setProgress(valueToProgress(s.value));
                        applySliders();
                        graphView.refresh();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
        head.addView(value);

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                s.value = progressToValue(p);
                value.setText(fmt(s.value));
                if (fromUser) {
                    applySliders();
                    graphView.refresh();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { }
            @Override public void onStopTrackingTouch(SeekBar sb) { }
        });
        box.addView(head);
        box.addView(seek);
        sliderRows.addView(box);
    }

    private String nextSliderName() {
        for (char c = 'a'; c <= 'z'; c++) {
            boolean used = false;
            for (Slider s : sliders) {
                if (s.name.equals(String.valueOf(c))) {
                    used = true;
                    break;
                }
            }
            if (!used) {
                return String.valueOf(c);
            }
        }
        return "a";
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
            env.setAngleUnit(settings.angleUnit());
            applySliders();
            List<GraphSeries> out = new ArrayList<>();
            for (PlotRow row : plots) {
                if (!row.visible) {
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
            b.append('|').append(row.visible ? '1' : '0').append(row.colorIndex)
                    .append(':').append(row.input.getText());
        }
        return b.toString();
    }

    private GraphSeries build(PlotRow row) {
        Input in = detect(row.input.getText().toString());
        row.kindLabel.setText(in == null ? "input" : kindName(in.kind));
        if (in == null) {
            return null;
        }
        int color = COLORS[row.colorIndex];
        try {
            switch (in.kind) {
                case FUNCTION -> {
                    return new GraphSeries(GraphSeries.Kind.FUNCTION, color,
                            new Expression(in.a, env), null, false, "y=" + in.a);
                }
                case IMPLICIT -> {
                    return new GraphSeries(GraphSeries.Kind.IMPLICIT, color,
                            Relations.implicit(in.a, env), null, false, in.a);
                }
                case INEQUALITY -> {
                    Relations.Relation rel = Relations.relation(in.a, env);
                    return new GraphSeries(GraphSeries.Kind.INEQUALITY, color,
                            rel.g(), null, rel.shadePositive(), in.a);
                }
                case PARAMETRIC -> {
                    return new GraphSeries(GraphSeries.Kind.PARAMETRIC, color,
                            new Expression(in.a, env), new Expression(in.b, env), false,
                            "(" + in.a + ", " + in.b + ")");
                }
                case POLAR -> {
                    return new GraphSeries(GraphSeries.Kind.POLAR, color,
                            new Expression(in.a, env), null, false, "r=" + in.a);
                }
                default -> {
                    return null;
                }
            }
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * GeoGebra-style auto-detection of a typed input line (guide section 7):
     * {@code f(x)=}/{@code y=} assignment or bare expression -> function,
     * {@code r=} or {@code theta} -> polar, comparison -> inequality,
     * top-level comma with {@code t} -> parametric, other {@code =} -> implicit.
     */
    private static Input detect(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) {
            return null;
        }
        Matcher m = ASSIGN.matcher(s);
        if (m.matches()) {
            return new Input(GraphSeries.Kind.FUNCTION, m.group(2).trim(), null);
        }
        String lower = s.toLowerCase(Locale.ROOT);
        if (lower.startsWith("r=") || s.indexOf('\u03b8') >= 0) {
            return new Input(GraphSeries.Kind.POLAR,
                    lower.startsWith("r=") ? s.substring(2).trim() : s, null);
        }
        if (s.indexOf('<') >= 0 || s.indexOf('>') >= 0
                || s.indexOf('\u2264') >= 0 || s.indexOf('\u2265') >= 0) {
            return new Input(GraphSeries.Kind.INEQUALITY, s, null);
        }
        String inner = s;
        if (s.startsWith("(") && s.endsWith(")")) {
            inner = s.substring(1, s.length() - 1);
        }
        int c = topComma(inner);
        if (c > 0) {
            String a = inner.substring(0, c).trim();
            String b = inner.substring(c + 1).trim();
            if (TVAR.matcher(a.toLowerCase(Locale.ROOT)).find()
                    || TVAR.matcher(b.toLowerCase(Locale.ROOT)).find()) {
                return new Input(GraphSeries.Kind.PARAMETRIC, a, b);
            }
        }
        if (s.indexOf('=') >= 0) {
            return new Input(GraphSeries.Kind.IMPLICIT, s, null);
        }
        return new Input(GraphSeries.Kind.FUNCTION, s, null);
    }

    private static int topComma(String s) {
        int depth = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '(' || ch == '[') {
                depth++;
            } else if (ch == ')' || ch == ']') {
                depth--;
            } else if (ch == ',' && depth == 0) {
                return i;
            }
        }
        return -1;
    }

    private static String kindName(GraphSeries.Kind k) {
        return switch (k) {
            case FUNCTION -> "y = f(x)";
            case IMPLICIT -> "implicit";
            case INEQUALITY -> "inequality";
            case PARAMETRIC -> "parametric";
            case POLAR -> "polar r(\u03b8)";
        };
    }

    private record Input(GraphSeries.Kind kind, String a, String b) { }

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
            toast("Add a y=f(x) plot first");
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
        dialog("ANALYSIS", sb.toString());
    }

    private void showTable() {
        List<GraphSeries> funcs = functionSeries();
        if (funcs.isEmpty()) {
            toast("Add a y=f(x) plot first");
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
        dialog("TABLE", sb.toString());
    }

    // --------------------------------------------------------------- export

    private void exportPng() {
        Bitmap bmp = graphView.exportBitmap(1290, 1290);
        File dir = getExternalFilesDir(null);
        if (dir == null) {
            dir = getFilesDir();
        }
        if (!dir.exists() && !dir.mkdirs()) {
            toast("Export failed: no storage");
            return;
        }
        File out = new File(dir, "graph-" + System.currentTimeMillis() + ".png");
        try (FileOutputStream fos = new FileOutputStream(out)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
            toast("Saved " + out.getAbsolutePath());
        } catch (IOException e) {
            toast("Export failed: " + e.getMessage());
        }
    }

    private void shareText() {
        StringBuilder sb = new StringBuilder("AndCalc graph\n");
        for (PlotRow row : plots) {
            String e = row.input.getText().toString().trim();
            if (!e.isEmpty()) {
                sb.append(label(row)).append('\n');
            }
        }
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(i, "Share graph"));
    }

    private String label(PlotRow row) {
        Input in = detect(row.input.getText().toString());
        if (in == null) {
            return "";
        }
        return switch (in.kind) {
            case FUNCTION -> "y=" + in.a;
            case IMPLICIT, INEQUALITY -> in.a;
            case PARAMETRIC -> "x=" + in.a + ", y=" + in.b;
            case POLAR -> "r=" + in.a;
        };
    }

    // ----------------------------------------------------------------- misc

    private EditText edit(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(Palette.subtext0);
        e.setTextColor(Palette.text);
        e.setTypeface(Typeface.MONOSPACE);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        return e;
    }

    private Button smallButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Palette.teal);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        b.setMinWidth(0);
        b.setMinHeight(dp(48));
        return b;
    }

    private void dialog(String title, String body) {
        TextView tv = new TextView(this);
        tv.setText(body);
        tv.setTextColor(Palette.text);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setPadding(dp(16), dp(12), dp(16), dp(12));
        android.widget.ScrollView sc = new android.widget.ScrollView(this);
        sc.addView(tv);
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(sc)
                .setPositiveButton("Close", (DialogInterface d, int which) -> { })
                .show();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private static int valueToProgress(double v) {
        return (int) Math.round((v + 10) / 20 * 400);
    }

    private static double progressToValue(int p) {
        return Math.round((-10 + p / 400.0 * 20) * 20) / 20.0;
    }

    private static String fmt(double v) {
        return trim(v);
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
        String s = String.format(Locale.US, "%.4f", v);
        while (s.contains(".") && (s.endsWith("0") || s.endsWith("."))) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }
}
