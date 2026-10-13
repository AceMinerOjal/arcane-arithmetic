package calc.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * String -> token stream. Identifiers cover multi-char names (sin, asin,
 * cosh, log, sqrt, cbrt ...), e-notation (1.5E3), the ANS/PreAns/M tokens and
 * the degree postfix. Implicit multiplication is resolved in the parser.
 */
public final class Lexer {

    private final String src;
    private int i;

    public Lexer(String src) {
        this.src = src;
    }

    public List<Token> lex() {
        List<Token> out = new ArrayList<>();
        while (i < src.length()) {
            char c = src.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            switch (c) {
                case '(' -> out.add(Token.of(TokenType.LPAREN, "(", i++));
                case ')' -> out.add(Token.of(TokenType.RPAREN, ")", i++));
                case ',' -> out.add(Token.of(TokenType.COMMA, ",", i++));
                case '×', '*' -> out.add(Token.operator("*", i++));
                case '÷', '/' -> out.add(Token.operator("/", i++));
                case '−', '-' -> out.add(Token.operator("-", i++));
                case '+' -> out.add(Token.operator("+", i++));
                case '^' -> out.add(Token.operator("^", i++));
                case '|' -> out.add(Token.operator("|", i++));
                case '=' -> out.add(Token.operator("=", i++));
                case '!' -> out.add(Token.postfix("!", i++));
                case '%' -> out.add(Token.postfix("%", i++));
                case '°', 'º' -> out.add(Token.postfix("deg", i++));
                default -> {
                    if (Character.isDigit(c)
                            || (c == '.' && i + 1 < src.length() && Character.isDigit(src.charAt(i + 1)))) {
                        out.add(readNumber());
                    } else if ((c == 'P' || c == 'C')
                            && !(i + 1 < src.length() && Character.isLetter(src.charAt(i + 1)))) {
                        out.add(Token.operator(String.valueOf(c), i++));
                    } else if (Character.isLetter(c)) {
                        readIdent(out);
                    } else {
                        throw new CalcException(CalcException.Kind.SYNTAX, "Syntax ERROR");
                    }
                }
            }
        }
        out.add(Token.of(TokenType.EOF, "", src.length()));
        return out;
    }

    private Token readNumber() {
        int start = i;
        while (i < src.length() && Character.isDigit(src.charAt(i))) {
            i++;
        }
        boolean dot = false;
        if (i < src.length() && src.charAt(i) == '.') {
            dot = true;
            i++;
            while (i < src.length() && Character.isDigit(src.charAt(i))) {
                i++;
            }
        }
        if (i < src.length() && src.charAt(i) == 'E') {
            int save = i;
            int j = i + 1;
            if (j < src.length() && (src.charAt(j) == '+' || src.charAt(j) == '-')) {
                j++;
            }
            if (j < src.length() && Character.isDigit(src.charAt(j))) {
                i = j;
                while (i < src.length() && Character.isDigit(src.charAt(i))) {
                    i++;
                }
            } else {
                i = save;
            }
        }
        String text = src.substring(start, i);
        return Token.number(text, Double.parseDouble(text), start);
    }

    private void readIdent(List<Token> out) {
        int start = i;
        while (i < src.length() && Character.isLetter(src.charAt(i))) {
            i++;
        }
        String text = src.substring(start, i);
        TokenType special = switch (text.toLowerCase(Locale.ROOT)) {
            case "ans" -> TokenType.ANS;
            case "preans" -> TokenType.PREANS;
            case "m" -> TokenType.MEMORY;
            default -> TokenType.IDENT;
        };
        if (special == TokenType.IDENT && text.length() > 1
                && !Functions.isFunction(text)
                && !Functions.isSpecial(text)
                && !text.equalsIgnoreCase("pi")) {
            for (int k = 0; k < text.length(); k++) {
                out.add(Token.of(TokenType.IDENT, String.valueOf(text.charAt(k)), start + k));
            }
            return;
        }
        out.add(Token.of(special, text, start));
    }
}