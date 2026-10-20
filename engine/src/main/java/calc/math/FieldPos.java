package calc.math;

import java.util.List;

/**
 * A structural caret position over a math expression, modelled on GeoGebra's
 * {@code (currentNode, currentOffset)} pair.
 *
 * <p>GeoGebra's caret is a position in the formula <em>tree</em>: a field (a
 * sequence of children) plus an offset within it. Arcane keeps the linear source
 * string as the storage/evaluation model, so a {@code FieldPos} is the
 * navigation currency and {@link CaretTree#project} maps it back to the source
 * index the UI and evaluator understand.
 *
 * <p>{@code path} holds the child indices from the root down to the leaf field;
 * {@code offset} is the index within that field's child list (and may equal the
 * field's size, i.e. just past its last child — GeoGebra's
 * {@code currentOffset == currentNode.size()} convention).
 */
public record FieldPos(List<Integer> path, int offset) {

    /** The whole line: the root field at {@code offset}. */
    public static FieldPos root(int offset) {
        return new FieldPos(List.of(), offset);
    }

    /** A child field of this position's leaf field, entered at {@code offset}. */
    public FieldPos child(int index, int offset) {
        List<Integer> p = new java.util.ArrayList<>(path);
        p.add(index);
        return new FieldPos(List.copyOf(p), offset);
    }

    public boolean isRoot() {
        return path.isEmpty();
    }

    @Override
    public String toString() {
        return "FieldPos" + path + "@" + offset;
    }
}
