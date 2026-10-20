package calc.app.ui;
import calc.app.R;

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
import calc.engine.Complex;
import calc.engine.Decimal;
import calc.engine.Engine;
import calc.engine.Environment;
import calc.engine.EquationSolver;
import calc.engine.Rational;

/**
 * EQUATION mode (guide 5.8): simultaneous linear systems (2/3/4 unknowns) by
 * exact Gauss-Jordan, polynomial roots (degree 2/3/4, real and complex),
 * quadratic inequalities, and a numeric Newton solver.
 */
public class EquationActivity extends BaseActivity {

    private final Environment env = new Environment();

    private Spinner unknowns;
    private LinearLayout coeffHost;
    private EditText[][] coeff;
    private int n = 2;

    private Spinner degree;
    private final EditText[] poly = new EditText[5];

    private final EditText[] ineq = new EditText[3];
    private Spinner relation;

    private EditText funcExpr;
    private EditText guess;

    private TextView results;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Palette.base);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(16));
        scroll.addView(content);

        TextView title = new TextView(this);
        title.setText(R.string.title_equation);
        title.setTextColor(Palette.mauve);
        title.setTextSize(18);
        title.setPadding(0, 0, 0, dp(12));
        content.addView(title);

        unknowns = new Spinner(this);
        ArrayAdapter<String> ua = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item,
                new String[] {"2 unknowns", "3 unknowns", "4 unknowns"});
        ua.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        unknowns.setAdapter(ua);
        keepSpinner(unknowns);
        unknowns.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                rebuildCoeff(pos + 2);
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        content.addView(label("Simultaneous linear (a x b = c)"));
        content.addView(unknowns);
        coeffHost = new LinearLayout(this);
        coeffHost.setOrientation(LinearLayout.VERTICAL);
        content.addView(coeffHost);
        content.addView(fullButton("Solve system", v -> solveSystem()));

        degree = new Spinner(this);
        ArrayAdapter<String> pa = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item,
                new String[] {"Degree 2", "Degree 3", "Degree 4"});
        pa.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        degree.setAdapter(pa);
        keepSpinner(degree);
        degree.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                relabelPoly(pos + 2);
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        content.addView(label("Polynomial (a0 + a1 x + ... = 0)"));
        content.addView(degree);
        for (int i = 0; i < 5; i++) {
            poly[i] = input("a" + i);
            content.addView(poly[i]);
        }
        content.addView(fullButton("Solve polynomial", v -> solvePolynomial()));

        content.addView(label("Quadratic inequality (a x² + b x + c rel 0)"));
        for (int i = 0; i < 3; i++) {
            ineq[i] = input("abc".substring(i, i + 1));
            content.addView(ineq[i]);
        }
        relation = new Spinner(this);
        ArrayAdapter<String> ra = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item,
                new String[] {"<", "\u2264", ">", "\u2265"});
        ra.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        relation.setAdapter(ra);
        keepSpinner(relation);
        content.addView(relation);
        content.addView(fullButton("Solve inequality", v -> solveInequality()));

        content.addView(label("Numeric solver (f(x) = 0)"));
        funcExpr = input("e.g. x^3-x-2");
        guess = input("initial guess x");
        content.addView(funcExpr);
        content.addView(guess);
        content.addView(fullButton("Solve f(x)=0", v -> solveNumeric()));

        results = new TextView(this);
        results.setTextColor(Palette.text);
        results.setTypeface(Typeface.MONOSPACE);
        results.setTextSize(16);
        results.setPadding(0, dp(12), 0, 0);
        content.addView(results);

        setContentView(scroll);
        int dim = savedInstanceState != null ? savedInstanceState.getInt("eq_dim", 2) : 2;
        rebuildCoeff(dim);
        relabelPoly(2);
        restoreInputs(savedInstanceState);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("eq_dim", n);
    }

    private void rebuildCoeff(int dim) {
        if (dim == n && coeff != null) {
            return;
        }
        if (coeff != null) {
            for (EditText[] row : coeff) {
                for (EditText e : row) {
                    forget(e);
                }
            }
        }
        n = dim;
        coeff = new EditText[n][n + 1];
        coeffHost.removeAllViews();
        for (int i = 0; i < n; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j <= n; j++) {
                EditText e = input(j == n ? "=" : "x" + (j + 1));
                e.setLayoutParams(new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                coeff[i][j] = e;
                row.addView(e);
            }
            coeffHost.addView(row);
        }
    }

    private void relabelPoly(int deg) {
        for (int i = 0; i < 5; i++) {
            poly[i].setVisibility(i <= deg ? View.VISIBLE : View.GONE);
        }
    }

    private void solveSystem() {
        try {
            Rational[][] a = new Rational[n][n];
            Rational[] b = new Rational[n];
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    a[i][j] = Rational.of(value(coeff[i][j]));
                }
                b[i] = Rational.of(value(coeff[i][n]));
            }
            Rational[] x = EquationSolver.solveLinear(a, b);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < n; i++) {
                sb.append("x").append(i + 1).append(" = ").append(x[i].toDisplayString()).append('\n');
            }
            results.setText(sb.toString().trim());
        } catch (CalcException | NumberFormatException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
    }

    private void solvePolynomial() {
        try {
            int deg = degree.getSelectedItemPosition() + 2;
            double[] c = new double[deg + 1];
            for (int i = 0; i <= deg; i++) {
                c[i] = value(poly[i]);
            }
            Complex[] roots = EquationSolver.polynomialRoots(c);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < roots.length; i++) {
                sb.append("x").append(i + 1).append(" = ").append(roots[i].toDisplayString()).append('\n');
            }
            if (deg == 2) {
                double[] v = EquationSolver.vertex(c[2], c[1], c[0]);
                sb.append("vertex (").append(fmt(v[0])).append(", ").append(fmt(v[1])).append(')');
            }
            results.setText(sb.toString().trim());
        } catch (CalcException | NumberFormatException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
    }

    private void solveInequality() {
        try {
            EquationSolver.Relation rel = switch (relation.getSelectedItemPosition()) {
                case 0 -> EquationSolver.Relation.LT;
                case 1 -> EquationSolver.Relation.LE;
                case 2 -> EquationSolver.Relation.GT;
                default -> EquationSolver.Relation.GE;
            };
            String s = EquationSolver.solveQuadraticInequality(
                    value(ineq[0]), value(ineq[1]), value(ineq[2]), rel);
            results.setText(getString(R.string.eq_solution, s));
        } catch (CalcException | NumberFormatException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
    }

    private void solveNumeric() {
        try {
            String expr = funcExpr.getText().toString().trim();
            double g = guess.getText().toString().trim().isEmpty() ? 1.0 : value(guess);
            double root = EquationSolver.numericSolve(x -> {
                env.set("X", new Decimal(x));
                try {
                    return Engine.evaluate(expr, env).toDecimal();
                } catch (CalcException e) {
                    return Double.NaN;
                }
            }, g);
            results.setText(getString(R.string.eq_root, fmt(root)));
        } catch (CalcException | NumberFormatException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
    }

    private static double value(EditText e) {
        String s = e.getText().toString().trim();
        if (s.isEmpty() || s.equals("-") || s.equals(".")) {
            return 0.0;
        }
        return Double.parseDouble(s);
    }

    private static String fmt(double v) {
        if (v == Math.rint(v) && Math.abs(v) < 1e15) {
            return Long.toString((long) Math.rint(v));
        }
        return Double.toString(v);
    }

    private TextView label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Palette.subtext1);
        t.setPadding(0, dp(10), 0, dp(2));
        return t;
    }

    private EditText input(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(Palette.subtext0);
        e.setTextColor(Palette.text);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        return keep(e);
    }

    private Button fullButton(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Palette.text);
        b.setOnClickListener(l);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
