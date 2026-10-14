package calc.app.graph;

import calc.graph.PlotParser;

/**
 * A parsed graph input line: its detected {@link GraphSeries.Kind} and the raw
 * sub-expressions to plot. The actual GeoGebra-style detection lives in the
 * engine ({@link PlotParser}) so it can be unit-tested; this type only maps the
 * engine's kind onto the UI's {@link GraphSeries.Kind}.
 */
public record PlotInput(GraphSeries.Kind kind, String a, String b) {

    public static PlotInput parse(String raw) {
        PlotParser.Result r = PlotParser.parse(raw);
        if (r == null) {
            return null;
        }
        return new PlotInput(map(r.kind()), r.a(), r.b());
    }

    private static GraphSeries.Kind map(PlotParser.Kind k) {
        return switch (k) {
            case FUNCTION -> GraphSeries.Kind.FUNCTION;
            case IMPLICIT -> GraphSeries.Kind.IMPLICIT;
            case INEQUALITY -> GraphSeries.Kind.INEQUALITY;
            case PARAMETRIC -> GraphSeries.Kind.PARAMETRIC;
            case POLAR -> GraphSeries.Kind.POLAR;
        };
    }

    /** Short human-readable kind, shown next to the plot swatch. */
    public String kindName() {
        return switch (kind) {
            case FUNCTION -> "y = f(x)";
            case IMPLICIT -> "implicit";
            case INEQUALITY -> "inequality";
            case PARAMETRIC -> "parametric";
            case POLAR -> "polar r(\u03b8)";
        };
    }

    /** GeoGebra-style label used in the legend, table and analysis output. */
    public String label() {
        return switch (kind) {
            case FUNCTION -> "y=" + a;
            case IMPLICIT, INEQUALITY -> a;
            case PARAMETRIC -> "x=" + a + ", y=" + b;
            case POLAR -> "r=" + a;
        };
    }
}
