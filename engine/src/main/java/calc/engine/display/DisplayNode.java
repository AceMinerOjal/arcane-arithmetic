package calc.engine.display;

import java.util.List;

/**
 * A 2D "natural textbook" display tree (guide 6.1). The engine produces this
 * from a linear expression string; the UI lays it out and draws it. Every node
 * carries the source range {@code [start,end)} it was built from so a caret can
 * be mapped back to a structural position.
 */
public sealed interface DisplayNode {

    /** First source index covered by this node. */
    int start();

    /** Source index just past this node. */
    int end();

    /** Linear re-rendering, used for history and re-editing. */
    String toLinearString();

    /** A literal run of characters (number, variable, operator, function name). */
    record Text(String text, int start) implements DisplayNode {
        @Override
        public int end() {
            return start + text.length();
        }

        @Override
        public String toLinearString() {
            return text;
        }
    }

    /** Horizontal concatenation of parts. */
    record Row(List<DisplayNode> parts) implements DisplayNode {
        @Override
        public int start() {
            return parts.isEmpty() ? 0 : parts.get(0).start();
        }

        @Override
        public int end() {
            return parts.isEmpty() ? 0 : parts.get(parts.size() - 1).end();
        }

        @Override
        public String toLinearString() {
            StringBuilder b = new StringBuilder();
            for (DisplayNode p : parts) {
                b.append(p.toLinearString());
            }
            return b.toString();
        }
    }

    /** A parenthesised group {@code ( inner )}. */
    record Group(DisplayNode inner, int start, int end) implements DisplayNode {
        @Override
        public String toLinearString() {
            return "(" + inner.toLinearString() + ")";
        }
    }

    /**
     * A value fenced by equal-height delimiters, e.g. {@code |x|} for
     * {@code abs}. The delimiters stretch to the inner box, unlike plain text
     * bars, so {@code abs(1/2)} gets full-height bars around the fraction.
     */
    record Delimited(DisplayNode inner, String mark, int start, int end) implements DisplayNode {
        @Override
        public String toLinearString() {
            return mark + inner.toLinearString() + mark;
        }
    }

    /** A subscript {@code base_index}, e.g. {@code a_1} or {@code s_{ab}}. */
    record Sub(DisplayNode base, DisplayNode index) implements DisplayNode {
        @Override
        public int start() {
            return base.start();
        }

        @Override
        public int end() {
            return index.end();
        }

        @Override
        public String toLinearString() {
            if (index instanceof Text) {
                return base.toLinearString() + "_" + index.toLinearString();
            }
            return base.toLinearString() + "_{" + index.toLinearString() + "}";
        }
    }

    /** A stacked fraction. */
    record Frac(DisplayNode numerator, DisplayNode denominator) implements DisplayNode {
        @Override
        public int start() {
            return numerator.start();
        }

        @Override
        public int end() {
            return denominator.end();
        }

        @Override
        public String toLinearString() {
            return wrap(numerator) + "/" + wrap(denominator);
        }
    }

    /** A radical: square root when {@code index == null}, else an n-th root. */
    record Root(DisplayNode radicand, DisplayNode index, int start, int end) implements DisplayNode {
        @Override
        public String toLinearString() {
            if (index == null) {
                return "sqrt(" + radicand.toLinearString() + ")";
            }
            if (index instanceof Text t && "3".equals(t.text())) {
                return "cbrt(" + radicand.toLinearString() + ")";
            }
            return "root(" + index.toLinearString() + "," + radicand.toLinearString() + ")";
        }
    }

    /** A raised exponent {@code base ^ exp}. */
    record Pow(DisplayNode base, DisplayNode exponent) implements DisplayNode {
        @Override
        public int start() {
            return base.start();
        }

        @Override
        public int end() {
            return exponent.end();
        }

        @Override
        public String toLinearString() {
            String e = exponent.toLinearString();
            if (exponent instanceof Row) {
                e = "(" + e + ")";
            }
            return base.toLinearString() + "^" + e;
        }
    }

    /**
     * A special (big-operator) function such as {@code sum}/{@code integral}.
     * Displays {@code glyph} but linearises back to its parsable {@code name}.
     */
    record BigOp(String glyph, String name, List<DisplayNode> args, int start, int end)
            implements DisplayNode {
        @Override
        public String toLinearString() {
            StringBuilder b = new StringBuilder(name).append('(');
            for (int i = 0; i < args.size(); i++) {
                if (i > 0) {
                    b.append(',');
                }
                b.append(args.get(i).toLinearString());
            }
            return b.append(')').toString();
        }
    }

    /** Scientific notation {@code mantissa x 10 ^ exponent}. */
    record Sci(DisplayNode mantissa, DisplayNode exponent) implements DisplayNode {
        @Override
        public int start() {
            return mantissa.start();
        }

        @Override
        public int end() {
            return exponent.end();
        }

        @Override
        public String toLinearString() {
            return mantissa.toLinearString() + "E" + exponent.toLinearString();
        }
    }

    private static String wrap(DisplayNode n) {
        boolean additive = n instanceof Row r
                && r.parts().stream().anyMatch(p -> p instanceof Text t
                        && ("+".equals(t.text()) || "-".equals(t.text())));
        return additive ? "(" + n.toLinearString() + ")" : n.toLinearString();
    }
}
