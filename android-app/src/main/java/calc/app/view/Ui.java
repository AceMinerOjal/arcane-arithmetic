package calc.app.view;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Small factories for the programmatically built (XML-free) screens: monospace
 * input fields, labelled form rows and read-only text dialogs, all themed with
 * {@link Palette}.
 */
public final class Ui {

    private Ui() {
    }

    public static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Trims trailing zeros from a fixed-precision decimal for display. */
    public static String num(double v) {
        String s = String.format(java.util.Locale.US, "%.4f", v);
        while (s.contains(".") && (s.endsWith("0") || s.endsWith("."))) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    /** Monospace free-text input with the given hint. */
    public static EditText edit(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(Palette.subtext0);
        e.setTextColor(Palette.text);
        e.setTypeface(Typeface.MONOSPACE);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        return e;
    }

    /** Monospace signed-decimal field pre-filled with {@code text}. */
    public static EditText numberField(Context c, String text) {
        EditText e = new EditText(c);
        e.setText(text);
        e.setTextColor(Palette.text);
        e.setTypeface(Typeface.MONOSPACE);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        return e;
    }

    /** A form row pairing a fixed-width label with a field. */
    public static LinearLayout labeled(Context c, String label, View field) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = new TextView(c);
        tv.setText(label);
        tv.setTextColor(Palette.subtext0);
        tv.setWidth(dp(c, 56));
        row.addView(tv);
        row.addView(field, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    /** A {@link TextWatcher} that runs {@code action} after every edit. */
    public static TextWatcher watcher(Runnable action) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                action.run();
            }
        };
    }

    /** A scrollable, monospace, read-only text dialog. Returns it for tracking. */
    public static AlertDialog dialog(Context c, String title, String body) {
        TextView tv = new TextView(c);
        tv.setText(body);
        tv.setTextColor(Palette.text);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        ScrollView sc = new ScrollView(c);
        sc.addView(tv);
        AlertDialog dialog = new AlertDialog.Builder(c)
                .setTitle(title)
                .setView(sc)
                .setPositiveButton("Close", (DialogInterface d, int which) -> { })
                .create();
        dialog.show();
        return dialog;
    }
}
