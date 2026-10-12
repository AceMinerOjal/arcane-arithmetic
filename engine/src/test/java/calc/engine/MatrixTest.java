package calc.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MatrixTest {

    private static Matrix m(long[][] v) {
        return Matrix.of(v);
    }

    @Test
    void addSubMul() {
        Matrix a = m(new long[][] {{1, 2}, {3, 4}});
        Matrix b = m(new long[][] {{5, 6}, {7, 8}});
        assertEquals(m(new long[][] {{6, 8}, {10, 12}}), a.add(b));
        assertEquals(m(new long[][] {{-4, -4}, {-4, -4}}), a.sub(b));
        assertEquals(m(new long[][] {{19, 22}, {43, 50}}), a.mul(b));
    }

    @Test
    void determinant() {
        assertEquals(Rational.ofLong(-2), m(new long[][] {{1, 2}, {3, 4}}).det());
        assertEquals(Rational.ofLong(0), m(new long[][] {{1, 2}, {2, 4}}).det());
        assertEquals(Rational.ofLong(-306), m(new long[][] {
                {6, 1, 1}, {4, -2, 5}, {2, 8, 7}}).det());
    }

    @Test
    void inverse() {
        Matrix inv = m(new long[][] {{1, 2}, {3, 4}}).inverse();
        assertEquals(Rational.of(-2, 1), inv.at(0, 0));
        assertEquals(Rational.of(1, 1), inv.at(0, 1));
        assertEquals(Rational.of(3, 2), inv.at(1, 0));
        assertEquals(Rational.of(-1, 2), inv.at(1, 1));
        assertEquals(Matrix.identity(2), m(new long[][] {{1, 2}, {3, 4}}).mul(inv));
    }

    @Test
    void singularInverseThrows() {
        assertThrows(CalcException.class, () -> m(new long[][] {{1, 2}, {2, 4}}).inverse());
    }

    @Test
    void transposeAndPower() {
        Matrix a = m(new long[][] {{1, 2, 3}, {4, 5, 6}});
        assertEquals(m(new long[][] {{1, 4}, {2, 5}, {3, 6}}), a.transpose());
        Matrix b = m(new long[][] {{1, 1}, {0, 1}});
        assertEquals(m(new long[][] {{1, 3}, {0, 1}}), b.pow(3));
        assertEquals(Matrix.identity(2), b.pow(0));
    }

    @Test
    void rref() {
        Matrix r = m(new long[][] {{1, 2, 3}, {4, 5, 6}}).rref();
        assertEquals(Rational.ofLong(1), r.at(0, 0));
        assertEquals(Rational.ofLong(0), r.at(0, 1));
        assertEquals(Rational.ofLong(-1), r.at(0, 2));
        assertEquals(Rational.ofLong(0), r.at(1, 0));
        assertEquals(Rational.ofLong(1), r.at(1, 1));
        assertEquals(Rational.ofLong(2), r.at(1, 2));
    }

    @Test
    void dimensionErrors() {
        assertThrows(CalcException.class,
                () -> m(new long[][] {{1, 2, 3}}).mul(m(new long[][] {{1, 2}, {3, 4}})));
        assertThrows(CalcException.class,
                () -> m(new long[][] {{1, 2, 3}}).det());
    }
}
