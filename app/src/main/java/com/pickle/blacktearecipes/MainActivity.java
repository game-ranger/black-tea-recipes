package com.pickle.blacktearecipes;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsetsController;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/**
 * Single-screen wrapper around the "홍차 레시피 수첩" page.
 *
 * <p>Starts by loading the GitHub Pages copy (https://game-ranger.github.io/black-tea-recipes/),
 * so pushing a new index.html to the repository updates the app without rebuilding the APK.
 * If the network is unavailable, the request fails or returns an HTTP error, the app falls back
 * to the offline copy bundled at file:///android_asset/index.html.
 */
public class MainActivity extends Activity {

    // GitHub Pages site (repository game-ranger/black-tea-recipes, Branch main / / (root)).
    private static final String REMOTE_URL = "https://game-ranger.github.io/black-tea-recipes/";
    private static final String REMOTE_HOST = "game-ranger.github.io";
    private static final String REMOTE_PATH_PREFIX = "/black-tea-recipes";

    // Offline copy shipped inside the APK.
    private static final String ASSET_URL = "file:///android_asset/index.html";
    private static final String ASSET_PREFIX = "file:///android_asset/";

    // If the GitHub Pages request hangs (captive portal, dead connection), fall back after this.
    private static final long REMOTE_TIMEOUT_MS = 8000L;

    // Match --bg of index.html in both palettes so the system bars blend with the page.
    private static final String COLOR_LIGHT_BG = "#FFFFFF";
    private static final String COLOR_DARK_BG = "#12151A";

    private WebView webView;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean usingFallback = false;
    private boolean remoteSettled = false;

    private final Runnable remoteTimeout = new Runnable() {
        @Override
        public void run() {
            if (!remoteSettled && !usingFallback) {
                loadFallback();
            }
        }
    };

