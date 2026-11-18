package calc.math;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;

import calc.engine.display.DisplayBuilder;
import calc.engine.display.DisplayNode;

/**
 * Structural caret navigation over the field tree, verifying the GeoGebra
 * movement semantics: one press crosses a construct prefix, left/right enter and
 * exit fields, up/down move to offset 0 of the declared target field and bubble
 * out of nested constructs.
 */
class CaretTreeTest {

    private static CaretTree tree(String s) {
        return CaretTree.of(DisplayBuilder.build(s), s.length());
    }

    /** Sentinel returned by {@link #walk} when a move runs off the end. */
    private static final int EDGE = -1;

    /** The source index the caret at {@code from} moves to after {@code steps}. */
    private static int walk(CaretTree t, FieldPos from, String move, int steps) {
        FieldPos p = from;
        for (int i = 0; i < steps; i++) {
            p = switch (move) {
                case "R" -> t.right(p);
                case "L" -> t.left(p);
                case "U" -> t.up(p);
                case "D" -> t.down(p);
                default -> null;
            };
            if (p == null) {
                return EDGE;
            }
        }
        return p == null ? EDGE : t.project(p);
    }

    // --------------------------------------------------------------- crossing

    @Test
    void onePressCrossesASqrtPrefix() {
        CaretTree t = tree("sqrt(9)");
        // 0..4 are "sqrt(", 5 is "9", 6 is ")".
        assertEquals(5, walk(t, t.home(), "R", 1), "one press crosses the whole prefix");
        assertEquals(6, walk(t, t.home(), "R", 2));
        assertEquals(7, walk(t, t.home(), "R", 3));
        assertEquals(EDGE, walk(t, t.home(), "R", 4));
    }

    @Test
    void onePressCrossesAFunctionName() {
        CaretTree t = tree("sin(x)");
        assertEquals(3, walk(t, t.home(), "R", 1), "the name sin( is one element");
    }

    @Test
    void piIsOneCaretElement() {
        CaretTree t = tree("pi");
        // The caret steps over the whole symbol in one press, like GeoGebra;
        // there is no phantom stop between the "p" and the "i".
        assertEquals(2, walk(t, t.home(), "R", 1));
        assertEquals(EDGE, walk(t, t.home(), "R", 2));
        assertEquals(0, walk(t, t.end(), "L", 1));

        CaretTree two = tree("2pi");
        assertEquals(1, walk(two, two.home(), "R", 1));
        assertEquals(3, walk(two, two.home(), "R", 2), "pi is crossed as one element");
    }

    @Test
    void leftCrossesBackOverThePrefix() {
        CaretTree t = tree("sqrt(9)");
        FieldPos atEnd = t.end();
        assertEquals(6, walk(t, atEnd, "L", 1));
        assertEquals(5, walk(t, atEnd, "L", 2));
        assertEquals(0, walk(t, atEnd, "L", 3), "left returns before the radical");
        assertEquals(EDGE, walk(t, atEnd, "L", 4));
    }

    // ------------------------------------------------------------------ fields

    @Test
    void rightWalksFractionNumeratorThenDenominator() {
        CaretTree t = tree("1/2");
        // numerator 0,1 then denominator 2,3.
        assertEquals(0, walk(t, t.home(), "R", 1));
        assertEquals(1, walk(t, t.home(), "R", 2));
        assertEquals(2, walk(t, t.home(), "R", 3), "the caret exits into the denominator");
        assertEquals(3, walk(t, t.home(), "R", 4));
    }

    @Test
    void upAndDownSwapFractionFieldsAndStopAtTheEdges() {
        CaretTree t = tree("1/2");
        FieldPos den = t.resolve(2);
        assertEquals(0, t.project(t.up(den)), "up from the denominator reaches the numerator");
        assertNull(t.up(t.resolve(0)), "nothing above the numerator");
        assertEquals(2, t.project(t.down(t.resolve(0))), "down reaches the denominator");
        assertNull(t.down(t.resolve(2)), "nothing below the denominator");
    }

    @Test
    void verticalMovesBubbleOutOfNestedConstructs() {
        CaretTree t = tree("(1/2)^3");
        // Numerator is source index 1; the power's exponent is index 6.
        FieldPos numerator = t.resolve(1);
        assertEquals(6, t.project(t.up(numerator)),
                "up from inside the fraction reaches the power's exponent");
    }

    @Test
    void powerSwapsBaseAndExponent() {
        CaretTree t = tree("2^3");
        assertEquals(2, t.project(t.up(t.resolve(0))), "up from the base reaches the exponent");
        assertEquals(0, t.project(t.down(t.resolve(2))), "down returns to the base");
        assertNull(t.up(t.resolve(2)), "nothing above the exponent");
    }

    @Test
    void subscriptSwapsBaseAndIndex() {
        CaretTree t = tree("a_1");
        assertEquals(2, t.project(t.down(t.resolve(0))), "down from the base reaches the index");
        assertEquals(0, t.project(t.up(t.resolve(2))), "up from the index returns to the base");
    }

    @Test
    void sumWalksEachArgumentField() {
        CaretTree t = tree("sum(1,2,3)");
        // args start at 4, 6, 8.
        assertEquals(4, walk(t, t.home(), "R", 1));
        assertEquals(6, walk(t, t.home(), "R", 3));
        assertEquals(8, walk(t, t.home(), "R", 5));
    }

    // ----------------------------------------------------------- empty fields

