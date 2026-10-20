package calc.math;

import java.util.ArrayList;
import java.util.List;

import calc.engine.display.DisplayNode;

/**
 * The field tree over a {@link DisplayNode} expression, built once and navigated
 * structurally, exactly as GeoGebra's {@code CursorController} navigates its
 * formula tree.
 *
 * <p>Two node kinds, mirroring GeoGebra's {@code SequenceNode} / {@code InternalNode}:
 *
 * <ul>
 *   <li>A {@link Field} is an ordered list of {@link Item}s the caret walks — the
 *       analogue of a {@code SequenceNode}. Each item boundary is a caret stop, so
 *       an empty field still has exactly one stop (GeoGebra's
 *       {@code CharPlaceholderNode}).</li>
 *   <li>An {@link Item} is either a {@link Leaf} token occupying source
 *       characters, or a {@link Construct} with named sub-{@link Field}s and
 *       declared up/down indices — the analogue of a {@code FunctionNode} with
 *       its {@code Parameter} navigation.</li>
 * </ul>
 *
 * <p>This explicit tree removes the ambiguity of deriving "fields" lazily from
 * source ranges: a caret position is a {@link Field} plus an offset, and
 * {@link #project}/{@link #resolve} bridge to the linear source string the UI and
 * evaluator use.
 */
public final class CaretTree {

    /** An ordered field: the caret addresses it together with an offset. */
    private static final class Field {
        final List<Item> items = new ArrayList<>();
        /** Source range covered by this field (for projection). */
        int start;
        int end;

        int size() {
            return items.size();
        }
    }

    private sealed interface Item permits Leaf, Construct {
        int start();

        int end();
    }

    /** A literal token (number, variable, operator, function name, group bracket). */
    private record Leaf(DisplayNode node, int start, int end) implements Item {
    }

    /** A construct with sub-fields and declared up/down navigation. */
    private static final class Construct implements Item {
        final DisplayNode node;
        final List<Field> fields = new ArrayList<>();
        /** Declared field indices for up/down, or -1 when no vertical move applies. */
        int upIndex = -1;
        int downIndex = -1;
        final int start;
        final int end;

        Construct(DisplayNode node, int start, int end) {
            this.node = node;
            this.start = start;
            this.end = end;
        }

        @Override
        public int start() {
            return start;
        }

        @Override
        public int end() {
            return end;
        }
    }

    private final Field root;
    private final int len;
    private final DisplayNode sourceTree;

    private CaretTree(Field root, int len, DisplayNode sourceTree) {
        this.root = root;
        this.len = len;
        this.sourceTree = sourceTree;
    }

    public static CaretTree of(DisplayNode tree, int sourceLen) {
        Field root = new Field();
        root.start = 0;
        root.end = sourceLen;
        buildInto(root, tree);
        return new CaretTree(root, sourceLen, tree);
    }

    // ------------------------------------------------------------------- build

    /** Appends {@code n} as items of {@code field}, descending rows. */
    private static void buildInto(Field field, DisplayNode n) {
        if (n == null) {
            return;
        }
        if (n instanceof DisplayNode.Row r) {
            for (DisplayNode p : r.parts()) {
                buildInto(field, p);
            }
            return;
        }
        if (n instanceof DisplayNode.CubeIndex) {
            // A drawn marker with no source characters: not a caret item.
            return;
        }
        Construct c = construct(field, n);
        if (c == null) {
            // A function name is one element (crossed in a single press); every
            // other literal exposes one caret stop per character, so digits and
            // operators are walked one at a time.
            if (n instanceof DisplayNode.Text t && t.text().length() > 1) {
                for (int k = 0; k < t.text().length(); k++) {
                    field.items.add(new Leaf(t, t.start() + k, t.start() + k + 1));
                }
            } else {
                field.items.add(new Leaf(n, n.start(), n.end()));
            }
        }
    }

