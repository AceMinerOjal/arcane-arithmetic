package calc.app.graph;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import calc.app.view.MathText;
import calc.app.view.Palette;
import calc.app.view.Ui;

/**
 * One plot entry: the show/hide toggle, colour swatch, detected-kind label, the
 * editable expression and a delete button.
 */
@SuppressLint("ViewConstructor")
public final class PlotRow extends LinearLayout {

    public interface Listener {
        void onChanged();

        void onDeleted(PlotRow row);
    }

    private static final String HINT =
            "input  e.g.  x^2  |  y=x^2  |  x^2+y^2=9  |  y<x^2  |  r=2cos(2\u03b8)  |  (sin(t),cos(t))";

    private final int colorIndex;
    private final TextView kindLabel;
    private final EditText input;
    private final MathText preview;
    private boolean visible = true;

    public PlotRow(Context c, String raw, int colorIndex, Listener l) {
        super(c);
        this.colorIndex = colorIndex;
        setOrientation(VERTICAL);

        LinearLayout line1 = new LinearLayout(c);
        line1.setOrientation(HORIZONTAL);
        line1.setGravity(Gravity.CENTER_VERTICAL);

        CheckBox vis = new CheckBox(c);
        vis.setChecked(true);
        vis.setContentDescription("Show plot");
        vis.setButtonTintList(ColorStateList.valueOf(Palette.mauve));
        vis.setOnCheckedChangeListener((b, on) -> {
            visible = on;
            l.onChanged();
        });
        line1.addView(vis);

        View swatch = new View(c);
        swatch.setBackgroundColor(PlotPalette.color(colorIndex));
        LinearLayout.LayoutParams swatchParams =
                new LinearLayout.LayoutParams(Ui.dp(c, 14), Ui.dp(c, 14));
        swatchParams.setMargins(0, 0, Ui.dp(c, 8), 0);
        line1.addView(swatch, swatchParams);

        kindLabel = new TextView(c);
        kindLabel.setTextColor(Palette.subtext0);
        kindLabel.setTextSize(11);
        line1.addView(kindLabel, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button del = new Button(c);
        del.setText("\u2715");
        del.setContentDescription("Delete plot");
        del.setAllCaps(false);
        del.setTextColor(Palette.peach);
        del.setBackgroundColor(Color.TRANSPARENT);
        del.setMinWidth(0);
        del.setMinHeight(Ui.dp(c, 48));
        del.setOnClickListener(v -> {
            if (getParent() instanceof ViewGroup g) {
                g.removeView(this);
            }
            l.onDeleted(this);
        });
        line1.addView(del);
        addView(line1);

        input = Ui.edit(c, "");
        input.setContentDescription("Plot expression");
        input.setHint(HINT);
        input.setText(raw);
        final MathText previewView = new MathText(c);
        input.addTextChangedListener(Ui.watcher(() -> {
            previewView.setMath(text());
            previewView.setContentDescription(textDesc());
            l.onChanged();
        }));
        addView(input);
        previewView.setTextColor(Palette.subtext1);
        previewView.setTextSizeSp(16f);
        previewView.setMath(raw == null ? "" : raw);
        previewView.setContentDescription(textDesc());
        addView(previewView);
        this.preview = previewView;
    }

    public int colorIndex() {
        return colorIndex;
    }

    public boolean visible() {
        return visible;
    }

    public void setText(String t) {
        input.setText(t == null ? "" : t);
        if (preview != null) {
            preview.setMath(t == null ? "" : t);
            preview.setContentDescription(textDesc());
        }
    }

    public String text() {
        return input.getText().toString();
    }

    private String textDesc() {
        String t = text();
        return t.isEmpty() ? "Plot preview empty" : "Plot preview " + t;
    }

    public void setKind(String kind) {
        kindLabel.setText(kind);
    }
}
