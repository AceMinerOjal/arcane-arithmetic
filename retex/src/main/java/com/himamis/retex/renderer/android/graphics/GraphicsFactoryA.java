package com.himamis.retex.renderer.android.graphics;

import org.geogebra.common.awt.GColor;

import com.himamis.retex.renderer.share.platform.FactoryProvider;
import com.himamis.retex.renderer.share.platform.graphics.GraphicsFactory;
import com.himamis.retex.renderer.share.platform.graphics.Image;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

/**
 * Android implementation of {@link GraphicsFactory}.
 */
public class GraphicsFactoryA extends GraphicsFactory {

    @Override
    public GColor createColor(int red, int green, int blue, int alpha) {
        return GColor.newColor(red, green, blue).deriveWithAlpha(alpha);
    }

    @Override
    public Image createImage(int width, int height, int type) {
        return new ImageA(width, height, type);
    }

    @Override
    public Image createImage(String base64, int width, int height) {
        String pngBase64 = base64;
        final String pngMarker = "data:image/png;base64,";
        if (pngBase64.startsWith(pngMarker)) {
            pngBase64 = pngBase64.substring(pngMarker.length());
        } else {
            FactoryProvider.debugS("invalid base64 image");
            return null;
        }
        byte[] imageData = Base64.decode(pngBase64, Base64.DEFAULT);
        Bitmap bitmap = BitmapFactory.decodeByteArray(imageData, 0,
                imageData.length);
        if (bitmap == null) {
            return null;
        }
        return new ImageA(bitmap);
    }
}
