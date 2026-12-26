package ro.pistonel.app;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** One zip with everything: the data and the photos. The person puts it wherever they want, Drive included. */
final class Backup {
    private static final String DATA = "date.json";
    private static final String PHOTOS = "poze/";
    private static final long MAX_DATA = 20L * 1024 * 1024;
    private static final long MAX_ALL = 2048L * 1024 * 1024;

    private Backup() {}

    static void write(Context context, OutputStream target) throws IOException {
        String json = Store.load(context);
        ZipOutputStream zip = new ZipOutputStream(target);
        zip.putNextEntry(new ZipEntry(DATA));
        zip.write((json.isEmpty() ? "{\"version\":1,\"cars\":[]}" : json).getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
        File[] photos = Files.photos(context).listFiles();
        if (photos != null) {
            for (File file : photos) {
                if (!Files.isName(file.getName())) continue;
                zip.putNextEntry(new ZipEntry(PHOTOS + file.getName()));
                try (InputStream in = new FileInputStream(file)) {
                    copy(in, zip, MAX_ALL);
                }
                zip.closeEntry();
            }
        }
        zip.finish();
        zip.flush();
    }

    /** Replaces the data only after the whole copy was read and looks right. */
    static void restore(Context context, InputStream source) throws IOException, JSONException {
        File waiting = new File(context.getCacheDir(), "adusa");
        empty(waiting);
        waiting.mkdirs();
        String json = null;
        long room = MAX_ALL;
        try {
            ZipInputStream zip = new ZipInputStream(source);
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if (DATA.equals(name)) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    copy(zip, out, MAX_DATA);
                    json = new String(out.toByteArray(), StandardCharsets.UTF_8);
                } else if (name.startsWith(PHOTOS) && Files.isName(name.substring(PHOTOS.length()))) {
                    try (OutputStream out = new FileOutputStream(new File(waiting, name.substring(PHOTOS.length())))) {
                        room -= copy(zip, out, room);
                    }
                }
            }
            if (json == null) throw new IOException("Nu e o copie Pistonel");
            new JSONObject(json).getJSONArray("cars");
            File[] files = waiting.listFiles();
            if (files != null) {
                for (File file : files) {
                    File place = new File(Files.photos(context), file.getName());
                    try (InputStream in = new FileInputStream(file); OutputStream out = new FileOutputStream(place)) {
                        copy(in, out, MAX_ALL);
                    }
                }
            }
            Store.save(context, json);
        } finally {
            empty(waiting);
        }
    }

    private static long copy(InputStream in, OutputStream out, long max) throws IOException {
        byte[] buffer = new byte[65536];
        long all = 0;
        int n;
        while ((n = in.read(buffer)) > 0) {
            all += n;
            if (all > max) throw new IOException("Copia e prea mare");
            out.write(buffer, 0, n);
        }
        return all;
    }

    private static void empty(File dir) {
        File[] files = dir.listFiles();
        if (files != null) for (File file : files) file.delete();
        dir.delete();
    }
}
