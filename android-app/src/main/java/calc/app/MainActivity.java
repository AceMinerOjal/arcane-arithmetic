package calc.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;

import calc.app.keyboard.KeyFace;
import calc.app.keyboard.KeySpec;
import calc.app.keyboard.Keys;
import calc.app.view.Palette;
import calc.engine.Angles;
import calc.engine.CalcException;
import calc.engine.Engine;
import calc.engine.Environment;
import calc.engine.Formatter;
import calc.engine.Number;

/**
 * Main calculator activity (M2/M3). Mirror of the fx-991EX keypad: SHIFT and
 * ALPHA latch modifiers like the hardware keys, keys resolve through the same
 * table as the reference emulator, expressions are evaluated by :engine.
 */
public class MainActivity extends Activity implements View.OnClickListener {

    private Environment env;
    private AppSettings settings;

    private final StringBuilder expr = new StringBuilder();
    private int cursor;
    private boolean shift;
    private boolean alpha;
    private boolean showResult;
    private int storeState; // 0 none, 1 STO, 2 RCL
    private Number lastResult;

    private TextView exprLine;
    private TextView resultLine;
    private TextView hintLine;
    private TextView statusLine;
    private Button shiftBtn;
    private Button alphaBtn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new AppSettings(this);
        env = new Environment();
        settings.loadEnvironment(env);

        setContentView(R.layout.activity_main);
        exprLine = findViewById(R.id.expr_line);
        resultLine = findViewById(R.id.result_line);
        hintLine = findViewById(R.id.hint_line);
        statusLine = findViewById(R.id.status_line);
        exprLine.setTextColor(Palette.subtext1);
        resultLine.setTextColor(Palette.text);
        hintLine.setTextColor(Palette.peach);
        statusLine.setTextColor(Palette.subtext0);

