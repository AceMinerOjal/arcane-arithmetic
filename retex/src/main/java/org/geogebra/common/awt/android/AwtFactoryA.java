package org.geogebra.common.awt.android;

import org.geogebra.common.awt.AwtFactory;
import org.geogebra.common.awt.GAffineTransform;
import org.geogebra.common.awt.GAlphaComposite;
import org.geogebra.common.awt.GArc2D;
import org.geogebra.common.awt.GArea;
import org.geogebra.common.awt.GBasicStroke;
import org.geogebra.common.awt.GBufferedImage;
import org.geogebra.common.awt.GColor;
import org.geogebra.common.awt.GDimension;
import org.geogebra.common.awt.GEllipse2DDouble;
import org.geogebra.common.awt.GFont;
import org.geogebra.common.awt.GFontRenderContext;
import org.geogebra.common.awt.GGeneralPath;
import org.geogebra.common.awt.GGradientPaint;
import org.geogebra.common.awt.GLine2D;
import org.geogebra.common.awt.GPaint;
import org.geogebra.common.awt.GQuadCurve2D;
import org.geogebra.common.awt.GRectangle;
import org.geogebra.common.awt.GRectangle2D;
import org.geogebra.common.awt.GRoundRectangle2D;
import org.geogebra.common.awt.GShape;
import org.geogebra.common.awt.MyImage;
import org.geogebra.common.awt.font.GTextLayout;

/**
 * Android implementation of the {@link AwtFactory} prototype. Only the geometry
 * types the TeX renderer actually needs are implemented; the rest throw
 * {@link UnsupportedOperationException} because they are never reached from the
 * rendering path.
 */
public class AwtFactoryA extends AwtFactory {

    private static final String UNSUPPORTED =
            "Not supported by the Android AwtFactory";

    @Override
    public GAffineTransform newAffineTransform() {
        return new GAffineTransformA();
    }

    @Override
    public GRectangle2D newRectangle2D() {
        return new GRectangle2DA();
    }

    @Override
    public GRectangle newRectangle(int x, int y, int width, int height) {
        return new GRectangleA(x, y, width, height);
    }

    @Override
    public GRoundRectangle2D newRoundRectangle2D() {
        return new GRoundRectangle2DA();
    }

    @Override
    public GBufferedImage newBufferedImage(int pixelWidth, int pixelHeight,
            double pixelRatio) {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }

    @Override
    public GBufferedImage createBufferedImage(int width, int height,
            boolean transparency) {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }

    @Override
    public GDimension newDimension(int width, int height) {
        return new GDimensionA(width, height);
    }

    @Override
    public GRectangle newRectangle(int width, int height) {
        return new GRectangleA(0, 0, width, height);
    }

    @Override
    public GRectangle newRectangle() {
        return new GRectangleA();
    }

    @Override
    public GGeneralPath newGeneralPath() {
        return new GGeneralPathA();
    }

    @Override
    public GBasicStroke newMyBasicStroke(double f) {
        return new GBasicStrokeA(f);
    }

    @Override
    public GBasicStroke newBasicStroke(double f, int cap, int join) {
        return new GBasicStrokeA(f, cap, join);
    }

    @Override
    public GBasicStroke newBasicStroke(double width, int endCap, int lineJoin,
            double miterLimit, double[] dash) {
        return new GBasicStrokeA(width, endCap, lineJoin, miterLimit, dash, 0.0);
    }

    @Override
    public GBasicStroke newBasicStroke(double f) {
        return new GBasicStrokeA(f);
    }

    @Override
    public GLine2D newLine2D() {
        return new GLine2DA();
    }

    @Override
    public GRectangle newRectangle(GRectangle bb) {
        return new GRectangleA((int) bb.getX(), (int) bb.getY(),
                (int) bb.getWidth(), (int) bb.getHeight());
    }

    @Override
    public GEllipse2DDouble newEllipse2DDouble() {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }

    @Override
    public GEllipse2DDouble newEllipse2DDouble(double x, double y, double width,
            double height) {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }

    @Override
    public GArc2D newArc2D() {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }

    @Override
    public GQuadCurve2D newQuadCurve2D() {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }

    @Override
    public GArea newArea() {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }

    @Override
    public GArea newArea(GShape shape) {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }

    @Override
    public GGeneralPath newGeneralPath(int rule) {
        return new GGeneralPathA(rule);
    }

    @Override
    public GTextLayout newTextLayout(String string, GFont fontLine,
            GFontRenderContext frc) {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }

    @Override
    public GAlphaComposite newAlphaComposite(double alpha) {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }

    @Override
    public GBasicStroke newBasicStrokeJoinMitre(double f) {
        return new GBasicStrokeA(f, GBasicStroke.CAP_SQUARE,
                GBasicStroke.JOIN_MITER);
    }

    @Override
    public GGradientPaint newGradientPaint(double x1, double y1, GColor color1,
            double x2, double y2, GColor color2) {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }

    @Override
    public GPaint newTexturePaint(GBufferedImage subimage, GRectangle rect) {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }

    @Override
    public GPaint newTexturePaint(MyImage subimage, GRectangle rect) {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }

    @Override
    public GFont newFont(String name, int style, double size) {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }
}
