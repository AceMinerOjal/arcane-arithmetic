package calc.math;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import calc.engine.display.DisplayNode;

/**
 * Structural caret navigation over a laid-out math expression, modelled on the
 * way GeoGebra's math field (MathQuill) moves its cursor.
 *
 * <p>Movement is expressed purely in terms of <em>source indices</em> into the
 * linear expression, so the editable line keeps its simple
 * {@code string + int cursor} model: the navigator only chooses which index a
 * key should move to.
 *
 * <ul>
 *   <li>{@link #left}/{@link #right} step between the meaningful caret positions
 *       in reading order, so prefix tokens such as {@code sqrt(} or the
 *       {@code ^}/{@code _}/{@code /} operators are crossed in a single press
 *       instead of one character at a time.</li>
 *   <li>{@link #up}/{@link #down} move between vertically stacked parts of a
 *       construct (fraction numerator/denominator, power base/exponent,
 *       subscript, big-operator limits), picking the horizontally nearest
 *       position, exactly like MathQuill's {@code moveUpDown}.</li>
 *   <li>{@link #EDGE} is returned when there is nowhere to go in that
 *       direction, so the caller can fall back to input history at the top and
 *       bottom of the field.</li>
 * </ul>
 *
 * <p>Kept in the engine (no Android) so the whole model is unit-testable with
 * plain metrics.
 */
public final class CaretNav {

    /** Returned when the caret cannot move further in the requested direction. */
    public static final int EDGE = -1;

    /** A vertical relation: pressing up/down from {@code lower} goes to {@code upper}. */
    private record Relation(int depth, DisplayNode upper, DisplayNode lower,
                            int outerStart, int outerEnd) {
    }

    private final CaretPositions map;
    private final int len;
    private final List<Integer> slots;
    private final boolean[] isSlot;
    private final List<Relation> relations;
    private final DisplayNode tree;

    private CaretNav(CaretPositions map, List<Integer> slots, boolean[] isSlot,
            List<Relation> relations, DisplayNode tree) {
        this.map = map;
        this.len = map.length() - 1;
        this.slots = slots;
        this.isSlot = isSlot;
        this.relations = relations;
        this.tree = tree;
    }

    /** Builds the navigator for a display {@code tree} laid out as {@code map}. */
    public static CaretNav of(DisplayNode tree, CaretPositions map) {
        TreeSet<Integer> set = new TreeSet<>();
        collect(tree, set);
        set.add(0);
        List<Integer> slots = new ArrayList<>(set);
        boolean[] isSlot = new boolean[map.length()];
        for (int s : slots) {
            if (s >= 0 && s < isSlot.length) {
                isSlot[s] = true;
            }
        }
        List<Relation> relations = new ArrayList<>();
        relations(tree, 0, relations);
        return new CaretNav(map, slots, isSlot, relations, tree);
    }

    // ------------------------------------------------------------- source slots

    private static void collect(DisplayNode n, TreeSet<Integer> out) {
        if (n == null) {
            return;
        }
        if (n instanceof DisplayNode.Text t) {
            for (int k = 0; k <= t.text().length(); k++) {
                out.add(t.start() + k);
            }
        } else if (n instanceof DisplayNode.Fn f) {
            // A function name is one element: only its two edges are caret stops,
            // so a single press steps over "sin(" rather than each letter.
            out.add(f.start());
            out.add(f.end());
        } else if (n instanceof DisplayNode.CubeIndex c) {
            // No source characters: a single edge stop, never an interior one.
            out.add(c.start());
        } else if (n instanceof DisplayNode.Row r) {
            for (DisplayNode p : r.parts()) {
                collect(p, out);
            }
        } else if (n instanceof DisplayNode.Group g) {
            out.add(g.start());
            collect(g.inner(), out);
            out.add(g.end());
        } else if (n instanceof DisplayNode.Delimited d) {
            out.add(d.start());
            collect(d.inner(), out);
            out.add(d.end());
        } else if (n instanceof DisplayNode.Frac f) {
            collect(f.numerator(), out);
            collect(f.denominator(), out);
        } else if (n instanceof DisplayNode.Pow pw) {
            collect(pw.base(), out);
            collect(pw.exponent(), out);
        } else if (n instanceof DisplayNode.Sub s) {
            collect(s.base(), out);
            collect(s.index(), out);
        } else if (n instanceof DisplayNode.Root r) {
            out.add(r.start());
            if (r.index() != null) {
                collect(r.index(), out);
            }
            collect(r.radicand(), out);
            out.add(r.end());
        } else if (n instanceof DisplayNode.BigOp b) {
            out.add(b.start());
            for (DisplayNode a : b.args()) {
                collect(a, out);
            }
            out.add(b.end());
        } else if (n instanceof DisplayNode.Sci sc) {
            collect(sc.mantissa(), out);
            collect(sc.exponent(), out);
        }
    }

