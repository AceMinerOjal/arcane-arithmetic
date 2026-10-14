package calc.app.keyboard;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The key table and token resolution for the keypad. Mirrors the fx-991EX
 * keymap (n = plain, s = after SHIFT, a = after ALPHA, letters for STO/RCL).
 */
public final class Keys {

    private static final Map<String, KeySpec> BY_TAG = new LinkedHashMap<>();

    private Keys() {
    }

    static {
        put("SHIFT", "SHIFT", null, null, KeySpec.Role.MOD);
        put("ALPHA", "ALPHA", null, null, KeySpec.Role.MOD);
        put("HYP", "hyp", null, null, KeySpec.Role.MOD);
        put("NAV_LEFT", "◀", null, null, KeySpec.Role.NAV);
        put("NAV_RIGHT", "▶", null, null, KeySpec.Role.NAV);
        put("NAV_UP", "▲", null, null, KeySpec.Role.NAV);
        put("NAV_DOWN", "▼", null, null, KeySpec.Role.NAV);
        put("NAV_HOME", "⇤", null, null, KeySpec.Role.NAV);
        put("NAV_END", "⇥", null, null, KeySpec.Role.NAV);
        put("HIST", "HIST", null, null, KeySpec.Role.MOD);
        put("SETUP", "SETUP", "MENU", null, KeySpec.Role.MOD);
        put("MODE", "MODE", null, null, KeySpec.Role.MOD);

        put("FRAC", "a/b", null, null, KeySpec.Role.FN);
        put("SQRT", "√", "∛", null, KeySpec.Role.FN);
        put("SQR", "x²", "x³", null, KeySpec.Role.FN);
        put("POW", "x⁰", "ˣ√", null, KeySpec.Role.FN);
        put("LOG", "log", "10ˣ", null, KeySpec.Role.FN);
        put("LN", "ln", "eˣ", null, KeySpec.Role.FN);

        put("NEG", "(−)", "log", "A", KeySpec.Role.FN);
        put("DMS", "DMS·°", "FACT", "B", KeySpec.Role.FN);
        put("INV", "x⁻¹", "x!", "C", KeySpec.Role.FN);
        put("SIN", "sin", "sin⁻¹", "D", KeySpec.Role.FN);
        put("COS", "cos", "cos⁻¹", "E", KeySpec.Role.FN);
        put("TAN", "tan", "tan⁻¹", "F", KeySpec.Role.FN);

        put("STO", "STO", "RCL", null, KeySpec.Role.FN);
        put("X", "x", "Σ", null, KeySpec.Role.FN);
        put("LP", "(", "abs", null, KeySpec.Role.FN);
        put("RP", ")", ",", "y", KeySpec.Role.FN);
        put("SD", "S⇔D", null, "y", KeySpec.Role.FN);
        put("MPLUS", "M+", "M−", "M", KeySpec.Role.FN);

        put("INTEGRAL", "∫", null, null, KeySpec.Role.FN);
        put("SIGMA", "Σ", null, null, KeySpec.Role.FN);
        put("PROD", "Π", null, null, KeySpec.Role.FN);
        put("DIFF", "d/dx", null, null, KeySpec.Role.FN);
        put("STEPS", "STEPS", null, null, KeySpec.Role.FN);

        put("7", "7", "CONST", null, KeySpec.Role.DIGIT);
        put("8", "8", "CONV", null, KeySpec.Role.DIGIT);
        put("9", "9", null, null, KeySpec.Role.DIGIT);
        put("DEL", "DEL", null, null, KeySpec.Role.DEL);
        put("AC", "AC", null, null, KeySpec.Role.AC);

        put("4", "4", null, null, KeySpec.Role.DIGIT);
        put("5", "5", null, null, KeySpec.Role.DIGIT);
        put("6", "6", null, null, KeySpec.Role.DIGIT);
        put("MUL", "×", "P", null, KeySpec.Role.OP);
        put("DIV", "÷", "C", null, KeySpec.Role.OP);

        put("1", "1", null, null, KeySpec.Role.DIGIT);
        put("2", "2", null, null, KeySpec.Role.DIGIT);
        put("3", "3", null, null, KeySpec.Role.DIGIT);
        put("ADD", "+", "Pol", null, KeySpec.Role.OP);
        put("SUB", "−", "Rec", null, KeySpec.Role.OP);

        put("0", "0", "Rnd", null, KeySpec.Role.DIGIT);
        put("DOT", ".", "Ran#", "RanInt", KeySpec.Role.DIGIT);
        put("EXP", "×10ˣ", "π", "e", KeySpec.Role.FN);
        put("ANS", "Ans", "%", null, KeySpec.Role.FN);
        put("EQ", "=", "≈", null, KeySpec.Role.EQ);
    }

