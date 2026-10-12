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
        b.setContentDescription(k.id());
        Spannable s = new SpannableString(span(k));
        colorize(s, k);
        b.setText(s);
        b.setTextSize(17);
        b.setPadding(2, 0, 2, 0);
        b.setLineSpacing(0.05f, 1.0f);
    }

    private static String span(KeySpec k) {
        StringBuilder sb = new StringBuilder();
        if (k.shift() != null && !k.shift().isEmpty()) {
            sb.append(k.shift()).append('\n');
        }
        sb.append(k.main());
        if (k.alpha() != null && !k.alpha().isEmpty()) {
            sb.append('\n').append("α ").append(k.alpha());
        }
        return sb.toString();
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