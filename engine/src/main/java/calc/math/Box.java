package calc.math;

import java.util.ArrayList;
import java.util.List;

/**
 * A positioned math box: the output of {@link MathLayout} and the input to a
 * renderer. Each box has an origin at its left baseline; children carry an
 * {@code (x, y)} offset relative to the parent's origin, where {@code y} grows
 * upward. {@link #width}, {@link #height} and {@link #depth} describe the
 * extent to the right, above and below the baseline.
 */
public final class Box {

    public enum Kind {
        /** An empty container whose extent comes from its children. */
        CONTAINER,
        /** A run of text drawn at the baseline. */
        GLYPH,
        /** A filled rectangle (fraction bar, radical overbar, matrix rule). */
        RULE,
        /** A stretchy delimiter drawn to span {@code height + depth}. */
        DELIM,
        /** A radical sign drawn to span the radicand's height. */
        RADICAL
    }

    public final Kind kind;
    public String glyph = "";
    public boolean roman = true;
    public double size = 1;
    public double ruleW;
    public double ruleH;
    public double width;
    public double height;
    public double depth;
    public double x;
    public double y;
    /** Source range {@code [start,end)} this box came from, or {@code -1} if none. */
    public int start = -1;
    public int end = -1;
    public final List<Box> children = new ArrayList<>();

    private Box(Kind kind) {
        this.kind = kind;
    }

    /** An empty container to be filled with placed children. */
    public static Box container() {
        return new Box(Kind.CONTAINER);
    }

    public static Box glyph(String text, double size, boolean roman, Metrics m) {
        Box b = new Box(Kind.GLYPH);
        b.glyph = text;
        b.size = size;
        b.roman = roman;
        b.width = m.width(text, size);
        b.height = m.ascent(size);
        b.depth = m.descent(size);
        return b;
    }

    public static Box rule(double w, double h) {
        Box b = new Box(Kind.RULE);
        b.ruleW = w;
        b.ruleH = h;
        b.width = w;
        b.height = h;
        b.depth = 0;
        return b;
    }

    /** A delimiter glyph stretched to span {@code span} upward from its baseline. */
    public static Box delim(String ch, double size, double span, Metrics m) {
        Box b = new Box(Kind.DELIM);
        b.glyph = ch;
        b.size = size;
        b.width = Math.max(m.width(ch, size), 0.3 * size);
        b.height = span;
        b.depth = 0;
        return b;
    }

    /** A radical sign spanning {@code span} vertically. */
    public static Box radical(double size, double span, Metrics m) {
        Box b = new Box(Kind.RADICAL);
        b.glyph = "\u221a";
        b.size = size;
        b.width = 0.55 * size;
        b.height = span;
        b.depth = 0;
        return b;
    }

    /** Placed {@code child} at offset {@code (dx, dy)} from this box's origin. */
    public Box add(Box child, double dx, double dy) {
        child.x = dx;
        child.y = dy;
        children.add(child);
        return this;
    }

    /** Recomputes {@link #height}/{@link #depth} from the placed children. */
    public Box boundsFromChildren() {
        double h = 0;
        double d = 0;
        for (Box c : children) {
            h = Math.max(h, c.y + c.height);
            d = Math.max(d, c.depth - c.y);
        }
        height = h;
        depth = d;
        return this;
    }
}
