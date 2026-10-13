package calc.app.graph;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import calc.app.R;
import calc.app.view.Palette;
import calc.app.view.Ui;
import calc.graph.Slider;

/**
 * One interactive slider row: the constant name, its live value (tap to edit
 * value/range/step) and a seek bar that re-samples the curve while dragging.
 */
@SuppressLint("ViewConstructor")
public final class SliderRow extends LinearLayout {

    private static final int PROGRESS_MAX = 1000;

    /** Callbacks into the owning activity. */
    public interface Listener {
        /** Value changed (drag or dialog): apply constants and redraw. */
        void onValueChanged();

        void onDragStart();

        void onDragEnd();

        void onDeleted();

        /** Name changed: needs a (debounced) recompile. */
        void onRenamed();
    }

    private final Slider slider;
    private final TextView value;
    private final SeekBar seek;

    public SliderRow(Context c, Slider s, Listener l) {
        super(c);
        this.slider = s;
        setOrientation(VERTICAL);

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        EditText name = Ui.edit(c, "");
        name.setText(s.name);
        name.setContentDescription("Slider name");
        name.setInputType(InputType.TYPE_CLASS_TEXT);
        name.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c2, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence c2, int a, int b, int d) { }
            @Override public void afterTextChanged(Editable e) {
                s.name = e.toString().trim();
                l.onRenamed();
            }
        });
        head.addView(name, new LinearLayout.LayoutParams(Ui.dp(c, 48),
                ViewGroup.LayoutParams.WRAP_CONTENT));

        value = new TextView(c);
        value.setTextColor(Palette.text);
        value.setPadding(Ui.dp(c, 8), 0, 0, 0);
        value.setText(Ui.num(s.value));
        value.setContentDescription("Slider value, tap to edit value and range");
        value.setMinHeight(Ui.dp(c, 48));
        value.setOnClickListener(v -> editRange(l));
        head.addView(value);

        Button del = new Button(c);
        del.setText("\u2715");
        del.setContentDescription("Delete slider " + s.name);
        del.setAllCaps(false);
        del.setTextColor(Palette.peach);
        del.setBackgroundColor(Color.TRANSPARENT);
        del.setMinWidth(0);
        del.setMinHeight(Ui.dp(c, 48));
        del.setOnClickListener(v -> {
            if (getParent() instanceof ViewGroup g) {
                g.removeView(this);
            }
            l.onDeleted();
        });
        head.addView(del);

        seek = new SeekBar(c);
        seek.setContentDescription("Slider " + s.name);
        seek.setMax(PROGRESS_MAX);
        seek.setProgress(valueToProgress(s, s.value));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                s.value = progressToValue(s, p);
                value.setText(Ui.num(s.value));
                if (fromUser) {
                    l.onValueChanged();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {
                l.onDragStart();
            }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                l.onDragEnd();
            }
        });

        addView(head);
        addView(seek);
    }

    public Slider slider() {
        return slider;
    }

    private void editRange(Listener l) {
        Context c = getContext();
        LinearLayout form = new LinearLayout(c);
        form.setOrientation(VERTICAL);
        int pad = Ui.dp(c, 16);
        form.setPadding(pad, Ui.dp(c, 8), pad, 0);
        EditText fv = Ui.numberField(c, Ui.num(slider.value));
        EditText fmin = Ui.numberField(c, Ui.num(slider.min));
        EditText fmax = Ui.numberField(c, Ui.num(slider.max));
        EditText fstep = Ui.numberField(c, Ui.num(slider.step));
        fv.setContentDescription("Slider value");
        fmin.setContentDescription("Slider minimum");
        fmax.setContentDescription("Slider maximum");
        fstep.setContentDescription("Slider step");
        form.addView(Ui.labeled(c, "value", fv));
        form.addView(Ui.labeled(c, "min", fmin));
        form.addView(Ui.labeled(c, "max", fmax));
        form.addView(Ui.labeled(c, "step", fstep));
        new AlertDialog.Builder(c)
                .setTitle(c.getString(R.string.slider_title, slider.name))
                .setView(form)
                .setPositiveButton(android.R.string.ok, (DialogInterface d, int w) -> {
                    double nv;
                    double nmin;
                    double nmax;
                    double nstep;
                    try {
                        nv = Double.parseDouble(fv.getText().toString().trim());
                        nmin = Double.parseDouble(fmin.getText().toString().trim());
                        nmax = Double.parseDouble(fmax.getText().toString().trim());
                        nstep = Double.parseDouble(fstep.getText().toString().trim());
                    } catch (NumberFormatException ignored) {
                        return;
                    }
                    if (nmax <= nmin || nstep <= 0) {
                        Toast.makeText(c, "max must exceed min and step must be positive",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    slider.min = nmin;
                    slider.max = nmax;
                    slider.step = nstep;
                    slider.value = Math.max(nmin, Math.min(nmax, nv));
                    value.setText(Ui.num(slider.value));
                    seek.setProgress(valueToProgress(slider, slider.value));
                    l.onValueChanged();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private static int valueToProgress(Slider s, double v) {
        double span = s.max - s.min;
        if (span <= 0) {
            return 0;
        }
        double f = (v - s.min) / span;
        return (int) Math.round(Math.max(0, Math.min(1, f)) * PROGRESS_MAX);
    }

    private static double progressToValue(Slider s, int p) {
        double span = s.max - s.min;
        double v = s.min + p / (double) PROGRESS_MAX * span;
        if (s.step > 0) {
            v = s.min + Math.round((v - s.min) / s.step) * s.step;
        }
        return v;
    }
}
