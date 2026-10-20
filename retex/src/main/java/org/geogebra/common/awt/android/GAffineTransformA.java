package org.geogebra.common.awt.android;

import org.geogebra.common.awt.GAffineTransform;
import org.geogebra.common.awt.GPoint2D;
import org.geogebra.common.awt.GShape;

import android.graphics.Matrix;

/**
 * Android implementation of {@link GAffineTransform} backed by
 * {@link android.graphics.Matrix}.
 */
public class GAffineTransformA implements GAffineTransform {

    private final Matrix impl;

    public GAffineTransformA() {
        impl = new Matrix();
    }

    public GAffineTransformA(Matrix matrix) {
        impl = new Matrix(matrix);
    }

    public Matrix getImpl() {
        return impl;
    }

    private float[] values() {
        float[] v = new float[9];
        impl.getValues(v);
        return v;
    }

    @Override
    public void setTransform(GAffineTransform Tx0) {
        impl.set(((GAffineTransformA) Tx0).impl);
    }

    @Override
    public void setTransform(double m00, double m10, double m01, double m11,
            double m02, double m12) {
        float[] v = {
                (float) m00, (float) m01, (float) m02,
                (float) m10, (float) m11, (float) m12,
                0f, 0f, 1f
        };
        impl.setValues(v);
    }

    @Override
    public void concatenate(GAffineTransform Tx0) {
        impl.preConcat(((GAffineTransformA) Tx0).impl);
    }

    @Override
    public double getScaleX() {
        return values()[Matrix.MSCALE_X];
    }

    @Override
    public double getScaleY() {
        return values()[Matrix.MSCALE_Y];
    }

    @Override
    public double getShearX() {
        return values()[Matrix.MSKEW_X];
    }

    @Override
    public double getShearY() {
        return values()[Matrix.MSKEW_Y];
    }

    @Override
    public GShape createTransformedShape(GShape pSrc) {
        android.graphics.Path path = ((AndroidShape) pSrc).androidPath();
        android.graphics.Path copy = new android.graphics.Path(path);
        copy.transform(impl);
        return new GGeneralPathA(copy);
    }

    @Override
    public GPoint2D transform(GPoint2D src, GPoint2D dest) {
        float[] pts = {(float) src.getX(), (float) src.getY()};
        impl.mapPoints(pts);
        GPoint2D result = dest != null ? dest : new GPoint2D();
        result.setLocation(pts[0], pts[1]);
        return result;
    }

    @Override
    public void transform(double[] srcCoordinates, int srcOffset,
            double[] destCoordinates, int destOffset, int nPoints) {
        for (int i = 0; i < nPoints; i++) {
            float[] pts = {
                    (float) srcCoordinates[srcOffset + 2 * i],
                    (float) srcCoordinates[srcOffset + 2 * i + 1]
            };
            impl.mapPoints(pts);
            destCoordinates[destOffset + 2 * i] = pts[0];
            destCoordinates[destOffset + 2 * i + 1] = pts[1];
        }
    }

    @Override
    public GAffineTransform createInverse() throws Exception {
        Matrix inverse = new Matrix();
        if (!impl.invert(inverse)) {
            throw new Exception("Matrix not invertible");
        }
        return new GAffineTransformA(inverse);
    }

    @Override
    public void scale(double sx, double sy) {
        impl.postScale((float) sx, (float) sy);
    }

    @Override
    public void translate(double tx, double ty) {
        impl.postTranslate((float) tx, (float) ty);
    }

    @Override
    public double getTranslateX() {
        return values()[Matrix.MTRANS_X];
    }

    @Override
    public double getTranslateY() {
        return values()[Matrix.MTRANS_Y];
    }

    @Override
    public void rotate(double theta) {
        impl.postRotate((float) Math.toDegrees(theta));
    }

    @Override
    public boolean isIdentity() {
        return impl.isIdentity();
    }

    @Override
    public void setToTranslation(double tx, double ty) {
        impl.reset();
        impl.setTranslate((float) tx, (float) ty);
    }

    @Override
    public void setToScale(double sx, double sy) {
        impl.reset();
        impl.setScale((float) sx, (float) sy);
    }

    @Override
    public void getMatrix(double[] flatmatrix) {
        float[] v = values();
        flatmatrix[0] = v[Matrix.MSCALE_X];
        flatmatrix[1] = v[Matrix.MSKEW_Y];
        flatmatrix[2] = v[Matrix.MSKEW_X];
        flatmatrix[3] = v[Matrix.MSCALE_Y];
        flatmatrix[4] = v[Matrix.MTRANS_X];
        flatmatrix[5] = v[Matrix.MTRANS_Y];
    }

    @Override
    public void setToRotation(double theta) {
        impl.reset();
        impl.setRotate((float) Math.toDegrees(theta));
    }

    @Override
    public void setToRotation(double theta, double anchorx, double anchory) {
        impl.reset();
        impl.setRotate((float) Math.toDegrees(theta), (float) anchorx,
                (float) anchory);
    }

    @Override
    public GAffineTransform duplicate() {
        return new GAffineTransformA(impl);
    }

    @Override
    public void rotate(double theta, double x, double y) {
        impl.postRotate((float) Math.toDegrees(theta), (float) x, (float) y);
    }
}