        bindKeys(findViewById(R.id.keypad));
        refresh();
    }

    private void bindKeys(ViewGroup keypad) {
        for (int r = 0; r < keypad.getChildCount(); r++) {
            View child = keypad.getChildAt(r);
            if (child instanceof ViewGroup row) {
                for (int c = 0; c < row.getChildCount(); c++) {
                    View v = row.getChildAt(c);
                    if (v instanceof Button b) {
                        final String tag = (String) b.getTag();
                        KeySpec spec = tag == null ? null : Keys.get(tag);
                        if (spec != null) {
                            KeyFace.bind(b, spec);
                            b.setOnClickListener(this);
                            if ("SHIFT".equals(tag)) {
                                shiftBtn = b;
                            } else if ("ALPHA".equals(tag)) {
                                alphaBtn = b;
                            }
                        }
                    }
                }
            }
        }
    }

    @Override
    public void onClick(View v) {
        String tag = (String) v.getTag();
        if (tag == null) {
            return;
        }
        hintLine.setText("");
        if (onControl(tag)) {
            return;
        }
        handleModifiersAndTokens(tag);
    }

    /** Returns true if the key was consumed as a control key. */
    private boolean onControl(String tag) {
        switch (tag) {
            case "SHIFT":
                shift = !shift;
                if (shift) {
                    alpha = false;
                }
                refreshModifiers();
                return true;
            case "ALPHA":
                alpha = !alpha;
                if (alpha) {
                    shift = false;
                }
                refreshModifiers();
                return true;
            case "SETUP":
                shift = false;
                alpha = false;
                refreshModifiers();
                openSettings();
                return true;
            case "NAV_LEFT":
                if (showResult) {
                    startFresh(false);
                }
                cursor = Math.max(0, cursor - 1);
                refresh();
                return true;
            case "NAV_RIGHT":
                if (showResult) {
                    startFresh(false);
                }
                cursor = Math.min(expr.length(), cursor + 1);
                refresh();
                return true;
            case "DEL":
                if (showResult) {
                    startFresh(false);
                }
                backspace();
                return true;
            case "AC":
                shift = false;
                alpha = false;
                storeState = 0;
                expr.setLength(0);
                cursor = 0;
                showResult = false;
                lastResult = null;
                refresh();
                return true;
            case "EQ":
                if (shift) {
                    shift = false;
                    settings.setSdMode(Formatter.Mode.DECIMAL);
                    refreshResult();
                    return true;
                }
                evaluate();
                return true;
            case "SD":
                shift = false;
                settings.setSdMode(settings.sdMode() == Formatter.Mode.EXACT
                        ? Formatter.Mode.DECIMAL : Formatter.Mode.EXACT);
                refreshResult();
                return true;
            case "STO":
                storeState = shift ? 2 : 1;
                shift = false;
                alpha = false;
                refreshModifiers();
                hint("STO: press letter key");
                return true;
            case "MPLUS":
                if (alpha || storeState != 0) {
                    return false;
                }
                if (shift) {
                    memoryAdjust(-1);
                } else {
                    memoryAdjust(1);
                }
                shift = false;
                return true;
            default:
                return false;
        }
    }

    private void handleModifiersAndTokens(String tag) {
        String letter;
        if (storeState != 0 && (letter = Keys.letterFor(tag)) != null) {
            if (storeState == 1) {
                Number value = currentValue();
                if (value != null) {
                    env.set(letter, value);
                }
            } else {
                lastResult = env.get(letter);
                showResult = true;
                expr.setLength(0);
                cursor = 0;
            }
            storeState = 0;
            refreshModifiers();
            settings.persistEnvironment(env);
            refresh();
            return;
        }
        if (storeState != 0) {
            storeState = 0;
            refreshModifiers();
        }

        if (showResult && Keys.letterFor(tag) == null) {
            startFresh(isOperatorOrDigit(tag));
        }

        String token = Keys.tokenFor(tag, shift, alpha);
        if (token == null) {
            if (shift) {
                shift = false;
            }
            refreshModifiers();
            return;
        }
        if (shift) {
            shift = false;
        }
        refreshModifiers();
        insert(token);
    }

    private boolean isOperatorOrDigit(String tag) {
        String t = Keys.tokenFor(tag, false, false);
        return t != null && ("+".equals(t) || "-".equals(t) || "*".equals(t) || "/".equals(t)
                || "^".equals(t) || tag.chars().allMatch(Character::isDigit));
    }

    private void startFresh(boolean keepResultAsOperand) {
        if (keepResultAsOperand && lastResult != null) {
            expr.setLength(0);
            expr.append(format(lastResult));
        } else {
            expr.setLength(0);
        }
        cursor = expr.length();
        showResult = false;
    }

    private void insert(String token) {
        expr.insert(cursor, token);
        cursor += token.length();
        refresh();
    }

    private void backspace() {
        if (cursor > 0) {
            expr.delete(cursor - 1, cursor);
            cursor--;
            showResult = false;
            refresh();
        }
    }

    private void evaluate() {
        String s = expr.toString().trim();
        if (s.isEmpty()) {
            return;
        }
        try {
            Number n = Engine.calculate(s, env);
            lastResult = n;
            showResult = true;
            settings.persistEnvironment(env);
        } catch (CalcException e) {
            hint(e.getMessage() == null ? CalcException.defaultMessage(e.kind()) : e.getMessage());
        }
        refresh();
    }

    private void memoryAdjust(int sign) {
        Number v = currentValue();
        if (v == null) {
            hint("M∘ : no value");
            return;
        }
        Number m = env.get("M");
        Number updated = sign > 0 ? m.add(v) : m.sub(v);
        env.set("M", updated);
        settings.persistEnvironment(env);
        lastResult = v;
        showResult = true;
        expr.setLength(0);
        cursor = 0;
        refresh();
    }

    private Number currentValue() {
        String s = expr.toString().trim();
        if (s.isEmpty()) {
            return lastResult;
        }
        try {
            return Engine.evaluate(s, env);
        } catch (CalcException e) {
            return lastResult;
        }
    }

    private void refresh() {
        String text = expr.length() == 0 ? "▏" : caretText();
        exprLine.setText(text);
        preview();
        renderStatus();
    }

    private String caretText() {
        return expr.substring(0, cursor) + "▏" + expr.substring(cursor);
    }

    private void preview() {
        if (showResult && lastResult != null) {
            resultLine.setText("= " + format(lastResult));
            resultLine.setTextColor(Palette.text);
            return;
        }
        String s = expr.toString().trim();
        if (s.isEmpty()) {
            if (lastResult != null) {
                resultLine.setText("= " + format(lastResult));
            } else {
                resultLine.setText("");
            }
            return;
        }
        try {
            Number n = Engine.evaluate(s, env);
            resultLine.setText("= " + format(n));
            resultLine.setTextColor(Palette.subtext1);
        } catch (CalcException e) {
            if (lastResult != null && showResult) {
                resultLine.setText("= " + format(lastResult));
            } else {
                resultLine.setText("");
            }
            resultLine.setTextColor(Palette.subtext1);
        }
    }

    private void refreshResult() {
        if (lastResult != null) {
            resultLine.setText("= " + format(lastResult));
            resultLine.setTextColor(Palette.text);
        }
        renderStatus();
    }

    private String format(Number n) {
        return Formatter.format(n, settings.digits(), settings.sdMode());
    }

    private void renderStatus() {
        String unit = env.angleUnit().name();
        String sd = settings.sdMode() == Formatter.Mode.DECIMAL ? "S⇔D:dec" : "S⇔D:frac";
        String m = env.get("M") != null && env.get("M").toDecimal() != 0.0 ? "  M" : "";
        statusLine.setText(unit + "  digits " + settings.digits() + "  " + sd + m);
    }

    private void refreshModifiers() {
        ColorStateList latched = ColorStateList.valueOf(0x33CBA6F7);
        if (shiftBtn != null) {
            shiftBtn.setBackgroundTintList(shift ? latched : null);
        }
        if (alphaBtn != null) {
            alphaBtn.setBackgroundTintList(alpha ? latched : null);
        }
    }

    private void hint(String text) {
        hintLine.setText(text);
    }

    private void openSettings() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("SETUP");

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 24, 48, 24);

        RadioGroup units = new RadioGroup(this);
        units.setOrientation(RadioGroup.VERTICAL);
        for (Angles.Unit u : Angles.Unit.values()) {
            RadioButton rb = new RadioButton(this);
            rb.setText(u.name());
            rb.setTag(u);
            rb.setId(View.generateViewId());
            rb.setChecked(env.angleUnit() == u);
            units.addView(rb);
        }
        TextView digitLabel = new TextView(this);
        digitLabel.setText("Display digits: " + settings.digits());
        digitLabel.setPadding(0, 32, 0, 0);
        SeekBar digits = new SeekBar(this);
        digits.setMax(9);
        digits.setProgress(settings.digits());
        digits.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean f) {
                digitLabel.setText("Display digits: " + p);
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });

        CheckBox sd = new CheckBox(this);
        sd.setText("Default S⇔D: decimal (off = fraction)");
        sd.setChecked(settings.sdMode() == Formatter.Mode.DECIMAL);
        sd.setPadding(0, 24, 0, 0);

        box.addView(units);
        box.addView(digitLabel);
        box.addView(digits);
        box.addView(sd);
        b.setView(box);

        b.setPositiveButton("OK", (DialogInterface d, int which) -> {
            for (int i = 0; i < units.getChildCount(); i++) {
                RadioButton rb = (RadioButton) units.getChildAt(i);
                if (rb.isChecked()) {
                    env.setAngleUnit(Angles.Unit.valueOf(rb.getText().toString()));
                    settings.setAngleUnit(env.angleUnit());
                }
            }
            settings.setDigits(digits.getProgress());
            settings.setSdMode(sd.isChecked() ? Formatter.Mode.DECIMAL : Formatter.Mode.EXACT);
            settings.persistEnvironment(env);
            refresh();
        });
        b.setNegativeButton("Cancel", null);
        b.show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        settings.persistEnvironment(env);
    }
}