    /** Builds a construct with its sub-fields, or {@code null} for a plain token. */
    private static Construct construct(Field field, DisplayNode n) {
        if (n instanceof DisplayNode.Group g) {
            // A parenthesised group is a single field holding its inner content:
            // the caret can step inside the brackets, which is what a function
            // call such as sin(x) needs. An empty group still gets a stop just
            // inside the opening bracket.
            Construct c = new Construct(n, g.start(), g.end());
            c.fields.add(fieldOf(g.inner(), g.start() + 1));
            field.items.add(c);
            return c;
        }
        if (n instanceof DisplayNode.Delimited d) {
            Construct c = new Construct(n, d.start(), d.end());
            c.fields.add(fieldOf(d.inner(), d.start()));
            field.items.add(c);
            return c;
        }
        if (n instanceof DisplayNode.Frac f) {
            Construct c = new Construct(n, f.start(), f.end());
            c.fields.add(fieldOf(f.numerator()));
            c.fields.add(fieldOf(f.denominator()));
            c.upIndex = 0;
            c.downIndex = 1;
            field.items.add(c);
            return c;
        }
        if (n instanceof DisplayNode.Pow pw) {
            Construct c = new Construct(n, pw.start(), pw.end());
            c.fields.add(fieldOf(pw.base()));
            c.fields.add(fieldOf(pw.exponent()));
            c.upIndex = 1;
            c.downIndex = 0;
            field.items.add(c);
            return c;
        }
        if (n instanceof DisplayNode.Sub s) {
            Construct c = new Construct(n, s.start(), s.end());
            c.fields.add(fieldOf(s.base()));
            c.fields.add(fieldOf(s.index()));
            c.upIndex = 0;
            c.downIndex = 1;
            field.items.add(c);
            return c;
        }
        if (n instanceof DisplayNode.Sci sc) {
            Construct c = new Construct(n, sc.start(), sc.end());
            c.fields.add(fieldOf(sc.mantissa()));
            c.fields.add(fieldOf(sc.exponent()));
            c.upIndex = 1;
            c.downIndex = 0;
            field.items.add(c);
            return c;
        }
        if (n instanceof DisplayNode.Root r) {
            Construct c = new Construct(n, r.start(), r.end());
            boolean hasIndex = r.index() != null && !(r.index() instanceof DisplayNode.CubeIndex);
            if (hasIndex) {
                c.fields.add(fieldOf(r.index()));
                c.upIndex = 1;
                c.downIndex = 0;
            }
            c.fields.add(fieldOf(r.radicand()));
            field.items.add(c);
            return c;
        }
        if (n instanceof DisplayNode.BigOp b) {
            Construct c = new Construct(n, b.start(), b.end());
            for (DisplayNode a : b.args()) {
                c.fields.add(fieldOf(a));
            }
            int[] v = bigOpVertical(b);
            c.upIndex = v[0];
            c.downIndex = v[1];
            field.items.add(c);
            return c;
        }
        return null;
    }

    /** A fresh field holding the items of {@code n}. */
    private static Field fieldOf(DisplayNode n) {
        return fieldOf(n, -1);
    }

    /**
     * A fresh field holding the items of {@code n}. When {@code n} is empty and
     * carries no span of its own (a bare {@code Row[]}), {@code fallback} gives
     * the caret position where the missing content would sit.
     */
    private static Field fieldOf(DisplayNode n, int fallback) {
        Field f = new Field();
        if (n != null) {
            f.start = n.start();
            f.end = n.end();
        }
        buildInto(f, n);
        if (f.items.isEmpty() && fallback >= 0) {
            f.start = fallback;
            f.end = fallback;
        }
        return f;
    }

    /** The up/down field indices for a big operator, as {upIndex, downIndex}. */
    private static int[] bigOpVertical(DisplayNode.BigOp b) {
        List<DisplayNode> args = b.args();
        int n = args.size();
        if ("integral".equals(b.name())) {
            // integral(expr, var, lower, upper): fields 0..3. Up/down move
            // between the two limits, upper (3) above lower (2).
            return n >= 4 ? new int[] {3, 2} : new int[] {-1, -1};
        }
        // sum/prod(expr, var, from, to): up/down move between to (3) and from (2),
        // or between var (1) and from (2) for the three-argument form.
        if (n >= 4) {
            return new int[] {3, 2};
        }
        if (n == 3) {
            return new int[] {2, 1};
        }
        return new int[] {-1, -1};
    }

    // -------------------------------------------------------------- projection

    /** The source index a caret at ({@code field}, {@code offset}) sits at. */
    private int projectField(Field f, int offset) {
        if (offset <= 0) {
            return clamp(f.items.isEmpty() ? f.start : f.items.get(0).start());
        }
        if (offset >= f.items.size()) {
            return clamp(f.items.isEmpty() ? f.end : f.items.get(f.items.size() - 1).end());
        }
        // Between items: the left item's end.
        return clamp(f.items.get(offset - 1).end());
    }

    private int clamp(int i) {
        return Math.max(0, Math.min(len, i));
    }

    /** The canonical source index of an in-field leaf offset (for a leaf field). */
    public int project(FieldPos pos) {
        return projectField(fieldAt(pos), pos.offset());
    }

    /** The last caret offset valid in the field named by the path. */
    public int size(FieldPos pos) {
        return fieldAt(pos).size();
    }

    // ---------------------------------------------------------------- lookup

