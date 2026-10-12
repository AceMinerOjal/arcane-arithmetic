package calc.engine.ast;

import calc.engine.Environment;
import calc.engine.Number;

/** A variable (or built-in name resolved by the environment). */
public final class Var extends Node {

    private final String name;

    public Var(String name) {
        this.name = name;
    }

    public String name() {
        return name;
    }

    @Override
    public Number eval(Environment env) {
        return env.get(name);
    }
}