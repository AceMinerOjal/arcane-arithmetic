package calc.app.graph;

import calc.graph.Expression;

/** One drawable curve on the graph, compiled and ready to sample. */
public final class GraphSeries {

    public enum Kind { FUNCTION, IMPLICIT, INEQUALITY, PARAMETRIC, POLAR }

    public final Kind kind;
    public final int color;
    public final Expression f1;   // f(x) / g(x,y) / r(theta) / x(t)
    public final Expression f2;   // y(t) for parametric, else null
    public final boolean shadePositive;
    public final String label;

    public GraphSeries(Kind kind, int color, Expression f1, Expression f2,
                       boolean shadePositive, String label) {
        this.kind = kind;
        this.color = color;
        this.f1 = f1;
        this.f2 = f2;
        this.shadePositive = shadePositive;
        this.label = label;
    }
}