    private static void relations(DisplayNode n, int depth, List<Relation> out) {
        if (n == null) {
            return;
        }
        if (n instanceof DisplayNode.Row r) {
            for (DisplayNode p : r.parts()) {
                relations(p, depth, out);
            }
        } else if (n instanceof DisplayNode.Group g) {
            relations(g.inner(), depth + 1, out);
        } else if (n instanceof DisplayNode.Delimited d) {
            relations(d.inner(), depth + 1, out);
        } else if (n instanceof DisplayNode.Frac f) {
            relations(f.numerator(), depth + 1, out);
            relations(f.denominator(), depth + 1, out);
            out.add(new Relation(depth, f.numerator(), f.denominator(), f.start(), f.end()));
        } else if (n instanceof DisplayNode.Pow pw) {
            relations(pw.base(), depth + 1, out);
            relations(pw.exponent(), depth + 1, out);
            out.add(new Relation(depth, pw.exponent(), pw.base(), pw.start(), pw.end()));
        } else if (n instanceof DisplayNode.Sub s) {
            relations(s.base(), depth + 1, out);
            relations(s.index(), depth + 1, out);
            out.add(new Relation(depth, s.base(), s.index(), s.start(), s.end()));
        } else if (n instanceof DisplayNode.Root r) {
            if (r.index() != null) {
                relations(r.index(), depth + 1, out);
            }
            relations(r.radicand(), depth + 1, out);
        } else if (n instanceof DisplayNode.BigOp b) {
            List<DisplayNode> args = b.args();
            for (DisplayNode a : args) {
                relations(a, depth + 1, out);
            }
            DisplayNode sub = null;
            DisplayNode sup = null;
            if (args.size() >= 4) {
                sub = args.get(2);
                sup = args.get(3);
            } else if (args.size() == 3) {
                sub = args.get(1);
                sup = args.get(2);
            }
            if (sub != null && sup != null) {
                out.add(new Relation(depth, sup, sub, b.start(), b.end()));
            }
        } else if (n instanceof DisplayNode.Sci sc) {
            relations(sc.mantissa(), depth + 1, out);
            relations(sc.exponent(), depth + 1, out);
            out.add(new Relation(depth, sc.exponent(), sc.mantissa(), sc.start(), sc.end()));
        }
    }

    // ------------------------------------------------------------- public moves

    /** Previous caret position, or {@link #EDGE}. */
    public int left(int index) {
        int pos = positionOf(snapIndex(index));
        return pos <= 0 ? EDGE : slots.get(pos - 1);
    }

    /** Next caret position, or {@link #EDGE}. */
    public int right(int index) {
        int pos = positionOf(snapIndex(index));
        return pos < 0 || pos >= slots.size() - 1 ? EDGE : slots.get(pos + 1);
    }

    /** Creates the whole line's start. */
    public int home() {
        return slots.isEmpty() ? 0 : slots.get(0);
    }

    /** Creates the whole line's end. */
    public int end() {
        return slots.isEmpty() ? 0 : slots.get(slots.size() - 1);
    }

    /** Structural move up, or {@link #EDGE}. */
    public int up(int index) {
        return vertical(index, true);
    }

    /** Structural move down, or {@link #EDGE}. */
    public int down(int index) {
        return vertical(index, false);
    }

    /**
     * The source range {@code [from, to)} a <em>backward delete</em> at
     * {@code cursor} should remove, or {@code null} to delete a single character.
     *
     * <p>Function names are one element: with the caret just after {@code sin}
     * (or {@code sin()}) the whole token goes in one press, matching the way the
     * caret crosses it in a single press. Everything else keeps the ordinary
     * one-character behaviour.
     */
    public int[] deleteRange(int cursor) {
        if (cursor <= 0 || tree == null) {
            return null;
        }
        return functionEndingAt(tree, cursor);
    }

