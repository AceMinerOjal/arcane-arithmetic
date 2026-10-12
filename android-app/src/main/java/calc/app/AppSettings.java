package calc.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

import calc.engine.Angles;
import calc.engine.Environment;
import calc.engine.Number;
import calc.engine.Formatter;

/**
 * M2 settings + result persistence. Stores the angle unit, display digit
 * limit, default S&lt;=&gt;D mode and the whole Environment (Ans, PreAns, slots)
 * as strings, so the calculator resumes exactly where it left off.
 */
public final class AppSettings {

    private static final String PREFS = "and_calc";
    private static final String[] SLOTS = {"ans", "preans", "A", "B", "C", "D", "E", "F", "X", "Y", "M"};

    private final SharedPreferences prefs;

    public AppSettings(Context c) {
        prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public Angles.Unit angleUnit() {
        try {
            return Angles.Unit.valueOf(prefs.getString("angle_unit", "DEG"));
        } catch (Exception e) {
            return Angles.Unit.DEG;
        }
    }

    public void setAngleUnit(Angles.Unit u) {
        prefs.edit().putString("angle_unit", u.name()).apply();
    }

    public int digits() {
        return prefs.getInt("digits", 0);
    }

    public void setDigits(int d) {
        prefs.edit().putInt("digits", d).apply();
    }

    public calc.app.keyboard.KeypadFamily keypadFamily() {
        return calc.app.keyboard.KeypadFamily.fromName(prefs.getString("keypad_family", "EX"));
    }

    public void setKeypadFamily(calc.app.keyboard.KeypadFamily f) {
        prefs.edit().putString("keypad_family", f.name()).apply();
    }

    public Formatter.Mode sdMode() {
        return "DECIMAL".equals(prefs.getString("sd_mode", "EXACT"))
                ? Formatter.Mode.DECIMAL
                : Formatter.Mode.EXACT;
    }

    public void setSdMode(Formatter.Mode m) {
        prefs.edit().putString("sd_mode", m.name()).apply();
    }

    public void persistEnvironment(Environment env) {
        SharedPreferences.Editor e = prefs.edit();
        e.putString("angle_unit", env.angleUnit().name());
        for (String slot : SLOTS) {
            Number v = slotValue(env, slot);
            if (v == null) {
                e.remove("env_" + slot);
            } else {
                e.putString("env_" + slot, v.toString());
            }
        }
        e.apply();
    }

    public void loadEnvironment(Environment env) {
        try {
            env.setAngleUnit(angleUnit());
        } catch (Exception ignore) {
            // keep default
        }
        for (String slot : SLOTS) {
            Number n = parse(prefs.getString("env_" + slot, null));
            if (n != null) {
                env.set(slot, n);
            }
        }
    }

    private static Number slotValue(Environment env, String slot) {
        switch (slot) {
            case "ans":
                return env.ans();
            case "preans":
                return env.preAns();
            default:
                return env.variables().get(slot);
        }
    }

    private static Number parse(String s) {
        if (s == null || s.isEmpty()) {
            return null;
        }
        try {
            if (s.contains("/")) {
                return calc.engine.Rational.parse(s);
            }
            return new calc.engine.Decimal(Double.parseDouble(s));
        } catch (Exception e) {
            return null;
        }
    }
}