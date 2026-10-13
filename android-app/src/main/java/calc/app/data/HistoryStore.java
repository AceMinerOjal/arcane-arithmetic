package calc.app.data;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * Persistent calculation history (guide 6.4). Newest entry first; used for the
 * HISTORY list and for up/down replay on the keypad. Stored as
 * {@code expr<US>result} lines in the same preferences file as the settings.
 */
public final class HistoryStore {

    private static final String PREFS = "and_calc";
    private static final String KEY = "history_v1";
    private static final char SEP = '\u001F';
    private static final char LINE = '\n';
    private static final int MAX = 50;

    private final SharedPreferences prefs;

    public HistoryStore(Context c) {
        prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public record Entry(String expr, String result) {
    }

    /** Most recent first. */
    public List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        String raw = prefs.getString(KEY, "");
        if (raw == null || raw.isEmpty()) {
            return out;
        }
        for (String line : raw.split(String.valueOf(LINE))) {
            if (line.isEmpty()) {
                continue;
            }
            int s = line.indexOf(SEP);
            if (s < 0) {
                out.add(new Entry(line, ""));
            } else {
                out.add(new Entry(line.substring(0, s), line.substring(s + 1)));
            }
        }
        return out;
    }

    public void add(String expr, String result) {
        if (expr == null || expr.isEmpty()) {
            return;
        }
        List<Entry> cur = entries();
        cur.removeIf(e -> e.expr().equals(expr));
        cur.add(0, new Entry(expr, result == null ? "" : result));
        while (cur.size() > MAX) {
            cur.remove(cur.size() - 1);
        }
        prefs.edit().putString(KEY, join(cur)).apply();
    }

    public void clear() {
        prefs.edit().remove(KEY).apply();
    }

    private static String join(List<Entry> list) {
        StringBuilder b = new StringBuilder();
        for (Entry e : list) {
            if (b.length() > 0) {
                b.append(LINE);
            }
            b.append(e.expr()).append(SEP).append(e.result());
        }
        return b.toString();
    }
}
