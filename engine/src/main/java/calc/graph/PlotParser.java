package calc.graph;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * GeoGebra-style auto-detection of a graph input line (guide section 7): works
 * out which kind of curve a typed line describes and splits it into its raw
 * sub-expressions. Kept in the engine (free of Android) so it is unit-testable.
 *
 * <p>Recognised forms:
 * <ul>
 *   <li>{@code f(x)=}/{@code y=} assignment or a bare expression &rarr; function</li>
 *   <li>{@code r=}/{@code r(\u03b8)=} or a standalone {@code \u03b8} &rarr; polar</li>
 *   <li>a comparison ({@code < > <= >=}) &rarr; inequality</li>
 *   <li>{@code (a, b)} with a parameter {@code t} &rarr; parametric</li>
 *   <li>any other {@code =} (including {@code x=}\u2026 vertical lines) &rarr; implicit</li>
 * </ul>
 */
public final class PlotParser {

    /** The kind of curve a line describes. */
    public enum Kind { FUNCTION, IMPLICIT, INEQUALITY, PARAMETRIC, POLAR }

    /** A parsed line: its {@link Kind} and the raw sub-expressions to plot. */
    public record Result(Kind kind, String a, String b) {
    }

    /** {@code f(x)=}/{@code y=} assignment (case-insensitive). */
    private static final Pattern ASSIGN = Pattern.compile(
            "^([a-zA-Z]\\s*\\(\\s*[a-zA-Z]\\s*\\)|y)\\s*=\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    /** Explicit polar assignment {@code r(\u03b8)=}. */
    private static final Pattern POLAR_ASSIGN = Pattern.compile(
            "^r\\s*\\(\\s*\\u03b8\\s*\\)\\s*=\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    /** Standalone parameter {@code t} (not the t in sin/tan/\u2026). */
    private static final Pattern TVAR = Pattern.compile("(^|[^a-z])t([^a-z]|$)");

    private PlotParser() {
    }

    /** Detects the kind of {@code raw}; returns {@code null} for a blank line. */
    public static Result parse(String raw) {
        String s = raw == null ? "" : raw.trim().replace(":=", "=");
        if (s.isEmpty()) {
            return null;
        }
        Matcher m = ASSIGN.matcher(s);
        if (m.matches()) {
            return new Result(Kind.FUNCTION, m.group(2).trim(), null);
        }
        Matcher pa = POLAR_ASSIGN.matcher(s);
        if (pa.matches()) {
            return new Result(Kind.POLAR, pa.group(1).trim(), null);
        }
        String lower = s.toLowerCase(Locale.ROOT);
        if (lower.startsWith("r=")) {
            return new Result(Kind.POLAR, s.substring(2).trim(), null);
        }
        if (s.indexOf('\u03b8') >= 0) {
            return new Result(Kind.POLAR, s, null);
        }
        if (s.indexOf('<') >= 0 || s.indexOf('>') >= 0
                || s.indexOf('\u2264') >= 0 || s.indexOf('\u2265') >= 0) {
            return new Result(Kind.INEQUALITY, s, null);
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
                return new Result(Kind.PARAMETRIC, a, b);
            }
        }
        if (s.indexOf('=') >= 0) {
            return new Result(Kind.IMPLICIT, s, null);
        }
        return new Result(Kind.FUNCTION, s, null);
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
}