    @SuppressLint("SetJavaScriptEnabled")
    @SuppressWarnings("deprecation")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor(COLOR_LIGHT_BG));
        webView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(webView);

        applySystemBarColors(false);

        WebSettings settings = webView.getSettings();
        // The page is a single self-contained HTML/JS app.
        settings.setJavaScriptEnabled(true);
        // localStorage: favorites, notes and custom recipes survive app restarts.
        settings.setDomStorageEnabled(true);
        // Needed when the offline copy is loaded from file:///android_asset/ (API 30+ defaults to false).
        settings.setAllowFileAccess(true);
        // Let the timer's voice alarm (audio element + WebAudio) play without a fresh tap.
        settings.setMediaPlaybackRequiresUserGesture(false);
        // Honor the page's responsive <meta name="viewport">.
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        // App-like feel: no pinch zoom controls bouncing around.
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        // Always ask the network for the latest index.html instead of trusting the HTTP cache,
        // so a freshly pushed GitHub Pages update shows up the next time the app is opened.
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // The page carries its own light/dark palettes; don't force algorithmic darkening.
            settings.setAlgorithmicDarkeningAllowed(false);
        }

        // The page reports which palette is on screen so the status/navigation bars can follow it.
        webView.addJavascriptInterface(new ThemeBridge(), "AndroidTea");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                // Keep navigation inside the GitHub Pages site or the bundled offline assets.
                Uri uri = request.getUrl();
                return !isAllowedPage(uri);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                Uri uri = (url != null) ? Uri.parse(url) : null;
                if (uri != null && isAllowedPage(uri)) {
                    if (!usingFallback && isRemotePage(uri)) {
                        remoteSettled = true;
                        handler.removeCallbacks(remoteTimeout);
                    }
                    // The app is a single page: drop earlier history entries (e.g. a failed
                    // remote attempt) so the back key always closes dialogs and then exits.
                    if (view.canGoBack()) {
                        view.clearHistory();
                    }
                    view.evaluateJavascript(THEME_SYNC_JS, null);
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request != null && request.isForMainFrame()) {
                    loadFallback();
                }
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request,
                                            WebResourceResponse errorResponse) {
                super.onReceivedHttpError(view, request, errorResponse);
                // e.g. GitHub Pages not enabled yet (404) or a server error.
                if (request != null && request.isForMainFrame()
                        && errorResponse != null && errorResponse.getStatusCode() >= 400) {
                    loadFallback();
                }
            }
        });

        if (hasNetwork()) {
            loadRemote();
        } else {
            loadFallback();
        }
    }

    /** Loads the GitHub Pages copy, adding a cache-busting query so the CDN serves the fresh file. */
    private void loadRemote() {
        usingFallback = false;
        remoteSettled = false;
        handler.removeCallbacks(remoteTimeout);
        handler.postDelayed(remoteTimeout, REMOTE_TIMEOUT_MS);
        String url = REMOTE_URL + "?v=" + System.currentTimeMillis();
        webView.loadUrl(url);
    }

    /** Loads the offline copy bundled in app/src/main/assets/index.html. */
    private void loadFallback() {
        if (usingFallback || webView == null) {
            return;
        }
        usingFallback = true;
        remoteSettled = true;
        handler.removeCallbacks(remoteTimeout);
        webView.stopLoading();
        webView.post(new Runnable() {
            @Override
            public void run() {
                if (webView != null) {
                    webView.loadUrl(ASSET_URL);
                }
            }
        });
    }

    private boolean isRemotePage(Uri uri) {
        if (uri == null) {
            return false;
        }
        String host = uri.getHost();
        String path = uri.getPath();
        return "https".equalsIgnoreCase(uri.getScheme())
                && REMOTE_HOST.equalsIgnoreCase(host)
                && path != null
                && (path.equals(REMOTE_PATH_PREFIX) || path.startsWith(REMOTE_PATH_PREFIX + "/"));
    }

    private boolean isAllowedPage(Uri uri) {
        if (uri == null) {
            return false;
        }
        if (uri.toString().startsWith(ASSET_PREFIX)) {
            return true;
        }
        return isRemotePage(uri);
    }

    private boolean hasNetwork() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (cm == null) {
            return false;
        }
        Network network = cm.getActiveNetwork();
        if (network == null) {
            return false;
        }
        NetworkCapabilities caps = cm.getNetworkCapabilities(network);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    public class ThemeBridge {
        @JavascriptInterface
        public void setTheme(final String mode) {
            final boolean dark = "dark".equals(mode);
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    applySystemBarColors(dark);
                }
            });
        }
    }

    @SuppressWarnings("deprecation")
    private void applySystemBarColors(boolean dark) {
        int color = Color.parseColor(dark ? COLOR_DARK_BG : COLOR_LIGHT_BG);
        getWindow().setStatusBarColor(color);
        getWindow().setNavigationBarColor(color);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                int lightBars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(dark ? 0 : lightBars, lightBars);
            }
        } else {
            View decor = getWindow().getDecorView();
            int flags = decor.getSystemUiVisibility();
            if (dark) {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            } else {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            }
            decor.setSystemUiVisibility(flags);
        }
    }

    // Runs once per page load: reports the current prefers-color-scheme and keeps listening for changes.
    private static final String THEME_SYNC_JS =
            "(function(){"
            + "function report(){"
            + "try{"
            + "var dark=window.matchMedia&&window.matchMedia('(prefers-color-scheme: dark)').matches;"
            + "if(window.AndroidTea&&window.AndroidTea.setTheme){window.AndroidTea.setTheme(dark?'dark':'light');}"
            + "}catch(e){}"
            + "}"
            + "try{"
            + "var mq=window.matchMedia?window.matchMedia('(prefers-color-scheme: dark)'):null;"
            + "if(mq){if(mq.addEventListener){mq.addEventListener('change',report);}else if(mq.addListener){mq.addListener(report);}}"
            + "}catch(e){}"
            + "report();"
            + "})()";

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (webView == null) {
            finish();
            return;
        }
        // Close an open recipe sheet first, then walk the WebView history, then exit.
        webView.evaluateJavascript(
                "(function(){"
                + "try{"
                + "var add=document.getElementById('addOverlay');"
                + "if(add&&add.classList.contains('show')&&typeof closeAddModal==='function'){closeAddModal();return 'handled';}"
                + "var detail=document.getElementById('detailOverlay');"
                + "if(detail&&detail.classList.contains('show')&&typeof closeDetail==='function'){closeDetail();return 'handled';}"
                + "}catch(e){}"
                + "return 'none';"
                + "})()",
                new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String value) {
                        if ("\"handled\"".equals(value)) {
                            return;
                        }
                        if (webView != null && webView.canGoBack()) {
                            webView.goBack();
                        } else {
                            finish();
                        }
                    }
                });
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(remoteTimeout);
        if (webView != null) {
            webView.removeJavascriptInterface("AndroidTea");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
