package calc.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class Vector3Test {

    static final double TOL = 1e-12;

    @Test
    void addSubAndScalar() {
        Vector3 a = new Vector3(1, 2, 3);
        Vector3 b = new Vector3(4, 5, 6);
        assertEquals(new Vector3(5, 7, 9), a.add(b));
        assertEquals(new Vector3(-3, -3, -3), a.sub(b));
        assertEquals(new Vector3(2, 4, 6), a.scale(2));
    }

    @Test
    void dotAndCross() {
        Vector3 a = new Vector3(1, 2, 3);
        Vector3 b = new Vector3(4, 5, 6);
        assertEquals(32.0, a.dot(b), TOL);
        assertEquals(new Vector3(-3, 6, -3), a.cross(b));
        assertEquals(new Vector3(0, 0, 1), new Vector3(1, 0, 0).cross(new Vector3(0, 1, 0)));
    }

    @Test
    void normAndUnit() {
        assertEquals(5.0, new Vector3(3, 4).norm(), TOL);
        Vector3 u = new Vector3(3, 4).unit();
        assertEquals(0.6, u.get(0), TOL);
        assertEquals(0.8, u.get(1), TOL);
        assertEquals(1.0, u.norm(), TOL);
    }

    @Test
    void angleBetween() {
        assertEquals(Math.PI / 2, new Vector3(1, 0).angle(new Vector3(0, 1)), TOL);
        assertEquals(0.0, new Vector3(2, 2).angle(new Vector3(3, 3)), TOL);
    }

    @Test
    void dimensionGuard() {
        assertThrows(CalcException.class, () -> new Vector3(1, 0).cross(new Vector3(1, 0, 0)));
        assertThrows(CalcException.class, () -> new Vector3(1, 2).dot(new Vector3(1, 2, 3)));
        assertThrows(CalcException.class, () -> new Vector3(1));
    }
}
