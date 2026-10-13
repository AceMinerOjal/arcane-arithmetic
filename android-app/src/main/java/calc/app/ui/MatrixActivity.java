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
import calc.engine.Matrix;
import calc.engine.Rational;

/**
 * MATRIX mode (guide 5.6): MatA/MatB up to 4x4 with +, -, x, determinant,
 * inverse, transpose, power, cofactors and RREF (exact rational arithmetic).
 */
public class MatrixActivity extends BaseActivity {

    private AppSettings settings;
    private Spinner size;
    private LinearLayout gridHost;
    private EditText[][] a;
    private EditText[][] b;
    private EditText power;
    private TextView results;
    private int n = 2;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new AppSettings(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Palette.base);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView title = new TextView(this);
        title.setText(R.string.title_matrix);
        title.setTextColor(Palette.mauve);
        title.setTextSize(18);
        title.setPadding(0, 0, 0, dp(12));
        root.addView(title);

        size = new Spinner(this);
        ArrayAdapter<String> sa = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, new String[] {"2x2", "3x3", "4x4"});
        sa.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        size.setAdapter(sa);
        root.addView(label("Size"));
        root.addView(size);

        ScrollView scroll = new ScrollView(this);
        gridHost = new LinearLayout(this);
        gridHost.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(gridHost);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        power = new EditText(this);
        power.setHint(R.string.matrix_power_hint);
        power.setHintTextColor(Palette.subtext0);
        power.setTextColor(Palette.text);
        power.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        power.setTag("power");
        root.addView(power);

        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        r1.addView(button("A+B", v -> guard(() -> read().add(readB()).toString())));
        r1.addView(button("A-B", v -> guard(() -> read().sub(readB()).toString())));
        r1.addView(button("A×B", v -> guard(() -> read().mul(readB()).toString())));
        root.addView(r1);

        LinearLayout r2 = new LinearLayout(this);
        r2.setOrientation(LinearLayout.HORIZONTAL);
        r2.addView(button("det A", v -> guard(() -> read().det().toDisplayString())));
        r2.addView(button("inv A", v -> guard(() -> read().inverse().toString())));
        r2.addView(button("T A", v -> guard(() -> read().transpose().toString())));
        root.addView(r2);

        LinearLayout r3 = new LinearLayout(this);
        r3.setOrientation(LinearLayout.HORIZONTAL);
        r3.addView(button("A^n", v -> guard(() -> read().pow(powerValue()).toString())));
        r3.addView(button("cof A", v -> guard(() -> read().cofactors().toString())));
        r3.addView(button("RREF A", v -> guard(() -> read().rref().toString())));
        root.addView(r3);

        results = new TextView(this);
        results.setTextColor(Palette.text);
        results.setTypeface(Typeface.MONOSPACE);
        results.setTextSize(16);
        results.setPadding(0, dp(8), 0, 0);
        root.addView(results);

        setContentView(root);

        int dim = settings.loadMatrixN();
        if (dim < 2 || dim > 4) {
            dim = 2;
        }
        // setSelection() posts an async onItemSelected; attach the listener only
        // after that pending notify has been flushed so it cannot rebuild after
        // the restore-fill below.
        size.setSelection(dim - 2);
        rebuild(dim);
        fill(a, settings.loadMatrixA());
        fill(b, settings.loadMatrixB());
        size.post(() -> size.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (pos + 2 != n) {
                    rebuild(pos + 2);
                }
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        }));
    }

    private static void fill(EditText[][] g, String[][] src) {
        if (src == null) {
            return;
        }
        for (int i = 0; i < g.length && i < src.length; i++) {
            for (int j = 0; j < g[i].length && j < src[i].length; j++) {
                if (src[i][j] != null && !src[i][j].isEmpty()) {
                    g[i][j].setText(src[i][j]);
                }
            }
        }
    }

    private static String[][] cells(EditText[][] g) {
        String[][] out = new String[g.length][g.length];
        for (int i = 0; i < g.length; i++) {
            for (int j = 0; j < g.length; j++) {
                out[i][j] = g[i][j].getText().toString();
            }
        }
        return out;
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (settings != null && a != null && b != null) {
            settings.persistMatrix(n, cells(a), cells(b));
        }
    }

    private void rebuild(int dim) {
        n = dim;
        a = new EditText[n][n];
        b = new EditText[n][n];
        gridHost.removeAllViews();
        gridHost.addView(label("Matrix A"));
        gridHost.addView(grid(a));
        gridHost.addView(label("Matrix B"));
        gridHost.addView(grid(b));
    }

    private LinearLayout grid(EditText[][] g) {
        LinearLayout host = new LinearLayout(this);
        host.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < n; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j < n; j++) {
                EditText e = new EditText(this);
                e.setHint("0");
                e.setHintTextColor(Palette.subtext0);
                e.setTextColor(Palette.text);
                e.setInputType(InputType.TYPE_CLASS_NUMBER
                        | InputType.TYPE_NUMBER_FLAG_DECIMAL
                        | InputType.TYPE_NUMBER_FLAG_SIGNED);
                e.setLayoutParams(new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                g[i][j] = e;
                row.addView(e);
            }
            host.addView(row);
        }
        return host;
    }

    private Matrix readMatrix(EditText[][] g) {
        Matrix m = new Matrix(n, n);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                m.set(i, j, Rational.of(cell(g[i][j])));
            }
        }
        return m;
    }

    private Matrix read() {
        return readMatrix(a);
    }

    private Matrix readB() {
        return readMatrix(b);
    }

    private int powerValue() {
        String s = power.getText().toString().trim();
        return s.isEmpty() ? 1 : Integer.parseInt(s);
    }

    private static double cell(EditText e) {
        String s = e.getText().toString().trim();
        if (s.isEmpty() || s.equals("-") || s.equals(".")) {
            return 0.0;
        }
        return Double.parseDouble(s);
    }

    private void guard(java.util.function.Supplier<String> f) {
        try {
            results.setText(f.get());
        } catch (CalcException | NumberFormatException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
    }

    private TextView label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Palette.subtext1);
        t.setPadding(0, dp(8), 0, dp(2));
        return t;
    }

    private Button button(String text, View.OnClickListener l) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextColor(Palette.text);
        btn.setOnClickListener(l);
        btn.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return btn;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