    /**
     * Resolves a {@link FieldPos} (published as a path of item indices) to the
     * concrete {@link Field}. The path's last entry names the field's item index
     * within its parent; the offset addresses the field itself.
     */
    private Field fieldAt(FieldPos pos) {
        Field f = root;
        List<Integer> path = pos.path();
        for (int i = 0; i < path.size(); i++) {
            int idx = path.get(i);
            if (idx < 0 || idx >= f.items.size()) {
                return f;
            }
            Item item = f.items.get(idx);
            if (!(item instanceof Construct c) || c.fields.isEmpty()) {
                return f;
            }
            // Descend into the field addressed by the next path entry, or field 0.
            int which = (i + 1 < path.size()) ? path.get(i + 1) : 0;
            f = c.fields.get(Math.max(0, Math.min(which, c.fields.size() - 1)));
            // The next path entry selected the field; skip it.
            i++;
        }
        return f;
    }

    // ------------------------------------------------------------------ moves

    /** One structural press to the right (GeoGebra's {@code nextCharacter}). */
    public FieldPos right(FieldPos from) {
        Field f = fieldAt(from);
        int off = from.offset();
        if (off < f.items.size()) {
            Item item = f.items.get(off);
            if (item instanceof Construct c && !c.fields.isEmpty()) {
                // Enter the construct's first field at its start.
                return enter(from.path(), off, c, 0, true);
            }
            return new FieldPos(from.path(), off + 1);
        }
        return step(from, true);
    }

    /** One structural press to the left (GeoGebra's {@code prevCharacter}). */
    public FieldPos left(FieldPos from) {
        Field f = fieldAt(from);
        int off = from.offset();
        if (off > 0) {
            Item item = f.items.get(off - 1);
            if (item instanceof Construct c && !c.fields.isEmpty()) {
                // Enter the construct's last field at its end.
                return enter(from.path(), off - 1, c, c.fields.size() - 1, false);
            }
            return new FieldPos(from.path(), off - 1);
        }
        return step(from, false);
    }

    /**
     * Enters a construct found at {@code itemIndex} in the field named by
     * {@code parentPath}, landing in sub-field {@code fieldIndex}. A forward entry
     * lands at offset 0; a backward entry lands at the field's end.
     */
    private FieldPos enter(List<Integer> parentPath, int itemIndex, Construct c,
            int fieldIndex, boolean atStart) {
        List<Integer> path = new ArrayList<>(parentPath);
        path.add(itemIndex);
        path.add(fieldIndex);
        Field target = c.fields.get(fieldIndex);
        return new FieldPos(List.copyOf(path), atStart ? 0 : target.size());
    }

    /** GeoGebra's {@code nextField}/{@code prevField}: exit to a sibling field. */
    private FieldPos step(FieldPos from, boolean forward) {
        List<Integer> path = from.path();
        if (path.size() < 2) {
            return null; // at the root field boundary
        }
        // Drop the leaf field (last entry); the parent field and our item index
        // are the last two entries.
        List<Integer> parentPath = path.subList(0, path.size() - 2);
        int itemIndex = path.get(path.size() - 2);
        int fieldIndex = path.get(path.size() - 1);
        Field parent = fieldAt(new FieldPos(parentPath, 0));
        int delta = forward ? 1 : -1;
        int fi = fieldIndex + delta;
        if (itemIndex >= 0 && itemIndex < parent.items.size()
                && parent.items.get(itemIndex) instanceof Construct c) {
            if (fi >= 0 && fi < c.fields.size()) {
                // Another field of the same construct: enter it at its edge.
                return enter(parentPath, itemIndex, c, fi, forward);
            }
        }
        // Leave the construct: step to the neighbouring item in the parent field.
        int ni = itemIndex + delta;
        if (ni < 0 || ni >= parent.items.size()) {
            // No sibling item: climb one field. When the parent is the root field
            // the climb itself is the landing position (the line's end/start);
            // deeper climbs continue the search from the parent's edge.
            FieldPos climbed = new FieldPos(parentPath,
                    forward ? parent.items.size() : 0);
            if (parentPath.isEmpty()) {
                return climbed;
            }
            return step(climbed, forward);
        }
        Item sib = parent.items.get(ni);
        if (sib instanceof Construct c && !c.fields.isEmpty()) {
            return enter(parentPath, ni, c, forward ? 0 : c.fields.size() - 1, forward);
        }
        return new FieldPos(parentPath, forward ? ni + 1 : ni);
    }

    /** GeoGebra's {@code upField}: declared up index, else climb and retry. */
    public FieldPos up(FieldPos from) {
        return vertical(from, true);
    }

    /** GeoGebra's {@code downField}: declared down index, else climb and retry. */
    public FieldPos down(FieldPos from) {
        return vertical(from, false);
    }

