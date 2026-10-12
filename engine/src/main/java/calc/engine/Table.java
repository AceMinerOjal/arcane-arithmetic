package calc.engine;

import java.util.ArrayList;
import java.util.List;

/**
 * Function table generator (guide section 5.5): evaluate f(x) and g(x) over
 * [start, end] in steps, reusing the single evaluator with X bound per row.
 * Rows are capped like the 991EX. A cell that triggers an engine error is left
 * {@code null} rather than failing the whole table.
 */
public final class Table {

    /** 991EX shows up to ~45 rows total for two functions. */
    public static final int DEFAULT_MAX_ROWS = 45;

    private Table() {}

    public record Row(double x, Number f, Number g) {}

    public static List<Row> generate(String fExpr, String gExpr,
                                     double start, double end, double step,
                                     Environment env) {
        return generate(fExpr, gExpr, start, end, step, env, DEFAULT_MAX_ROWS);
    }

    public static List<Row> generate(String fExpr, String gExpr,
                                     double start, double end, double step,
                                     Environment env, int maxRows) {
        if (step == 0) {
            throw new CalcException(CalcException.Kind.RANGE, "Range ERROR");
        }
        if (maxRows <= 0) {
            throw new CalcException(CalcException.Kind.RANGE, "Range ERROR");
        }
        boolean ascending = step > 0;
        if (ascending ? end < start : end > start) {
            throw new CalcException(CalcException.Kind.RANGE, "Range ERROR");
        }

        Number savedX = env.peek("X");
        List<Row> rows = new ArrayList<>();
        int guard = maxRows * 4 + 16;
        for (int i = 0; i < guard && rows.size() < maxRows; i++) {
            double x = start + i * step;
            if (ascending ? x > end + 1e-12 * Math.abs(step) : x < end - 1e-12 * Math.abs(step)) {
                break;
            }
            env.set("X", Numbers.checked(x));
            Number fv = evalCell(fExpr, env);
            Number gv = evalCell(gExpr, env);
            rows.add(new Row(x, fv, gv));
        }
        if (savedX == null) {
            env.clearVariable("X");
        } else {
            env.set("X", savedX);
        }
        return rows;
    }

    private static Number evalCell(String expr, Environment env) {
        if (expr == null || expr.isBlank()) {
            return null;
        }
        try {
            return Engine.evaluate(expr, env);
        } catch (CalcException e) {
            return null;
        }
    }
}
