package calc.engine;

/**
 * Engine error with the 991EX error families (guide section 2.6).
 */
public class CalcException extends RuntimeException {

    public enum Kind { SYNTAX, MATH, STACK, ARGUMENT, DIMENSION, VARIABLE, RANGE, TIMEOUT }

    private final Kind kind;

    public CalcException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public CalcException(Kind kind) {
        this(kind, defaultMessage(kind));
    }

    public Kind kind() {
        return kind;
    }

    public static String defaultMessage(Kind kind) {
        return switch (kind) {
            case SYNTAX -> "Syntax ERROR";
            case MATH -> "Math ERROR";
            case STACK -> "Stack ERROR";
            case ARGUMENT -> "Argument ERROR";
            case DIMENSION -> "Dimension ERROR";
            case VARIABLE -> "Variable ERROR";
            case RANGE -> "Range ERROR";
            case TIMEOUT -> "Time Out";
        };
    }
}