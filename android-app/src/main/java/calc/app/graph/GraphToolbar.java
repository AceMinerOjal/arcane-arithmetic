package calc.app.graph;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;

import calc.app.view.Palette;
import calc.app.view.Ui;

/** The graph action bar: zoom, grid, reset, box-zoom, trace, table, analyze, export, share. */
@SuppressLint("ViewConstructor")
public final class GraphToolbar extends LinearLayout {

    public interface Listener {
        void onAction(String action);
    }

    private static final String[][] BUTTONS = {
            {"+", "Zoom in"}, {"-", "Zoom out"}, {"Grid", "Toggle grid"},
            {"\u03c0", "Axis tick units"},
            {"\u21ba", "Reset view"}, {"\u2318", "Box zoom"}, {"\u25c9", "Trace"},
            {"Table", "Table of values"}, {"Analyze", "Analyze graph"},
            {"Export", "Export PNG"}, {"Share", "Share graph"}
    };

    public GraphToolbar(Context c, Listener l) {
        super(c);
        setOrientation(HORIZONTAL);
        setBackgroundColor(Palette.mantle);
        for (String[] b : BUTTONS) {
            Button btn = new Button(c);
            btn.setText(b[0]);
            btn.setContentDescription(b[1]);
            btn.setAllCaps(false);
            btn.setTextColor(Palette.text);
            btn.setTextSize(12);
            btn.setMinWidth(0);
            btn.setMinHeight(Ui.dp(c, 48));
            btn.setPadding(Ui.dp(c, 2), 0, Ui.dp(c, 2), 0);
            btn.setSingleLine(true);
            btn.setBackgroundColor(Color.TRANSPARENT);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                btn.setAutoSizeTextTypeUniformWithConfiguration(
                        8, 12, 1, TypedValue.COMPLEX_UNIT_SP);
            }
            btn.setOnClickListener(v -> l.onAction(b[0]));
            addView(btn, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
    }
}
