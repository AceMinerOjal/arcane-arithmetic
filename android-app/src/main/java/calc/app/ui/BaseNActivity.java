package calc.app.ui;
import calc.app.R;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import calc.app.view.Palette;
import calc.engine.BaseN;
import calc.engine.CalcException;

/**
 * BASE-N mode (guide 5.4): DEC/HEX/BIN/OCT in and out, And/Or/Xor/Xnor/Not/Neg
 * and logical shifts within a 16/32/64-bit word.
 */
public class BaseNActivity extends BaseActivity {

    private static final String[] BASES = {"DEC", "HEX", "BIN", "OCT"};
    private static final String[] WORDS = {"16-bit", "32-bit", "64-bit"};
    private static final int[] WORD_BITS = {16, 32, 64};

    private Spinner base;
    private Spinner word;
    private EditText fieldA;
    private EditText fieldB;
    private TextView results;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Palette.base);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView title = new TextView(this);
        title.setText(R.string.title_base_n);
        title.setTextColor(Palette.mauve);
        title.setTextSize(18);
        title.setPadding(0, 0, 0, dp(12));
        root.addView(title);

        base = spinner(BASES);
        word = spinner(WORDS);
        root.addView(label("Input base"));
        root.addView(base);
        root.addView(label("Word size"));
        root.addView(word);

        fieldA = input("value A");
        fieldB = input("operand B");
        root.addView(label("A"));
        root.addView(fieldA);
        root.addView(label("B"));
        root.addView(fieldB);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.addView(button("A", v -> show(parseA())));
        row1.addView(button("And", v -> binary((a, b) -> a.and(b))));
        row1.addView(button("Or", v -> binary((a, b) -> a.or(b))));
        row1.addView(button("Xor", v -> binary((a, b) -> a.xor(b))));
        root.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.addView(button("Xnor", v -> binary((a, b) -> a.xnor(b))));
        row2.addView(button("Not A", v -> show(parseA().not())));
        row2.addView(button("Neg A", v -> show(parseA().neg())));
        row2.addView(button("A<<B", v -> shift(true)));
        row2.addView(button("A>>B", v -> shift(false)));
        root.addView(row2);

        results = new TextView(this);
        results.setTextColor(Palette.text);
        results.setTextSize(16);
        results.setTypeface(Typeface.MONOSPACE);
        results.setPadding(0, dp(12), 0, 0);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(results);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        restoreInputs(savedInstanceState);
    }

    private interface BinOp {
        BaseN apply(BaseN a, BaseN b);
    }

    private int bits() {
        return WORD_BITS[word.getSelectedItemPosition()];
    }

    private BaseN.Base selectedBase() {
        return BaseN.Base.valueOf(BASES[base.getSelectedItemPosition()]);
    }

    private BaseN parseA() {
        return BaseN.parse(fieldA.getText().toString(), selectedBase(), bits());
    }

    private void binary(BinOp op) {
        try {
            show(op.apply(parseA(), BaseN.parse(fieldB.getText().toString(), selectedBase(), bits())));
        } catch (CalcException | NumberFormatException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
    }

    private void shift(boolean left) {
        try {
            int n = (int) parseB().signedValue();
            show(left ? parseA().logicalShl(n) : parseA().logicalShr(n));
        } catch (CalcException | NumberFormatException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
    }

    private BaseN parseB() {
        return BaseN.parse(fieldB.getText().toString(), selectedBase(), bits());
    }

    private void show(BaseN value) {
        try {
            results.setText(value.allBases());
        } catch (CalcException e) {
            results.setText(getString(R.string.error_message, e.getMessage()));
        }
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

    private Spinner spinner(String[] values) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, values);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        return keepSpinner(s);
    }

    private Button button(String text, View.OnClickListener l) {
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
