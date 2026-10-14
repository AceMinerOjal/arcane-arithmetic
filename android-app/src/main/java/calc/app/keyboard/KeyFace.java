package calc.app.keyboard;

import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.widget.Button;

import calc.app.view.Palette;

/** Renders the two- or three-line face of a key (main + optional SHIFT/ALPHA mini-labels). */
public final class KeyFace {

    private KeyFace() {
    }

    public static void bind(Button b, KeySpec k) {
        bind(b, k, KeypadFamily.EX);
    }

    public static void bind(Button b, KeySpec k, KeypadFamily family) {
        b.setContentDescription(description(k, family));
        Spannable s = new SpannableString(span(k, family));
        colorize(s, k);
        b.setText(s);
        b.setPadding(2, 0, 2, 0);
        b.setLineSpacing(0.05f, 1.0f);
        // Let the label shrink to fit the (often narrow, oval) key instead of
        // overflowing it; mini SHIFT/ALPHA labels scale with the base size.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            b.setAutoSizeTextTypeUniformWithConfiguration(
                    8, 17, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        } else {
            b.setTextSize(fitSize(k));
        }
    }

    /** Fallback text size (pre-Oreo) based on the widest line of the key face. */
    private static float fitSize(KeySpec k) {
        int len = Math.max(k.main() == null ? 0 : k.main().length(),
                k.shift() == null ? 0 : k.shift().length());
        if (len <= 1) {
            return 17f;
        }
        if (len == 2) {
            return 15f;
        }
        if (len == 3) {
            return 13f;
        }
        return 11f;
    }

    /** Spoken label for screen readers: main function plus SHIFT/ALPHA alternates. */
    private static String description(KeySpec k, KeypadFamily family) {
        StringBuilder d = new StringBuilder(spokenMain(k, family));
        String shift = shiftLabel(k, family);
        if (shift != null && !shift.isEmpty()) {
            d.append(", shift ").append(shift);
        }
        if (k.alpha() != null && !k.alpha().isEmpty()) {
            d.append(", alpha ").append(k.alpha());
        }
        return d.toString();
    }

    private static String span(KeySpec k, KeypadFamily family) {
        String main = renderMain(k, family);
        String shift = shiftLabel(k, family);
        StringBuilder sb = new StringBuilder();
        if (shift != null && !shift.isEmpty()) {
            sb.append(shift).append('\n');
        }
        sb.append(main);
        if (k.alpha() != null && !k.alpha().isEmpty()) {
            sb.append('\n').append("α ").append(k.alpha());
        }
        return sb.toString();
    }

    /**
     * The glyph drawn on the key. The top row (SHIFT/ALPHA/HYP/nav/SETUP/MODE/
     * HIST) is rendered as compact Unicode so it fits the round keys cleanly.
     */
    private static String renderMain(KeySpec k, KeypadFamily family) {
        return switch (k.id()) {
            case "SHIFT" -> "\u21e7";   // ⇧
            case "ALPHA" -> "\u03b1";   // α
            case "HYP" -> "hyp";
            case "SETUP" -> "\u2699";   // ⚙
            case "MODE" -> "\u2261";    // ≡
            case "HIST" -> "\u27f2";    // ⟲
            default -> mainLabel(k, family);
        };
    }

    /** Verbose name for accessibility, independent of the drawn glyph. */
    private static String spokenMain(KeySpec k, KeypadFamily family) {
        return switch (k.id()) {
            case "SHIFT" -> "SHIFT";
            case "ALPHA" -> "ALPHA";
            case "HYP" -> "hyperbolic";
            case "SETUP" -> "SETTINGS";
            case "MODE" -> "MODE";
            case "HIST" -> "history";
            case "NAV_UP" -> "Up";
            case "NAV_DOWN" -> "Down";
            case "NAV_LEFT" -> "Left";
            case "NAV_RIGHT" -> "Right";
            case "NAV_HOME" -> "Home";
            case "NAV_END" -> "End";
            default -> mainLabel(k, family);
        };
    }

    /**
     * The same key id reads slightly differently across families (guide 6.2):
     * e.g. CW calls the format toggle FORMAT and STO is VARIABLE.
     */
    private static String mainLabel(KeySpec k, KeypadFamily family) {
        if (family == null || family == KeypadFamily.EX) {
            return k.main();
        }
        if (family == KeypadFamily.ES_PLUS) {
            return switch (k.id()) {
                case "FRAC" -> "a b/c";
                case "SQR" -> "x²";
                case "POW" -> "xʸ";
                case "DMS" -> "°′″";
                default -> k.main();
            };
        }
        return switch (k.id()) {
            case "SD" -> "FORMAT";
            case "STO" -> "VARIABLE";
            case "X" -> "CATALOG";
            case "SETUP" -> "SETTINGS";
            case "MPLUS" -> "TOOLS";
            case "INTEGRAL" -> "∫dx";
            case "DIFF" -> "d/dx";
            case "DMS" -> "°′″";
            case "NEG" -> "(−)";
            default -> k.main();
        };
    }

    private static String shiftLabel(KeySpec k, KeypadFamily family) {
        if (family == KeypadFamily.CW) {
            return null; // ClassWiz hides the shift mini-labels; SHIFT reveals them
        }
        if (family == KeypadFamily.ES_PLUS) {
            return switch (k.id()) {
                case "DMS" -> "eff";
                default -> k.shift();
            };
        }
        return k.shift();
    }

    private static void colorize(Spannable s, KeySpec k) {
        int shiftColor = Palette.peach;
        int alphaColor = Palette.sky;
        int mainColor = mainColor(k);
        String text = s.toString();
        int i = 0;
        while (i < text.length()) {
            int next = text.indexOf('\n', i);
            int end = next < 0 ? text.length() : next;
            int c = (i == 0 && k.shift() != null && !k.shift().isEmpty()) ? shiftColor
                    : (text.startsWith("α ", i) ? alphaColor : mainColor);
            if (k.shift() != null && i == 0 && !k.shift().isEmpty()) {
                s.setSpan(new RelativeSizeSpan(0.62f), i, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            s.setSpan(new ForegroundColorSpan(c), i, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            i = next < 0 ? text.length() : next + 1;
        }
        if (text.contains("\nα ")) {
            int a = text.indexOf("α ");
            s.setSpan(new RelativeSizeSpan(0.62f), a, text.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private static int mainColor(KeySpec k) {
        return switch (k.role()) {
            case DIGIT -> Palette.text;
            case FN -> k.main().equals("×10ˣ") ? Palette.sky : Palette.subtext1;
            case OP -> Palette.sky;
            case DEL, AC -> Palette.peach;
            case EQ -> Palette.base;
            case NAV -> Palette.subtext1;
            case MOD -> switch (k.id()) {
                case "SHIFT" -> Palette.peach;
                case "ALPHA" -> Palette.sky;
                case "SETUP" -> Palette.teal;
                default -> Palette.text;
            };
        };
    }
}