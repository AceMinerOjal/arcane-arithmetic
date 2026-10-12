package calc.engine.ast;

import calc.engine.Environment;
import calc.engine.Number;

public final class Num extends Node {

    private final Number value;

    public Num(Number value) {
        this.value = value;
    }

    public Number value() {
        return value;
    }

    @Override
    public Number eval(Environment env) {
        return value;
    }
}