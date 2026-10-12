package calc.engine;

import org.junit.jupiter.api.Test;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Fuzz the lexer/parser/evaluator (guide section 9): random inputs must either
 * evaluate to a Number or raise CalcException — never crash another way.
 */
class FuzzTest {

    private static final String ALPHABET = "0123456789+-*/^().!%,|abπe°";

    @Test
    void randomShortExpressionsNeverCrash() {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        for (int i = 0; i < 2000; i++) {
            int len = rng.nextInt(0, 14);
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < len; j++) {
                sb.append(ALPHABET.charAt(rng.nextInt(ALPHABET.length())));
            }
            String input = sb.toString();
            try {
                Number n = Engine.calculate(input, new Environment());
                // A Number is always legit (exact big results may overflow the
                // double projection); the contract is: never crash otherwise.
            } catch (CalcException expected) {
                // any Kind is acceptable for fuzzed garbage
            }
        }
    }
}