    private static void put(String id, String main, String shift, String alpha, KeySpec.Role role) {
        BY_TAG.put(id, new KeySpec(id, main, shift, alpha, role));
    }

    public static KeySpec get(String tag) {
        return BY_TAG.get(tag);
    }

    /** Reserved-name shortcut (like the 991EX ALPHA letter keys), used by STO/RCL. */
    public static String letterFor(String id) {
        return switch (id) {
            case "NEG" -> "A";
            case "DMS" -> "B";
            case "INV" -> "C";
            case "SIN" -> "D";
            case "COS" -> "E";
            case "TAN" -> "F";
            case "MPLUS" -> "M";
            case "X" -> "X";
            case "SD" -> "Y";
            default -> null;
        };
    }

    /** Token to insert for the key, given modifier latches. null = no insert. */
    public static String tokenFor(String id, boolean shift, boolean alpha) {
        if (alpha) {
            String a = alphaToken(id);
            if (a != null) {
                return a;
            }
        }
        if (shift) {
            String s = shiftToken(id);
            if (s != null) {
                return s;
            }
        }
        return plainToken(id);
    }

    private static String alphaToken(String id) {
        return switch (id) {
            case "EXP" -> "e";
            case "LP" -> "x";
            case "RP" -> "y";
            case "DOT" -> "ranint(";
            default -> letterFor(id);
        };
    }

    private static String shiftToken(String id) {
        return switch (id) {
            case "SQRT" -> "cbrt(";
            case "SQR" -> "^3";
            case "POW" -> "root(";
            case "LOG" -> "10^(";
            case "LN" -> "exp(";
            case "NEG" -> "log(";
            case "DMS" -> "!";
            case "INV" -> "!";
            case "SIN" -> "asin(";
            case "COS" -> "acos(";
            case "TAN" -> "atan(";
            case "LP" -> "abs(";
            case "RP" -> ",";
            case "X" -> "sum(";
            case "MUL" -> "P";
            case "DIV" -> "C";
            case "ADD" -> "pol(";
            case "SUB" -> "rec(";
            case "0" -> "rnd(";
            case "DOT" -> "rand()";
            case "EXP" -> "pi";
            case "ANS" -> "%";
            default -> null;
        };
    }

    private static String plainToken(String id) {
        if (id.length() == 1 && Character.isDigit(id.charAt(0))) {
            return id;
        }
        return switch (id) {
            case "FRAC" -> "/";
            case "SQRT" -> "sqrt(";
            case "SQR" -> "^2";
            case "POW" -> "^";
            case "LOG" -> "log(";
            case "LN" -> "ln(";
            case "NEG" -> "-";
            case "DMS" -> "°";
            case "INV" -> "^(-1)";
            case "SIN" -> "sin(";
            case "COS" -> "cos(";
            case "TAN" -> "tan(";
            case "X" -> "X";
            case "LP" -> "(";
            case "RP" -> ")";
            case "MUL" -> "*";
            case "DIV" -> "/";
            case "ADD" -> "+";
            case "SUB" -> "-";
            case "DOT" -> ".";
            case "EXP" -> "E";
            case "ANS" -> "Ans";
            case "INTEGRAL" -> "integral(";
            case "SIGMA" -> "sum(";
            case "PROD" -> "prod(";
            case "DIFF" -> "deriv(";
            default -> null;
        };
    }
}