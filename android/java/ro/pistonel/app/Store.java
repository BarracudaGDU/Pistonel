package ro.pistonel.app;

import android.content.Context;
import android.util.AtomicFile;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Keeps all app data in one JSON file in the app's private storage. */
final class Store {
    private static final Object LOCK = new Object();

    private Store() {}

    private static File file(Context context) {
        return new File(context.getFilesDir(), "date.json");
    }

    /** Returns the saved JSON, or an empty string when nothing usable is saved. */
    static String load(Context context) throws IOException {
        synchronized (LOCK) {
            File file = file(context);
            String text;
            try {
                text = new String(new AtomicFile(file).readFully(), StandardCharsets.UTF_8);
            } catch (FileNotFoundException e) {
                return "";
            }
            try {
                new JSONObject(text);
                return text;
            } catch (JSONException e) {
                // Set the damaged file aside so that the next save cannot destroy it.
                file.renameTo(new File(context.getFilesDir(), "date-deteriorat.json"));
                return "";
            }
        }
    }

    static void save(Context context, String json) throws IOException, JSONException {
        new JSONObject(json);
        synchronized (LOCK) {
            AtomicFile atomic = new AtomicFile(file(context));
            FileOutputStream out = atomic.startWrite();
            try {
                out.write(json.getBytes(StandardCharsets.UTF_8));
                atomic.finishWrite(out);
            } catch (IOException e) {
                atomic.failWrite(out);
                throw e;
            }
        }
    }
}
