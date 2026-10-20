package calc.app.ui;
import calc.app.R;
import calc.app.data.AppSettings;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import calc.app.view.Palette;
import calc.engine.CalcException;
import calc.engine.Environment;
import calc.engine.Formatter;
import calc.engine.Table;

import java.util.List;

/**
 * TABLE mode (guide section 5.5): evaluate f(x) and g(x) over start..end step,
 * reusing the single evaluator with X bound per row.
 */
public class TableActivity extends BaseActivity {

    private AppSettings settings;
    private Environment env;

    private EditText fInput;
    private EditText gInput;
    private EditText startInput;
    private EditText endInput;
    private EditText stepInput;
    private TextView results;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new AppSettings(this);
        env = new Environment();
        settings.loadEnvironment(env);
        env.setDigits(settings.digits());

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Palette.base);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView title = new TextView(this);
        title.setText(R.string.title_table);
        title.setTextColor(Palette.mauve);
        title.setTextSize(18);
        title.setPadding(0, 0, 0, dp(12));
        root.addView(title);

        root.addView(label("f(x)"));
        fInput = field("e.g. X^2");
        root.addView(fInput);

        root.addView(label("g(x) (optional)"));
        gInput = field("e.g. 2X+1");
        root.addView(gInput);

        root.addView(label("Start"));
        startInput = field("0");
        root.addView(startInput);

        root.addView(label("End"));
        endInput = field("10");
        root.addView(endInput);

        root.addView(label("Step"));
        stepInput = field("1");
        root.addView(stepInput);

        Button gen = new Button(this);
        gen.setText(R.string.table_generate);
        gen.setOnClickListener(v -> generate());
        root.addView(gen);

        results = new TextView(this);
        results.setTextColor(Palette.text);
        results.setTypeface(Typeface.MONOSPACE);
        results.setPadding(0, dp(12), 0, 0);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(results);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        restoreInputs(savedInstanceState);
    }

    private void generate() {
        try {
            String fx = fInput.getText().toString().trim();
            String gx = gInput.getText().toString().trim();
            double start = decimal(startInput, 0);
            double end = decimal(endInput, 10);
            double step = decimal(stepInput, 1);
            List<Table.Row> rows = Table.generate(fx, gx.isEmpty() ? null : gx, start, end, step, env);
            boolean two = rows.stream().anyMatch(r -> r.g() != null);
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("%-14s", "x"));
            sb.append(String.format("%-16s", "f(x)"));
            if (two) {
                sb.append("g(x)");
            }
            sb.append('\n');
            for (Table.Row r : rows) {
                sb.append(String.format("%-14s", num(r.x())));
                sb.append(String.format("%-16s", cell(r.f())));
                if (two) {
                    sb.append(cell(r.g()));
                }
                sb.append('\n');
            }
            results.setText(sb.toString());
        } catch (CalcException | NumberFormatException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
    }

    private String cell(calc.engine.Number n) {
        return n == null ? "ERROR" : Formatter.format(n, settings.digits(), Formatter.Mode.DECIMAL);
    }

    private String num(double v) {
        return Formatter.format(v, settings.digits(), Formatter.Mode.DECIMAL);
    }

    private static double decimal(EditText e, double fallback) {
        String s = e.getText().toString().trim();
        if (s.isEmpty()) {
            return fallback;
        }
        return Double.parseDouble(s);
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
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        return keep(e);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