    private FieldPos vertical(FieldPos from, boolean upwards) {
        List<Integer> path = from.path();
        // Examine each enclosing construct, innermost first.
        for (int level = path.size() - 2; level >= 0; level -= 2) {
            int itemIndex = path.get(level);
            List<Integer> parentPath = path.subList(0, level);
            Field parent = fieldAt(new FieldPos(parentPath, 0));
            if (itemIndex < 0 || itemIndex >= parent.items.size()) {
                continue;
            }
            if (!(parent.items.get(itemIndex) instanceof Construct c)) {
                continue;
            }
            int target = upwards ? c.upIndex : c.downIndex;
            if (target < 0 || target >= c.fields.size()) {
                continue;
            }
            // Skip a construct whose target field is the one the caret currently
            // occupies: pressing up in the numerator must not "move" to the
            // numerator. GeoGebra avoids this by moving from the parent node.
            int current = level + 1 < path.size() ? path.get(level + 1) : 0;
            if (current == target) {
                continue;
            }
            List<Integer> np = new ArrayList<>(parentPath);
            np.add(itemIndex);
            np.add(target);
            // GeoGebra moves to offset 0 of the target field.
            return new FieldPos(List.copyOf(np), 0);
        }
        return null;
    }

    // ------------------------------------------------------------ enumeration

    /** Start of the whole line. */
    public FieldPos home() {
        return new FieldPos(List.of(), 0);
    }

    /** End of the whole line. */
    public FieldPos end() {
        return new FieldPos(List.of(), root.size());
    }

    /** Every caret position, in reading order. */
    public List<FieldPos> allPositions() {
        List<FieldPos> out = new ArrayList<>();
        collect(root, List.of(), out);
        return out;
    }

    private void collect(Field f, List<Integer> path, List<FieldPos> out) {
        for (int off = 0; off <= f.size(); off++) {
            out.add(new FieldPos(path, off));
            if (off < f.size() && f.items.get(off) instanceof Construct c) {
                for (int fi = 0; fi < c.fields.size(); fi++) {
                    List<Integer> np = new ArrayList<>(path);
                    np.add(off);
                    np.add(fi);
                    collect(c.fields.get(fi), List.copyOf(np), out);
                }
            }
        }
    }

    /** The field position nearest to a source index (scan, ties to the deepest). */
    public FieldPos resolve(int index) {
        FieldPos best = new FieldPos(List.of(), 0);
        int bestAt = Integer.MIN_VALUE;
        int bestDepth = -1;
        for (FieldPos p : allPositions()) {
            int src = project(p);
            boolean closer = src > bestAt;
            // On the same source index prefer the inner position, so a caret at
            // the end of a power sits in the exponent rather than after the whole
            // construct (both project to the same character).
            boolean deeper = src == bestAt && p.path().size() > bestDepth;
            if (src <= index && (closer || deeper)) {
                bestAt = src;
                bestDepth = p.path().size();
                best = p;
            }
        }
        return best;
    }

    /**
     * Mirrors GeoGebra's {@code moveCaretToClosestValidPoint}: when the caret sits
     * immediately after an empty field marker, it snaps back to sit <em>before</em>
     * it, so a tap near an empty box lands inside it rather than after it.
     */
    public FieldPos snapToPlaceholder(FieldPos pos) {
        Field f = fieldAt(pos);
        int off = pos.offset();
        if (off > 0 && off <= f.items.size() && isEmptyMarker(f.items.get(off - 1))) {
            return new FieldPos(pos.path(), off - 1);
        }
        return pos;
    }

    /** True when an item renders as an empty-field placeholder (all fields empty). */
    private static boolean isEmptyMarker(Item item) {
        if (!(item instanceof Construct c)) {
            return false;
        }
        for (Field sub : c.fields) {
            if (!sub.items.isEmpty()) {
                return false;
            }
        }
        return !c.fields.isEmpty();
    }

    // ------------------------------------------------------------------ delete

    /**
     * The source range {@code [from, to)} a backward delete at {@code cursor}
     * should remove, or {@code null} to delete a single character. A function
     * name is one element, so {@code sin(} or the empty {@code sin()} goes in one
     * press — matching the way the caret crosses it.
     */
    public int[] deleteRange(int cursor) {
        if (cursor <= 0 || sourceTree == null) {
            return null;
        }
        return functionEndingAt(sourceTree, cursor);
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
                if (next instanceof DisplayNode.Group g && isEmptyNode(g.inner())) {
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

    private static boolean isEmptyNode(DisplayNode n) {
        if (n instanceof DisplayNode.Text t) {
            return t.text().isEmpty();
        }
        if (n instanceof DisplayNode.Row r) {
            return r.parts().isEmpty() || r.parts().stream().allMatch(CaretTree::isEmptyNode);
        }
        return false;
    }
}
