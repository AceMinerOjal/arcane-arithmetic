package calc.engine.steps;

import calc.engine.Number;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Collects {@link Step}s and the final answer for one solved problem. */
public final class StepRecorder {

    /** A finished solution: the answer first, then every step. */
    public record Solution(Number answer, List<Step> steps) {}

    private final List<Step> steps = new ArrayList<>();

    public StepRecorder add(String title, String expression) {
        steps.add(new Step(steps.size() + 1, title, expression));
        return this;
    }

    public List<Step> steps() {
        return Collections.unmodifiableList(steps);
    }

    public Solution solution(Number answer) {
        return new Solution(answer, steps());
    }
}
