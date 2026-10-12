package calc.engine;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Variable storage, Ans/PreAns, independent memory M and settings (guide
 * section 4). Resolution is case-insensitive; reserved names: pi, e, ans,
 * preans, m and the default slots A..F, X, Y (unset slots read as 0).
 */
public final class Environment {

    private static final Set<String> SLOTS = Set.of("A", "B", "C", "D", "E", "F", "X", "Y", "M");

    private final Map<String, Number> vars = new HashMap<>();
    private Number ans;
    private Number preAns;
    private Angles.Unit angleUnit = Angles.Unit.DEG;

    public Number get(String rawName) {
        String n = rawName.toLowerCase(Locale.ROOT);
        switch (n) {
            case "pi", "π" -> { return new Decimal(Math.PI); }
            case "e" -> { return new Decimal(Math.E); }
            case "ans" -> { return require(ans, "Ans"); }
            case "preans" -> { return require(preAns, "PreAns"); }
            default -> { }
        }
        String key = n.toUpperCase(Locale.ROOT);
        Number v = vars.get(key);
        if (v != null) {
            return v;
        }
        if (SLOTS.contains(key)) {
            return Rational.ofLong(0);
        }
        throw new CalcException(CalcException.Kind.VARIABLE, "Variable ERROR");
    }

    public void set(String rawName, Number value) {
        String n = rawName.toLowerCase(Locale.ROOT);
        switch (n) {
            case "ans" -> ans = value;
            case "preans" -> preAns = value;
            default -> vars.put(n.toUpperCase(Locale.ROOT), value);
        }
    }

    /** Records a finished calculation: the previous Ans moves to PreAns. */
    public void setResult(Number value) {
        preAns = ans;
        ans = value;
    }

    public void clearVariable(String rawName) {
        vars.remove(rawName.toUpperCase(Locale.ROOT));
    }

    public Number ans() {
        return ans;
    }

    public Number preAns() {
        return preAns;
    }

    public Map<String, Number> variables() {
        return Collections.unmodifiableMap(vars);
    }

    public Angles.Unit angleUnit() {
        return angleUnit;
    }

    public void setAngleUnit(Angles.Unit unit) {
        this.angleUnit = unit;
    }

    private static Number require(Number v, String name) {
        if (v == null) {
            throw new CalcException(CalcException.Kind.VARIABLE, "Variable ERROR");
        }
        return v;
    }
}