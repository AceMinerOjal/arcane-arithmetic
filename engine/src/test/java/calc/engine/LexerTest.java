package calc.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LexerTest {

    @Test
    void basicTokens() {
        var toks = new Lexer("sin(30)+2.5E3").lex();
        assertEquals(TokenType.IDENT, toks.get(0).type());
        assertEquals("sin", toks.get(0).text());
        assertEquals(TokenType.LPAREN, toks.get(1).type());
        assertEquals(TokenType.NUMBER, toks.get(2).type());
        assertEquals(30.0, toks.get(2).number());
        assertEquals(TokenType.RPAREN, toks.get(3).type());
        assertEquals(TokenType.OPERATOR, toks.get(4).type());
        assertEquals("+", toks.get(4).text());
        assertEquals(TokenType.NUMBER, toks.get(5).type());
        assertEquals(2500.0, toks.get(5).number());
        assertEquals(TokenType.EOF, toks.get(6).type());
    }

    @Test
    void specialTokens() {
        var toks = new Lexer("Ans+PreAns+M").lex();
        assertEquals(TokenType.ANS, toks.get(0).type());
        assertEquals(TokenType.OPERATOR, toks.get(1).type());
        assertEquals(TokenType.PREANS, toks.get(2).type());
        assertEquals(TokenType.OPERATOR, toks.get(3).type());
        assertEquals(TokenType.MEMORY, toks.get(4).type());
    }

    @Test
    void postfixDegree() {
        var toks = new Lexer("90°").lex();
        assertEquals(TokenType.NUMBER, toks.get(0).type());
        assertEquals(TokenType.POSTFIX, toks.get(1).type());
        assertEquals("deg", toks.get(1).text());
    }

    @Test
    void unicodeOperators() {
        var toks = new Lexer("2×3÷4−5").lex();
        assertEquals("*", toks.get(1).text());
        assertEquals("/", toks.get(3).text());
        assertEquals("-", toks.get(5).text());
    }

    @Test
    void syntaxError() {
        assertThrows(CalcException.class, () -> new Lexer("2 @ 3").lex());
    }
}