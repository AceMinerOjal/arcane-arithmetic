package calc.app.data;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

import calc.engine.Angles;
import calc.engine.Environment;
import calc.engine.Number;
import calc.engine.Formatter;
import calc.graph.GraphWindow;

/**
 * Settings + session persistence (M2/M8). Stores the angle unit, display digit
 * limit, default S&lt;=&gt;D mode, the whole Environment (Ans, PreAns, slots) and
 * the working state of the specialist modes (graph window + expressions, matrix,
 * vector and stat inputs) as strings, so the calculator resumes exactly where it
 * left off. The store is schema-versioned so upgrades can migrate/clear state.
 */
public final class AppSettings {

    private static final String PREFS = "and_calc";
    private static final String KEY_SCHEMA = "schema_version";
    /** Bump when the persisted payload layout changes; older state is dropped. */
    private static final int SCHEMA = 1;
    private static final char SEP = '\u001F';
    private static final String[] SLOTS = {"ans", "preans", "A", "B", "C", "D", "E", "F", "X", "Y", "M"};
    private static final String[] VERSIONED_PREFIXES = {"graph_", "mat_", "vec_", "stat_"};

    private final SharedPreferences prefs;

    public AppSettings(Context c) {
        prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        migrate();
    }

    /** Drops versioned payloads written by an older schema, then stamps the current one. */
    private void migrate() {
        if (prefs.getInt(KEY_SCHEMA, 0) == SCHEMA) {
            return;
        }
        SharedPreferences.Editor e = prefs.edit();
        for (String key : prefs.getAll().keySet()) {
            for (String prefix : VERSIONED_PREFIXES) {
                if (key.startsWith(prefix)) {
                    e.remove(key);
                    break;
                }
            }
        }
        e.putInt(KEY_SCHEMA, SCHEMA).apply();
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
            Number n = parseNumber(prefs.getString("env_" + slot, null));
            if (n != null) {
                env.set(slot, n);
            } else if (!"ans".equals(slot) && !"preans".equals(slot)) {
                // The variable was cleared elsewhere; drop any stale value.
                env.clearVariable(slot);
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

    /** Parses a persisted {@link Number} spelling back into a value, or null. */
    public static Number parseNumber(String s) {
        if (s == null || s.isEmpty()) {
            return null;
        }
        try {
            if (s.indexOf('i') >= 0) {
                return parseComplex(s);
            }
            if (s.contains("/")) {
                return calc.engine.Rational.parse(s);
            }
            return new calc.engine.Decimal(Double.parseDouble(s));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Number parseComplex(String s) {
        String body = s.substring(0, s.indexOf('i'));
        String realPart = null;
        String imagPart = body;
        for (int k = body.length() - 1; k > 0; k--) {
            char c = body.charAt(k);
            if (c == '+' || c == '-') {
                realPart = body.substring(0, k);
                imagPart = body.substring(k);
                break;
            }
        }
        double im;
        if (imagPart.isEmpty() || "+".equals(imagPart)) {
            im = 1.0;
        } else if ("-".equals(imagPart)) {
            im = -1.0;
        } else {
            im = Double.parseDouble(imagPart);
        }
        double re = (realPart == null || realPart.isEmpty()) ? 0.0 : Double.parseDouble(realPart);
        return new calc.engine.Complex(re, im);
    }

    // ------------------------------------------------- M8 graph session

    public void persistGraph(List<String> exprs, List<calc.graph.Slider> sliders, GraphWindow w) {
        StringBuilder joined = new StringBuilder();
        if (exprs != null) {
            for (String s : exprs) {
                if (joined.length() > 0) {
                    joined.append(SEP);
                }
                joined.append(s == null ? "" : s);
            }
        }
        StringBuilder sl = new StringBuilder();
        if (sliders != null) {
            for (calc.graph.Slider s : sliders) {
                if (sl.length() > 0) {
                    sl.append(SEP);
                }
                sl.append(s.name == null ? "" : s.name).append('=').append(s.value)
                        .append(';').append(s.min).append(';').append(s.max)
                        .append(';').append(s.step);
            }
        }
        SharedPreferences.Editor e = prefs.edit();
        e.putString("graph_exprs", joined.toString());
        e.putString("graph_sliders", sl.toString());
        if (w != null) {
            e.putString("graph_window",
                    w.xMin + " " + w.xMax + " " + w.yMin + " " + w.yMax);
        }
        e.apply();
    }

    public List<calc.graph.Slider> loadGraphSliders() {
        List<calc.graph.Slider> out = new ArrayList<>();
        String raw = prefs.getString("graph_sliders", "");
        if (raw == null || raw.isEmpty()) {
            return out;
        }
        for (String s : raw.split(String.valueOf(SEP))) {
            int eq = s.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            try {
                String rest = s.substring(eq + 1);
                String[] parts = rest.split(";");
                calc.graph.Slider sl = calc.graph.Slider.of(s.substring(0, eq),
                        Double.parseDouble(parts[0]));
                if (parts.length >= 4) {
                    sl.min = Double.parseDouble(parts[1]);
                    sl.max = Double.parseDouble(parts[2]);
                    sl.step = Double.parseDouble(parts[3]);
                }
                out.add(sl);
            } catch (RuntimeException ignore) {
                // skip malformed entry
            }
        }
        return out;
    }

    public List<String> loadGraphExprs() {
        List<String> out = new ArrayList<>();
        String raw = prefs.getString("graph_exprs", "");
        if (raw == null || raw.isEmpty()) {
            return out;
        }
        for (String s : raw.split(String.valueOf(SEP))) {
            out.add(s);
        }
        return out;
    }

    public GraphWindow loadGraphWindow() {
        String raw = prefs.getString("graph_window", null);
        if (raw == null) {
            return null;
        }
        try {
            String[] p = raw.trim().split("\\s+");
            return new GraphWindow(Double.parseDouble(p[0]), Double.parseDouble(p[1]),
                    Double.parseDouble(p[2]), Double.parseDouble(p[3]));
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ------------------------------------------------- M8 matrix session

    public void persistMatrix(int n, String[][] a, String[][] b) {
        prefs.edit()
                .putInt("mat_n", n)
                .putString("mat_a", joinGrid(a, n))
                .putString("mat_b", joinGrid(b, n))
                .apply();
    }

    public int loadMatrixN() {
        return prefs.getInt("mat_n", 0);
    }

    public String[][] loadMatrixA() {
        return loadGrid("mat_a", loadMatrixN(), loadMatrixN());
    }

    public String[][] loadMatrixB() {
        return loadGrid("mat_b", loadMatrixN(), loadMatrixN());
    }

    // ------------------------------------------------- M8 vector session

    public void persistVector(int dim, String[][] v) {
        prefs.edit()
                .putInt("vec_dim", dim)
                .putString("vec_cells", joinGrid(v, v == null ? 0 : v.length))
                .apply();
    }

    public int loadVectorDim() {
        return prefs.getInt("vec_dim", 0);
    }

    public String[][] loadVector() {
        return loadGrid("vec_cells", 2, 3);
    }

    // ------------------------------------------------- M8 stat session

    public void persistStat(int type, String x, String y, String freq, String predict) {
        prefs.edit()
                .putInt("stat_type", type)
                .putString("stat_x", x == null ? "" : x)
                .putString("stat_y", y == null ? "" : y)
                .putString("stat_freq", freq == null ? "" : freq)
                .putString("stat_predict", predict == null ? "" : predict)
                .apply();
    }

    public int loadStatType() {
        return prefs.getInt("stat_type", -1);
    }

    public String loadStatX() {
        return prefs.getString("stat_x", "");
    }

    public String loadStatY() {
        return prefs.getString("stat_y", "");
    }

    public String loadStatFreq() {
        return prefs.getString("stat_freq", "");
    }

    public String loadStatPredict() {
        return prefs.getString("stat_predict", "");
    }

    // ------------------------------------------------- shared grid io

    private static String joinGrid(String[][] g, int rows) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < rows && g != null && i < g.length; i++) {
            for (int j = 0; j < g[i].length; j++) {
                if (sb.length() > 0) {
                    sb.append(SEP);
                }
                sb.append(g[i][j] == null ? "" : g[i][j]);
            }
        }
        return sb.toString();
    }

    private String[][] loadGrid(String key, int rows, int cols) {
        if (rows <= 0 || cols <= 0) {
            return null;
        }
        String[][] g = new String[rows][cols];
        String raw = prefs.getString(key, "");
        String[] parts = raw == null ? new String[0] : raw.split(String.valueOf(SEP));
        int k = 0;
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                g[i][j] = k < parts.length ? parts[k] : "";
                k++;
            }
        }
        return g;
    }
}