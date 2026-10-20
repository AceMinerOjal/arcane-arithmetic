package calc.app.ui;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import calc.app.R;
import calc.app.view.Palette;
import calc.engine.CalcException;
import calc.engine.Complex;
import calc.engine.Engine;
import calc.engine.Environment;
import calc.engine.Formatter;
import calc.engine.Number;

/**
 * COMPLEX mode (guide 5.2): evaluate expressions over the imaginary unit with a
 * bind-to-i, then take modulus, argument (in the active angle unit), conjugate
 * and the polar form a+bi / r∠θ.
 */
public class ComplexActivity extends BaseActivity {

    private final Environment env = new Environment();
    private EditText input;
    private TextView results;
    private Complex last;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        env.set("i", Complex.I);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Palette.base);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView title = new TextView(this);
        title.setText(R.string.title_complex);
        title.setTextColor(Palette.mauve);
        title.setTextSize(18);
        title.setPadding(0, 0, 0, dp(12));
        root.addView(title);

        input = new EditText(this);
        input.setHint(R.string.complex_hint);
        input.setHintTextColor(Palette.subtext0);
        input.setTextColor(Palette.text);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        keep(input);
        root.addView(input);

        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        r1.addView(button("i", v -> insert("i")));
        r1.addView(button(getString(R.string.action_evaluate), v -> evaluate()));
        r1.addView(button(getString(R.string.action_clear),
                v -> { input.setText(""); results.setText(""); }));
        root.addView(r1);

        LinearLayout r2 = new LinearLayout(this);
        r2.setOrientation(LinearLayout.HORIZONTAL);
        r2.addView(button("|z|", v -> guard(() -> num(require().modulus()))));
        r2.addView(button("arg z", v -> guard(() -> num(degrees(require().argument())))));
        r2.addView(button("conj", v -> guard(() -> require().conjugate().toDisplayString())));
        root.addView(r2);

        LinearLayout r3 = new LinearLayout(this);
        r3.setOrientation(LinearLayout.HORIZONTAL);
        r3.addView(button("r∠θ", v -> guard(() -> polar())));
        root.addView(r3);

        results = new TextView(this);
        results.setTextColor(Palette.text);
        results.setTypeface(Typeface.MONOSPACE);
        results.setTextSize(20);
        results.setPadding(0, dp(12), 0, 0);
        root.addView(results);

        setContentView(root);
        restoreInputs(savedInstanceState);
    }

    private void insert(String s) {
        int start = Math.max(0, input.getSelectionStart());
        input.getText().insert(start, s);
    }

    private void evaluate() {
        try {
            Number n = Engine.calculate(input.getText().toString().trim(), env);
            last = Complex.of(n);
            results.setText(Formatter.format(n, 10, Formatter.Mode.DECIMAL));
        } catch (CalcException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
    }

    private Complex require() {
        if (last == null) {
            evaluate();
        }
        if (last == null) {
            throw new CalcException(CalcException.Kind.MATH, "Math ERROR");
        }
        return last;
    }

    private String polar() {
        Complex z = require();
        double r = z.modulus();
        double theta = degrees(z.argument());
        return num(r) + "\u2220" + num(theta) + "\u00B0";
    }

    private double degrees(double radians) {
        return env.angleUnit() == calc.engine.Angles.Unit.DEG
                ? Math.toDegrees(radians)
                : radians;
    }

    private static String num(double v) {
        if (v == Math.rint(v) && Math.abs(v) < 1e15) {
            return Long.toString((long) Math.rint(v));
        }
        double rounded = Math.round(v * 1e10) / 1e10;
        return Double.toString(rounded);
    }

    private void guard(java.util.function.Supplier<String> f) {
        try {
            results.setText(f.get());
        } catch (CalcException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
    }

    private Button button(String text, android.view.View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Palette.text);
        b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
