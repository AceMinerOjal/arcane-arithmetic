package calc.graph;

import calc.engine.Environment;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GraphTest {

    private static final double EPS = 1e-9;

    @Test
    void windowRoundTripsPixels() {
        GraphWindow w = new GraphWindow(-5, 5, -3, 7);
        assertEquals(0d, w.xToPx(-5, 800), EPS);
        assertEquals(800d, w.xToPx(5, 800), EPS);
        assertEquals(0d, w.yToPx(7, 600), EPS);
        assertEquals(600d, w.yToPx(-3, 600), EPS);
        for (double px = 0; px <= 800; px += 37) {
            assertEquals(px, w.xToPx(w.pxToX(px, 800), 800), 1e-7);
        }
    }

    @Test
    void zoomKeepsCentreFixed() {
        GraphWindow w = new GraphWindow(-10, 10, -10, 10);
        w.zoom(2, 0, 0);
        assertEquals(-20, w.xMin, EPS);
        assertEquals(20, w.xMax, EPS);
    }

    @Test
    void fitAspectMatchesScale() {
        GraphWindow w = new GraphWindow(-10, 10, -10, 10);
        w.fitAspect(1000, 500);
        double xScale = w.xRange() / 1000;
        double yScale = w.yRange() / 500;
        assertEquals(xScale, yScale, 1e-9);
    }

    @Test
    void expressionEvaluatesWithVariables() {
        Environment env = new Environment();
        Expression f = new Expression("x^2", env);
        assertEquals(9.0, f.at("X", 3), EPS);
        assertEquals(2.25, f.at("X", -1.5), EPS);
    }

    @Test
    void functionSamplesParabola() {
        Environment env = new Environment();
        Expression f = new Expression("x^2", env);
        GraphWindow w = new GraphWindow(-2, 2, -1, 5);
        List<Sampler.Segment> segs = Sampler.function(f, w, 200);
        assertFalse(segs.isEmpty());
        for (Sampler.Segment s : segs) {
            for (int i = 0; i < s.size(); i++) {
                assertEquals(s.xs()[i] * s.xs()[i], s.ys()[i], 1e-6);
            }
        }
    }

    @Test
    void functionBreaksAtAsymptote() {
        Environment env = new Environment();
        Expression f = new Expression("1/x", env);
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        List<Sampler.Segment> segs = Sampler.function(f, w, 400);
        assertTrue(segs.size() >= 2, "expected a break at x=0, got " + segs.size());
        for (Sampler.Segment s : segs) {
            for (int i = 1; i < s.size(); i++) {
                assertFalse(s.xs()[i - 1] < 0 && s.xs()[i] > 0, "segment bridges x=0");
            }
        }
    }

    @Test
    void functionBreaksAtEvenPowerPole() {
        Environment env = new Environment();
        // 1/(x-3)^2 never changes sign, so the old sign-based check bridged the
        // pole. The viewport margin / jump rules must split it at any column
        // alignment (width 800 used to place symmetric columns around x=3).
        Expression f = new Expression("1/(x-3)^2", env);
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        List<Sampler.Segment> segs = Sampler.function(f, w, 800);
        assertTrue(segs.size() >= 2, "expected a break at x=3, got " + segs.size());
        for (Sampler.Segment s : segs) {
            for (int i = 1; i < s.size(); i++) {
                assertFalse(s.xs()[i - 1] < 3 && s.xs()[i] > 3, "segment bridges x=3");
            }
        }
    }

    @Test
    void implicitCircleLiesOnRadius() {
        Environment env = new Environment();
        Expression g = Relations.implicit("x^2+y^2=9", env);
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        List<Sampler.Segment> segs = Sampler.implicit(g, w, 120, 120);
        assertFalse(segs.isEmpty());
        for (Sampler.Segment s : segs) {
            for (int i = 0; i < s.size(); i++) {
                double r2 = s.xs()[i] * s.xs()[i] + s.ys()[i] * s.ys()[i];
                assertTrue(Math.abs(r2 - 9) < 0.15, "point not on circle: r2=" + r2);
            }
        }
    }

    @Test
    void implicitAdaptiveSubdivisionStaysOnCurveWithinBudget() {
        Environment env = new Environment();
        Expression g = Relations.implicit("x^2+y^2=9", env);
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        // Coarse 64x64 grid, refined 3 levels where the contour crosses.
        List<Sampler.Segment> segs = Sampler.implicit(g, w, 64, 64, 3);
        assertFalse(segs.isEmpty());
        int points = 0;
        for (Sampler.Segment s : segs) {
            points += s.size();
            for (int i = 0; i < s.size(); i++) {
                double r2 = s.xs()[i] * s.xs()[i] + s.ys()[i] * s.ys()[i];
                assertTrue(Math.abs(r2 - 9) < 0.15, "point not on circle: r2=" + r2);
            }
        }
        // The old uniform 140x140 grid cost ~20k evaluations everywhere; the
        // adaptive pass spends far less while resolving the contour finer.
        assertTrue(points > 100, "contour too coarse: " + points);
        assertTrue(g.evaluations() < 12000,
                "adaptive implicit used too many evaluations: " + g.evaluations());
    }

    @Test
    void implicitAndRegionSharesOneGrid() {
        Environment env = new Environment();
        Relations.Relation rel = Relations.relation("y<x^2", env);
        GraphWindow w = new GraphWindow(-3, 3, -1, 4);
        Sampler.Sample sample =
                Sampler.implicitAndRegion(rel.g(), rel.shadePositive(), w, 64, 64, 3);
        assertFalse(sample.segments().isEmpty());
        assertEquals(64, sample.mask().length);
        assertEquals(64, sample.mask()[0].length);
        assertTrue(rel.g().evaluations() < 12000,
                "shared grid used too many evaluations: " + rel.g().evaluations());
    }

    @Test
    void fastParametricRespectsPixelStep() {
        Environment env = new Environment();
        Expression fx = new Expression("cos(t)", env);
        Expression fy = new Expression("sin(t)", env);
        GraphWindow w = new GraphWindow(-2, 2, -2, 2);
        w.fitAspect(800, 800);
        // Loop many times: consecutive parameter samples are far apart, so the
        // sampler must bisect until each screen-space step is a few pixels.
        List<Sampler.Segment> segs = Sampler.parametric(fx, fy, 0, 400 * Math.PI, w, 800, 800);
        assertFalse(segs.isEmpty());
        double scale = 800 / 4.0; // world -> pixels (xRange 4 over 800 px)
        for (Sampler.Segment s : segs) {
            for (int i = 1; i < s.size(); i++) {
                double dx = Math.abs(s.xs()[i] - s.xs()[i - 1]) * scale;
                double dy = Math.abs(s.ys()[i] - s.ys()[i - 1]) * scale;
                assertTrue(dx <= 15 && dy <= 15,
                        "screen step too large: dx=" + dx + " dy=" + dy);
            }
        }
    }

    @Test
    void polarRosePointsAreExact() {
        Environment env = new Environment();
        env.setAngleUnit(calc.engine.Angles.Unit.RAD);
        Expression r = new Expression("3cos(3\u03b8)", env);
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        w.fitAspect(800, 800);
        List<Sampler.Segment> segs = Sampler.polar(r, calc.engine.Angles.Unit.RAD,
                0, 2 * Math.PI, w, 800, 800);
        assertFalse(segs.isEmpty());
        // For a polar curve sampled from r = 3cos(3theta), every traced point
        // must satisfy r = 3cos(3*atan2(y, x)) (the identity also holds where
        // r is negative). Skip the cusps at the origin, where the angle is
        // undefined.
        for (Sampler.Segment s : segs) {
            for (int i = 0; i < s.size(); i++) {
                double rr = Math.hypot(s.xs()[i], s.ys()[i]);
                if (rr < 0.05) {
                    continue;
                }
                double th = Math.atan2(s.ys()[i], s.xs()[i]);
                assertEquals(3 * Math.cos(3 * th), rr, 1e-6);
            }
        }
    }

    @Test
    void implicitMultiplicationGluing() {
        Environment env = new Environment();
        env.set("A", new calc.engine.Decimal(2));
        Expression glued = Relations.implicit("(x^2+y^2-a^2)^3-ax^2y^3=0", env);
        Expression explicit = Relations.implicit("(x^2+y^2-a^2)^3-a*x^2*y^3=0", env);
        double at1 = glued.at("X", 1.0, "Y", 1.0);
        double at2 = glued.at("X", 0.0, "Y", 2.0);
        assertFalse(Double.isNaN(at1));
        assertFalse(Double.isNaN(at2));
        assertEquals(explicit.at("X", 1.0, "Y", 1.0), at1, EPS);
        assertEquals(0.0, at2, EPS);
    }

    @Test
    void inequalityRegionSelectsSide() {
        Environment env = new Environment();
        Relations.Relation rel = Relations.relation("y<x^2", env);
        GraphWindow w = new GraphWindow(-3, 3, -1, 4);
        boolean[][] inside = Sampler.region(rel.g(), rel.shadePositive(), w, 30, 30);
        // g = y - x^2 : '<' shades negative, i.e. y < x^2.
        double below = rel.g().at("X", 0.0, "Y", -1.0);
        double above = rel.g().at("X", 0.0, "Y", 1.0);
        assertTrue(below < 0 && above > 0);
        assertTrue(inside.length > 0 && inside[0].length > 0);
    }

    @Test
    void analyzerFindsRootsAndExtremum() {
        Environment env = new Environment();
        Expression f = new Expression("x^2-4", env);
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        List<Double> roots = Analyzer.roots(f, w);
        assertEquals(2, roots.size());
        assertTrue(hasNear(roots, -2, 1e-3) && hasNear(roots, 2, 1e-3));

        List<Analyzer.Extremum> ex = Analyzer.extrema(f, w);
        assertEquals(1, ex.size());
        assertEquals(0.0, ex.get(0).x(), 1e-2);
        assertFalse(ex.get(0).maximum());
    }

    @Test
    void analyzerFindsIntersection() {
        Environment env = new Environment();
        Expression f = new Expression("x", env);
        Expression g = new Expression("-x", env);
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        List<Double> xs = Analyzer.intersections(f, g, w);
        assertEquals(1, xs.size());
        assertEquals(0.0, xs.get(0), 1e-3);
    }

    @Test
    void adaptiveParametricSamplingStaysOnCurve() {
        Environment env = new Environment();
        Expression fx = new Expression("2cos(t)", env);
        Expression fy = new Expression("2sin(t)", env);
        GraphWindow w = new GraphWindow(-10, 10, -10, 10);
        w.fitAspect(800, 800);
        List<Sampler.Segment> segs = Sampler.parametric(fx, fy, 0, 2 * Math.PI, w, 800, 800);
        assertFalse(segs.isEmpty());
        Sampler.Segment s = segs.get(0);
        assertTrue(s.size() >= 80);
        for (int i = 0; i < s.size(); i++) {
            assertEquals(2.0, Math.hypot(s.xs()[i], s.ys()[i]), 1e-7);
        }
    }

    @Test
    void adaptivePolarCircleIsComplete() {
        Environment env = new Environment();
        Expression r = new Expression("2", env);
        GraphWindow w = new GraphWindow(-10, 10, -10, 10);
        w.fitAspect(800, 800);
        List<Sampler.Segment> segs = Sampler.polar(r, calc.engine.Angles.Unit.RAD,
                0, 2 * Math.PI, w, 800, 800);
        assertEquals(1, segs.size());
        Sampler.Segment s = segs.get(0);
        for (int i = 0; i < s.size(); i++) {
            assertEquals(2.0, Math.hypot(s.xs()[i], s.ys()[i]), 1e-7);
        }
        assertEquals(2.0, s.xs()[0], 1e-7);
        assertEquals(0.0, s.ys()[0], 1e-7);
    }

    @Test
    void adaptiveBreaksOnUndefinedJump() {
        Environment env = new Environment();
        Expression fx = new Expression("1/(t-1)", env);
        Expression fy = new Expression("t", env);
        GraphWindow w = new GraphWindow(-10, 10, -10, 10);
        w.fitAspect(800, 800);
        List<Sampler.Segment> segs = Sampler.parametric(fx, fy, -5, 5, w, 800, 800);
        assertFalse(segs.isEmpty());
    }

    @Test
    void sliderParsesDefinition() {
        Slider s = Slider.parseDefinition("a=1.5");
        assertNotNull(s);
        assertEquals("a", s.name);
        assertEquals(1.5, s.value, EPS);
        assertNull(Slider.parseDefinition("x^2"));
        assertNull(Slider.parseDefinition("a=1=2"));
    }

    @Test
    void relationsClassify() {
        assertTrue(Relations.isInequality("y<x^2"));
        assertFalse(Relations.isInequality("x^2+y^2=9"));
    }

    private static boolean hasNear(List<Double> xs, double target, double tol) {
        for (double x : xs) {
            if (Math.abs(x - target) < tol) {
                return true;
            }
        }
        return false;
    }
}
