package calc.engine;

import calc.engine.ast.Node;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Golden tests sourced from the MathDA CalcES guides (guide section 9).
 * Columns: expression, result kind (rat|dec), expected, angle unit.
 */
class GoldenTest {

    static final double TOL = 1e-9;

    @Test
    void allGoldenRows() throws Exception {
        InputStream in = getClass().getResourceAsStream("/golden.csv");
        assertNotNull(in, "golden.csv must exist on the test classpath");
        int count = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String header = reader.readLine();
            assertTrue(header.startsWith("expr,"), "unexpected header: " + header);
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] cols = line.strip().split(",");
                assertEquals(4, cols.length, "bad golden row: " + line);
                count++;
                String expr = cols[0];
                String kind = cols[1];
                String expected = cols[2];
                Angles.Unit unit = Angles.Unit.valueOf(cols[3]);

                Environment env = new Environment();
                env.setAngleUnit(unit);
                Number n = Engine.calculate(expr, env);

                if (kind.equals("rat")) {
                    assertEquals(Rational.parse(expected), n, "golden rat: " + expr);
                } else {
                    assertEquals(Double.parseDouble(expected), n.toDecimal(), TOL, "golden dec: " + expr);
                }
            }
        }
        assertTrue(count >= 12, "expected several golden rows, got " + count);
    }

    @Test
    void parserCorrectnessSpotChecks() {
        // 991EX semantics locked in stone.
        Environment env = new Environment();
        Node a = new Parser(new Lexer("2^3^2").lex()).parse();
        assertEquals(512.0, a.eval(env).toDecimal(), TOL);

        Node b = new Parser(new Lexer("-2^2").lex()).parse();
        assertEquals(-4.0, b.eval(env).toDecimal(), TOL);

        Node c = new Parser(new Lexer("2^-2").lex()).parse();
        assertEquals(Rational.of(1, 4), c.eval(env));

        Node d = new Parser(new Lexer("1/2π").lex()).parse();
        assertEquals(1.5707963267948966, d.eval(env).toDecimal(), TOL);
    }
}