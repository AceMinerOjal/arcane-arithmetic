package calc.app.view;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import calc.app.R;

import java.util.List;

/**
 * GeoGebra-style on-screen mathematical keypad. Keys are grouped into tabs
 * (Basic, Functions, Greek, Advanced); tapping a key reports the text to insert
 * and how many characters to step the caret back, so templates such as
 * {@code sqrt()} drop the cursor inside the parentheses. It is fed into any
 * {@link android.widget.EditText} through the {@link Listener}.
 */
public class MathKeypad extends LinearLayout {

    /** Receives key presses: insert {@code token}, then move the caret back by {@code caretBack}. */
    public interface Listener {
        void onKey(String token, int caretBack);
    }

    private record Key(String label, String insert, int caretBack) {
        static Key of(String label, String insert) {
            return new Key(label, insert, 0);
        }

        /** A function template such as {@code sin()} with the caret left inside. */
        static Key fn(String label, String insert) {
            return new Key(label, insert, 1);
        }
    }

    private final Listener listener;
    private final LinearLayout grid;
    private int tab;

    private static final String[] TAB_NAMES = {"123", "f(x)", "\u03c0", "\u2211"};

    private static final List<List<Key>> TABS = List.of(
            // 123 — numbers, operators, brackets, relations
            List.of(
                    Key.of("7", "7"), Key.of("8", "8"), Key.of("9", "9"), Key.of("\u00f7", "/"),
                    Key.of("4", "4"), Key.of("5", "5"), Key.of("6", "6"), Key.of("\u00d7", "*"),
                    Key.of("1", "1"), Key.of("2", "2"), Key.of("3", "3"), Key.of("\u2212", "-"),
                    Key.of("0", "0"), Key.of(".", "."), Key.of("=", "="), Key.of("+", "+"),
                    Key.of("(", "("), Key.of(")", ")"), Key.of("^", "^"), Key.of("/", "/"),
                    Key.of("x", "x"), Key.of("y", "y"), Key.of("<", "<"), Key.of(">", ">"),
                    Key.of("\u2264", "\u2264"), Key.of("\u2265", "\u2265"), Key.of("\u2260", "\u2260"),
                    Key.of(",", ",")),
            // f(x) — functions
            List.of(
                    Key.fn("sin", "sin()"), Key.fn("cos", "cos()"), Key.fn("tan", "tan()"),
                    Key.fn("ln", "ln()"),
                    Key.fn("arcsin", "arcsin()"), Key.fn("arccos", "arccos()"),
                    Key.fn("arctan", "arctan()"), Key.fn("log", "log()"),
                    Key.fn("sqrt", "sqrt()"), Key.fn("abs", "abs()"), Key.fn("cbrt", "cbrt()"),
                    Key.fn("e^", "e^()"),
                    Key.of("x\u00b2", "^2"), Key.of("x\u00b3", "^3"), Key.of("x\u207f", "^"),
                    Key.fn("10^", "10^()")),
            // pi — Greek letters
            List.of(
                    Key.of("\u03b1", "\u03b1"), Key.of("\u03b2", "\u03b2"), Key.of("\u03b3", "\u03b3"),
                    Key.of("\u03b4", "\u03b4"),
                    Key.of("\u03b5", "\u03b5"), Key.of("\u03b8", "\u03b8"), Key.of("\u03bb", "\u03bb"),
                    Key.of("\u03bc", "\u03bc"),
                    Key.of("\u03c0", "\u03c0"), Key.of("\u03c1", "\u03c1"), Key.of("\u03c3", "\u03c3"),
                    Key.of("\u03c6", "\u03c6"),
                    Key.of("\u03c9", "\u03c9"), Key.of("\u0394", "\u0394"), Key.of("\u221e", "\u221e"),
                    Key.of("e", "e")),
            // sum — calculus and large operators (display symbols)
            List.of(
                    Key.of("\u2211", "\u2211"), Key.of("\u222b", "\u222b"), Key.of("d/dx", "d/dx"),
                    Key.of("\u2202", "\u2202"),
                    Key.of("\u221a", "sqrt()"), Key.of("\u221b", "cbrt()"), Key.of("|x|", "abs()"),
                    Key.of("!", "!"),
                    Key.of("\u2192", "\u2192"), Key.of("\u2260", "\u2260"), Key.of("\u2248", "\u2248"),
                    Key.of("\u00b0", "\u00b0")));

    public MathKeypad(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        setOrientation(VERTICAL);
        setBackgroundColor(Palette.mantle);

        LinearLayout tabs = new LinearLayout(context);
        tabs.setOrientation(HORIZONTAL);
        for (int i = 0; i < TAB_NAMES.length; i++) {
            Button b = tabButton(context, TAB_NAMES[i], i);
            tabs.addView(b, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        addView(tabs);

        grid = new LinearLayout(context);
        grid.setOrientation(VERTICAL);
        addView(grid);
        render();
    }

    private Button tabButton(Context c, String label, int index) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setMinWidth(0);
        b.setMinHeight(0);
        b.setBackgroundResource(R.drawable.bg_key);
        b.setTextColor(Palette.text);
        b.setOnClickListener(v -> {
            tab = index;
            render();
        });
        return b;
    }

    private void render() {
        grid.removeAllViews();
        List<Key> keys = TABS.get(tab);
        int perRow = 4;
        for (int i = 0; i < keys.size(); i += perRow) {
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(HORIZONTAL);
            int count = Math.min(perRow, keys.size() - i);
            for (int j = 0; j < count; j++) {
                row.addView(keyButton(getContext(), keys.get(i + j)));
            }
            // Pad a short row so its keys stay the same width as the others.
            for (int j = count; j < perRow; j++) {
                TextView spacer = new TextView(getContext());
                row.addView(spacer, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            grid.addView(row);
        }
    }

    private View keyButton(Context c, Key key) {
        Button b = new Button(c);
        b.setText(key.label());
        b.setAllCaps(false);
        b.setGravity(Gravity.CENTER);
        b.setMinWidth(0);
        b.setMinHeight(0);
        b.setTextColor(Palette.text);
        b.setBackgroundResource(R.drawable.bg_key);
        b.setContentDescription("Insert " + key.label());
        b.setOnClickListener(v -> listener.onKey(key.insert(), key.caretBack()));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        int m = (int) (3 * getResources().getDisplayMetrics().density);
        lp.setMargins(m, m, m, m);
        b.setLayoutParams(lp);
        return b;
    }
}
