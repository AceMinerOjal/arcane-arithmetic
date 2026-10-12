package calc.graph;

import calc.engine.Environment;

/**
 * Helpers for the non-function plot kinds: implicit equalities ({@code x^2+y^2=9})
 * and inequalities ({@code y < x^2}). The relation is normalised to a single
 * expression {@code g = lhs - rhs} whose sign selects the solution region.
 */
public final class Relations {

    private Relations() {
    }

    /** A parsed inequality: shade where g has the given sign; boundary is g = 0. */
    public record Relation(Expression g, boolean shadePositive, String op) {
    }

    private static final String[] INEQ = {"\u2264", "\u2265", "<=", ">=", "<", ">"};

    public static boolean isInequality(String src) {
        for (String op : INEQ) {
            if (src.contains(op)) {
                return true;
            }
        }
        return false;
    }

    public static Relation relation(String src, Environment env) {
        for (String op : INEQ) {
            int at = src.indexOf(op);
            if (at >= 0) {
                String lhs = src.substring(0, at);
                String rhs = src.substring(at + op.length());
                Expression g = new Expression("(" + lhs + ")-(" + rhs + ")", env);
                boolean positive = op.equals(">") || op.equals(">=")
                        || op.equals("\u2265");
                return new Relation(g, positive, op);
            }
        }
        throw new IllegalArgumentException("not an inequality: " + src);
    }

    /** Splits {@code lhs=rhs} into the expression {@code lhs - rhs} (zero contour). */
    public static Expression implicit(String src, Environment env) {
        int at = src.indexOf('=');
        if (at <= 0) {
            throw new IllegalArgumentException("not an implicit equation: " + src);
        }
        String lhs = src.substring(0, at);
        String rhs = src.substring(at + 1);
        return new Expression("(" + lhs + ")-(" + rhs + ")", env);
    }
}
