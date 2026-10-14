package calc.app.graph;

import calc.engine.Environment;
import calc.graph.Conic;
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
                    Expression g = Relations.implicit(in.a(), env);
                    // Detection writes X/Y; run it against a throwaway copy so the
                    // shared environment is untouched (workers copy it anyway, but
                    // the UI thread owns it and must not see stray bindings).
                    Conic conic = Conic.detect(g.forEnv(env.copy()));
                    return new GraphSeries(GraphSeries.Kind.IMPLICIT, color,
                            g, null, false, in.a(), conic);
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
