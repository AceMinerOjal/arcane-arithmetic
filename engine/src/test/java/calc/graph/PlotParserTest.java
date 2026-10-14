package calc.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** GeoGebra-style graph input detection. */
class PlotParserTest {

    private static void expect(PlotParser.Kind kind, String a, String b, String input) {
        PlotParser.Result r = PlotParser.parse(input);
        assertEquals(kind, r.kind(), input);
        assertEquals(a, r.a(), input);
        assertEquals(b, r.b(), input);
    }

    @Test
    void blankIsNull() {
        assertNull(PlotParser.parse(null));
        assertNull(PlotParser.parse("   "));
    }

    @Test
    void assignmentsAreFunctions() {
        expect(PlotParser.Kind.FUNCTION, "x^2", null, "y=x^2");
        expect(PlotParser.Kind.FUNCTION, "sin(x)", null, "f(x)=sin(x)");
        expect(PlotParser.Kind.FUNCTION, "x^2", null, "g ( x ) = x^2");
        // Upper case and the := spelling are accepted.
        expect(PlotParser.Kind.FUNCTION, "x^2", null, "Y=x^2");
        expect(PlotParser.Kind.FUNCTION, "x^2", null, "f(x):=x^2");
    }

    @Test
    void bareExpressionIsFunction() {
        expect(PlotParser.Kind.FUNCTION, "sin(x)", null, "sin(x)");
        expect(PlotParser.Kind.FUNCTION, "x^2-1", null, "x^2-1");
    }

    @Test
    void polarForms() {
        expect(PlotParser.Kind.POLAR, "2cos(2\u03b8)", null, "r=2cos(2\u03b8)");
        expect(PlotParser.Kind.POLAR, "1+cos(\u03b8)", null, "r(\u03b8)=1+cos(\u03b8)");
        expect(PlotParser.Kind.POLAR, "\u03b8", null, "\u03b8");
    }

    @Test
    void inequalities() {
        expect(PlotParser.Kind.INEQUALITY, "y<x^2", null, "y<x^2");
        expect(PlotParser.Kind.INEQUALITY, "x^2+y^2<=9", null, "x^2+y^2<=9");
    }

    @Test
    void implicitAndVerticalLines() {
        expect(PlotParser.Kind.IMPLICIT, "x^2+y^2=9", null, "x^2+y^2=9");
        // x=... is a vertical line, i.e. an implicit relation.
        expect(PlotParser.Kind.IMPLICIT, "x=2", null, "x=2");
    }

    @Test
    void parametricNeedsT() {
        expect(PlotParser.Kind.PARAMETRIC, "cos(t)", "sin(t)", "(cos(t),sin(t))");
        expect(PlotParser.Kind.PARAMETRIC, "t^2", "t", "(t^2, t)");
    }
}
