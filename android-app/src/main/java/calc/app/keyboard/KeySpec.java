package calc.app.keyboard;

/**
 * One key on the fx-991EX-style keypad, mirroring the reference emulator's
 * keymap: a main label plus the SHIFT (peach) and ALPHA (sky) mini-labels.
 */
public record KeySpec(String id, String main, String shift, String alpha, Role role) {

    public enum Role { DIGIT, FN, OP, DEL, AC, EQ, MOD, NAV }
}