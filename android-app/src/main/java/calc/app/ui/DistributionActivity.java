package calc.app.ui;
import calc.app.R;
import calc.app.data.AppSettings;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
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
import calc.engine.stats.Distributions;

/**
 * DISTRIBUTION mode (guide section 5.9): Normal (incl. inverse), Binomial,
 * Poisson, Geometric and Hypergeometric PDF/CDF.
 */
public class DistributionActivity extends BaseActivity {

    private AppSettings settings;

    private Spinner type;
    private final EditText[] fields = new EditText[4];
    private final TextView[] labels = new TextView[4];
    private TextView results;

    private static final String[] TYPES = {
            "Normal", "Inverse Normal", "Binomial", "Poisson", "Geometric", "Hypergeometric"
    };

    // Label text per distribution (4 slots; blank slots are hidden).
    private static final String[][] LABELS = {
            {"x", "μ (mean)", "σ (sd)", ""},
            {"p (0–1)", "μ (mean)", "σ (sd)", ""},
            {"k (successes)", "n (trials)", "p (0–1)", ""},
            {"k (events)", "λ (mean)", "", ""},
            {"k (trials)", "p (0–1)", "", ""},
            {"k", "N (population)", "K (successes)", "n (draws)"}
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new AppSettings(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Palette.base);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView title = new TextView(this);
        title.setText(R.string.title_distribution);
        title.setTextColor(Palette.mauve);
        title.setTextSize(18);
        title.setPadding(0, 0, 0, dp(12));
        root.addView(title);

        type = new Spinner(this);
        ArrayAdapter<String> ta = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, TYPES);
        ta.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        type.setAdapter(ta);
        keepSpinner(type);
        type.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                relabel(pos);
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        root.addView(type);

        for (int i = 0; i < 4; i++) {
            TextView l = new TextView(this);
            l.setTextColor(Palette.subtext1);
            l.setPadding(0, dp(10), 0, dp(2));
            EditText e = new EditText(this);
            e.setHint(R.string.dist_value_hint);
            e.setHintTextColor(Palette.subtext0);
            e.setTextColor(Palette.text);
            e.setInputType(InputType.TYPE_CLASS_TEXT);
            labels[i] = l;
            fields[i] = e;
            keep(e);
            root.addView(l);
            root.addView(e);
        }

        Button pdf = new Button(this);
        pdf.setText(R.string.dist_pdf);
        pdf.setOnClickListener(v -> calc(false));
        root.addView(pdf);

        Button cdf = new Button(this);
        cdf.setText(R.string.dist_cdf);
        cdf.setOnClickListener(v -> calc(true));
        root.addView(cdf);

        results = new TextView(this);
        results.setTextColor(Palette.text);
        results.setTypeface(Typeface.MONOSPACE);
        results.setPadding(0, dp(12), 0, 0);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(results);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        relabel(0);
        restoreInputs(savedInstanceState);
    }

    private void relabel(int pos) {
        for (int i = 0; i < 4; i++) {
            String text = LABELS[pos][i];
            boolean show = !text.isEmpty();
            labels[i].setVisibility(show ? View.VISIBLE : View.GONE);
            fields[i].setVisibility(show ? View.VISIBLE : View.GONE);
            labels[i].setText(text);
        }
    }

    private void calc(boolean cdf) {
        try {
            int pos = type.getSelectedItemPosition();
            double v = decimal(fields[0], 0);
            double p1 = decimal(fields[1], 0);
            double p2 = decimal(fields[2], 0);
            double p3 = decimal(fields[3], 0);
            double out;
            switch (pos) {
                case 0 -> out = cdf ? Distributions.normalCdf(v, p1, p2) : Distributions.normalPdf(v, p1, p2);
                case 1 -> out = Distributions.normalInv(p1, p2, p3);
                case 2 -> out = cdf ? Distributions.binomialCdf((int) v, (int) p1, p2)
                        : Distributions.binomialPdf((int) v, (int) p1, p2);
                case 3 -> out = cdf ? Distributions.poissonCdf((int) v, p1) : Distributions.poissonPdf((int) v, p1);
                case 4 -> out = cdf ? Distributions.geometricCdf((int) v, p1) : Distributions.geometricPdf((int) v, p1);
                default -> out = cdf ? Distributions.hypergeometricCdf((int) v, (int) p1, (int) p2, (int) p3)
                        : Distributions.hypergeometricPdf((int) v, (int) p1, (int) p2, (int) p3);
            }
            results.setText(Formatter.format(out, settings.digits(), Formatter.Mode.DECIMAL));
        } catch (CalcException | NumberFormatException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
    }

    private static double decimal(EditText e, double fallback) {
        String s = e.getText().toString().trim();
        if (s.isEmpty()) {
            return fallback;
        }
        return Double.parseDouble(s);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
