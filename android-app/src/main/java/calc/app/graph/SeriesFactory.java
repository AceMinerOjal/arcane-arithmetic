package calc.app.graph;

import calc.engine.Environment;
import calc.graph.Expression;
import calc.graph.Relations;

/** Compiles a parsed {@link PlotInput} into a sampleable {@link GraphSeries}. */
public final class SeriesFactory {

    private SeriesFactory() {
    }

    public static GraphSeries build(PlotInput in, int color, Environment env) {
        if (in == null) {
            return null;
        }
        try {
            switch (in.kind()) {
                case FUNCTION -> {
                    return new GraphSeries(GraphSeries.Kind.FUNCTION, color,
                            new Expression(in.a(), env), null, false, "y=" + in.a());
                }
                case IMPLICIT -> {
                    return new GraphSeries(GraphSeries.Kind.IMPLICIT, color,
                            Relations.implicit(in.a(), env), null, false, in.a());
                }
                case INEQUALITY -> {
                    Relations.Relation rel = Relations.relation(in.a(), env);
                    return new GraphSeries(GraphSeries.Kind.INEQUALITY, color,
                            rel.g(), null, rel.shadePositive(), in.a());
                }
                case PARAMETRIC -> {
                    return new GraphSeries(GraphSeries.Kind.PARAMETRIC, color,
                            new Expression(in.a(), env), new Expression(in.b(), env), false,
                            "(" + in.a() + ", " + in.b() + ")");
                }
                case POLAR -> {
                    return new GraphSeries(GraphSeries.Kind.POLAR, color,
                            new Expression(in.a(), env), null, false, "r=" + in.a());
                }
                default -> {
                    return null;
                }
            }
        } catch (RuntimeException e) {
            return null;
        }
    }
}
