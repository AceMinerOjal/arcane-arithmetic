package calc.app.view;

import android.graphics.Canvas;

import com.himamis.retex.renderer.android.graphics.Graphics2DA;
import com.himamis.retex.renderer.share.Box;
import com.himamis.retex.renderer.share.BoxPosition;
import com.himamis.retex.renderer.share.CursorBox;
import com.himamis.retex.renderer.share.TeXConstants;
import com.himamis.retex.renderer.share.TeXFormula;
import com.himamis.retex.renderer.share.TeXIcon;
import com.himamis.retex.renderer.share.exception.ParseException;

import org.geogebra.common.awt.GColor;

/**
 * Thin bridge between the calculator and the vendored TeX typesetter
 * (GeoGebra's fork of JLaTeXMath). A formula is parsed once into a
 * {@link TeXIcon} at a given pixel size; the icon knows its own width, ascent
 * and depth so callers can lay it out and then paint it onto a
 * {@link android.graphics.Canvas}.
 *
 * <p>Icons are built with {@code trueValues} so their insets are exactly zero:
 * the baseline then sits at {@code y + ascent} with no hidden offset, which lets
 * the caret line up with the glyphs to the pixel.
 *
 * <p>The {@code *Caret} variants expect a LaTeX string that carries GeoGebra's
 * zero-width caret marker (see {@code calc.math.LatexWriter#writeWithCaret}).
 * The marker's box is located in the typeset output and exposed as a caret
 * rectangle in box units, which is how GeoGebra itself places its caret.
 *
 * <p>This is the single place where the calculator talks to the renderer, so
 * swapping or extending the platform binding only affects this class.
 */
public final class TexMath {

    private TexMath() {
    }

    /** A laid-out formula, in device pixels. */
    public static final class Rendered {

        public final TeXIcon icon;
        /** Total advance width. */
        public final double width;
        /** Height above the baseline. */
        public final double ascent;
        /** Height below the baseline. */
        public final double depth;

        /** True when this render carries a caret marker. */
        public final boolean hasCaret;
        /**
         * Caret marker position in box units: {@code caretX} is the offset from
         * the left edge, {@code caretBaseline} the marker's local baseline
         * relative to the root baseline ({@code +y} downward), and
         * {@code caretScale} the em size there — exactly GeoGebra's
         * {@code BoxPosition} for the marker.
         */
        public final double caretX;
        public final double caretBaseline;
        public final double caretScale;

        Rendered(TeXIcon icon, BoxPosition caret) {
            this.icon = icon;
            this.width = icon.getTrueIconWidth();
            this.ascent = icon.getTrueIconHeight() - icon.getTrueIconDepth();
            this.depth = icon.getTrueIconDepth();
            this.hasCaret = caret != null;
            if (caret != null) {
                this.caretX = caret.x();
                this.caretBaseline = caret.baseline();
                this.caretScale = caret.scale();
            } else {
                this.caretX = 0;
                this.caretBaseline = 0;
                this.caretScale = 0;
            }
        }

        /** Top of GeoGebra's caret, in box units relative to the root baseline. */
        public double caretTop() {
            return caretBaseline - 0.8 * caretScale;
        }

        /** Height of GeoGebra's caret, in box units (one em). */
        public double caretHeight() {
            return caretScale;
        }

        /** Total height (ascent + depth). */
        public double height() {
            return ascent + depth;
        }
    }

    /**
     * Typesets {@code latex} at {@code sizePx}. Returns {@code null} when the
     * formula cannot be parsed, so callers can fall back to plain text.
     *
     * @param latex  the LaTeX fragment (see {@code calc.math.LatexWriter})
     * @param sizePx the base font size in pixels
     * @param display true for display style (limits above sums, etc.)
     */
    public static Rendered layout(String latex, double sizePx, boolean display) {
        return build(latex, sizePx, display, false);
    }

    /**
     * Like {@link #layout} but also locates the caret marker in the output, so
     * the returned {@link Rendered} exposes a caret rectangle.
     */
    public static Rendered layoutCaret(String latex, double sizePx, boolean display) {
        return build(latex, sizePx, display, true);
    }

    private static Rendered build(String latex, double sizePx, boolean display,
            boolean wantCaret) {
        if (sizePx <= 0) {
            return null;
        }
        try {
            TeXFormula formula = new TeXFormula(latex == null ? "" : latex);
            TeXIcon icon = formula.createTeXIcon(
                    display ? TeXConstants.STYLE_DISPLAY : TeXConstants.STYLE_TEXT,
                    sizePx, true);
            BoxPosition caret = wantCaret ? findCaret(icon.getBox()) : null;
            return new Rendered(icon, caret);
        } catch (ParseException e) {
            return null;
        }
    }

    /** The box position of the (single) caret marker, or null if absent. */
    private static BoxPosition findCaret(Box root) {
        if (root == null) {
            return null;
        }
        BoxPosition[] found = new BoxPosition[1];
        root.inspect((box, pos) -> {
            if (found[0] == null && box instanceof CursorBox) {
                found[0] = pos;
            }
        }, BoxPosition.ZERO);
        return found[0];
    }

    /**
     * Paints a laid-out formula with its baseline at {@code yBaseline}.
     *
     * @param color an ARGB colour
     */
    public static void draw(Canvas canvas, Rendered rendered, float x,
            float yBaseline, int color) {
        if (rendered == null) {
            return;
        }
        Graphics2DA g = new Graphics2DA(canvas);
        rendered.icon.setForeground(GColor.getColorARGB(color));
        rendered.icon.paintIcon(null, g, x, yBaseline - rendered.ascent);
    }
}
