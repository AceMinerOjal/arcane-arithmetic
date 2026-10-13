package calc.app.ui;
import calc.app.R;
import calc.app.data.AppSettings;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import calc.app.view.Palette;
import calc.engine.CalcException;
import calc.engine.Formatter;
import calc.engine.stats.Regressions;
import calc.engine.stats.Stats1Var;
import calc.engine.stats.Stats2Var;

/**
 * STAT mode (guide section 5.3): one-variable summary and two-variable
 * regression. Values are entered as whitespace/comma separated lists.
 */
public class StatActivity extends BaseActivity {

    private AppSettings settings;

    private Spinner type;
    private TextView yLabel;
    private EditText xInput;
    private EditText yInput;
    private EditText freqInput;
    private EditText predictInput;
    private TextView results;

    static final String[] TYPES = {
            "1-Variable",
            "y=a+bx",
            "y=a+bx+cx²",
            "y=a+bx+cx²+dx³",
            "y=a+bx+cx²+dx³+ex⁴",
            "y=a+b·ln(x)",
            "y=a·e^(bx)",
            "y=a·b^x",
            "y=a·x^b",
            "y=a+b/x"
    };

    private static final Regressions.Type[] REG = {
            null,
            Regressions.Type.LINEAR,
            Regressions.Type.QUADRATIC,
            Regressions.Type.CUBIC,
            Regressions.Type.QUARTIC,
            Regressions.Type.LN,
            Regressions.Type.EXP_E,
            Regressions.Type.EXP_AB,
            Regressions.Type.POWER,
            Regressions.Type.INVERSE
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new AppSettings(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Palette.base);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));

        root.addView(title("STATISTICS"));

        type = new Spinner(this);
        ArrayAdapter<String> ta = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, TYPES);
        ta.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        type.setAdapter(ta);
        type.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                boolean paired = REG[pos] != null;
                yLabel.setVisibility(paired ? View.VISIBLE : View.GONE);
                yInput.setVisibility(paired ? View.VISIBLE : View.GONE);
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        root.addView(type);

        root.addView(label("X values"));
        xInput = field("e.g. 1 2 3 4 5");
        root.addView(xInput);

        yLabel = label("Y values");
        root.addView(yLabel);
        yInput = field("e.g. 2 4 6 8 10");
        root.addView(yInput);

        root.addView(label("Frequency (optional)"));
        freqInput = field("blank = 1 each");
        root.addView(freqInput);

        root.addView(label("Predict at value (optional)"));
        predictInput = field("x for ŷ  /  y for x̂");
        root.addView(predictInput);

        Button compute = new Button(this);
        compute.setText(R.string.stat_compute);
        compute.setOnClickListener(v -> compute());
        root.addView(compute);

        results = new TextView(this);
        results.setTextColor(Palette.text);
        results.setTypeface(Typeface.MONOSPACE);
        results.setPadding(0, dp(12), 0, 0);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(results);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);

        int t = settings.loadStatType();
        if (t >= 0 && t < TYPES.length) {
            type.setSelection(t);
        }
        xInput.setText(settings.loadStatX());
        yInput.setText(settings.loadStatY());
        freqInput.setText(settings.loadStatFreq());
        predictInput.setText(settings.loadStatPredict());
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (settings == null) {
            return;
        }
        settings.persistStat(type.getSelectedItemPosition(),
                xInput.getText().toString(), yInput.getText().toString(),
                freqInput.getText().toString(), predictInput.getText().toString());
    }

    private void compute() {
        try {
            double[] x = parse(xInput.getText().toString());
            double[] freq = parse(freqInput.getText().toString());
            int idx = type.getSelectedItemPosition();
            if (x == null) {
                results.setText(R.string.stat_enter_x);
                return;
            }
            StringBuilder sb = new StringBuilder();
            Regressions.Type t = REG[idx];
            if (t == null) {
                Stats1Var.Result r = Stats1Var.compute(x, freq);
                row(sb, "n", r.n());
                row(sb, "Σx", r.sumX());
                row(sb, "Σx²", r.sumX2());
                row(sb, "x̄", r.mean());
                row(sb, "σ²x", r.popVar());
                row(sb, "σx", r.popSd());
                row(sb, "s²x", r.sampleVar());
                row(sb, "sx", r.sampleSd());
                row(sb, "min(X)", r.min());
                row(sb, "Q1", r.q1());
                row(sb, "Median", r.median());
                row(sb, "Q3", r.q3());
                row(sb, "max(X)", r.max());
                row(sb, "Mode", r.mode());
            } else {
                double[] y = parse(yInput.getText().toString());
                if (y == null || y.length != x.length) {
                    results.setText(R.string.stat_y_count);
                    return;
                }
                Stats2Var.Result s = Stats2Var.compute(x, y, freq);
                row(sb, "Σx", s.sumX());
                row(sb, "Σy", s.sumY());
                row(sb, "Σx²", s.sumX2());
                row(sb, "Σy²", s.sumY2());
                row(sb, "Σxy", s.sumXY());
                row(sb, "x̄", s.meanX());
                row(sb, "ȳ", s.meanY());
                row(sb, "σx", s.popSdX());
                row(sb, "sx", s.sampleSdX());
                row(sb, "σy", s.popSdY());
                row(sb, "sy", s.sampleSdY());
                row(sb, "Cov", s.covariance());
                row(sb, "r", s.r());
                sb.append("\n");
                Regressions.Fit fit = Regressions.fit(t, x, y, freq);
                String[] names = {"a", "b", "c", "d", "e"};
                for (int i = 0; i < fit.coeffs().length; i++) {
                    row(sb, names[i], fit.coeffs()[i]);
                }
                row(sb, "r²", fit.r2());
                predict(sb, fit, x);
            }
            results.setText(sb.toString());
        } catch (CalcException | NumberFormatException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
    }

    private void predict(StringBuilder sb, Regressions.Fit fit, double[] x) {
        double[] p = parse(predictInput.getText().toString());
        if (p == null || p.length == 0) {
            return;
        }
        double v = p[0];
        sb.append("\n");
        try {
            row(sb, "ŷ(" + num(v) + ")", Regressions.predictY(fit, v));
        } catch (CalcException e) {
            sb.append("ŷ: ").append(e.getMessage()).append('\n');
        }
        try {
            row(sb, "x̂(" + num(v) + ")", Regressions.predictX(fit, v, 1));
            if (fit.type() == Regressions.Type.QUADRATIC) {
                row(sb, "x̂₂(" + num(v) + ")", Regressions.predictX(fit, v, 2));
            }
        } catch (CalcException e) {
            sb.append("x̂: ").append(e.getMessage()).append('\n');
        }
    }

    private void row(StringBuilder sb, String name, double v) {
        sb.append(String.format("%-8s", name)).append("= ").append(num(v)).append('\n');
    }

    private String num(double v) {
        if (Double.isNaN(v)) {
            return "—";
        }
        return Formatter.format(v, settings.digits(), Formatter.Mode.DECIMAL);
    }

    private static double[] parse(String s) {
        if (s == null || s.trim().isEmpty()) {
            return null;
        }
        String[] parts = s.trim().split("[,\\s;]+");
        double[] out = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            out[i] = Double.parseDouble(parts[i]);
        }
        return out;
    }

    private TextView title(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Palette.mauve);
        t.setTextSize(18);
        t.setPadding(0, 0, 0, dp(12));
        return t;
    }

    private TextView label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Palette.subtext1);
        t.setPadding(0, dp(10), 0, dp(2));
        return t;
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(Palette.subtext0);
        e.setTextColor(Palette.text);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        return e;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
