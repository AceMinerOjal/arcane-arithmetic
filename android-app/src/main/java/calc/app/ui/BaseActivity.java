package calc.app.ui;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.EditText;
import android.widget.Spinner;

import java.util.ArrayList;
import java.util.List;

public abstract class BaseActivity extends Activity {

    private final List<Dialog> liveDialogs = new ArrayList<>();
    private final List<EditText> keptInputs = new ArrayList<>();
    private final List<Spinner> keptSpinners = new ArrayList<>();

    /**
     * Registers an input field so its text is preserved across a configuration
     * change. Activities call {@link #restoreInputs(Bundle)} once the fields are
     * built (after any dynamic content has been created in a deterministic order).
     */
    protected <T extends EditText> T keep(T field) {
        keptInputs.add(field);
        return field;
    }

    /** Registers a spinner so its selected position is preserved. */
    protected <T extends Spinner> T keepSpinner(T spinner) {
        keptSpinners.add(spinner);
        return spinner;
    }

    /** Drops a field from state tracking (used when a dynamic section is rebuilt). */
    protected void forget(EditText field) {
        keptInputs.remove(field);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        ArrayList<String> texts = new ArrayList<>();
        for (EditText e : keptInputs) {
            texts.add(e.getText() == null ? "" : e.getText().toString());
        }
        ArrayList<Integer> positions = new ArrayList<>();
        for (Spinner s : keptSpinners) {
            positions.add(s.getSelectedItemPosition());
        }
        outState.putStringArrayList("base_input_texts", texts);
        outState.putIntegerArrayList("base_spinner_positions", positions);
    }

    /**
     * Reapplies text/selection captured by {@link #keep} / {@link #keepSpinner}.
     * Call from {@code onCreate} after the fields exist.
     */
    protected void restoreInputs(Bundle savedInstanceState) {
        if (savedInstanceState == null) {
            return;
        }
        ArrayList<Integer> positions = savedInstanceState.getIntegerArrayList("base_spinner_positions");
        if (positions != null) {
            for (int i = 0; i < keptSpinners.size() && i < positions.size(); i++) {
                keptSpinners.get(i).setSelection(positions.get(i));
            }
        }
        ArrayList<String> texts = savedInstanceState.getStringArrayList("base_input_texts");
        if (texts != null) {
            for (int i = 0; i < keptInputs.size() && i < texts.size(); i++) {
                keptInputs.get(i).setText(texts.get(i));
            }
        }
    }

    /**
     * Shows a dialog and tracks it, so a configuration change / teardown can
     * dismiss it instead of leaking the window ({@code WindowLeaked}).
     */
    protected AlertDialog show(AlertDialog.Builder builder) {
        AlertDialog dialog = builder.create();
        liveDialogs.add(dialog);
        dialog.setOnDismissListener(d -> liveDialogs.remove(dialog));
        dialog.show();
        return dialog;
    }

    /** Tracks an already-created dialog (e.g. one built by the view layer). */
    protected Dialog track(Dialog dialog) {
        liveDialogs.add(dialog);
        dialog.setOnDismissListener(d -> liveDialogs.remove(dialog));
        return dialog;
    }

    @Override
    protected void onDestroy() {
        for (Dialog d : new ArrayList<>(liveDialogs)) {
            if (d.isShowing()) {
                d.dismiss();
            }
        }
        liveDialogs.clear();
        super.onDestroy();
    }

    @Override
    protected void onPostResume() {
        super.onPostResume();
        hideStatusBar();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideStatusBar();
        }
    }

    @SuppressLint("DeprecatedSinceApi")
    private void hideStatusBar() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.statusBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }
    }
}
