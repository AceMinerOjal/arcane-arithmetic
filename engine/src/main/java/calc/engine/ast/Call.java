package calc.engine.ast;

import calc.engine.Environment;
import calc.engine.Functions;
import calc.engine.Number;
import calc.engine.SpecialForms;

import java.util.List;

public final class Call extends Node {

    private final String name;
    private final List<Node> args;

    public Call(String name, List<Node> args) {
        this.name = name;
        this.args = args;
    }

    public String name() {
        return name;
    }

    @Override
    public Number eval(Environment env) {
        if (Functions.isSpecial(name)) {
            return SpecialForms.eval(name, args, env);
        }
        Number[] values = args.stream().map(a -> a.eval(env)).toArray(Number[]::new);
        return Functions.apply(name, values, env);
    }
}