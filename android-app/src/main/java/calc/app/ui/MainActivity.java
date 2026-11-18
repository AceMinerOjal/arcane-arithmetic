package calc.app.ui;
import calc.app.R;
import calc.app.data.HistoryStore;
import calc.app.data.AppSettings;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.HapticFeedbackConstants;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import calc.app.keyboard.KeyFace;
import calc.app.keyboard.KeySpec;
import calc.app.keyboard.KeypadFamily;
import calc.app.keyboard.Keys;
import calc.app.view.MathText;
import calc.app.view.MathView;
import calc.app.view.Palette;
import calc.math.CaretTree;
import calc.math.FieldPos;
import calc.engine.Angles;
import calc.engine.CalcException;
import calc.engine.Constants;
import calc.engine.Engine;
import calc.engine.Environment;
import calc.engine.Formatter;
import calc.engine.Number;
import calc.engine.Units;
import calc.engine.display.DisplayBuilder;
import calc.engine.display.DisplayNode;
import calc.engine.steps.Step;
import calc.engine.steps.StepRecorder;
import calc.engine.steps.StepSolver;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Main calculator activity (M2/M3). Mirror of the fx-991EX keypad: SHIFT and
 * ALPHA latch modifiers like the hardware keys, keys resolve through the same
 * table as the reference emulator, expressions are evaluated by :engine.
 */
public class MainActivity extends BaseActivity implements View.OnClickListener {

    private Environment env;
    private AppSettings settings;
    private HistoryStore history;
    private KeypadFamily family = KeypadFamily.EX;

    private final StringBuilder expr = new StringBuilder();
    /** Structural caret position; {@link #cursorIndex()} projects it to the source. */
    private FieldPos cursor = FieldPos.root(0);
    /** Source index restored from a saved instance, re-anchored by {@link #refreshAt}. */
    private int restoredCursor;
    /** Set when an edit replaced the whole expression, so the caret goes to its end. */
    private boolean pendingEnd;
    private boolean shift;
    private boolean alpha;
    private boolean hyp;
    private boolean showResult;
    private int storeState; // 0 none, 1 STO, 2 RCL
    private Number lastResult;
    private int replayIndex = -1; // -1 = editing fresh; else index into history
    private String replayStash = "";

    private LinearLayout keypad;
    private MathView exprLine;
    private MathText resultLine;
    private TextView hintLine;
    private TextView statusLine;
    private Button shiftBtn;
    private Button alphaBtn;
    private Button hypBtn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new AppSettings(this);
        env = new Environment();
        settings.loadEnvironment(env);
        env.setDigits(settings.digits());
        history = new HistoryStore(this);
        family = settings.keypadFamily();

