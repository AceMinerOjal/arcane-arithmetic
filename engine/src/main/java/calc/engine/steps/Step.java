package calc.engine.steps;

/**
 * One Tales-style solution step: a short human label plus the actual math
 * performed (guide section 2.7). Every step is produced by real computation,
 * never generated prose.
 */
public record Step(int index, String title, String expression) {

    @Override
    public String toString() {
        return index + ". " + title + "  ->  " + expression;
    }
}
