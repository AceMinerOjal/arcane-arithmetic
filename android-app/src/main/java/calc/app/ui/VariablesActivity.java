package calc.app.ui;
import calc.app.R;
import calc.app.data.HistoryStore;
import calc.app.data.AppSettings;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import calc.app.view.Palette;
import calc.engine.CalcException;
import calc.engine.Engine;
import calc.engine.Environment;
import calc.engine.Formatter;
import calc.engine.Number;

/**
 * M8 variable-tab polish: a dedicated VARIABLES screen listing Ans, PreAns and
 * the A..F / X / Y / M memory slots with inline edit + clear, plus a summary of
 * the saved specialist-mode data (matrix / vector / stat). Values are written
 * back to the persisted Environment via {@link AppSettings}.
 */
public class VariablesActivity extends BaseActivity {

    private static final String[] SLOTS = {"A", "B", "C", "D", "E", "F", "X", "Y", "M"};

    private AppSettings settings;
    private Environment env;
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new AppSettings(this);
        env = new Environment();
        settings.loadEnvironment(env);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Palette.base);
        root.setPadding(dp(16), 0, dp(16), dp(16));

        TextView title = new TextView(this);
        title.setText(R.string.title_variables);
        title.setTextColor(Palette.mauve);
        title.setTextSize(18);
        title.setPadding(0, 0, 0, dp(12));
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(R.string.vars_subtitle);
        subtitle.setTextColor(Palette.subtext0);
        subtitle.setTextSize(12);
        subtitle.setPadding(0, 0, 0, dp(8));
        root.addView(subtitle);

        ScrollView scroll = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        Button clearAll = new Button(this);
        clearAll.setText(R.string.vars_clear_all);
        clearAll.setAllCaps(false);
        clearAll.setTextColor(Palette.peach);
        clearAll.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        clearAll.setOnClickListener(v -> confirmClearAll());
        root.addView(clearAll);

        setContentView(root);
        rebuildList();
    }

    private void rebuildList() {
        list.removeAllViews();
        addVarRow("Ans", env.ans());
        addVarRow("PreAns", env.preAns());
        list.addView(separator());
        for (String slot : SLOTS) {
            addVarRow(slot, env.peek(slot));
        }
        list.addView(separator());
        addSavedSummary();
    }

    private void addVarRow(String name, Number value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));
        row.setBackgroundColor(Palette.surface0);

        TextView nm = new TextView(this);
        nm.setText(name);
        nm.setTextColor(Palette.sky);
        nm.setTypeface(Typeface.MONOSPACE);
        row.addView(nm, new LinearLayout.LayoutParams(dp(72),
                LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView val = new TextView(this);
        val.setTextColor(Palette.text);
        val.setTypeface(Typeface.MONOSPACE);
        val.setText(value == null ? "\u2014  unset" : format(value));
        row.addView(val, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button edit = new Button(this);
        edit.setText(R.string.vars_edit);
        edit.setContentDescription("Edit " + name);
        edit.setAllCaps(false);
        edit.setMinWidth(0);
        edit.setMinHeight(dp(48));
        edit.setTextColor(Palette.green);
        edit.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        edit.setOnClickListener(v -> editDialog(name, value));
        row.addView(edit);

        row.setLongClickable(true);
        row.setOnLongClickListener(v -> {
            clearValue(name);
            toast(getString(R.string.vars_cleared, name));
            return true;
        });
        row.setContentDescription(name + " = "
                + (value == null ? "unset" : format(value)));

        list.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) row.getLayoutParams()).setMargins(0, 0, 0, dp(6));
    }

    private void addSavedSummary() {
        TextView head = new TextView(this);
        head.setText(R.string.vars_saved_session);
        head.setTextColor(Palette.subtext1);
        head.setPadding(0, dp(10), 0, dp(4));
        list.addView(head);

        int mn = settings.loadMatrixN();
        int vd = settings.loadVectorDim();
        int st = settings.loadStatType();
        addInfoRow(mn >= 2 && mn <= 4
                ? "Matrix  " + mn + "x" + mn + "  (MATRIX mode)"
                : "Matrix  \u2014  (MATRIX mode)");
        addInfoRow(vd == 2 || vd == 3
                ? "Vector  " + vd + "D  (VECTOR mode)"
                : "Vector  \u2014  (VECTOR mode)");
        addInfoRow(st >= 0 && st < StatActivity.TYPES.length
                ? StatActivity.TYPES[st] + "  (STAT mode)"
                : "Stat  \u2014  (STAT mode)");
        addInfoRow("History  \u2014  " + new HistoryStore(this).entries().size()
                + " entries (replay with \u2191/\u2193)");
    }

    private void addInfoRow(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Palette.subtext0);
        t.setTextSize(13);
        t.setPadding(dp(4), dp(4), dp(4), dp(4));
        t.setTypeface(Typeface.MONOSPACE);
        list.addView(t);
    }

    private View separator() {
        View v = new View(this);
        v.setBackgroundColor(Palette.mantle);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        return v;
    }

    private void editDialog(String name, Number current) {
        EditText in = new EditText(this);
        in.setText(current == null ? "" : format(current));
        in.setHint(R.string.vars_edit_hint);
        in.setHintTextColor(Palette.subtext0);
        in.setTextColor(Palette.text);
        in.setTypeface(Typeface.MONOSPACE);
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        String msg = name + (current == null ? "  (unset)" : "  =  " + format(current));
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.vars_title, name))
                .setMessage(msg)
                .setView(in)
                .setPositiveButton(R.string.action_set, (DialogInterface d, int which) -> {
                    String text = in.getText().toString().trim();
                    if (text.isEmpty()) {
                        clearValue(name);
                    } else {
                        setValueDialog(name, text);
                    }
                    rebuildList();
                })
                .setNegativeButton(R.string.action_clear, (DialogInterface d, int which) -> {
                    clearValue(name);
                    rebuildList();
                })
                .setNeutralButton(R.string.action_cancel, null)
                .show();
    }

    private void setValueDialog(String name, String text) {
        try {
            Number n = Engine.evaluate(text, env);
            env.set(name, n);
            settings.persistEnvironment(env);
            toast(name + " = " + format(n));
        } catch (CalcException e) {
            toast(getString(R.string.vars_cannot_set, name,
                    e.getMessage() == null ? "Syntax ERROR" : e.getMessage()));
        }
    }

    private void clearValue(String name) {
        if ("ans".equalsIgnoreCase(name) || "preans".equalsIgnoreCase(name)) {
            env.set(name, null);
        } else {
            env.clearVariable(name);
        }
        settings.persistEnvironment(env);
        rebuildList();
    }

    private void confirmClearAll() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.vars_clear_title)
                .setMessage(R.string.vars_clear_message)
                .setPositiveButton(R.string.action_clear, (DialogInterface d, int which) -> {
                    env.set("ans", null);
                    env.set("preans", null);
                    for (String slot : SLOTS) {
                        env.clearVariable(slot);
                    }
                    settings.persistEnvironment(env);
                    rebuildList();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private String format(Number n) {
        try {
            return Formatter.format(n, settings.digits(), settings.sdMode());
        } catch (RuntimeException e) {
            return n.toString();
        }
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}