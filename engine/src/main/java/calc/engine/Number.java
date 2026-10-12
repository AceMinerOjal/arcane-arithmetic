package calc.engine;

/**
 * Exact-or-decimal hybrid value carried through the engine (guide section 2.1).
 * Implementations: {@link Decimal} (double carrier), {@link Rational} (exact
 * fraction) and {@link DegreeMarked} (a literal carrying the degree sign).
 */
public sealed interface Number permits Decimal, Rational, DegreeMarked, Complex {

    Number add(Number other);

    Number sub(Number other);

    Number mul(Number other);

    Number div(Number other);

    Number pow(Number other);

    Number neg();

    double toDecimal();

    boolean isExact();

    boolean isZero();

    int signum();

    String toDisplayString();
}