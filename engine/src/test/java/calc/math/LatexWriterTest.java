package calc.math;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import calc.engine.display.DisplayBuilder;
import calc.engine.display.math.DisplayToMath;

/**
 * Checks that {@link LatexWriter} turns the calculator's {@link MathNode} tree
 * into LaTeX the bundled renderer understands.
 */
class LatexWriterTest {

    private static String latex(String source) {
        return LatexWriter.write(MathParser.parse(source));
    }

    @Test
    void fraction() {
        assertEquals("\\frac{1}{2}", latex("1/2"));
    }

    @Test
    void powerAndSubscript() {
        assertEquals("{x}^{2}", latex("x^2"));
        assertEquals("{a}_{1}", latex("a_1"));
    }

    @Test
    void squareRootCommand() {
        assertTrue(latex("sqrt(x)").startsWith("\\sqrt{"), latex("sqrt(x)"));
        assertEquals("\\sqrt[3]{x}", latex("sqrt[3]{x}"));
    }

    @Test
    void functionNameIsUprightOperator() {
        assertTrue(latex("sin(x)").startsWith("\\sin"), latex("sin(x)"));
    }

    @Test
    void unknownFunctionNameUsesOperatorname() {
        assertTrue(latex("gcd(x)").contains("\\operatorname{gcd}"),
                latex("gcd(x)"));
    }

    @Test
    void relationsAndSymbolsMapToMacros() {
        assertEquals("\\le", latex("\u2264"));
        assertEquals("\\ge", latex("\u2265"));
        assertEquals("\\neq", latex("\u2260"));
        assertEquals("\\pi", latex("pi"));
        assertEquals("\\infty", latex("\\infty"));
    }

    @Test
    void bigOperatorWithLimits() {
        assertEquals("\\sum_{1}^{n}", latex("\\sum_{1}^{n}"));
        assertEquals("\\int_{a}^{b}", latex("\\int_{a}^{b}"));
    }

    @Test
    void absoluteValueBecomesFence() {
        assertTrue(latex("abs(x)").startsWith("\\left|"), latex("abs(x)"));
    }

    @Test
    void matrixBecomesEnvironment() {
        String s = latex("\\begin{pmatrix}1 & 2 \\\\ 3 & 4\\end{pmatrix}");
        assertTrue(s.contains("\\begin{pmatrix}"), s);
        assertTrue(s.contains("&"), s);
        assertTrue(s.contains("\\\\"), s);
        assertTrue(s.contains("\\end{pmatrix}"), s);
    }

    @Test
    void emptySourceIsEmpty() {
        assertEquals("", latex(""));
    }

    // ------------------------------------------------------- caret marker

    private static final String M = "\\jlmcursor{0}";

    private static String withCaret(String source, int caret) {
        return LatexWriter.writeWithCaret(
                DisplayToMath.convert(DisplayBuilder.build(source)), caret);
    }

    /** Markerless LaTeX over the same {@link DisplayBuilder} path as {@link #withCaret}. */
    private static String displayLatex(String source) {
        return LatexWriter.write(DisplayToMath.convert(DisplayBuilder.build(source)));
    }

    private static int countMarkers(String s) {
        int n = 0;
        int i = 0;
        while ((i = s.indexOf(M, i)) >= 0) {
            n++;
            i += M.length();
        }
        return n;
    }

    @Test
    void markerAlwaysExactlyOnce() {
        for (String src : new String[] {"", "1/2", "12.5", "sqrt(x)+1", "x^2+3x+1"}) {
            for (int caret = 0; caret <= src.length(); caret++) {
                String out = withCaret(src, caret);
                assertEquals(1, countMarkers(out), src + "@" + caret + " -> " + out);
                // Removing the marker must yield exactly the markerless LaTeX,
                // proving the marker never disturbs the glyphs around it.
                assertEquals(displayLatex(src), out.replace(M, ""), src + "@" + caret);
            }
        }
    }

    @Test
    void markerSplitsALiteralToken() {
        assertEquals("1" + M + "2.5", withCaret("12.5", 1));
    }

    @Test
    void markerBetweenIdentifiers() {
        assertEquals("a" + M + "b", withCaret("ab", 1));
    }

    @Test
    void markerAtEndOfNumerator() {
        assertEquals("\\frac{1" + M + "}{2}", withCaret("1/2", 1));
    }

    @Test
    void markerAtStartOfDenominator() {
        assertEquals("\\frac{1}{" + M + "2}", withCaret("1/2", 2));
    }

    @Test
    void markerAtLineStartAndEnd() {
        assertEquals(M + "\\frac{1}{2}", withCaret("1/2", 0));
        // At the end the marker sits just inside the fraction's closing brace.
        assertEquals("\\frac{1}{2" + M + "}", withCaret("1/2", 3));
    }
}
