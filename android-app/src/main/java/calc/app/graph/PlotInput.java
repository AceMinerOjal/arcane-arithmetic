package calc.app.graph;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A parsed graph input line: its detected {@link GraphSeries.Kind} and the raw
 * sub-expressions to plot. GeoGebra-style auto-detection (guide section 7):
 * {@code f(x)=}/{@code y=} assignment or bare expression -> function,
 * {@code r=} or {@code theta} -> polar, comparison -> inequality, top-level
 * comma with {@code t} -> parametric, other {@code =} -> implicit.
 */
public record PlotInput(GraphSeries.Kind kind, String a, String b) {

    /** GeoGebra-style input: {@code f(x)=}/{@code y=} assignment. */
    private static final Pattern ASSIGN =
            Pattern.compile("^([a-zA-Z]\\s*\\(\\s*[a-zA-Z]\\s*\\)|y)\\s*=\\s*(.+)$");
    /** Standalone parameter {@code t} (not the t in sin/tan/...). */
    private static final Pattern TVAR = Pattern.compile("(^|[^a-z])t([^a-z]|$)");

    public static PlotInput parse(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) {
            return null;
        }
        Matcher m = ASSIGN.matcher(s);
        if (m.matches()) {
            return new PlotInput(GraphSeries.Kind.FUNCTION, m.group(2).trim(), null);
        }
        String lower = s.toLowerCase(Locale.ROOT);
        if (lower.startsWith("r=") || s.indexOf('\u03b8') >= 0) {
            return new PlotInput(GraphSeries.Kind.POLAR,
                    lower.startsWith("r=") ? s.substring(2).trim() : s, null);
        }
        if (s.indexOf('<') >= 0 || s.indexOf('>') >= 0
                || s.indexOf('\u2264') >= 0 || s.indexOf('\u2265') >= 0) {
            return new PlotInput(GraphSeries.Kind.INEQUALITY, s, null);
        }
        String inner = s;
        if (s.startsWith("(") && s.endsWith(")")) {
            inner = s.substring(1, s.length() - 1);
        }
        int c = topComma(inner);
        if (c > 0) {
            String a = inner.substring(0, c).trim();
            String b = inner.substring(c + 1).trim();
            if (TVAR.matcher(a.toLowerCase(Locale.ROOT)).find()
                    || TVAR.matcher(b.toLowerCase(Locale.ROOT)).find()) {
                return new PlotInput(GraphSeries.Kind.PARAMETRIC, a, b);
            }
        }
        if (s.indexOf('=') >= 0) {
            return new PlotInput(GraphSeries.Kind.IMPLICIT, s, null);
        }
        return new PlotInput(GraphSeries.Kind.FUNCTION, s, null);
    }

    private static int topComma(String s) {
        int depth = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '(' || ch == '[') {
                depth++;
            } else if (ch == ')' || ch == ']') {
                depth--;
            } else if (ch == ',' && depth == 0) {
                return i;
            }
        }
        return -1;
    }

    /** Short human-readable kind, shown next to the plot swatch. */
    public String kindName() {
        return switch (kind) {
            case FUNCTION -> "y = f(x)";
            case IMPLICIT -> "implicit";
            case INEQUALITY -> "inequality";
            case PARAMETRIC -> "parametric";
            case POLAR -> "polar r(\u03b8)";
        };
    }

    /** GeoGebra-style label used in the legend, table and analysis output. */
    public String label() {
        return switch (kind) {
            case FUNCTION -> "y=" + a;
            case IMPLICIT, INEQUALITY -> a;
            case PARAMETRIC -> "x=" + a + ", y=" + b;
            case POLAR -> "r=" + a;
        };
    }
}
