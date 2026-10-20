package calc.app.ui;
import calc.app.R;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import calc.app.view.Palette;
import calc.engine.CalcException;
import calc.engine.Ratio;

/**
 * RATIO mode (guide 5.11): solves {@code a:b = c:d} for one unknown term and
 * reduces ratios to lowest terms.
 */
public class RatioActivity extends BaseActivity {

    private static final String[] UNKNOWN = {"a", "b", "c", "d"};

    private Spinner unknown;
    private final EditText[] fields = new EditText[4];
    private TextView results;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Palette.base);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView title = new TextView(this);
        title.setText(R.string.title_ratio);
        title.setTextColor(Palette.mauve);
        title.setTextSize(18);
        title.setPadding(0, 0, 0, dp(12));
        root.addView(title);

        TextView hint = new TextView(this);
        hint.setText(R.string.ratio_hint);
        hint.setTextColor(Palette.subtext1);
        root.addView(hint);

        unknown = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, UNKNOWN);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        unknown.setAdapter(a);
        keepSpinner(unknown);
        root.addView(label("Unknown term"));
        root.addView(unknown);

        String[] names = {"a", "b", "c", "d"};
        for (int i = 0; i < 4; i++) {
            fields[i] = new EditText(this);
            fields[i].setHint(names[i]);
            fields[i].setHintTextColor(Palette.subtext0);
            fields[i].setTextColor(Palette.text);
            fields[i].setInputType(InputType.TYPE_CLASS_NUMBER
                    | InputType.TYPE_NUMBER_FLAG_DECIMAL
                    | InputType.TYPE_NUMBER_FLAG_SIGNED);
            keep(fields[i]);
            root.addView(label(names[i]));
            root.addView(fields[i]);
        }

        Button solve = new Button(this);
        solve.setText(R.string.ratio_solve);
        solve.setAllCaps(false);
        solve.setTextColor(Palette.text);
        solve.setOnClickListener(v -> solve());
        root.addView(solve);

        Button simplify = new Button(this);
        simplify.setText(R.string.ratio_simplify);
        simplify.setAllCaps(false);
        simplify.setTextColor(Palette.text);
        simplify.setOnClickListener(v -> simplify());
        root.addView(simplify);

        results = new TextView(this);
        results.setTextColor(Palette.text);
        results.setTypeface(Typeface.MONOSPACE);
        results.setTextSize(18);
        results.setPadding(0, dp(12), 0, 0);
        root.addView(results);

        setContentView(root);
        restoreInputs(savedInstanceState);
    }

    private void solve() {
        try {
            int missing = unknown.getSelectedItemPosition();
            double[] v = new double[4];
            for (int i = 0; i < 4; i++) {
                v[i] = (i == missing) ? 0 : value(fields[i]);
            }
            String x = Ratio.solve(v[0], v[1], v[2], v[3], missing);
            String[] names = {"a", "b", "c", "d"};
            results.setText(getString(R.string.ratio_result, names[missing], x));
        } catch (CalcException | NumberFormatException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
    }

    private void simplify() {
        try {
            long x = Math.round(value(fields[0]));
            long y = Math.round(value(fields[1]));
            results.setText(Ratio.simplify(x, y));
        } catch (CalcException | NumberFormatException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
    }

    private static double value(EditText e) {
        String s = e.getText().toString().trim();
        if (s.isEmpty() || s.equals("-")) {
            throw new NumberFormatException("blank");
        }
        return Double.parseDouble(s);
    }

    private TextView label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Palette.subtext1);
        t.setPadding(0, dp(8), 0, dp(2));
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
