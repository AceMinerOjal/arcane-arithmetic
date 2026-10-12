package calc.engine;

public record Token(TokenType type, String text, double number, int pos) {

    public static Token of(TokenType type, String text, int pos) {
        return new Token(type, text, Double.NaN, pos);
    }

    public static Token number(String text, double value, int pos) {
        return new Token(TokenType.NUMBER, text, value, pos);
    }

    public static Token operator(String text, int pos) {
        return new Token(TokenType.OPERATOR, text, Double.NaN, pos);
    }

    public static Token postfix(String text, int pos) {
        return new Token(TokenType.POSTFIX, text, Double.NaN, pos);
    }

    public boolean isOperator(String op) {
        return type == TokenType.OPERATOR && text.equals(op);
    }
}