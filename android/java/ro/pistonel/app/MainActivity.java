package ro.pistonel.app;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Base64;
import android.util.Log;
import android.view.DisplayCutout;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Shows the page from assets and gives it what only the phone can do: files, camera, notifications, copies. */
public class MainActivity extends Activity {
    private static final String TAG = "Pistonel";
    // Reserved by Google for content that an app serves to itself; nothing is asked from the internet.
    static final String HOST = "appassets.androidplatform.net";
    private static final int EXPORT = 1;
    private static final int IMPORT = 2;
    private static final int PICK = 3;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ExecutorService net = Executors.newSingleThreadExecutor(); // Apart, so that a slow network never holds back a copy.
    private WebView web;
    private FrameLayout root;
    private SitePanel site;
    private boolean dark;
    private volatile int top; // Height of the camera cutout, in the page's pixels.
    private volatile boolean corner; // The cutout is over the left part, where the title of the first page stands.
    private final Runnable hide = new Runnable() {
        @Override
        public void run() {
            hideBars();
        }
    };
    private ValueCallback<Uri[]> picking;
    private File shot;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.ground));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        // Large system text is followed only as far as the cards still hold it.
        settings.setTextZoom(Math.min(115, Math.round(100 * getResources().getConfiguration().fontScale)));
        web.setWebViewClient(new Client());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                return pick(callback, params);
            }
        });
        web.addJavascriptInterface(new Bridge(), "Telefon");
        root = new FrameLayout(this);
        root.setBackgroundColor(getColor(R.color.ground));
        root.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        site = new SitePanel(this, root);
        dark = isNight(getResources().getConfiguration());
        fillScreen();
        web.loadUrl("https://" + HOST + "/index.html");
        Reminders.createChannel(this);
        Reminders.schedule(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        call("resume", null);
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) hideBars(); // The notification shade, a file picker or a dialog may have brought them back.
    }

    // ---------------------------------------------------------------- the whole screen

    /** The page takes the whole screen, also around the camera; it is told how tall the cutout is. */
    private void fillScreen() {
        Window window = getWindow();
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams params = window.getAttributes();
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(params);
        }
        if (Build.VERSION.SDK_INT >= 29) {
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View view, WindowInsets insets) {
                return placePage(insets);
            }
        });
        hideBars();
    }

    /** Keeps the page above the keyboard and passes on the height of the camera cutout. */
    private WindowInsets placePage(WindowInsets insets) {
        float density = getResources().getDisplayMetrics().density;
        DisplayCutout cutout = Build.VERSION.SDK_INT >= 28 ? insets.getDisplayCutout() : null;
        int height = cutout == null ? 0 : (int) Math.ceil(cutout.getSafeInsetTop() / density);
        boolean left = false;
        if (cutout != null) {
            for (Rect hole : cutout.getBoundingRects()) left |= hole.top == 0 && hole.left < 120 * density;
        }
        if (height != top || left != corner) {
            top = height;
            corner = left;
            call("top", height + ", " + left);
        }
        int keyboard;
        root.removeCallbacks(hide);
        if (Build.VERSION.SDK_INT >= 30) {
            keyboard = insets.getInsets(WindowInsets.Type.ime()).bottom;
            boolean shown = insets.isVisible(WindowInsets.Type.statusBars()) || insets.isVisible(WindowInsets.Type.navigationBars());
            if (shown && keyboard == 0) root.postDelayed(hide, 2500); // Pulled in from the edge: they leave again by themselves.
        } else {
            keyboard = insets.getSystemWindowInsetBottom();
            if (keyboard < 100 * density) keyboard = 0; // Only the navigation bar.
        }
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) web.getLayoutParams();
        if (params.bottomMargin != keyboard) {
            params.bottomMargin = keyboard;
            web.setLayoutParams(params);
        }
        return Build.VERSION.SDK_INT >= 30 ? WindowInsets.CONSUMED : insets.consumeSystemWindowInsets();
    }

    /** Hides the status bar and the navigation bar; a swipe from the edge shows them for a moment, in the colours of the theme. */
    private void hideBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController bars = getWindow().getInsetsController();
            if (bars == null) return;
            int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            bars.setSystemBarsAppearance(dark ? 0 : light, light);
            // From Android 12 the default lets the back gesture work at the first swipe while the bars are hidden.
            bars.setSystemBarsBehavior(Build.VERSION.SDK_INT >= 31 ? WindowInsetsController.BEHAVIOR_DEFAULT : WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            bars.hide(WindowInsets.Type.systemBars());
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | (dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
        }
    }

    @Override
    public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        call("night", String.valueOf(isNight(config)));
    }

    @Override
    protected void onDestroy() {
        worker.shutdown();
        net.shutdownNow();
        site.close();
        web.destroy();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.pistonel ? pistonel.back() : false", new ValueCallback<String>() {
            @Override
            public void onReceiveValue(String handled) {
                if (!"true".equals(handled)) finish();
            }
        });
    }

    private static boolean isNight(Configuration config) {
        return (config.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Calls a function of the page, with an argument already written as JavaScript. */
    void call(final String name, final String argument) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (isDestroyed()) return;
                web.evaluateJavascript("window.pistonel && pistonel." + name + "(" + (argument == null ? "" : argument) + ")", null);
            }
        });
    }

    private void toast(final String text) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(MainActivity.this, text, Toast.LENGTH_LONG).show();
            }
        });
    }

    // ---------------------------------------------------------------- the page and its files

    private final class Client extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            if (HOST.equals(uri.getHost())) return false;
            // The page never leaves the app. The donation page is the only link in it, and it opens in the phone's browser.
            if ("https".equals(uri.getScheme()) && "ko-fi.com".equals(uri.getHost())) start(new Intent(Intent.ACTION_VIEW, uri), 0);
            return true;
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            if (!HOST.equals(uri.getHost())) return null;
            String path = uri.getPath();
            try {
                if (path != null && path.startsWith("/poze/")) {
                    File file = Files.photo(MainActivity.this, path.substring(6));
                    if (file != null && file.exists()) return new WebResourceResponse(Files.mime(file.getName()), null, new FileInputStream(file));
                } else if (path != null && path.length() > 1 && !path.contains("..")) {
                    return new WebResourceResponse(assetMime(path), path.endsWith(".bin") ? null : "UTF-8", getAssets().open(path.substring(1)));
                }
            } catch (IOException e) {
                Log.w(TAG, "Lipsește " + path);
            }
            return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", null, new ByteArrayInputStream(new byte[0]));
        }

        @Override
        public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            recreate(); // Everything is already saved, so the page simply starts again.
            return true;
        }
    }

    static String assetMime(String path) {
        if (path.endsWith(".html")) return "text/html";
        if (path.endsWith(".js")) return "text/javascript";
        return "application/octet-stream";
    }

    // ---------------------------------------------------------------- photos, PDFs, camera

    private boolean pick(ValueCallback<Uri[]> callback, WebChromeClient.FileChooserParams params) {
        if (picking != null) picking.onReceiveValue(null);
        picking = callback;
        boolean pdf = false;
        for (String type : params.getAcceptTypes()) if (type != null && type.contains("pdf")) pdf = true;
        shot = Files.newShot(this);
        Uri place = Files.uri("camera", shot.getName());
        Intent camera = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, place)
                .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        camera.setClipData(ClipData.newRawUri("", place));
        Intent gallery = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(pdf ? "*/*" : "image/*")
                .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, params.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE);
        if (pdf) gallery.putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"image/*", "application/pdf"});
        Intent both = Intent.createChooser(gallery, pdf
                ? Lang.pick(this, "Fă o poză sau alege un fișier", "Készíts fotót, vagy válassz egy fájlt")
                : Lang.pick(this, "Fă o poză sau alege una", "Készíts fotót, vagy válassz egyet"))
                .putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[] {camera});
        boolean many = params.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE;
        Intent[] tries = params.isCaptureEnabled() ? new Intent[] {camera, gallery} : many ? new Intent[] {gallery} : new Intent[] {both, gallery};
        for (Intent intent : tries) {
            try {
                startActivityForResult(intent, PICK);
                return true;
            } catch (ActivityNotFoundException e) {
                Log.w(TAG, "Fără aplicație pentru " + intent.getAction());
            }
        }
        picking = null;
        toast(Lang.pick(this, "Telefonul nu are o aplicație pentru poze", "A telefonon nincs alkalmazás a fotókhoz"));
        return false;
    }

    private void picked(int result, Intent data) {
        if (picking == null) return;
        Uri[] uris = null;
        if (result == RESULT_OK) {
            if (data != null && data.getClipData() != null && data.getClipData().getItemCount() > 0 && !isShot(data.getClipData().getItemAt(0).getUri())) {
                ClipData clip = data.getClipData();
                uris = new Uri[clip.getItemCount()];
                for (int i = 0; i < uris.length; i++) uris[i] = clip.getItemAt(i).getUri();
            } else if (data != null && data.getData() != null && !isShot(data.getData())) {
                uris = new Uri[] {data.getData()};
            } else if (shot != null && shot.length() > 0) {
                uris = new Uri[] {Files.uri("camera", shot.getName())};
            }
        }
        picking.onReceiveValue(uris);
        picking = null;
    }

    private static boolean isShot(Uri uri) {
        return uri != null && Files.AUTHORITY.equals(uri.getAuthority());
    }

    // ---------------------------------------------------------------- copies

    @Override
    protected void onActivityResult(final int request, int result, Intent data) {
        if (request == PICK) {
            picked(result, data);
            return;
        }
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        worker.execute(new Runnable() {
            @Override
            public void run() {
                boolean ok = false;
                try {
                    if (request == EXPORT) {
                        export(uri);
                    } else {
                        try (InputStream in = getContentResolver().openInputStream(uri)) {
                            Backup.restore(MainActivity.this, in);
                        }
                    }
                    ok = true;
                } catch (Exception e) {
                    Log.e(TAG, "Copia nu a mers", e);
                }
                call("copied", "{act:'" + (request == EXPORT ? "export" : "import") + "',ok:" + ok + "}");
            }
        });
    }

    /** Writes the copy where the person chose; a file that could not be finished is not left behind. */
    private void export(Uri uri) throws IOException {
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null) throw new IOException("Locul ales nu se deschide");
            Backup.write(this, out);
        } catch (IOException | RuntimeException e) {
            try {
                DocumentsContract.deleteDocument(getContentResolver(), uri);
            } catch (Exception ignored) {
                // Some places do not let a file be removed.
            }
            throw e;
        }
    }

    void start(final Intent intent, final int request) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (request == 0) startActivity(intent); else startActivityForResult(intent, request);
                } catch (ActivityNotFoundException e) {
                    toast(Lang.pick(MainActivity.this, "Telefonul nu are o aplicație pentru asta", "A telefonon nincs ehhez alkalmazás"));
                }
            }
        });
    }

    /** What the page can call. These run on a WebView thread, not on the main one. */
    final class Bridge {
        /** The page tells its language at every start and when another one is picked. */
        @JavascriptInterface
        public void language(String language) {
            Lang.set(MainActivity.this, language);
            Reminders.createChannel(MainActivity.this); // The channel's name in the phone's settings follows it.
        }

        /** The version on the phone. */
        @JavascriptInterface
        public String version() {
            return Update.installed(MainActivity.this);
        }

        /** The newer version found by the last search, as JSON, or "". */
        @JavascriptInterface
        public String newer() {
            return Update.newer(MainActivity.this);
        }

        /** Looks for a newer version: at most once a day by itself, or now, when the person asks. */
        @JavascriptInterface
        public void search(final boolean now) {
            net.execute(new Runnable() {
                @Override
                public void run() {
                    long time = System.currentTimeMillis();
                    if (!now && !Update.isDue(MainActivity.this, time)) return;
                    String act;
                    try {
                        Update.search(MainActivity.this, time);
                        act = Update.newer(MainActivity.this).isEmpty() ? "same" : "found";
                    } catch (IOException | JSONException e) {
                        Log.w(TAG, "GitHub nu a răspuns", e);
                        act = "bad";
                    }
                    call("fresh", "{act:'" + act + "'}");
                }
            });
        }

        /** Brings the newer version, then opens Android's own window for installing it. */
        @JavascriptInterface
        public void fetch() {
            net.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        File file = Update.fetch(MainActivity.this, new Update.Progress() {
                            @Override
                            public void at(long bytes) {
                                call("fresh", "{act:'load',got:" + bytes + "}");
                            }
                        });
                        Uri uri = Files.uri("versiune", file.getName());
                        call("fresh", "{act:'ready'}");
                        start(new Intent(Intent.ACTION_VIEW).setDataAndType(uri, Files.mime(file.getName()))
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), 0);
                    } catch (IOException | JSONException | RuntimeException e) {
                        Log.w(TAG, "Versiunea nouă nu a ajuns", e);
                        call("fresh", "{act:'fail'}");
                    }
                }
            });
        }

        /** The saved data, "" when there is none, or null when it is there but could not be read. */
        @JavascriptInterface
        public String load() {
            try {
                return Store.load(MainActivity.this);
            } catch (IOException e) {
                Log.e(TAG, "Citirea datelor a eșuat", e);
                return null;
            }
        }

        @JavascriptInterface
        public boolean save(String json) {
            try {
                Store.save(MainActivity.this, json);
                return true;
            } catch (Exception e) {
                Log.e(TAG, "Salvarea datelor a eșuat", e);
                return false;
            }
        }

        /** Keeps a photo or a PDF and returns its name, or "" when it could not be written. */
        @JavascriptInterface
        public String saveFile(String base64, String kind) {
            File file = Files.newPhoto(MainActivity.this, "pdf".equals(kind) ? "pdf" : "jpg");
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(Base64.decode(base64, Base64.DEFAULT));
                return file.getName();
            } catch (Exception e) {
                Log.e(TAG, "Fișierul nu a fost salvat", e);
                file.delete();
                return "";
            }
        }

        @JavascriptInterface
        public void openFile(String name, String title) {
            File file = Files.photo(MainActivity.this, name);
            if (file == null || !file.exists()) {
                toast(Lang.pick(MainActivity.this, "Fișierul nu mai e pe telefon", "A fájl már nincs a telefonon"));
                return;
            }
            Uri uri = Files.uri("poze", name);
            Intent view = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, Files.mime(name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            view.setClipData(ClipData.newRawUri(title, uri));
            start(view, 0);
        }

        /** Opens an official site in a tab of the phone's browser over the app, with what has to be typed there already copied. */
        @JavascriptInterface
        public void openSite(String url, String copy) {
            Uri uri = Uri.parse(url);
            if (!SitePanel.isOfficial(uri)) return;
            if (copy != null && !copy.isEmpty()) {
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Pistonel", copy));
                toast(Lang.pick(MainActivity.this, "Am copiat ", "Kimásolva: ") + copy);
            }
            Bundle tab = new Bundle();
            tab.putBinder("android.support.customtabs.extra.SESSION", null); // Asks for a tab; a browser without them opens as usual.
            start(new Intent(Intent.ACTION_VIEW, uri).putExtras(tab), 0);
        }

        /** Shows an official site over a part of the page; the page fills in the form there. */
        @JavascriptInterface
        public void siteOpen(final String url, final int left, final int top, final int width, final int height) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    site.open(url, left, top, width, height);
                }
            });
        }

        @JavascriptInterface
        public void sitePlace(final int left, final int top, final int width, final int height) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    site.place(left, top, width, height);
                }
            });
        }

        @JavascriptInterface
        public void siteRun(final String script) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    site.run(script);
                }
            });
        }

        @JavascriptInterface
        public void siteClose() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    site.close();
                }
            });
        }

        /** Removes files that no car uses any more. */
        @JavascriptInterface
        public void clean(String names) {
            try {
                JSONArray list = new JSONArray(names);
                Set<String> used = new HashSet<String>();
                for (int i = 0; i < list.length(); i++) used.add(list.getString(i));
                Files.clean(MainActivity.this, used);
            } catch (JSONException e) {
                Log.w(TAG, "Listă greșită", e);
            }
        }

        /** After a car was deleted: its notifications and the photos left from the camera go too. */
        @JavascriptInterface
        public void forget() {
            Files.forgetShots(MainActivity.this);
            try {
                Reminders.forget(MainActivity.this);
            } catch (IOException | JSONException e) {
                Log.w(TAG, "Notificările nu au fost curățate", e);
            }
        }

        @JavascriptInterface
        public boolean night() {
            return isNight(getResources().getConfiguration());
        }

        @JavascriptInterface
        public int top() {
            return top;
        }

        @JavascriptInterface
        public boolean corner() {
            return corner;
        }

        @JavascriptInterface
        public void bars(final boolean night) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    int color = night ? 0xFF1B1E25 : 0xFFD9DEE7;
                    dark = night;
                    root.setBackgroundColor(color);
                    web.setBackgroundColor(color);
                    hideBars();
                }
            });
        }

        /** Asked once, right after the first date is written, when it is clear what the notifications are for. */
        @JavascriptInterface
        public void askNotify() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    String permission = Manifest.permission.POST_NOTIFICATIONS;
                    if (Build.VERSION.SDK_INT < 33 || checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
                            || getPreferences(MODE_PRIVATE).getBoolean("asked", false)) return;
                    getPreferences(MODE_PRIVATE).edit().putBoolean("asked", true).apply();
                    requestPermissions(new String[] {permission}, 1);
                }
            });
        }

        @JavascriptInterface
        public boolean canNotify() {
            return getSystemService(NotificationManager.class).areNotificationsEnabled();
        }

        /** The phone's own question the first time, then its settings page for this app. */
        @JavascriptInterface
        public void allowNotify() {
            if (Build.VERSION.SDK_INT >= 33 && !getPreferences(MODE_PRIVATE).getBoolean("asked", false)) askNotify();
            else start(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()), 0);
        }

        @JavascriptInterface
        public void exportCopy(String name) {
            start(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/zip").putExtra(Intent.EXTRA_TITLE, name), EXPORT);
        }

        @JavascriptInterface
        public void importCopy() {
            start(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), IMPORT);
        }
    }
}
