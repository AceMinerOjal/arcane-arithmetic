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
 * Euler's constant is the lowercase {@code e}; the uppercase {@code E} is the
 * storage slot, so the two never collide.
 */
public final class Environment {

    private static final Set<String> SLOTS = Set.of("A", "B", "C", "D", "E", "F", "X", "Y", "M");

    private final Map<String, Number> vars = new HashMap<>();
    private Number ans;
    private Number preAns;
    private Angles.Unit angleUnit = Angles.Unit.DEG;
    private int digits = 10;

    public Number get(String rawName) {
        // Euler's constant is the lowercase "e"; uppercase "E" is a storage slot,
        // so they must not collapse onto each other during case folding.
        if ("e".equals(rawName)) {
            return new Decimal(Math.E);
        }
        String n = rawName.toLowerCase(Locale.ROOT);
        switch (n) {
            case "pi", "π" -> { return new Decimal(Math.PI); }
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

    /** Display digits (0–9, 0 = full precision). Used by Rnd and formatters. */
    public int digits() {
        return digits;
    }

    public void setDigits(int digits) {
        this.digits = digits;
    }

    /**
     * A deep-enough snapshot for worker threads: the variable map is copied
     * (values are immutable {@link Number}s), so a worker that binds X/Y/θ
     * while sampling never mutates the shared environment the UI thread owns.
     */
    public Environment copy() {
        Environment c = new Environment();
        c.vars.putAll(vars);
        c.ans = ans;
        c.preAns = preAns;
        c.angleUnit = angleUnit;
        c.digits = digits;
        return c;
    }

    /** Returns the stored value or {@code null} when the name is unset (no slot default). */
    public Number peek(String rawName) {
        return vars.get(rawName.toUpperCase(Locale.ROOT));
    }

    private static Number require(Number v, String name) {
        if (v == null) {
            throw new CalcException(CalcException.Kind.VARIABLE, "Variable ERROR");
        }
        return v;
    }
}