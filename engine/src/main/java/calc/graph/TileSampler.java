package calc.graph;

import calc.engine.Angles;

import java.util.ArrayList;
import java.util.List;

/**
 * Helper for running one series' sampling across a worker pool (guide section
 * 7, threading note). It only describes how to split and how to merge; the UI
 * decides what runs where. Tiling is designed so the merged output is
 * behaviourally identical to a single pass:
 *
 * <ul>
 *   <li>implicit contours and inequality masks split by coarse cell rows; cells
 *       are disjoint across bands and share vertex rows, so a concatenated
 *       result reproduces {@code Sampler.implicit}/{@code implicitAndRegion}
 *       exactly;</li>
 *   <li>function curves split by pixel columns with the boundary column shared;</li>
 *   <li>parametric/polar curves split their parameter range, keeping each band's
 *       minimum chord count proportional to the whole so the sampling density
 *       (and therefore the pixel-driven refinement) stays uniform.</li>
 * </ul>
 */
public final class TileSampler {

    private TileSampler() {
    }

    /**
     * Background worker count: one fewer than the hardware cores, never less
     * than one, so the UI thread always keeps a core to itself.
     */
    public static int workerCount() {
        return Math.max(1, Runtime.getRuntime().availableProcessors() - 1);
    }

    /** Tile bounds for pixel columns {@code [0, width]}: {@code tiles + 1} ends. */
    public static int[] columnBounds(int width, int tiles) {
        int[] b = new int[Math.max(1, tiles) + 1];
        b[0] = 0;
        b[b.length - 1] = width;
        for (int t = 1; t < b.length - 1; t++) {
            b[t] = width * t / (b.length - 1);
        }
        return b;
    }

    /** Tile bounds for a parameter range {@code [t0, t1]}: {@code tiles + 1} ends. */
    public static double[] rangeBounds(double t0, double t1, int tiles) {
        int n = Math.max(1, tiles);
        double[] b = new double[n + 1];
        for (int t = 0; t <= n; t++) {
            b[t] = t0 + (t1 - t0) * t / n;
        }
        return b;
    }

    /** Tile bounds for coarse cell rows {@code [0, gh)}: {@code tiles + 1} ends. */
    public static int[] rowBounds(int gh, int tiles) {
        return columnBounds(gh, tiles);
    }

    /** Ordered concatenation of per-tile segment lists. */
    public static List<Sampler.Segment> merge(List<List<Sampler.Segment>> parts) {
        int total = 0;
        for (List<Sampler.Segment> p : parts) {
            total += p.size();
        }
        List<Sampler.Segment> out = new ArrayList<>(total);
        for (List<Sampler.Segment> p : parts) {
            out.addAll(p);
        }
        return out;
    }

    /** Row-wise concatenation of per-band inequality masks into one full mask. */
    public static boolean[][] mergeMask(List<boolean[][]> bands, int gw) {
        int gh = 0;
        for (boolean[][] b : bands) {
            gh += b.length;
        }
        boolean[][] out = new boolean[gh][gw];
        int row = 0;
        for (boolean[][] b : bands) {
            for (boolean[] r : b) {
                out[row++] = r;
            }
        }
        return out;
    }

    // --- Single-threaded tiled conveniences (used by the engine tests to show
    // --- tiled == whole; the app fans the bands out across its own pool). ---

    public static List<Sampler.Segment> function(Expression f, GraphWindow w, int width, int tiles) {
        int[] b = columnBounds(width, tiles);
        List<List<Sampler.Segment>> parts = new ArrayList<>();
        for (int t = 0; t < b.length - 1; t++) {
            parts.add(Sampler.functionBand(f, w, width, b[t], b[t + 1]));
        }
        return merge(parts);
    }

    public static List<Sampler.Segment> parametric(Expression fx, Expression fy,
                                                   double t0, double t1,
                                                   GraphWindow w, int width, int height,
                                                   int tiles) {
        double[] b = rangeBounds(t0, t1, tiles);
        List<List<Sampler.Segment>> parts = new ArrayList<>();
        for (int t = 0; t < b.length - 1; t++) {
            int bandMin = bandMinSamples(width, tiles);
            parts.add(Sampler.parametricBand(fx, fy, b[t], b[t + 1], w, width, height, bandMin));
        }
        return merge(parts);
    }

    public static List<Sampler.Segment> polar(Expression fr, Angles.Unit unit,
                                              double t0, double t1,
                                              GraphWindow w, int width, int height,
                                              int tiles) {
        double[] b = rangeBounds(t0, t1, tiles);
        List<List<Sampler.Segment>> parts = new ArrayList<>();
        for (int t = 0; t < b.length - 1; t++) {
            int bandMin = bandMinSamples(width, tiles);
            parts.add(Sampler.polarBand(fr, unit, b[t], b[t + 1], w, width, height, bandMin));
        }
        return merge(parts);
    }

    /**
     * Minimum chords per parameter band that preserves roughly the whole-range
     * density ({@code Sampler.minSamplesFor}); with a single tile this equals
     * the single-pass count exactly.
     */
    public static int bandMinSamples(int width, int tiles) {
        return Math.max(16, Sampler.minSamplesFor(width) / Math.max(1, tiles));
    }

    public static Sampler.Sample implicit(Expression g, boolean shadePositive,
                                          GraphWindow w, int gw, int gh, int depth, int tiles) {
        int[] b = rowBounds(gh, tiles);
        List<List<Sampler.Segment>> parts = new ArrayList<>();
        List<boolean[][]> bands = new ArrayList<>();
        for (int t = 0; t < b.length - 1; t++) {
            Sampler.Sample s =
                    Sampler.implicitAndRegionBand(g, shadePositive, w, gw, gh, depth, b[t], b[t + 1]);
            parts.add(s.segments());
            bands.add(s.mask());
        }
        return new Sampler.Sample(merge(parts), mergeMask(bands, gw));
    }
}