    @Test
    void anEmptyFractionFieldStillHasACaretStop() {
        CaretTree t = tree("1/");
        // With no denominator the caret can still enter the lower field.
        List<FieldPos> all = t.allPositions();
        boolean hasDenominatorField = all.stream()
                .anyMatch(p -> p.path().size() >= 2 && p.path().get(1) == 1);
        org.junit.jupiter.api.Assertions.assertTrue(hasDenominatorField,
                "the empty denominator keeps a caret stop");
    }

    // ----------------------------------------------------------- projection

    @Test
    void everyPositionProjectsToAValidSourceIndex() {
        for (String s : List.of("1/2", "sqrt(9)", "sin(x)", "sum(1,2,3)",
                "integral(1,2,3,4)", "(1/2)^3", "root(4,16)", "cbrt(8)", "a_1",
                "sin()", "1/", "log()")) {
            CaretTree t = tree(s);
            for (FieldPos p : t.allPositions()) {
                int src = t.project(p);
                org.junit.jupiter.api.Assertions.assertTrue(src >= 0 && src <= s.length(),
                        s + ": " + p + " projected out of range: " + src);
            }
        }
    }

    @Test
    void homeAndEndCoverTheWholeLine() {
        CaretTree t = tree("1/2");
        assertEquals(0, t.project(t.home()));
        assertEquals(3, t.project(t.end()));
    }

    @Test
    void resolveAndProjectRoundTripAtEveryStop() {
        CaretTree t = tree("2^3");
        for (FieldPos p : t.allPositions()) {
            assertEquals(t.project(p), t.project(t.resolve(t.project(p))),
                    "resolve(project(p)) lands on the same source index for " + p);
        }
    }

    @Test
    void distinctPositionsAreDistinct() {
        CaretTree t = tree("(1/2)^3");
        List<FieldPos> all = t.allPositions();
        assertEquals(all.size(), all.stream().distinct().count(),
                "no duplicate structural positions");
        assertNotEquals(0, all.size());
    }

    // ------------------------------------------------------ per-character walk

    @Test
    void literalsExposeOneStopPerCharacter() {
        CaretTree t = tree("123");
        assertEquals(1, walk(t, t.home(), "R", 1), "digits walk one at a time");
        assertEquals(2, walk(t, t.home(), "R", 2));
        assertEquals(3, walk(t, t.home(), "R", 3));
        assertEquals(2, walk(t, t.end(), "L", 1), "left walks back one digit");
    }

    @Test
    void aFunctionNameIsStillOneStop() {
        CaretTree t = tree("sin(2)");
        // sin( is a single element: one press from the start lands after it.
        assertEquals(3, walk(t, t.home(), "R", 1));
    }

    // -------------------------------------------------- function-call fields

    @Test
    void aFunctionCallOpensItsArgumentField() {
        CaretTree t = tree("sin(x)");
        List<FieldPos> all = t.allPositions();
        boolean hasArgumentField = all.stream()
                .anyMatch(p -> p.path().size() >= 2 && t.project(p) == 4);
        org.junit.jupiter.api.Assertions.assertTrue(hasArgumentField,
                "the caret can step inside the call's parentheses");
    }

    @Test
    void anEmptyCallStillHasACaretStopInsideTheBrackets() {
        CaretTree t = tree("sin()");
        // The stop just inside the empty brackets sits at index 4.
        assertEquals(4, t.project(t.resolve(4)),
                "the caret enters the empty sin() argument slot");
    }

    // --------------------------------------------------------------- deletion

    @Test
    void deletingAtAnEmptyCallRemovesTheWholeCall() {
        CaretTree t = tree("sin()");
        assertEquals(List.of(0, 5), range(t, 4), "DEL inside sin() removes sin()");
    }

    @Test
    void deletingAfterARealArgumentRemovesOneCharacter() {
        CaretTree t = tree("sin(2)");
        assertNull(t.deleteRange(t.project(t.resolve(5))),
                "DEL after the argument deletes a single character");
    }

    @Test
    void deletingAfterAFunctionNameRemovesTheName() {
        CaretTree t = tree("sin(2)");
        assertEquals(List.of(0, 3), range(t, 3), "DEL after sin removes the name only");
    }

    /** The delete range at a source index as a two-element list, or null. */
    private static List<Integer> range(CaretTree t, int index) {
        int[] r = t.deleteRange(t.project(t.resolve(index)));
        return r == null ? null : List.of(r[0], r[1]);
    }

    // ----------------------------------------------------- tap placeholder snap

    @Test
    void aTapJustAfterAnEmptyCallSnapsBackToTheBox() {
        CaretTree t = tree("sin()");
        // The position after the whole empty call is []@2; GeoGebra snaps it back
        // to the child before the empty-box placeholder.
        FieldPos after = new FieldPos(List.of(), 2);
        assertEquals(3, t.project(t.snapToPlaceholder(after)),
                "the caret snaps to just before the empty call");
    }

    @Test
    void aFilledCallDoesNotSnap() {
        CaretTree t = tree("sin(2)");
        FieldPos after = new FieldPos(List.of(), 2);
        assertEquals(after, t.snapToPlaceholder(after),
                "nothing snaps when the call has an argument");
    }

    @Test
    void anOrdinaryPositionDoesNotSnap() {
        CaretTree t = tree("1/2");
        for (FieldPos p : t.allPositions()) {
            assertEquals(p, t.snapToPlaceholder(p),
                    "no placeholder means no snap-back: " + p);
        }
    }
}
