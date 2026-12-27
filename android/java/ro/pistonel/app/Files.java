package ro.pistonel.app;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/** The photos and PDFs of the app, and the way to lend one of them to the camera or to a viewer. */
public class Files extends ContentProvider {
    static final String AUTHORITY = "ro.pistonel.app.files";
    private static final Pattern NAME = Pattern.compile("[a-z0-9-]{1,60}\\.(jpg|pdf)");

    static File photos(Context context) {
        File dir = new File(context.getFilesDir(), "poze");
        dir.mkdirs();
        return dir;
    }

    private static File shots(Context context) {
        File dir = new File(context.getCacheDir(), "camera");
        dir.mkdirs();
        return dir;
    }

    static boolean isName(String name) {
        return name != null && NAME.matcher(name).matches();
    }

    /** The file with this name, or null when the name is not one the app could have given. */
    static File photo(Context context, String name) {
        return isName(name) ? new File(photos(context), name) : null;
    }

    static File newPhoto(Context context, String kind) {
        return new File(photos(context), UUID.randomUUID() + "." + kind);
    }

    /** An empty place for the camera; the photos taken before are no longer needed there. */
    static File newShot(Context context) {
        forgetShots(context);
        return new File(shots(context), UUID.randomUUID() + ".jpg");
    }

    static void forgetShots(Context context) {
        File[] old = shots(context).listFiles();
        if (old != null) for (File file : old) file.delete();
    }

    static Uri uri(String folder, String name) {
        return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(folder).appendPath(name).build();
    }

    static String mime(String name) {
        if (name.endsWith(".apk")) return "application/vnd.android.package-archive";
        return name.endsWith(".pdf") ? "application/pdf" : "image/jpeg";
    }

    static void clean(Context context, Set<String> used) {
        File[] all = photos(context).listFiles();
        if (all != null) for (File file : all) if (!used.contains(file.getName())) file.delete();
    }

    private File find(Uri uri) throws FileNotFoundException {
        List<String> path = uri.getPathSegments();
        if (path.size() == 2 && isName(path.get(1))) {
            if ("poze".equals(path.get(0))) return new File(photos(getContext()), path.get(1));
            if ("camera".equals(path.get(0))) return new File(shots(getContext()), path.get(1));
        }
        if (path.size() == 2 && "versiune".equals(path.get(0)) && path.get(1).matches("Pistonel-[0-9.]{3,20}\\.apk")) {
            return new File(Update.folder(getContext()), path.get(1)); // Lent only to the phone's installer.
        }
        throw new FileNotFoundException(uri.toString());
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        boolean camera = "camera".equals(uri.getPathSegments().get(0));
        // Only the camera writes, and only in its own place.
        return ParcelFileDescriptor.open(find(uri), camera ? ParcelFileDescriptor.parseMode(mode) : ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        return mime(uri.getLastPathSegment());
    }

    @Override
    public Cursor query(Uri uri, String[] columns, String where, String[] args, String order) {
        String[] names = columns == null ? new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : columns;
        MatrixCursor cursor = new MatrixCursor(names, 1);
        try {
            File file = find(uri);
            Object[] row = new Object[names.length];
            for (int i = 0; i < names.length; i++) {
                if (OpenableColumns.DISPLAY_NAME.equals(names[i])) row[i] = file.getName();
                else if (OpenableColumns.SIZE.equals(names[i])) row[i] = file.length();
            }
            cursor.addRow(row);
        } catch (FileNotFoundException e) {
            // An unknown address has no rows.
        }
        return cursor;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int delete(Uri uri, String where, String[] args) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int update(Uri uri, ContentValues values, String where, String[] args) {
        throw new UnsupportedOperationException();
    }
}
