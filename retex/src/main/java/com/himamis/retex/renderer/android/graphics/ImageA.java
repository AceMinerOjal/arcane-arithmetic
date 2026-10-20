package com.himamis.retex.renderer.android.graphics;

import com.himamis.retex.renderer.share.platform.graphics.Graphics2DInterface;
import com.himamis.retex.renderer.share.platform.graphics.Image;

import android.graphics.Bitmap;
import android.graphics.Canvas;

/**
 * Android implementation of the renderer's {@link Image} backed by an
 * {@link android.graphics.Bitmap}.
 */
public class ImageA implements Image {

    private final Bitmap bitmap;

    public ImageA(int width, int height, int type) {
        this(Bitmap.createBitmap(Math.max(1, width), Math.max(1, height),
                type == TYPE_INT_RGB ? Bitmap.Config.ARGB_8888
                        : Bitmap.Config.ARGB_8888));
    }

    public ImageA(Bitmap bitmap) {
        this.bitmap = bitmap;
    }

    public Bitmap getBitmap() {
        return bitmap;
    }

    @Override
    public int getWidth() {
        return bitmap.getWidth();
    }

    @Override
    public int getHeight() {
        return bitmap.getHeight();
    }

    @Override
    public Graphics2DInterface createGraphics2D() {
        return new Graphics2DA(new Canvas(bitmap));
    }
}
