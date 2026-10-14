package calc.app.graph;

import calc.graph.Conic;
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
    /**
     * For an implicit equality that is algebraically a circle/ellipse/hyperbola,
     * the recognised {@link Conic} so it can be drawn analytically instead of
     * traced by marching squares. Null for every other kind (and for implicit
     * relations that are not a plain central conic).
     */
    public final Conic conic;

    public GraphSeries(Kind kind, int color, Expression f1, Expression f2,
                       boolean shadePositive, String label) {
        this(kind, color, f1, f2, shadePositive, label, null);
    }

    public GraphSeries(Kind kind, int color, Expression f1, Expression f2,
                       boolean shadePositive, String label, Conic conic) {
        this.kind = kind;
        this.color = color;
        this.f1 = f1;
        this.f2 = f2;
        this.shadePositive = shadePositive;
        this.label = label;
        this.conic = conic;
    }
}
