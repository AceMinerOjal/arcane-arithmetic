package calc.app.data;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Minimal file-content provider that hands exported graph PNGs to other apps
 * (share sheets) as a {@code content://} URI. The app is deliberately
 * framework-only (no AndroidX), so this stands in for
 * {@code androidx.core.content.FileProvider}. Only files directly inside the
 * app cache's {@code shared/} directory are served; path traversal is rejected.
 */
public final class ExportProvider extends ContentProvider {

    /** Suffix of the provider authority declared in the manifest. */
    public static final String AUTHORITY_SUFFIX = ".exports";

    /** Builds the shareable URI for a file previously written by {@link #sharedDir}. */
    public static Uri uriFor(Context context, File file) {
        return new Uri.Builder()
                .scheme("content")
                .authority(context.getPackageName() + AUTHORITY_SUFFIX)
                .appendPath(file.getName())
                .build();
    }

    /** The directory exported/shareable files must live in. Created on demand. */
    public static File sharedDir(Context context) {
        File dir = new File(context.getCacheDir(), "shared");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("cannot create shared export dir");
        }
        return dir;
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        Context ctx = getContext();
        if (ctx == null) {
            throw new FileNotFoundException("no context");
        }
        File root = sharedDir(ctx);
        File file = new File(root, uri.getLastPathSegment());
        try {
            String canonicalRoot = root.getCanonicalPath() + File.separator;
            if (!file.getCanonicalPath().startsWith(canonicalRoot)) {
                throw new FileNotFoundException("path outside provider root");
            }
        } catch (java.io.IOException e) {
            throw new FileNotFoundException(e.getMessage());
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        return "image/png";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("read-only provider");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
