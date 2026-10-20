package org.geogebra.common.awt.android;

import android.graphics.Path;

/**
 * Internal bridge used by {@link Graphics2DA}: every Android-backed shape can
 * hand out an {@link android.graphics.Path} so it can be drawn on a canvas,
 * mirroring how the desktop canvas classes expose their native shape.
 */
public interface AndroidShape {

    /** The path to draw/fill for this shape (never null). */
    Path androidPath();
}