        setContentView(R.layout.activity_main);
        exprLine = findViewById(R.id.expr_line);
        resultLine = findViewById(R.id.result_line);
        hintLine = findViewById(R.id.hint_line);
        statusLine = findViewById(R.id.status_line);
        exprLine.setTextColor(Palette.subtext1);
        exprLine.setTextSizeSp(20f);
        exprLine.setOnLongClickListener(v -> {
            String s2 = expr.toString();
            if (!s2.isEmpty()) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("expression", s2));
                hintLine.setText("Copied");
            }
            return true;
        });
        exprLine.setOnCaretMoved(pos -> {
            cursor = pos;
            showResult = false;
            refresh();
        });
        resultLine.setTextColor(Palette.text);
        resultLine.setTextSizeSp(44f);
        hintLine.setTextColor(Palette.peach);
        // Errors and hints are written here only; announce them to TalkBack.
        hintLine.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        statusLine.setTextColor(Palette.subtext0);

        keypad = findViewById(R.id.keypad);
        buildKeypad();
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // A specialist screen (VARIABLES, SETUP in another activity) may have
        // edited slots while this activity was paused; reload so the stale
        // in-memory Environment we would otherwise persist on the next pause
        // cannot silently revert their changes.
        settings.loadEnvironment(env);
        env.setDigits(settings.digits());
        refresh();
    }

    /** Builds (or rebuilds) the keypad from the active family definition. */
    private void buildKeypad() {
        keypad.removeAllViews();
        shiftBtn = null;
        alphaBtn = null;
        hypBtn = null;
        for (List<KeypadFamily.Entry> row : family.rows()) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            float weight = KeypadFamily.isNavRow(row) ? 0.85f
                    : KeypadFamily.isNumericRow(row) ? 1.1f : 1f;
            keypad.addView(line, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, weight));
            float weightSum = 0f;
            for (KeypadFamily.Entry e : row) {
                weightSum += e.weight();
            }
            line.setWeightSum(weightSum);
            for (KeypadFamily.Entry e : row) {
                KeySpec spec = Keys.get(e.id());
                if (spec == null) {
                    continue;
                }
                Button b = new Button(this);
                b.setGravity(android.view.Gravity.CENTER);
                b.setMinWidth(0);
                b.setMinHeight(0);
                b.setTag(e.id());
                KeyFace.bind(b, spec, family);
                b.setOnClickListener(this);
                b.setBackgroundResource(keyBackground(spec));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, e.weight());
                int m = (int) (4 * getResources().getDisplayMetrics().density);
                lp.setMargins(m, m, m, m);
                line.addView(b, lp);
                if ("SHIFT".equals(e.id())) {
                    shiftBtn = b;
                } else if ("ALPHA".equals(e.id())) {
                    alphaBtn = b;
                } else if ("HYP".equals(e.id())) {
                    hypBtn = b;
                } else if ("EQ".equals(e.id())) {
                    b.setOnLongClickListener(v -> {
                        openGraph();
                        return true;
                    });
                }
            }
        }
        refreshModifiers();
    }

    private int keyBackground(KeySpec spec) {
        return switch (spec.role()) {
            case EQ -> R.drawable.bg_key_eq;
            case MOD -> R.drawable.bg_key_round;
            default -> R.drawable.bg_key;
        };
    }

    @Override
    public void onClick(View v) {
        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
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
            case "HYP":
                hyp = !hyp;
                shift = false;
                alpha = false;
                refreshModifiers();
                return true;
            case "STEPS":
                shift = false;
                refreshModifiers();
                openSteps();
                return true;
            case "7":
                if (shift) {
                    shift = false;
                    refreshModifiers();
                    openConstants();
                    return true;
                }
                return false;
            case "8":
                if (shift) {
                    shift = false;
                    refreshModifiers();
                    openUnits();
                    return true;
                }
                return false;
            case "SETUP":
                shift = false;
                alpha = false;
                refreshModifiers();
                openSettings();
                return true;
            case "MODE":
                shift = false;
                alpha = false;
                refreshModifiers();
                openModePicker();
                return true;
            case "NAV_LEFT": {
                if (showResult) {
                    startFresh(false);
                }
                FieldPos t = exprLine.cursorLeft(cursor);
                cursor = t != null ? t
                        : cursorAt(Math.max(0, cursorIndex() - 1));
                refresh();
                return true;
            }
            case "NAV_RIGHT": {
                if (showResult) {
                    startFresh(false);
                }
                FieldPos t = exprLine.cursorRight(cursor);
                cursor = t != null ? t
                        : cursorAt(Math.min(expr.length(), cursorIndex() + 1));
                refresh();
                return true;
            }
            case "NAV_UP": {
                if (showResult) {
                    startFresh(false);
                }
                FieldPos t = exprLine.cursorUp(cursor);
                if (t == null) {
                    replay(true);
                } else {
                    cursor = t;
                    refresh();
                }
                return true;
            }
            case "NAV_DOWN": {
                if (showResult) {
                    startFresh(false);
                }
                FieldPos t = exprLine.cursorDown(cursor);
                if (t == null) {
                    replay(false);
                } else {
                    cursor = t;
                    refresh();
                }
                return true;
            }
            case "NAV_HOME":
                if (showResult) {
                    startFresh(false);
                }
                cursor = exprLine.cursorHome();
                refresh();
                return true;
            case "NAV_END":
                if (showResult) {
                    startFresh(false);
                }
                cursor = exprLine.cursorEnd();
                refresh();
                return true;
            case "HIST":
                shift = false;
                alpha = false;
                refreshModifiers();
                openHistory();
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
                cursor = FieldPos.root(0);
                showResult = false;
                lastResult = null;
                replayIndex = -1;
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
                cursor = FieldPos.root(0);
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

        String token = hypToken(tag);
        if (token == null) {
            token = Keys.tokenFor(tag, shift, alpha);
        }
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

    private String hypToken(String tag) {
        if (!hyp || alpha) {
            return null;
        }
        String base = switch (tag) {
            case "SIN" -> "sinh";
            case "COS" -> "cosh";
            case "TAN" -> "tanh";
            default -> null;
        };
        if (base == null) {
            return null;
        }
        return shift ? "a" + base + "(" : base + "(";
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
        pendingEnd = true;
        showResult = false;
    }

    private void insert(String token) {
        replayIndex = -1;
        int at = cursorIndex();
        if (")".equals(token) && at < expr.length() && expr.charAt(at) == ')') {
            refreshAt(at + 1);
            return;
        }
        if (autoCloses(token)) {
            expr.insert(at, token + ")");
            refreshAt(at + token.length());
        } else {
            expr.insert(at, token);
            refreshAt(at + token.length());
        }
    }

    /** Named functions/templates (but not a bare bracket) get an auto closing paren. */
    private static boolean autoCloses(String token) {
        return token.length() > 1 && token.endsWith("(");
    }

    private void backspace() {
        int at = cursorIndex();
        if (at <= 0) {
            return;
        }
        replayIndex = -1;
        // A function name is one element: delete the whole token in one press,
        // matching the way the caret crosses it (e.g. sin( goes in one DEL).
        int[] range = exprLine.deleteRange(cursor);
        int anchor;
        if (range != null && range[0] >= 0 && range[1] <= expr.length() && range[1] > range[0]) {
            expr.delete(range[0], range[1]);
            anchor = range[0];
        } else if (expr.charAt(at - 1) == '(' && at < expr.length()
                && expr.charAt(at) == ')') {
            expr.delete(at - 1, at + 1);
            anchor = at - 1;
        } else {
            expr.delete(at - 1, at);
            anchor = at - 1;
        }
        showResult = false;
        refreshAt(anchor);
    }

    /** Up/down replay over the history list (guide 6.4). Older = up. */
    private void replay(boolean older) {
        List<HistoryStore.Entry> es = history.entries();
        if (es.isEmpty()) {
            hint("No history yet");
            return;
        }
        if (replayIndex < 0) {
            if (!older) {
                return;
            }
            replayStash = expr.toString();
            replayIndex = 0;
        } else {
            replayIndex += older ? 1 : -1;
            if (replayIndex < 0) {
                replayIndex = -1;
                expr.setLength(0);
                expr.append(replayStash);
                pendingEnd = true;
                showResult = false;
                lastResult = null;
                refresh();
                return;
            }
            if (replayIndex >= es.size()) {
                replayIndex = es.size() - 1;
            }
        }
        expr.setLength(0);
        expr.append(es.get(replayIndex).expr());
        pendingEnd = true;
        showResult = false;
        lastResult = null;
        refresh();
    }

    private void openHistory() {
        List<HistoryStore.Entry> es = history.entries();
        if (es.isEmpty()) {
            hint("No history yet");
            return;
        }
        String[] labels = new String[es.size()];
        for (int i = 0; i < es.size(); i++) {
            HistoryStore.Entry e = es.get(i);
            labels[i] = e.expr() + (e.result().isEmpty() ? "" : "  =  " + e.result());
        }
        show(new AlertDialog.Builder(this)
                .setTitle(R.string.history_title)
                .setItems(labels, (DialogInterface d, int which) -> {
                    expr.setLength(0);
                    expr.append(es.get(which).expr());
                    pendingEnd = true;
                    showResult = false;
                    replayIndex = -1;
                    refresh();
                })
                .setNeutralButton(R.string.action_clear, (DialogInterface d, int which) -> {
                    history.clear();
                    hint(getString(R.string.hint_history_cleared));
                })
                .setNegativeButton(R.string.action_close, null));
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
            replayIndex = -1;
            history.add(s, format(n));
            settings.persistEnvironment(env);
        } catch (CalcException e) {
            hint(e.getMessage() == null ? CalcException.defaultMessage(e.kind()) : e.getMessage());
        } catch (RuntimeException e) {
            hint(CalcException.defaultMessage(CalcException.Kind.MATH));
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
        cursor = FieldPos.root(0);
        refresh();
    }

    private Number currentValue() {
        String s = expr.toString().trim();
        if (s.isEmpty()) {
            return lastResult;
        }
        try {
            return Engine.evaluate(s, env);
        } catch (RuntimeException e) {
            return lastResult;
        }
    }

    private void refresh() {
        if (pendingEnd) {
            pendingEnd = false;
            refreshAt(expr.length());
            return;
        }
        String s = expr.toString();
        DisplayNode tree = DisplayBuilder.build(s);
        exprLine.setContentDescription(s.isEmpty() ? "Expression, empty" : "Expression " + s);
        exprLine.setContent(tree, cursor, s.length());
        preview();
        renderStatus();
    }

    /**
     * Rebuilds the line and re-anchors the structural cursor at {@code index} in
     * the <em>new</em> source string. Edits change the tree, so the caret must be
     * resolved against the fresh tree rather than carried over — the same
     * re-anchoring GeoGebra does when it edits its formula tree.
     */
    private void refreshAt(int index) {
        String s = expr.toString();
        DisplayNode tree = DisplayBuilder.build(s);
        cursor = exprLine.cursorAtOn(tree, Math.max(0, Math.min(s.length(), index)), s.length());
        exprLine.setContentDescription(s.isEmpty() ? "Expression, empty" : "Expression " + s);
        exprLine.setContent(tree, cursor, s.length());
        preview();
        renderStatus();
    }

    /** The source index the structural cursor currently projects to. */
    private int cursorIndex() {
        return exprLine.cursorIndex(cursor);
    }

    /** The structural cursor at (or nearest to) a source index in the current tree. */
    private FieldPos cursorAt(int index) {
        return exprLine.cursorAt(index);
    }

    private void preview() {
        if (showResult && lastResult != null) {
            showResultLine(format(lastResult), Palette.text);
            return;
        }
        String s = expr.toString().trim();
        if (s.isEmpty()) {
            if (lastResult != null) {
                showResultLine(format(lastResult), Palette.text);
            } else {
                resultLine.setMath("");
            }
            return;
        }
        try {
            Number n = Engine.evaluate(s, env);
            showResultLine(format(n), Palette.subtext1);
        } catch (RuntimeException e) {
            if (lastResult != null && showResult) {
                showResultLine(format(lastResult), Palette.subtext1);
            } else {
                resultLine.setMath("");
            }
        }
    }

    private void showResultLine(String value, int color) {
        // Typeset through the central math engine; keep the ×10^ form so the
        // power renders as a real superscript instead of a literal "E".
        resultLine.setTextColor(color);
        resultLine.setContentDescription("Result " + value);
        resultLine.setMath("= " + value);
    }

    private void refreshResult() {
        if (lastResult != null) {
            showResultLine(format(lastResult), Palette.text);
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
        String h = hyp ? "  HYP" : "";
        statusLine.setText(getString(R.string.status_line, unit, settings.digits(), sd, m, h));
    }

    private void refreshModifiers() {
        ColorStateList latched = ColorStateList.valueOf(0x33CBA6F7);
        if (shiftBtn != null) {
            shiftBtn.setBackgroundTintList(shift ? latched : null);
            shiftBtn.setSelected(shift);
        }
        if (alphaBtn != null) {
            alphaBtn.setBackgroundTintList(alpha ? latched : null);
            alphaBtn.setSelected(alpha);
        }
        if (hypBtn != null) {
            hypBtn.setBackgroundTintList(hyp ? latched : null);
            hypBtn.setSelected(hyp);
        }
    }

    private void hint(String text) {
        hintLine.setText(text);
    }

    private void openModePicker() {
        String[] modes = {
                "COMPUTE (current)",
                "COMPLEX",
                "BASE-N",
                "MATRIX",
                "VECTOR",
                "EQUATION",
                "RATIO",
                "STAT",
                "TABLE",
                "DISTRIBUTION",
                "GRAPH",
                "VARIABLES"
        };
        show(new AlertDialog.Builder(this)
                .setTitle(R.string.mode_title)
                .setItems(modes, (DialogInterface d, int which) -> {
                    switch (which) {
                        case 1 -> startActivity(new Intent(this, ComplexActivity.class));
                        case 2 -> startActivity(new Intent(this, BaseNActivity.class));
                        case 3 -> startActivity(new Intent(this, MatrixActivity.class));
                        case 4 -> startActivity(new Intent(this, VectorActivity.class));
                        case 5 -> startActivity(new Intent(this, EquationActivity.class));
                        case 6 -> startActivity(new Intent(this, RatioActivity.class));
                        case 7 -> startActivity(new Intent(this, StatActivity.class));
                        case 8 -> startActivity(new Intent(this, TableActivity.class));
                        case 9 -> startActivity(new Intent(this, DistributionActivity.class));
                        case 10 -> openGraph();
                        case 11 -> startActivity(new Intent(this, VariablesActivity.class));
                        default -> { }
                    }
                }));
    }

    private void openGraph() {
        Intent i = new Intent(this, GraphActivity.class);
        String s = expr.toString().trim();
        if (!s.isEmpty()) {
            i.putExtra("expr", s);
        }
        startActivity(i);
    }

    private void openSettings() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(R.string.setup_title);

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
        digitLabel.setText(getString(R.string.display_digits, settings.digits()));
        digitLabel.setPadding(0, 32, 0, 0);
        SeekBar digits = new SeekBar(this);
        digits.setMax(9);
        digits.setProgress(settings.digits());
        digits.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean f) {
                digitLabel.setText(getString(R.string.display_digits, p));
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });

        CheckBox sd = new CheckBox(this);
        sd.setText(R.string.sd_default);
        sd.setChecked(settings.sdMode() == Formatter.Mode.DECIMAL);
        sd.setPadding(0, 24, 0, 0);

        TextView familyLabel = new TextView(this);
        familyLabel.setText(R.string.keypad_family);
        familyLabel.setPadding(0, 32, 0, 4);
        List<String> familyNames = new ArrayList<>();
        for (KeypadFamily f : KeypadFamily.values()) {
            familyNames.add(f.label());
        }
        Spinner familySpinner = spinner(familyNames);
        familySpinner.setSelection(family.ordinal());

        box.addView(units);
        box.addView(digitLabel);
        box.addView(digits);
        box.addView(sd);
        box.addView(familyLabel);
        box.addView(familySpinner);
        b.setView(box);

        b.setPositiveButton(R.string.action_ok, (DialogInterface d, int which) -> {
            for (int i = 0; i < units.getChildCount(); i++) {
                RadioButton rb = (RadioButton) units.getChildAt(i);
                if (rb.isChecked()) {
                    env.setAngleUnit(Angles.Unit.valueOf(rb.getText().toString()));
                    settings.setAngleUnit(env.angleUnit());
                }
            }
            settings.setDigits(digits.getProgress());
            settings.setSdMode(sd.isChecked() ? Formatter.Mode.DECIMAL : Formatter.Mode.EXACT);
            KeypadFamily chosen = KeypadFamily.values()[familySpinner.getSelectedItemPosition()];
            if (chosen != family) {
                family = chosen;
                settings.setKeypadFamily(chosen);
                buildKeypad();
            }
            settings.persistEnvironment(env);
            env.setDigits(settings.digits());
            refresh();
        });
        b.setNegativeButton(R.string.action_cancel, null);
        show(b);
    }

    private void openConstants() {
        List<Constants.Entry> all = Constants.all();
        String[] labels = new String[all.size()];
        for (int i = 0; i < all.size(); i++) {
            Constants.Entry e = all.get(i);
            labels[i] = e.symbol() + "   " + valueString(e.value()) + " " + e.unit();
        }
        show(new AlertDialog.Builder(this)
                .setTitle(R.string.constants_title)
                .setItems(labels, (DialogInterface d, int which) -> insert(valueString(all.get(which).value()))));
    }

    private void openUnits() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 24, 48, 24);

        Spinner category = spinner(Units.categories());
        Spinner from = spinner(Units.units(Units.categories().get(0)));
        Spinner to = spinner(Units.units(Units.categories().get(0)));
        category.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                String c = (String) category.getSelectedItem();
                from.setAdapter(spinnerAdapter(Units.units(c)));
                to.setAdapter(spinnerAdapter(Units.units(c)));
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        EditText value = editField("1");

        box.addView(label(getString(R.string.unit_category)));
        box.addView(category);
        box.addView(label(getString(R.string.unit_from)));
        box.addView(from);
        box.addView(label(getString(R.string.unit_to)));
        box.addView(to);
        box.addView(label(getString(R.string.unit_value)));
        box.addView(value);

        show(new AlertDialog.Builder(this)
                .setTitle(R.string.unit_conversion_title)
                .setView(box)
                .setPositiveButton(R.string.action_convert, (DialogInterface d, int which) -> {
                    double v = parseDouble(value.getText().toString(), 0.0);
                    double result = Units.convert((String) category.getSelectedItem(),
                            (String) from.getSelectedItem(), (String) to.getSelectedItem(), v);
                    insert(valueString(result));
                })
                .setNegativeButton(R.string.action_cancel, null));
    }

    private void openSteps() {
        String[] classes = {
                "Quadratic  ax²+bx+c=0", "Linear  ax+b=0", "GCD(a,b)",
                "nCr(n,r)", "nPr(n,r)", "Prime factors(n)", "Percent  p% of x"
        };
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 24, 48, 24);

        Spinner kind = spinner(Arrays.asList(classes));
        EditText f1 = editField("1");
        EditText f2 = editField("0");
        EditText f3 = editField("0");
        EditText[] fields = {f1, f2, f3};
        String[] names = {"a (or p / n)", "b (or x / r)", "c"};
        box.addView(label(getString(R.string.steps_category)));
        box.addView(kind);
        for (int i = 0; i < 3; i++) {
            box.addView(label(names[i]));
            box.addView(fields[i]);
        }

        show(new AlertDialog.Builder(this)
                .setTitle(R.string.steps_title)
                .setView(box)
                .setPositiveButton(R.string.action_solve, (DialogInterface d, int which) -> {
                    int k = kind.getSelectedItemPosition();
                    try {
                        StepRecorder.Solution sol = switch (k) {
                            case 0 -> StepSolver.quadratic(longOf(f1), longOf(f2), longOf(f3));
                            case 1 -> StepSolver.linear(longOf(f1), longOf(f2));
                            case 2 -> StepSolver.gcd(longOf(f1), longOf(f2));
                            case 3 -> StepSolver.nCr(longOf(f1), longOf(f2));
                            case 4 -> StepSolver.nPr(longOf(f1), longOf(f2));
                            case 5 -> StepSolver.primeFactors(longOf(f1));
                            default -> StepSolver.percent(parseDouble(f1.getText().toString(), 0),
                                    parseDouble(f2.getText().toString(), 0));
                        };
                        showSolution(sol);
                    } catch (RuntimeException e) {
                        hint(getString(R.string.hint_cannot_solve, e.getMessage()));
                    }
                })
                .setNegativeButton(R.string.action_cancel, null));
    }

    private void showSolution(StepRecorder.Solution sol) {
        StringBuilder sb = new StringBuilder();
        sb.append(getString(R.string.steps_answer,
                sol.answer() == null ? getString(R.string.steps_none_complex) : format(sol.answer())));
        sb.append("\n\n");
        for (Step s : sol.steps()) {
            sb.append(s.index()).append(". ").append(s.title()).append("\n    ")
                    .append(s.expression()).append("\n\n");
        }
        TextView tv = new TextView(this);
        tv.setText(sb.toString());
        tv.setTextColor(Palette.text);
        tv.setTypeface(android.graphics.Typeface.MONOSPACE);
        tv.setPadding(48, 32, 48, 32);
        if (sol.answer() != null) {
            lastResult = sol.answer();
            showResult = true;
            expr.setLength(0);
            cursor = FieldPos.root(0);
            refresh();
        }
        ScrollView sc = new ScrollView(this);
        sc.addView(tv);
        show(new AlertDialog.Builder(this)
                .setTitle(R.string.solution_title)
                .setView(sc)
                .setPositiveButton(R.string.action_ok, null));
    }

    private Spinner spinner(List<String> items) {
        Spinner s = new Spinner(this);
        s.setAdapter(spinnerAdapter(items));
        return s;
    }

    private ArrayAdapter<String> spinnerAdapter(List<String> items) {
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return a;
    }

    private TextView label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setPadding(0, 20, 0, 4);
        return t;
    }

    private EditText editField(String value) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        return e;
    }

    private static long longOf(EditText e) {
        String s = e.getText().toString().trim();
        if (s.isEmpty()) {
            return 0;
        }
        return (long) Double.parseDouble(s);
    }

    private static double parseDouble(String s, double fallback) {
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String valueString(double v) {
        if (v == Math.rint(v) && Math.abs(v) < 1e15) {
            return Long.toString((long) v);
        }
        return Double.toString(v);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("expr", expr.toString());
        outState.putInt("cursor", cursorIndex());
        outState.putBoolean("shift", shift);
        outState.putBoolean("alpha", alpha);
        outState.putBoolean("hyp", hyp);
        outState.putBoolean("showResult", showResult);
        outState.putInt("storeState", storeState);
        outState.putInt("replayIndex", replayIndex);
        outState.putString("replayStash", replayStash);
        outState.putString("family", family.name());
        // lastResult drives the "press = to continue the chain" preview, so it
        // must survive rotation or chaining silently stops working.
        outState.putString("lastResult", lastResult == null ? null : lastResult.toString());
    }

    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        if (savedInstanceState == null) {
            return;
        }
        expr.setLength(0);
        expr.append(savedInstanceState.getString("expr", ""));
        restoredCursor = savedInstanceState.getInt("cursor", expr.length());
        shift = savedInstanceState.getBoolean("shift", false);
        alpha = savedInstanceState.getBoolean("alpha", false);
        hyp = savedInstanceState.getBoolean("hyp", false);
        showResult = savedInstanceState.getBoolean("showResult", false);
        storeState = savedInstanceState.getInt("storeState", 0);
        replayIndex = savedInstanceState.getInt("replayIndex", -1);
        replayStash = savedInstanceState.getString("replayStash", "");
        lastResult = AppSettings.parseNumber(savedInstanceState.getString("lastResult", null));
        String fam = savedInstanceState.getString("family", null);
        if (fam != null) {
            try {
                family = KeypadFamily.valueOf(fam);
                buildKeypad();
            } catch (Exception ignored) {
            }
        }
        refreshAt(restoredCursor);
    }

    @Override
    protected void onPause() {
        super.onPause();
        settings.persistEnvironment(env);
    }
}