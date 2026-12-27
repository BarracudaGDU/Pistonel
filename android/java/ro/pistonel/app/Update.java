package ro.pistonel.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.regex.Pattern;

/** Finds a newer version among the releases on GitHub and brings its file. Android itself checks the signature and installs it. */
final class Update {
    /** Told how much of the file is here. */
    interface Progress {
        void at(long bytes);
    }

    static String latest = "https://api.github.com/repos/BarracudaGDU/Pistonel/releases/latest"; // The tests put another one here.
    static String files = "https://github.com/BarracudaGDU/Pistonel/releases/download/";
    private static final long PAUSE = 20 * 60 * 60 * 1000L; // Once a day, also when the app is opened a little earlier than yesterday.
    private static final long LARGEST = 60L << 20;
    private static final Pattern VERSION = Pattern.compile("\\d{1,4}(\\.\\d{1,4}){1,3}");

    private Update() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("versiune", Context.MODE_PRIVATE);
    }

    static File folder(Context context) {
        File dir = new File(context.getCacheDir(), "versiune");
        dir.mkdirs();
        return dir;
    }

    static String installed(Context context) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    static boolean isNewer(String version, String than) {
        if (!VERSION.matcher(version).matches() || !VERSION.matcher(than).matches()) return false;
        String[] a = version.split("\\."), b = than.split("\\.");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? Integer.parseInt(a[i]) : 0, y = i < b.length ? Integer.parseInt(b[i]) : 0;
            if (x != y) return x > y;
        }
        return false;
    }

    /** The newer version found by the last search, or null. */
    private static JSONObject known(Context context) {
        try {
            JSONObject found = new JSONObject(prefs(context).getString("found", "{}"));
            return isNewer(found.optString("version"), installed(context)) ? found : null;
        } catch (JSONException e) {
            return null;
        }
    }

    /** The same, as the page reads it, or "". After an update the downloaded file is no longer needed. */
    static String newer(Context context) {
        JSONObject found = known(context);
        if (found == null) {
            clean(context);
            return "";
        }
        try {
            return new JSONObject().put("version", found.getString("version")).put("size", found.getLong("size"))
                    .put("notes", found.optString("notes")).put("ready", file(context, found).exists()).toString();
        } catch (JSONException e) {
            return "";
        }
    }

    static boolean isDue(Context context, long now) {
        long last = prefs(context).getLong("asked", 0);
        return now - last > PAUSE || now < last;
    }

    /** Asks GitHub for the latest release. Nothing about the phone or the cars is in the question. */
    static void search(Context context, long now) throws IOException, JSONException {
        HttpURLConnection line = open(latest);
        String text;
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            copy(line.getInputStream(), out, 1 << 20, null);
            text = new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            line.disconnect();
        }
        JSONObject release = new JSONObject(text), found = new JSONObject();
        String version = release.getString("tag_name").replaceFirst("^v", "");
        JSONArray assets = release.getJSONArray("assets");
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.getJSONObject(i);
            String url = asset.getString("browser_download_url");
            if (!VERSION.matcher(version).matches() || !url.startsWith(files) || !url.endsWith(".apk")) continue;
            found.put("version", version).put("url", url).put("size", asset.getLong("size")).put("notes", release.optString("body"))
                    .put("digest", asset.optString("digest"));
            break;
        }
        prefs(context).edit().putString("found", found.toString()).putLong("asked", now).apply();
    }

    /** The file of the newer version, downloaded now or before; it is given only when it is whole and is this app. */
    static File fetch(Context context, Progress progress) throws IOException, JSONException {
        JSONObject found = known(context);
        if (found == null) throw new IOException("Nicio versiune mai nouă");
        File file = file(context, found);
        if (file.exists()) return file;
        clean(context);
        File part = new File(folder(context), "descarcare.part");
        try {
            MessageDigest hash = MessageDigest.getInstance("SHA-256");
            HttpURLConnection line = open(found.getString("url"));
            try (OutputStream out = new FileOutputStream(part)) {
                copy(line.getInputStream(), new DigestOutputStream(out, hash), LARGEST, progress);
            } finally {
                line.disconnect();
            }
            StringBuilder hex = new StringBuilder("sha256:");
            for (byte b : hash.digest()) hex.append(String.format("%02x", b));
            if (part.length() != found.getLong("size") || !hex.toString().equals(found.getString("digest"))) throw new IOException("Fișierul nu e întreg");
            if (!isThisApp(context, part)) throw new IOException("Fișierul nu e Pistonel");
            if (!part.renameTo(file)) throw new IOException("Fișierul nu a putut fi pus la loc");
            return file;
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        } finally {
            part.delete();
        }
    }

    private static boolean isThisApp(Context context, File apk) {
        PackageInfo info = context.getPackageManager().getPackageArchiveInfo(apk.getPath(), 0);
        return info != null && context.getPackageName().equals(info.packageName);
    }

    private static File file(Context context, JSONObject found) throws JSONException {
        return new File(folder(context), "Pistonel-" + found.getString("version") + ".apk");
    }

    private static void clean(Context context) {
        File[] old = folder(context).listFiles();
        if (old != null) for (File file : old) file.delete();
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection line = (HttpURLConnection) new URL(url).openConnection();
        line.setConnectTimeout(15000);
        line.setReadTimeout(20000);
        line.setUseCaches(false);
        line.setRequestProperty("User-Agent", "Pistonel"); // GitHub wants a name; the default one would tell the phone's model.
        if (line.getResponseCode() != 200) {
            line.disconnect();
            throw new IOException("Răspuns " + line.getResponseCode());
        }
        return line;
    }

    private static void copy(InputStream in, OutputStream out, long most, Progress progress) throws IOException {
        byte[] block = new byte[32768];
        long all = 0, told = 0;
        for (int n; (n = in.read(block)) > 0; ) {
            all += n;
            if (all > most) throw new IOException("Prea mare");
            out.write(block, 0, n);
            if (progress != null && all - told > 100000) progress.at(told = all);
        }
    }
}
