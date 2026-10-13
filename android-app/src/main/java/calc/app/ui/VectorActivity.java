package calc.app.ui;
import calc.app.R;
import calc.app.data.AppSettings;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import calc.app.view.Palette;
import calc.engine.CalcException;
import calc.engine.Vector3;

/**
 * VECTOR mode (guide 5.7): VctA..VctD up to 3D — add, subtract, dot, cross,
 * norm, unit vector and the angle between two vectors.
 */
public class VectorActivity extends BaseActivity {

    private static final String[] DIMS = {"2D", "3D"};

    private AppSettings settings;
    private Spinner dim;
    private final EditText[][] vec = new EditText[2][3];
    private TextView results;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new AppSettings(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Palette.base);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView title = new TextView(this);
        title.setText(R.string.title_vector);
        title.setTextColor(Palette.mauve);
        title.setTextSize(18);
        title.setPadding(0, 0, 0, dp(12));
        root.addView(title);

        dim = new Spinner(this);
        ArrayAdapter<String> da = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, DIMS);
        da.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        dim.setAdapter(da);
        root.addView(label("Dimension"));
        root.addView(dim);

        String[] names = {"A", "B"};
        String[] comps = {"x", "y", "z"};
        for (int i = 0; i < 2; i++) {
            root.addView(label("Vector " + names[i]));
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j < 3; j++) {
                EditText e = new EditText(this);
                e.setHint(comps[j]);
                e.setHintTextColor(Palette.subtext0);
                e.setTextColor(Palette.text);
                e.setInputType(InputType.TYPE_CLASS_NUMBER
                        | InputType.TYPE_NUMBER_FLAG_DECIMAL
                        | InputType.TYPE_NUMBER_FLAG_SIGNED);
                e.setLayoutParams(new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                vec[i][j] = e;
                row.addView(e);
            }
            root.addView(row);
        }

        dim.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> p,
                                                  android.view.View v, int pos, long id) {
                applyDim();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> p) { }
        });

        LinearLayout r1 = new LinearLayout(this);
        r1.setOrientation(LinearLayout.HORIZONTAL);
        r1.addView(button("A+B", v -> guard(() -> a().add(b()).toString())));
        r1.addView(button("A-B", v -> guard(() -> a().sub(b()).toString())));
        r1.addView(button("A·B", v -> guard(() -> num(a().dot(b())))));
        root.addView(r1);

        LinearLayout r2 = new LinearLayout(this);
        r2.setOrientation(LinearLayout.HORIZONTAL);
        r2.addView(button("A×B", v -> guard(() -> a().cross(b()).toString())));
        r2.addView(button("|A|", v -> guard(() -> num(a().norm()))));
        r2.addView(button("A/|A|", v -> guard(() -> a().unit().toString())));
        root.addView(r2);

        Button angle = new Button(this);
        angle.setText(R.string.vector_angle);
        angle.setTextColor(Palette.text);
        angle.setOnClickListener(v -> guard(() -> num(Math.toDegrees(a().angle(b())))));
        root.addView(angle);

        results = new TextView(this);
        results.setTextColor(Palette.text);
        results.setTypeface(Typeface.MONOSPACE);
        results.setTextSize(18);
        results.setPadding(0, dp(12), 0, 0);
        root.addView(results);

        setContentView(root);

        int d = settings.loadVectorDim();
        dim.setSelection(d == 3 ? 1 : 0);
        String[][] saved = settings.loadVector();
        if (saved != null) {
            for (int i = 0; i < 2 && i < saved.length; i++) {
                for (int j = 0; j < 3 && j < saved[i].length; j++) {
                    if (saved[i][j] != null && !saved[i][j].isEmpty()) {
                        vec[i][j].setText(saved[i][j]);
                    }
                }
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (settings == null) {
            return;
        }
        String[][] cells = new String[2][3];
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 3; j++) {
                cells[i][j] = vec[i][j].getText().toString();
            }
        }
        settings.persistVector(dim.getSelectedItemPosition() == 0 ? 2 : 3, cells);
    }

    private void applyDim() {
        int n = dim.getSelectedItemPosition() == 0 ? 2 : 3;
        for (int i = 0; i < 2; i++) {
            vec[i][2].setVisibility(n == 3
                    ? android.view.View.VISIBLE : android.view.View.GONE);
        }
    }

    private void guard(java.util.function.Supplier<String> f) {
        try {
            results.setText(f.get());
        } catch (CalcException | NumberFormatException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
    }

    private Vector3 a() {
        return build(0);
    }

    private Vector3 b() {
        return build(1);
    }

    private Vector3 build(int idx) {
        int n = dim.getSelectedItemPosition() == 0 ? 2 : 3;
        double[] c = new double[n];
        for (int j = 0; j < n; j++) {
            c[j] = value(vec[idx][j]);
        }
        return new Vector3(c);
    }

    private static String num(double d) {
        if (d == Math.rint(d) && Math.abs(d) < 1e15) {
            return Long.toString((long) Math.rint(d));
        }
        return Double.toString(d);
    }

    private static double value(EditText e) {
        String s = e.getText().toString().trim();
        if (s.isEmpty() || s.equals("-")) {
            throw new CalcException(CalcException.Kind.SYNTAX, "Syntax ERROR");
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
