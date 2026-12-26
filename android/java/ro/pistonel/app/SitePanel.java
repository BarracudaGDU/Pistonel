package ro.pistonel.app;

import android.content.Intent;
import android.graphics.Outline;
import android.net.Uri;
import android.net.http.SslError;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.webkit.CookieManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SslErrorHandler;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONObject;

/**
 * An official site, shown over a part of the page. It is a separate view, without the bridge, so the site cannot reach
 * the person's data; the page only fills in the form and reads the text that is on the screen.
 */
final class SitePanel {
    private static final String[] SITES = {"aida.info.ro", "rarom.ro", "etoll.ro", "erovinieta.ro"};

    private final MainActivity activity;
    private final FrameLayout root;
    private WebView view;
    private boolean failed;

    SitePanel(MainActivity activity, FrameLayout root) {
        this.activity = activity;
        this.root = root;
    }

    static boolean isOfficial(Uri uri) {
        String host = uri.getHost();
        if (host == null || !"https".equals(uri.getScheme())) return false;
        for (String site : SITES) if (host.equals(site) || host.endsWith("." + site)) return true;
        return false;
    }

    /** The place is in the page's pixels. */
    void open(String url, int left, int top, int width, int height) {
        if (!isOfficial(Uri.parse(url))) return;
        close();
        failed = false;
        view = new WebView(activity);
        WebSettings settings = view.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setUseWideViewPort(true); // The older sites are made for a computer's screen: shown whole, then enlarged by hand.
        settings.setLoadWithOverviewMode(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, true); // The code against robots needs them.
        final float corner = 22 * density();
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View shape, Outline outline) {
                outline.setRoundRect(0, 0, shape.getWidth(), shape.getHeight(), corner);
            }
        });
        view.setClipToOutline(true);
        view.setVisibility(View.INVISIBLE);
        view.setWebChromeClient(new WebChromeClient());
        view.setWebViewClient(new Client());
        root.addView(view, new FrameLayout.LayoutParams(0, 0));
        place(left, top, width, height);
        view.loadUrl(url);
    }

    void place(int left, int top, int width, int height) {
        if (view == null) return;
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) view.getLayoutParams();
        params.leftMargin = Math.round(left * density());
        params.topMargin = Math.round(top * density());
        params.width = Math.round(width * density());
        params.height = Math.round(height * density());
        view.setLayoutParams(params);
    }

    /** Runs a script of the app in the site and gives its answer to the page. */
    void run(String script) {
        if (view == null) return;
        final WebView asked = view;
        view.evaluateJavascript(script, new ValueCallback<String>() {
            @Override
            public void onReceiveValue(String answer) {
                if (asked == view && answer != null) tell("said", JSONObject.quote(answer));
            }
        });
    }

    void close() {
        if (view == null) return;
        WebView old = view;
        view = null;
        root.removeView(old);
        old.stopLoading();
        old.destroy();
    }

    private void tell(String event, String argument) {
        activity.call("site", "'" + event + "'" + (argument == null ? "" : "," + argument));
    }

    private float density() {
        return activity.getResources().getDisplayMetrics().density;
    }

    private final class Client extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView site, WebResourceRequest request) {
            if (!request.isForMainFrame() || isOfficial(request.getUrl())) return false;
            if (request.hasGesture() && "https".equals(request.getUrl().getScheme())) {
                activity.start(new Intent(Intent.ACTION_VIEW, request.getUrl()), 0); // Other links open in the browser.
            }
            return true;
        }

        @Override
        public void onPageCommitVisible(WebView site, String url) {
            if (site != view || failed) return;
            site.setVisibility(View.VISIBLE);
            tell("loaded", null);
        }

        @Override
        public void onReceivedError(WebView site, WebResourceRequest request, WebResourceError error) {
            if (site == view && request.isForMainFrame()) fail();
        }

        /** The connection cannot be trusted: nothing of the car's data is sent there. */
        @Override
        public void onReceivedSslError(WebView site, SslErrorHandler handler, SslError error) {
            handler.cancel();
            Uri asked = Uri.parse(error.getUrl());
            if (site == view && isOfficial(asked) && site.getVisibility() != View.VISIBLE) fail();
        }

        @Override
        public boolean onRenderProcessGone(WebView site, RenderProcessGoneDetail detail) {
            if (site == view) {
                view = null;
                ((ViewGroup) site.getParent()).removeView(site);
                site.destroy();
                tell("failed", null);
            }
            return true;
        }

        private void fail() {
            failed = true;
            view.setVisibility(View.INVISIBLE);
            tell("failed", null);
        }
    }
}
