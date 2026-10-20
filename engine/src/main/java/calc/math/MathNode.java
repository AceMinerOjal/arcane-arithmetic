package calc.math;

import java.util.List;

/**
 * Immutable syntax tree for typeset mathematics. The parser produces this from
 * either LaTeX-style commands or the calculator's plain input; {@link MathLayout}
 * turns it into positioned {@link Box}es. Kept free of any drawing dependency so
 * the whole layout pipeline stays pure Java and unit-testable.
 */
public sealed interface MathNode {

    /** How an atom should be set: when in doubt a letter is italic, a digit roman. */
    enum Kind {
        /** A number such as {@code 12.5}. */
        NUM,
        /** A variable such as {@code x}. */
        IDENT,
        /** A binary/prefix operator such as {@code +}. */
        OP,
        /** A relation such as {@code =}, {@code <}, {@code \leq}. */
        REL,
        /** A punctuation mark such as {@code ,}. */
        PUNCT,
        /** A function name set upright, such as {@code sin}. */
        FUNC,
        /** A run of upright literal text, such as {@code \text{...}}. */
        TEXT,
        /** A raw LaTeX fragment emitted verbatim, such as {@code \,\mathrm{d}}. */
        RAW,
        /** A horizontal space. */
        SPACE,
        /** A standalone symbol or operator glyph, such as {@code \pi} or {@code \int}. */
        SYMBOL
    }

    /** A single glyph. {@code font} is a hint: "rm" upright, "it" italic, "op" operator. */
    record Atom(String text, Kind kind, String font) implements MathNode {
        public static Atom of(String text, Kind kind) {
            return new Atom(text, kind, switch (kind) {
                case IDENT -> "it";
                case FUNC, NUM, TEXT -> "rm";
                default -> "op";
            });
        }
    }

    /** A horizontal sequence. */
    record Row(List<MathNode> items) implements MathNode {
    }

    /** A stacked fraction with a horizontal bar. */
    record Fraction(MathNode num, MathNode den) implements MathNode {
    }

    /** A base with optional subscript and superscript. */
    record Script(MathNode base, MathNode sub, MathNode sup) implements MathNode {
    }

    /** A radical; {@code index} is null for a square root. */
    record Radical(MathNode index, MathNode body) implements MathNode {
    }

    /**
     * A large operator such as {@code \sum} or {@code \int}. {@code limits}
     * places the scripts above/below (display style) instead of beside.
     */
    record BigOp(String op, MathNode sub, MathNode sup, boolean limits) implements MathNode {
    }

    /** A stretchy fenced group: {@code left} and {@code right} may be null or empty. */
    record Fenced(String left, String right, MathNode body) implements MathNode {
    }

    /** A grid of cells between optional fences. */
    record Matrix(List<List<MathNode>> rows, String left, String right) implements MathNode {
    }

    /** Overrides the script size/roman setting for a subtree (e.g. {@code \text}). */
    record Styled(MathNode body, double sizeScale, boolean roman) implements MathNode {
    }

    /** Attaches source indices from the display tree to a math node. */
    record Span(MathNode body, int start, int end) implements MathNode {
    }
}
