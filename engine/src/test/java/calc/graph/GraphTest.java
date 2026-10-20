package calc.graph;

import calc.engine.Environment;
import calc.engine.Angles;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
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
    void implicitAvoidsNanPointsAtADomainBoundary() {
        Environment env = new Environment();
        // y = sqrt(x) is undefined for x < 0, so cells straddling x = 0 mix NaN
        // corners with defined ones; no segment endpoint may come out NaN.
        Expression g = new Expression("y-sqrt(x)", env);
        GraphWindow w = new GraphWindow(-4, 4, -4, 4);
        for (int depth : new int[]{0, 3}) {
            List<Sampler.Segment> segs = Sampler.implicit(g, w, 48, 48, depth);
            assertFalse(segs.isEmpty(), "curve should still draw for x > 0 (depth " + depth + ")");
            for (Sampler.Segment s : segs) {
                for (int i = 0; i < s.size(); i++) {
                    assertTrue(Double.isFinite(s.xs()[i]), "non-finite x (depth " + depth + ")");
                    assertTrue(Double.isFinite(s.ys()[i]), "non-finite y (depth " + depth + ")");
                }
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
        assertFalse(sample.fill().isEmpty());
        for (Sampler.Segment poly : sample.fill()) {
            for (int i = 0; i < poly.size(); i++) {
                assertTrue(poly.xs()[i] >= -3 - 1e-9 && poly.xs()[i] <= 3 + 1e-9);
                assertTrue(poly.ys()[i] >= -1 - 1e-9 && poly.ys()[i] <= 4 + 1e-9);
            }
        }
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
    void analyzerDoesNotReportPoleAsRoot() {
        Environment env = new Environment();
        // 1/(x-3) changes sign across x=3 but has no root there.
        Expression f = new Expression("1/(x-3)", env);
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        assertTrue(Analyzer.roots(f, w).isEmpty(),
                "a vertical asymptote must not be reported as a root");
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
    void analyzerFindsImplicitAxisRoots() {
        Environment env = new Environment();
        Expression g = new Expression("x^2+y^2-4", env);
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        List<Double> xr = Analyzer.implicitRootsOnAxisX(g, w);
        assertEquals(2, xr.size(), "circle meets the x-axis at x=+/-2");
        assertTrue(hasNear(xr, -2, 1e-3) && hasNear(xr, 2, 1e-3));
        List<Double> yr = Analyzer.implicitRootsOnAxisY(g, w);
        assertEquals(2, yr.size(), "circle meets the y-axis at y=+/-2");
        assertTrue(hasNear(yr, -2, 1e-3) && hasNear(yr, 2, 1e-3));
    }

    @Test
    void analyzerFindsImplicitCurveIntersections() {
        Environment env = new Environment();
        Expression g1 = new Expression("x^2+y^2-4", env);
        Expression g2 = new Expression("y-x", env);
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        List<Analyzer.Point> pts = Analyzer.curveIntersections(g1, g2, w);
        assertEquals(2, pts.size(), "line y=x cuts the circle twice");
        double s = Math.sqrt(2);
        assertTrue(hasPointNear(pts, s, s, 0.05));
        assertTrue(hasPointNear(pts, -s, -s, 0.05));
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

    @Test
    void conicDetectsCircle() {
        Environment env = new Environment();
        Conic conic = Conic.detect(Relations.implicit("x^2+y^2=9", env));
        assertNotNull(conic);
        assertEquals(Conic.Type.CIRCLE, conic.type());
        assertEquals(0.0, conic.centerX(), 1e-9);
        assertEquals(0.0, conic.centerY(), 1e-9);
        assertEquals(3.0, conic.radius(), 1e-9);
    }

    @Test
    void conicDetectsOffCentreCircle() {
        Environment env = new Environment();
        Conic conic = Conic.detect(Relations.implicit("(x-2)^2+(y+1)^2=5", env));
        assertNotNull(conic);
        assertEquals(Conic.Type.CIRCLE, conic.type());
        assertEquals(2.0, conic.centerX(), 1e-9);
        assertEquals(-1.0, conic.centerY(), 1e-9);
        assertEquals(Math.sqrt(5), conic.radius(), 1e-9);
    }

    @Test
    void conicDetectsEllipse() {
        Environment env = new Environment();
        Conic conic = Conic.detect(Relations.implicit("x^2/9+y^2/4=1", env));
        assertNotNull(conic);
        assertEquals(Conic.Type.ELLIPSE, conic.type());
        // Semi-axes are 3 and 2 (order may swap with the eigenvector pairing);
        // every sampled point must nevertheless satisfy the equation.
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        List<Sampler.Segment> segs = conic.sample(w, 800, 800);
        assertEquals(1, segs.size());
        for (Sampler.Segment s : segs) {
            for (int i = 0; i < s.size(); i++) {
                double x = s.xs()[i];
                double y = s.ys()[i];
                assertEquals(1.0, x * x / 9 + y * y / 4, 1e-9);
            }
        }
    }

    @Test
    void conicDetectsHyperbola() {
        Environment env = new Environment();
        Conic conic = Conic.detect(Relations.implicit("x^2-y^2=1", env));
        assertNotNull(conic);
        assertEquals(Conic.Type.HYPERBOLA, conic.type());
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        List<Sampler.Segment> segs = conic.sample(w, 800, 800);
        assertEquals(2, segs.size(), "two branches");
        for (Sampler.Segment s : segs) {
            for (int i = 0; i < s.size(); i++) {
                double x = s.xs()[i];
                double y = s.ys()[i];
                assertEquals(1.0, x * x - y * y, 1e-6);
            }
        }
    }

    @Test
    void conicDetectsRotatedHyperbola() {
        Environment env = new Environment();
        // x*y = 1 is a rectangular hyperbola about y = x.
        Conic conic = Conic.detect(Relations.implicit("x*y=1", env));
        assertNotNull(conic);
        assertEquals(Conic.Type.HYPERBOLA, conic.type());
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        for (Sampler.Segment s : conic.sample(w, 800, 800)) {
            for (int i = 0; i < s.size(); i++) {
                assertEquals(1.0, s.xs()[i] * s.ys()[i], 1e-6);
            }
        }
    }

    @Test
    void conicRejectsHigherDegreeAndNonPolynomial() {
        Environment env = new Environment();
        env.set("a", new calc.engine.Decimal(2));
        // Heart curve: cubic, must not be mistaken for a conic.
        assertNull(Conic.detect(
                Relations.implicit("(x^2+y^2-a^2)^3-ax^2y^3=0", env)));
        // Transcendental relation.
        assertNull(Conic.detect(Relations.implicit("sin(x)=y", env)));
        // Degenerate: a single point (x^2+y^2=0) and a line pair (x^2-y^2=0).
        assertNull(Conic.detect(Relations.implicit("x^2+y^2=0", env)));
        assertNull(Conic.detect(Relations.implicit("x^2-y^2=0", env)));
        // Parabola: left to marching squares for now.
        assertNull(Conic.detect(Relations.implicit("y^2=x", env)));
    }

    @Test
    void conicSampleMatchesEquationAtEveryPoint() {
        Environment env = new Environment();
        Conic circle = Conic.detect(Relations.implicit("x^2+y^2=9", env));
        GraphWindow w = new GraphWindow(-10, 10, -10, 10);
        List<Sampler.Segment> segs = circle.sample(w, 1080, 1080);
        assertEquals(1, segs.size());
        Sampler.Segment s = segs.get(0);
        assertTrue(s.size() > 50);
        for (int i = 0; i < s.size(); i++) {
            assertEquals(9.0, s.xs()[i] * s.xs()[i] + s.ys()[i] * s.ys()[i], 1e-9);
        }
        // Closed loop: first and last points coincide.
        assertEquals(s.xs()[0], s.xs()[s.size() - 1], 1e-12);
        assertEquals(s.ys()[0], s.ys()[s.size() - 1], 1e-12);
    }

    @Test
    void plotPathClipsToViewportMargin() {
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        Sampler.Segment seg = new Sampler.Segment(
                new double[]{-10, 10}, new double[]{0, 0});
        RecordingSink sink = new RecordingSink();
        PlotPath.build(List.of(seg), w, 100, 100, sink);
        assertTrue(sink.pts.size() >= 2);
        float left = -PlotPath.VIEWPORT_CLIP_MARGIN_PX;
        float right = 100 + PlotPath.VIEWPORT_CLIP_MARGIN_PX;
        for (float[] p : sink.pts) {
            assertTrue(p[0] >= left - 1e-4 && p[0] <= right + 1e-4,
                    "clipped x outside margin: " + p[0]);
        }
        assertEquals(left, sink.pts.get(0)[0], 1e-4);
        assertEquals(right, sink.pts.get(sink.pts.size() - 1)[0], 1e-4);
    }

    @Test
    void plotPathDecimatesSubPixelPoints() {
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        double[] xs = new double[50];
        double[] ys = new double[50];
        for (int i = 0; i < 50; i++) {
            xs[i] = i * 0.0001; // far below MIN_PIXEL_DISTANCE on a 100px view
        }
        RecordingSink sink = new RecordingSink();
        PlotPath.build(List.of(new Sampler.Segment(xs, ys)), w, 100, 100, sink);
        assertEquals(1, sink.pts.size(), "sub-pixel run should collapse to one point");
        assertTrue(sink.moves.get(0), "first point is a moveTo");
    }

    @Test
    void plotPathBreaksWhenCurveLeavesViewport() {
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        Sampler.Segment seg = new Sampler.Segment(
                new double[]{0, 0, 1}, new double[]{0, 100, 0});
        RecordingSink sink = new RecordingSink();
        PlotPath.build(List.of(seg), w, 100, 100, sink);
        assertEquals(2, sink.moveCount(), "curve leaving and re-entering starts a new subpath");
    }

    @Test
    void regionRunsMergesHorizontalSpans() {
        boolean[][] mask = {
                {false, true, true, false},
                {true, true, true, true},
                {false, false, false, false},
                {false, true, false, true},
        };
        int[] runs = Sampler.regionRuns(mask);
        assertArrayEquals(new int[]{0, 1, 2, 1, 0, 3, 3, 1, 1, 3, 3, 3}, runs);
    }

    @Test
    void regionRunsHandlesEmptyMask() {
        assertEquals(0, Sampler.regionRuns(new boolean[0][0]).length);
        assertEquals(0, Sampler.regionRuns(new boolean[][]{{false, false}}).length);
    }

    @Test
    void environmentCopyIsDeep() {
        Environment env = new Environment();
        env.set("A", new calc.engine.Decimal(2));
        env.setAngleUnit(Angles.Unit.RAD);
        env.setDigits(5);
        Environment copy = env.copy();
        copy.set("A", new calc.engine.Decimal(9));
        copy.set("B", new calc.engine.Decimal(1));
        copy.setAngleUnit(Angles.Unit.GRAD);
        copy.setDigits(3);
        assertEquals(2.0, env.get("A").toDecimal(), EPS);
        assertTrue(env.peek("B") == null);
        assertEquals(Angles.Unit.RAD, env.angleUnit());
        assertEquals(5, env.digits());
        assertEquals(9.0, copy.get("A").toDecimal(), EPS);
        assertEquals(Angles.Unit.GRAD, copy.angleUnit());
        assertEquals(3, copy.digits());
    }

    @Test
    void expressionForEnvSharesTreeButNotEnvironment() {
        Environment env = new Environment();
        env.set("A", new calc.engine.Decimal(2));
        Expression f = new Expression("x+a", env);
        Environment worker = env.copy();
        Expression wf = f.forEnv(worker);
        assertEquals(3.0, f.at("X", 1), EPS);     // 1 + a = 3 on the shared env
        assertEquals(5.0, wf.at("X", 3), EPS);    // 3 + a = 5 on the worker env
        // Each at() wrote only to its own environment.
        assertEquals(1.0, env.get("X").toDecimal(), EPS);
        assertEquals(3.0, worker.get("X").toDecimal(), EPS);
        // And both share the identical parsed tree.
        assertEquals(f.at("X", 5), wf.at("X", 5), EPS);
    }

    @Test
    void tiledFunctionMatchesWhole() {
        Environment env = new Environment();
        Expression f = new Expression("x^2", env);
        GraphWindow w = new GraphWindow(-2, 2, -1, 5);
        List<double[]> whole = dedupe(flatten(Sampler.function(f, w, 800)));
        List<double[]> tiled = dedupe(flatten(TileSampler.function(f, w, 800, 3)));
        assertFlattenedEqual(tiled, whole);
    }

    @Test
    void tiledImplicitMatchesWholeExactly() {
        Environment env = new Environment();
        Expression g = Relations.implicit("x^2+y^2=9", env);
        GraphWindow w = new GraphWindow(-5, 5, -5, 5);
        List<Sampler.Segment> whole = Sampler.implicit(g, w, 64, 64, 3);
        List<Sampler.Segment> tiled = TileSampler.implicit(g, false, w, 64, 64, 3, 4).segments();
        assertSegmentsEqual(tiled, whole);
        // Row-band tiling is an exact partition: the concatenated contour must
        // be indistinguishable from the single pass cell for cell.
        assertEquals(whole.size(), tiled.size());
    }

    @Test
    void tiledInequalityMatchesWholeExactly() {
        Environment env = new Environment();
        Relations.Relation rel = Relations.relation("y<x^2", env);
        GraphWindow w = new GraphWindow(-3, 3, -1, 4);
        Sampler.Sample whole =
                Sampler.implicitAndRegion(rel.g(), rel.shadePositive(), w, 40, 40, 2);
        Sampler.Sample tiled =
                TileSampler.implicit(rel.g(), rel.shadePositive(), w, 40, 40, 2, 3);
        assertSegmentsEqual(tiled.segments(), whole.segments());
        assertSegmentsEqual(tiled.fill(), whole.fill());
    }

    @Test
    void tiledParametricSingleTileMatchesWhole() {
        Environment env = new Environment();
        Expression fx = new Expression("cos(t)", env);
        Expression fy = new Expression("sin(t)", env);
        GraphWindow w = new GraphWindow(-2, 2, -2, 2);
        w.fitAspect(800, 800);
        List<Sampler.Segment> whole = Sampler.parametric(fx, fy, 0, 2 * Math.PI, w, 800, 800);
        List<Sampler.Segment> oneTile = TileSampler.parametric(fx, fy, 0, 2 * Math.PI, w, 800, 800, 1);
        assertFlattenedEqual(flatten(oneTile), flatten(whole));
    }

    @Test
    void tiledParametricBandsCoverWholeCurve() {
        Environment env = new Environment();
        Expression fx = new Expression("cos(t)", env);
        Expression fy = new Expression("sin(t)", env);
        GraphWindow w = new GraphWindow(-2, 2, -2, 2);
        w.fitAspect(800, 800);
        List<Sampler.Segment> whole = Sampler.parametric(fx, fy, 0, 2 * Math.PI, w, 800, 800);
        List<Sampler.Segment> tiled = TileSampler.parametric(fx, fy, 0, 2 * Math.PI, w, 800, 800, 3);
        assertFalse(tiled.isEmpty());
        double[] wb = bbox(whole);
        double[] tb = bbox(tiled);
        assertArrayEquals(wb, tb, 1e-6);
        int wholePts = flatCount(whole);
        int tiledPts = flatCount(tiled);
        assertTrue(Math.abs(tiledPts - wholePts) <= Math.max(40, wholePts / 4),
                "band count drifted from whole: " + tiledPts + " vs " + wholePts);
        // Every sampled point lies on the unit circle.
        for (Sampler.Segment s : tiled) {
            for (int i = 0; i < s.size(); i++) {
                assertEquals(1.0, Math.hypot(s.xs()[i], s.ys()[i]), 1e-7);
            }
        }
    }

    @Test
    void tiledBoundsAreCovers() {
        int[] cols = TileSampler.columnBounds(100, 4);
        assertArrayEquals(new int[]{0, 25, 50, 75, 100}, cols);
        int[] rows = TileSampler.rowBounds(97, 3);
        assertEquals(0, rows[0]);
        assertEquals(97, rows[rows.length - 1]);
        assertTrue(rows.length == 4 && rows[1] > 0 && rows[2] > rows[1] && rows[2] < 97);
        double[] rng = TileSampler.rangeBounds(0, 2 * Math.PI, 3);
        assertEquals(0, rng[0], EPS);
        assertEquals(2 * Math.PI, rng[3], EPS);
        assertTrue(rng[1] > 0 && rng[1] < rng[2] && rng[2] < 2 * Math.PI);
    }

    @Test
    void tileWorkerCountLeavesAuiCore() {
        int workers = TileSampler.workerCount();
        int cores = Runtime.getRuntime().availableProcessors();
        assertTrue(workers >= 1);
        assertTrue(workers == Math.max(1, cores - 1));
    }

    // --- tiling helpers -----------------------------------------------------

    private static List<double[]> flatten(List<Sampler.Segment> segs) {
        List<double[]> pts = new ArrayList<>();
        for (Sampler.Segment s : segs) {
            for (int i = 0; i < s.size(); i++) {
                pts.add(new double[]{s.xs()[i], s.ys()[i]});
            }
        }
        return pts;
    }

    /** Removes consecutive duplicate points (seam samples emitted by both tiles). */
    private static List<double[]> dedupe(List<double[]> pts) {
        List<double[]> out = new ArrayList<>();
        for (double[] p : pts) {
            if (out.isEmpty() || out.get(out.size() - 1)[0] != p[0]
                    || out.get(out.size() - 1)[1] != p[1]) {
                out.add(p);
            }
        }
        return out;
    }

    private static void assertFlattenedEqual(List<double[]> a, List<double[]> b) {
        assertEquals(a.size(), b.size());
        for (int i = 0; i < a.size(); i++) {
            assertArrayEquals(a.get(i), b.get(i), 1e-9);
        }
    }

    private static void assertSegmentsEqual(List<Sampler.Segment> a, List<Sampler.Segment> b) {
        assertEquals(a.size(), b.size());
        for (int i = 0; i < a.size(); i++) {
            assertArrayEquals(a.get(i).xs(), b.get(i).xs(), 1e-12);
            assertArrayEquals(a.get(i).ys(), b.get(i).ys(), 1e-12);
        }
    }

    private static int flatCount(List<Sampler.Segment> segs) {
        int n = 0;
        for (Sampler.Segment s : segs) {
            n += s.size();
        }
        return n;
    }

    private static double[] bbox(List<Sampler.Segment> segs) {
        double[] b = {Double.MAX_VALUE, -Double.MAX_VALUE,
                Double.MAX_VALUE, -Double.MAX_VALUE};
        for (Sampler.Segment s : segs) {
            for (int i = 0; i < s.size(); i++) {
                b[0] = Math.min(b[0], s.xs()[i]);
                b[1] = Math.max(b[1], s.xs()[i]);
                b[2] = Math.min(b[2], s.ys()[i]);
                b[3] = Math.max(b[3], s.ys()[i]);
            }
        }
        return b;
    }

    private static final class RecordingSink implements PlotPath.Sink {
        final List<float[]> pts = new ArrayList<>();
        final List<Boolean> moves = new ArrayList<>();

        @Override
        public void moveTo(double x, double y) {
            pts.add(new float[]{(float) x, (float) y});
            moves.add(true);
        }

        @Override
        public void lineTo(double x, double y) {
            pts.add(new float[]{(float) x, (float) y});
            moves.add(false);
        }

        int moveCount() {
            int n = 0;
            for (boolean m : moves) {
                if (m) {
                    n++;
                }
            }
            return n;
        }
    }

    private static boolean hasNear(List<Double> xs, double target, double tol) {
        for (double x : xs) {
            if (Math.abs(x - target) < tol) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasPointNear(List<Analyzer.Point> pts, double x, double y, double tol) {
        for (Analyzer.Point p : pts) {
            if (Math.abs(p.x() - x) < tol && Math.abs(p.y() - y) < tol) {
                return true;
            }
        }
        return false;
    }
}