    /**
     * If a function name ends exactly at {@code cursor}, the range to delete:
     * just the name, extended through the following parenthesis group when that
     * group is the still-empty auto-inserted {@code ()}.
     */
    private static int[] functionEndingAt(DisplayNode n, int cursor) {
        if (n == null) {
            return null;
        }
        if (n instanceof DisplayNode.Fn f) {
            return f.end() == cursor ? new int[] {f.start(), f.end()} : null;
        }
        if (n instanceof DisplayNode.Row r) {
            List<DisplayNode> parts = r.parts();
            for (int i = 0; i < parts.size(); i++) {
                DisplayNode child = parts.get(i);
                if (!(child instanceof DisplayNode.Fn f)) {
                    int[] deep = functionEndingAt(child, cursor);
                    if (deep != null) {
                        return deep;
                    }
                    continue;
                }
                DisplayNode next = i + 1 < parts.size() ? parts.get(i + 1) : null;
                if (next instanceof DisplayNode.Group g && isEmpty(g.inner())) {
                    // The caret is either just after the name, or just inside the
                    // empty, auto-inserted "()": both delete the whole call.
                    if (f.end() == cursor || f.end() + 1 == cursor) {
                        return new int[] {f.start(), g.end()};
                    }
                } else if (f.end() == cursor) {
                    return new int[] {f.start(), f.end()};
                }
            }
            return null;
        }
        if (n instanceof DisplayNode.Group g) {
            return functionEndingAt(g.inner(), cursor);
        }
        if (n instanceof DisplayNode.Delimited d) {
            return functionEndingAt(d.inner(), cursor);
        }
        return null;
    }

    private static boolean isEmpty(DisplayNode n) {
        if (n instanceof DisplayNode.Text t) {
            return t.text().isEmpty();
        }
        if (n instanceof DisplayNode.Row r) {
            return r.parts().isEmpty() || r.parts().stream().allMatch(CaretNav::isEmpty);
        }
        return false;
    }

    /** Caret index nearest to a point ({@code x}, {@code baselineY}) used for taps. */
    public int seek(float x, float baselineY) {
        int best = slots.isEmpty() ? 0 : slots.get(0);
        double bestCost = Double.MAX_VALUE;
        for (int s : slots) {
            float sx = map.x(s);
            if (Float.isNaN(sx)) {
                continue;
            }
            float sb = map.baseline(s);
            float sa = map.ascent(s);
            float sd = map.descent(s);
            double center = sb + (sd - sa) / 2.0;
            double cost = Math.abs(sx - x) + 0.4 * Math.abs(center - baselineY);
            if (cost < bestCost) {
                bestCost = cost;
                best = s;
            }
        }
        return best;
    }

    // ------------------------------------------------------------- internals

    private int vertical(int index, boolean upwards) {
        int i = snapIndex(index);
        Relation best = null;
        for (Relation r : relations) {
            boolean candidate;
            if (upwards) {
                candidate = contains(r.lower, i) || i == r.outerStart - 1;
            } else {
                candidate = contains(r.upper, i) || i == r.outerStart - 1;
            }
            if (candidate && (best == null || r.depth > best.depth)) {
                best = r;
            }
        }
        if (best == null) {
            return EDGE;
        }
        DisplayNode target = upwards ? best.upper : best.lower;
        return nearest(target, i);
    }

    private static boolean contains(DisplayNode part, int i) {
        return part != null && part.start() <= i && i <= part.end();
    }

    /** The slot within {@code part} whose x is closest to the caret at {@code from}. */
    private int nearest(DisplayNode part, int from) {
        float fx = map.x(from);
        int a = Math.max(0, part.start());
        int b = Math.min(len, part.end());
        int best = -1;
        double bestDx = Double.MAX_VALUE;
        for (int j = a; j <= b; j++) {
            if (j >= isSlot.length || !isSlot[j]) {
                continue;
            }
            float jx = map.x(j);
            if (Float.isNaN(jx)) {
                continue;
            }
            double dx = Float.isNaN(fx) ? 0 : Math.abs(jx - fx);
            if (dx < bestDx - 1e-4 || (Math.abs(dx - bestDx) <= 1e-4 && (best < 0 || j < best))) {
                bestDx = dx;
                best = j;
            }
        }
        return best < 0 ? snapIndex(part.start()) : best;
    }

    /** Nearest real caret slot to an arbitrary source index. */
    private int snapIndex(int index) {
        if (slots.isEmpty()) {
            return 0;
        }
        if (index <= slots.get(0)) {
            return slots.get(0);
        }
        if (index >= slots.get(slots.size() - 1)) {
            return slots.get(slots.size() - 1);
        }
        if (index < isSlot.length && isSlot[index]) {
            return index;
        }
        // Fall back to the slot whose x is nearest (ties resolve to the lower index).
        float ix = map.x(index);
        int best = slots.get(0);
        double bestDx = Double.MAX_VALUE;
        for (int s : slots) {
            float sx = map.x(s);
            double dx = Float.isNaN(ix) || Float.isNaN(sx) ? Math.abs((double) s - index)
                    : Math.abs(sx - ix);
            if (dx < bestDx - 1e-4) {
                bestDx = dx;
                best = s;
            }
        }
        return best;
    }

    private int positionOf(int slot) {
        int lo = 0;
        int hi = slots.size() - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            int v = slots.get(mid);
            if (v == slot) {
                return mid;
            }
            if (v < slot) {
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return -1;
    }
}
